package com.diagyar.app.elm

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import com.diagyar.app.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.util.UUID

enum class ConnectionStage(val fa: String) {
    BT_DISCONNECTED("بلوتوث قطع است"), BT_CONNECTED("بلوتوث متصل شد"),
    ELM_RESPONDING("ELM327 پاسخ می‌دهد"), ECU_DETECTED("ECU شناسایی شد"),
    SESSION_READY("جلسه عیب‌یابی آماده است")
}

data class CommLogEntry(val timeMs: Long, val direction: String, val text: String)
data class AdapterTestResult(
    val responds: Boolean, val identity: String, val firmware: String,
    val initResults: Map<String, Boolean>, val ecuAvailable: Boolean,
    val protocol: String, val avgResponseMs: Long, val stabilityPercent: Int,
    val unsupported: List<String>, val cloneWarning: Boolean, val vin: String?
)

interface ElmTransport {
    suspend fun connect(): Boolean
    suspend fun write(cmd: String)
    suspend fun readUntilPrompt(timeoutMs: Long): String
    fun close()
    val displayName: String
}

/** Serializes every command through one mutex: ELM327 is strictly half-duplex. */
class Elm327Engine(private val transport: ElmTransport) {
    private val mutex = Mutex()
    private val _stage = MutableStateFlow(ConnectionStage.BT_DISCONNECTED)
    val stage: StateFlow<ConnectionStage> = _stage
    private val _log = MutableStateFlow<List<CommLogEntry>>(emptyList())
    val log: StateFlow<List<CommLogEntry>> = _log
    @Volatile var supportedPids: Set<Int> = emptySet(); private set
    @Volatile var detectedProtocol: String = "نامشخص"; private set

    private fun addLog(dir: String, text: String) {
        _log.value = (_log.value + CommLogEntry(System.currentTimeMillis(), dir, text)).takeLast(300)
    }

    suspend fun send(cmd: String, timeoutMs: Long = 5000): String = mutex.withLock {
        addLog("TX", cmd)
        try {
            transport.write(cmd)
        } catch (e: IOException) { CrashLogger.record("ELM write $cmd", e); onTransportLost(e); throw e }
        val resp = try {
            withTimeoutOrNull(timeoutMs) { transport.readUntilPrompt(timeoutMs) }
                ?: throw IOException("Timeout waiting for ELM327 response to $cmd")
        } catch (e: IOException) {
            // Timeout alone does not prove disconnection; socket errors do.
            if (e.message?.contains("disconnect", true) == true || e.message?.contains("Socket", true) == true ||
                e.message?.contains("Broken pipe", true) == true) onTransportLost(e)
            throw e
        }
        addLog("RX", resp.replace("\r", "\\r").replace("\n", "\\n").take(400))
        resp
    }

    suspend fun connectAndInit(): Boolean {
        if (!transport.connect()) { _stage.value = ConnectionStage.BT_DISCONNECTED; return false }
        _stage.value = ConnectionStage.BT_CONNECTED
        // ATZ resets; some clones reply slowly or not at all to ATI afterwards.
        runCatching { send("ATZ", 8000) }
        val id = runCatching { send("ATI", 4000) }.getOrDefault("")
        if (id.isBlank()) return false
        _stage.value = ConnectionStage.ELM_RESPONDING
        listOf("ATE0", "ATL0", "ATS0", "ATH0", "ATSP0").forEach { runCatching { send(it, 3000) } }
        val proto = runCatching { send("ATDP", 3000) }.getOrDefault("")
        ElmParser.parseProtocol(proto)?.let { detectedProtocol = "${it.second} (${it.first})" }
        val probe = runCatching { send("0100", 8000) }.getOrDefault("")
        if (ElmParser.responseBytes(probe, 0x01, 0x00) == null) return false
        _stage.value = ConnectionStage.ECU_DETECTED
        supportedPids = discoverPids()
        _stage.value = ConnectionStage.SESSION_READY
        return true
    }

    suspend fun discoverPids(): Set<Int> {
        val all = mutableSetOf<Int>()
        for (base in listOf(0x00, 0x20, 0x40, 0x60)) {
            val resp = runCatching { send("01%02X".format(base), 5000) }.getOrDefault("")
            val data = ElmParser.responseBytes(resp, 0x01, base) ?: break
            val found = PidDefinitions.parseSupported(base, data)
            all += found
            if (base + 0x20 !in found) break
        }
        return all
    }

    /** Never throws: null means unavailable/unsupported/corrupt — other PIDs keep working. */
    suspend fun readPid(def: PidDefinition): Double? {
        val resp = try { send(def.request, 4000) }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            if (e is IOException) onTransportLost(e)
            return null
        }
        val data = runCatching { ElmParser.responseBytes(resp, 0x01, def.pid) }.getOrNull() ?: return null
        val raw = runCatching { def.formula(data) }.getOrNull()
        return ValueSafety.sanitize(raw, def)
    }

    @Volatile private var transportLostListener: ((String) -> Unit)? = null
    fun setOnTransportLost(listener: ((String) -> Unit)?) { transportLostListener = listener }
    private fun onTransportLost(e: IOException) {
        _stage.value = ConnectionStage.BT_DISCONNECTED
        transportLostListener?.invoke(e.message ?: "ارتباط قطع شد")
    }

    /** Distinct outcomes: a failed read is NEVER reported as "no faults". */
    sealed interface DtcReadResult {
        data class Codes(val codes: List<String>) : DtcReadResult
        data object NoFaults : DtcReadResult
        data object NoData : DtcReadResult
        data object Unsupported : DtcReadResult
        data object Timeout : DtcReadResult
        data class Error(val message: String) : DtcReadResult
    }

    suspend fun readDtcs(mode: Int): DtcReadResult {
        require(mode in listOf(0x03, 0x07, 0x0A))
        val cmd = "%02X".format(mode)
        val resp = try { send(cmd, 6000) }
        catch (e: CancellationException) { throw e }
        catch (e: IOException) {
            return if (e.message?.contains("Timeout", true) == true || e.message?.contains("No ELM prompt", true) == true)
                DtcReadResult.Timeout else DtcReadResult.Error(e.message ?: "خطای ارتباط")
        } catch (e: Exception) { return DtcReadResult.Error(e.message ?: "خطای نامشخص") }
        // Parse exactly once; any parser surprise becomes Unsupported, never a crash.
        val parsed: List<Int>? = try { ElmParser.responseBytes(resp, mode) }
            catch (e: Exception) { CrashLogger.record("DTC parse mode %02X".format(mode), e); null }
        return when {
            resp.contains("NO DATA", true) -> DtcReadResult.NoData
            resp.contains("UNABLE TO CONNECT", true) -> DtcReadResult.Error("ECU پاسخ نمی‌دهد (UNABLE TO CONNECT)")
            parsed == null -> DtcReadResult.Unsupported
            else -> {
                val codes = try { ElmParser.decodeDtcBytes(parsed) }
                    catch (e: Exception) { CrashLogger.record("DTC decode mode %02X".format(mode), e); emptyList() }
                if (codes.isEmpty()) DtcReadResult.NoFaults else DtcReadResult.Codes(codes)
            }
        }
    }

    @Deprecated("Use readDtcs returning DtcReadResult")
    suspend fun readDtcCodes(mode: Int): List<String> =
        (readDtcs(mode) as? DtcReadResult.Codes)?.codes ?: emptyList()

    suspend fun clearDtcs(): Boolean {
        val resp = try { send("04", 6000) } catch (e: IOException) { if (e.message?.contains("disconnect", true) == true) onTransportLost(e); return false }
        return runCatching { ElmParser.responseBytes(resp, 0x04) != null || resp.contains("44") }.getOrDefault(false)
    }

    /** Safe reconnect: full close, then the same init sequence as a fresh connect. */
    suspend fun reconnect(): Boolean {
        runCatching { transport.close() }
        _stage.value = ConnectionStage.BT_DISCONNECTED
        supportedPids = emptySet()
        sessionVin = null
        return runCatching { connectAndInit() }.getOrDefault(false)
    }

    sealed class VinResult(val fa: String) {
        data class Detected(val vin: String) : VinResult("VIN از ECU خوانده شد")
        data object Unsupported : VinResult("ECU پشتیبانی از خواندن VIN را گزارش نکرده است.")
        data object NoResponse : VinResult("ECU برای VIN پاسخی نداد؛ پشتیبانی نامشخص است.")
        data object Incomplete : VinResult("پاسخ VIN ناقص بود؛ اتصال و آداپتور را بررسی کنید.")
        data object Invalid : VinResult("پاسخ VIN معتبر یا قابل تفسیر نبود.")
        data object Timeout : VinResult("زمان انتظار برای پاسخ VIN تمام شد.")
        data object AdapterFailure : VinResult("خطای ارتباط با آداپتور هنگام خواندن VIN.")
    }
    private var sessionVin: String? = null

    /** Request VIN first: some ECUs/clones give unreliable 0900 capability masks.
     * Retry only incomplete prompt-terminated responses (never a timeout: a late
     * prompt could otherwise be mistaken for the next command's answer). */
    suspend fun readVinResult(): VinResult {
        sessionVin?.let { return VinResult.Detected(it) }
        repeat(2) { attempt ->
            val raw = try { send("0902", 8000) }
            catch (e: CancellationException) { throw e }
            catch (e: IOException) {
                return if (e.message?.contains("timeout", true) == true || e.message?.contains("No ELM prompt", true) == true) {
                    // An eventual late prompt would desynchronize subsequent commands.
                    disconnect()
                    VinResult.Timeout
                } else VinResult.AdapterFailure
            } catch (e: Exception) { return VinResult.AdapterFailure }
            val vin = ElmParser.parseVin(raw)
            if (vin != null) { sessionVin = vin; return VinResult.Detected(vin) }
            val upper = raw.uppercase()
            val compact = upper.replace(Regex("\\s+"), "")
            if (compact.contains("7F0911") || compact.contains("7F0912") || compact.contains("7F0931")) return VinResult.Unsupported
            if (upper.contains("NO DATA") || upper.isBlank() || upper.trim() == ">") {
                val support = try { send("0900", 5000) }
                catch (e: CancellationException) { throw e }
                catch (e: IOException) {
                    if (e.message?.contains("timeout", true) == true || e.message?.contains("No ELM prompt", true) == true) {
                        disconnect(); return VinResult.Timeout
                    }
                    return VinResult.AdapterFailure
                }
                catch (e: Exception) { return VinResult.AdapterFailure }
                return if (ElmParser.mode09PidSupported(support, 0x02) == false) VinResult.Unsupported else VinResult.NoResponse
            }
            if (ElmParser.isError(raw) != null) return VinResult.AdapterFailure
            val hexBytes = Regex("(?i)[0-9a-f]{2}").findAll(upper).count()
            val incomplete = hexBytes < 20 || (Regex("(?i)(?:^|[\\r\\n])\\s*[0-9]+\\s*:").containsMatchIn(raw) && hexBytes < 24)
            if (incomplete && attempt == 0) return@repeat
            return if (incomplete) VinResult.Incomplete else VinResult.Invalid
        }
        return VinResult.Incomplete
    }
    suspend fun readVin(): String? = (readVinResult() as? VinResult.Detected)?.vin

    /** Every step (send, parse, formula) is guarded per PID: one bad frame cannot abort the scan. */
    suspend fun readFreezeFrame(): Map<String, Double> {
        val out = mutableMapOf<String, Double>()
        for (def in PidDefinitions.ALL.take(12)) {
            try {
                val resp = send("02%02X00".format(def.pid), 4000)
                val data = ElmParser.responseBytes(resp, 0x02, def.pid)
                if (data != null && data.size >= 2) {
                    // Mode 02 response has an extra frame-number byte.
                    ValueSafety.sanitize(def.formula(data.drop(1)), def)?.let { out[def.nameFa] = it }
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { CrashLogger.record("FreezeFrame PID %02X".format(def.pid), e) }
        }
        return out
    }

    suspend fun runAdapterTest(): AdapterTestResult {
        val initCmds = listOf("ATZ", "ATI", "ATE0", "ATL0", "ATS0", "ATH0", "ATSP0", "ATDP")
        val results = mutableMapOf<String, Boolean>()
        var identity = ""; var firmware = ""
        for (cmd in initCmds) {
            val r = runCatching { send(cmd, 5000) }.getOrDefault("")
            val ok = r.isNotBlank() && ElmParser.isError(r) == null && !r.trim().endsWith("?")
            results[cmd] = ok
            if (cmd == "ATI") { identity = ElmParser.cleanLines(r).firstOrNull() ?: ""; firmware = identity }
        }
        ElmParser.parseProtocol(runCatching { send("ATDP", 3000) }.getOrDefault(""))?.let {
            detectedProtocol = "${it.second} (${it.first})"
        }
        var successes = 0; var totalMs = 0L; val trials = 5
        repeat(trials) {
            val t0 = System.currentTimeMillis()
            val r = runCatching { send("010C", 4000) }.getOrDefault("")
            totalMs += System.currentTimeMillis() - t0
            if (ElmParser.responseBytes(r, 0x01, 0x0C) != null) successes++
        }
        val vin = readVin()
        val unsupported = results.filterValues { !it }.keys.toList()
        val cloneWarning = identity.contains("v2.1", true) && firmware.contains("ELM327", true) &&
            (unsupported.contains("ATL0") || unsupported.contains("ATSP0")) ||
            identity.contains("v2.1", true) && successes in 1..3
        return AdapterTestResult(
            responds = results["ATI"] == true, identity = identity.ifBlank { "نامشخص" },
            firmware = firmware.ifBlank { "نامشخص" }, initResults = results,
            ecuAvailable = successes > 0, protocol = detectedProtocol,
            avgResponseMs = if (trials > 0) totalMs / trials else 0,
            stabilityPercent = successes * 100 / trials,
            unsupported = unsupported, cloneWarning = cloneWarning, vin = vin
        )
    }

    fun disconnect() { sessionVin = null; transport.close(); _stage.value = ConnectionStage.BT_DISCONNECTED }
}

@SuppressLint("MissingPermission")
class BluetoothElmTransport(private val device: BluetoothDevice) : ElmTransport {
    private var socket: BluetoothSocket? = null
    override val displayName: String get() = try { device.name ?: device.address } catch (e: SecurityException) { device.address }

    override suspend fun connect(): Boolean = withContext(Dispatchers.IO) {
        val spp = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
        close()
        val s = try { device.createRfcommSocketToServiceRecord(spp) } catch (e: Exception) { return@withContext false }
        socket = s
        val ok = runCatching {
            withTimeout(15000) { s.connect() }
            true
        }.getOrDefault(false)
        // Fallback channel-1 reflection socket, common workaround for clone adapters.
        if (!ok) {
            runCatching {
                val m = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                val s2 = m.invoke(device, 1) as BluetoothSocket
                socket = s2
                withTimeout(15000) { s2.connect() }
                true
            }.getOrDefault(false)
        } else ok
    }

    override suspend fun write(cmd: String) = withContext(Dispatchers.IO) {
        val out = socket?.outputStream ?: throw IOException("Socket not connected")
        out.write((cmd + "\r").toByteArray(Charsets.US_ASCII)); out.flush()
    }

    override suspend fun readUntilPrompt(timeoutMs: Long): String = withContext(Dispatchers.IO) {
        val input = socket?.inputStream ?: throw IOException("Socket not connected")
        val maxBytes = 32_768 // hard cap: a runaway adapter stream can never grow memory unbounded
        val sb = StringBuilder(); val deadline = System.currentTimeMillis() + timeoutMs
        var readError: IOException? = null
        while (System.currentTimeMillis() < deadline) {
            val avail = try { input.available() } catch (e: IOException) { readError = e; break }
            if (avail > 0) {
                val b = try { input.read() } catch (e: IOException) { readError = e; break }
                if (b == -1) { readError = IOException("Adapter disconnected (EOF)"); break }
                sb.append(b.toChar())
                if (sb.length > maxBytes) throw IOException("ELM response too large (>${maxBytes} bytes) — malformed stream")
                if (b.toChar() == '>') break
            } else {
                delay(10)
            }
        }
        if (readError != null) {
            // Partial response is discarded, never parsed as data.
            CrashLogger.record("Bluetooth read (partial=${sb.length} bytes discarded)", readError)
            throw readError
        }
        if (!sb.contains('>')) throw IOException("No ELM prompt (timeout)")
        sb.toString()
    }

    override fun close() { runCatching { socket?.close() }; socket = null }
}

/** Clearly-labelled demo transport: simulated values, NEVER real vehicle data. */
class DemoElmTransport : ElmTransport {
    override val displayName = "حالت دمو (داده ساختگی)"
    private var lastCmd = ""
    private var tick = 0
    override suspend fun connect() = true
    override fun close() {}
    override suspend fun write(cmd: String) { lastCmd = cmd.uppercase() }
    override suspend fun readUntilPrompt(timeoutMs: Long): String {
        delay(70); tick++
        val rpm = 850 + (tick % 50) * 48
        val rpmRaw = rpm * 4
        fun hex2(v: Int) = "%02X".format(v and 0xFF)
        return when {
            lastCmd == "ATZ" -> "ELM327 v2.1 DEMO\r>"
            lastCmd == "ATI" -> "ELM327 v2.1 DEMO\r>"
            lastCmd == "ATDP" -> "ISO 15765-4 CAN (11 bit ID, 500 kbaud)\r>"
            lastCmd.startsWith("AT") -> "OK\r>"
            lastCmd == "0100" -> "41 00 BE 3E B8 11\r>"
            lastCmd == "0120" -> "41 20 80 00 00 01\r>"
            lastCmd == "0140" -> "41 40 44 00 00 00\r>"
            lastCmd == "010C" -> "41 0C ${hex2(rpmRaw shr 8)} ${hex2(rpmRaw)}\r>"
            lastCmd == "010D" -> "41 0D ${hex2(40 + tick % 60)}\r>"
            lastCmd == "0105" -> "41 05 ${hex2(88 + 40)}\r>"
            lastCmd == "010F" -> "41 0F ${hex2(28 + 40)}\r>"
            lastCmd == "0104" -> "41 04 ${hex2(60)}\r>"
            lastCmd == "0111" -> "41 11 ${hex2(45)}\r>"
            lastCmd == "010B" -> "41 0B ${hex2(98)}\r>"
            lastCmd == "0110" -> "41 10 07 D0\r>"
            lastCmd == "0106" -> "41 06 82\r>"
            lastCmd == "0107" -> "41 07 85\r>"
            lastCmd == "010E" -> "41 0E 8A\r>"
            lastCmd == "0142" -> "41 42 36 B0\r>"
            lastCmd == "012F" -> "41 2F B4\r>"
            lastCmd.startsWith("01") -> "NO DATA\r>"
            lastCmd == "03" -> "43 03 00 01 71 00 00\r>"
            lastCmd == "07" -> "47 01 05 00 00\r>"
            lastCmd == "0A" -> "4A 00 00\r>"
            lastCmd == "04" -> "44\r>"
            lastCmd == "0900" -> "49 00 FE 3E B8 11\r>"
            lastCmd == "0902" -> "014\r0: 49 02 01 31 44 34\r1: 47 50 30 30 52 35\r2: 35 42 31 32 33 34\r3: 35 36\r>"
            lastCmd.startsWith("02") -> "NO DATA\r>"
            else -> "OK\r>"
        }
    }
}
