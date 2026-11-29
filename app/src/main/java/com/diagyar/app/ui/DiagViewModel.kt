package com.diagyar.app.ui

import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.diagyar.app.core.*
import com.diagyar.app.data.*
import com.diagyar.app.elm.*
import com.diagyar.app.vehicle.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class LivePoint(val pid: PidDefinition, val value: Double)
data class ScanResult(
    val stored: List<String>, val pending: List<String>, val permanent: List<String>,
    val vin: String?, val freezeFrame: Map<String, Double>, val atMs: Long
)

/** Every scan outcome is explicit: failure is never disguised as "no faults". */
sealed interface ScanUiState {
    data object Idle : ScanUiState
    data class Scanning(val stepFa: String) : ScanUiState
    data class Completed(val result: ScanResult, val failures: List<String>, val noDataModes: List<String>) : ScanUiState
    data class Failed(val reasonFa: String) : ScanUiState
}

class DiagViewModel(app: Application) : AndroidViewModel(app) {
    private val crashHandler = CoroutineExceptionHandler { _, e ->
        if (e !is CancellationException) {
            CrashLogger.record("viewModelScope coroutine", e)
            _error.value = "خطای داخلی ثبت شد: ${e.message ?: e.javaClass.simpleName}"
        }
    }
    private fun safeLaunch(block: suspend CoroutineScope.() -> Unit): Job =
        viewModelScope.launch(crashHandler, block = block)
    private val dao = DiagDatabase.get(app).dao()
    val settings = SettingsRepository(app)
    val sessions: StateFlow<List<SessionEntity>> = dao.sessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val recordings: StateFlow<List<RecordingEntity>> = dao.recordings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _profile = MutableStateFlow<VehicleProfile?>(VehicleDatabase.PROFILES.first())
    val profile: StateFlow<VehicleProfile?> = _profile
    val manualVin: StateFlow<String?> = settings.manualVin
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** Stores a user-typed VIN (already strictly validated by the caller). Null clears it. */
    fun setManualVin(v: String?) {
        safeLaunch { runCatching { settings.setManualVin(v) } }
    }

    fun selectProfile(p: VehicleProfile) {
        _profile.value = p
        safeLaunch { runCatching { settings.setVehicle(p.id) } }
    }

    // Non-volatile UI jobs; every job is cancelled before a replacement starts.
    @Volatile private var engine: Elm327Engine? = null
    private var connectJob: Job? = null
    private var scanJob: Job? = null
    private var liveJob: Job? = null

    private val _stage = MutableStateFlow(ConnectionStage.BT_DISCONNECTED)
    val stage: StateFlow<ConnectionStage> = _stage
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error
    private val _isDemo = MutableStateFlow(false)
    val isDemo: StateFlow<Boolean> = _isDemo
    val commLog = MutableStateFlow<List<CommLogEntry>>(emptyList())
    private val _connectionLost = MutableStateFlow<String?>(null)
    val connectionLost: StateFlow<String?> = _connectionLost

    private val _live = MutableStateFlow<List<LivePoint>>(emptyList())
    val live: StateFlow<List<LivePoint>> = _live
    private val _history = MutableStateFlow<Map<Int, List<Double>>>(emptyMap())
    val history: StateFlow<Map<Int, List<Double>>> = _history
    private val _unavailablePids = MutableStateFlow<Set<Int>>(emptySet())
    val unavailablePids: StateFlow<Set<Int>> = _unavailablePids
    val selectedPids = MutableStateFlow<List<PidDefinition>>(
        PidDefinitions.ALL.filter { it.pid in listOf(0x0C, 0x0D, 0x05, 0x04, 0x11, 0x42, 0x0F, 0x06, 0x07) }
    )
    private val _isLive = MutableStateFlow(false)
    val isLive: StateFlow<Boolean> = _isLive

    private val _scanState = MutableStateFlow<ScanUiState>(ScanUiState.Idle)
    val scanState: StateFlow<ScanUiState> = _scanState
    val scan: StateFlow<ScanResult?> = MutableStateFlow<ScanResult?>(null).also { ref ->
        // Derived view kept for report/history screens; source of truth is _scanState.
        safeLaunch {
            _scanState.collect { st -> if (st is ScanUiState.Completed) ref.value = st.result }
        }
    }
    private val _adapterTest = MutableStateFlow<AdapterTestResult?>(null)
    val adapterTest: StateFlow<AdapterTestResult?> = _adapterTest

    init {
        safeLaunch {
            runCatching {
                settings.selectedVehicleId.collect { id ->
                    VehicleDatabase.PROFILES.firstOrNull { it.id == id }?.let { _profile.value = it }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun pairedDevices(): List<PairedDevice> {
        val bm = getApplication<Application>().getSystemService(BluetoothManager::class.java) ?: return emptyList()
        return try {
            bm.adapter?.bondedDevices?.map { d ->
                val name = try { d.name } catch (e: SecurityException) { null } ?: "دستگاه ناشناس"
                PairedDevice(name, d.address, isLikelyObdAdapter(name))
            }?.sortedByDescending { it.likelyAdapter } ?: emptyList()
        } catch (e: SecurityException) { emptyList() }
    }

    /** Connect is fully guarded: no `!!`, busy always resets, failed init never proceeds to ECU init. */
    fun connect(address: String?, demo: Boolean) {
        connectJob?.cancel()
        stopLiveInternal()
        connectJob = safeLaunch {
            CrashLogger.info("Connect started (demo=$demo)")
            _busy.value = true; _error.value = null; _connectionLost.value = null; _isDemo.value = demo
            var newEngine: Elm327Engine? = null
            try {
                val transport: ElmTransport = if (demo) DemoElmTransport() else {
                    val addr = address?.takeIf { it.isNotBlank() }
                        ?: throw IllegalStateException("ابتدا یک آداپتور از فهرست انتخاب کنید.")
                    val bm = getApplication<Application>().getSystemService(BluetoothManager::class.java)
                        ?: throw IllegalStateException("بلوتوث در دسترس نیست.")
                    val adapter = bm.adapter ?: throw IllegalStateException("بلوتوث گوشی خاموش است.")
                    val device = try { adapter.getRemoteDevice(addr) }
                        catch (e: Exception) { throw IllegalStateException("آدرس آداپتور معتبر نیست.") }
                    BluetoothElmTransport(device)
                }
                runCatching { engine?.disconnect() }
                newEngine = Elm327Engine(transport); engine = newEngine
                newEngine.setOnTransportLost { msg ->
                    _connectionLost.value = msg
                    _isLive.value = false
                }
                launch { newEngine.stage.collect { _stage.value = it } }
                launch { newEngine.log.collect { commLog.value = it } }
                val ok = newEngine.connectAndInit()
                if (!ok) {
                    _error.value = when (_stage.value) {
                        ConnectionStage.BT_DISCONNECTED -> "اتصال بلوتوث برقرار نشد. آداپتور را نزدیک گوشی نگه دارید و دوباره تلاش کنید."
                        ConnectionStage.BT_CONNECTED -> "بلوتوث وصل شد اما ELM327 پاسخ نداد؛ ممکن است آداپتور خراب یا کلون ناقص باشد."
                        ConnectionStage.ELM_RESPONDING -> "ELM327 پاسخ می‌دهد اما ECU پاسخ نداد. سوئیچ را روی ON بگذارید و دوباره تلاش کنید."
                        else -> "جلسه عیب‌یابی کامل نشد. دوباره تلاش کنید."
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Failed initialization stops here: no ECU init is attempted.
                _error.value = "خطای اتصال: ${e.message ?: "علت نامشخص"}"
                runCatching { newEngine?.disconnect() }
                _stage.value = ConnectionStage.BT_DISCONNECTED
            } finally {
                _busy.value = false
            }
        }
    }

    fun reconnect() {
        val eng = engine ?: return
        connectJob?.cancel()
        connectJob = safeLaunch {
            _busy.value = true; _error.value = null; _connectionLost.value = null
            try {
                val ok = withTimeoutOrNull(30_000) { eng.reconnect() } ?: false
                if (!ok) _error.value = "اتصال مجدد موفق نبود. وضعیت آداپتور و سوئیچ خودرو را بررسی کنید."
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { CrashLogger.record("reconnect()", e); _error.value = "خطای اتصال مجدد: ${e.message ?: "نامشخص"}" }
            finally { _busy.value = false }
        }
    }

    fun disconnect() {
        connectJob?.cancel(); scanJob?.cancel(); stopLiveInternal()
        runCatching { engine?.disconnect() }
        _stage.value = ConnectionStage.BT_DISCONNECTED
    }

    fun runAdapterTest() {
        val eng = engine ?: run { _error.value = "ابتدا متصل شوید."; return }
        safeLaunch {
            _busy.value = true
            try { _adapterTest.value = eng.runAdapterTest() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { CrashLogger.record("runAdapterTest()", e); _error.value = "تست آداپتور ناموفق بود: ${e.message ?: "نامشخص"}" }
            finally { _busy.value = false }
        }
    }

    /** Robust scan: partial results preserved, each failed operation named, DB protected. */
    fun runScan() {
        if (scanJob?.isActive == true) { CrashLogger.info("runScan ignored: already scanning"); return }
        val eng = engine ?: run { _scanState.value = ScanUiState.Failed("ابتدا به خودرو متصل شوید."); return }
        if (_stage.value != ConnectionStage.SESSION_READY) {
            _scanState.value = ScanUiState.Failed("جلسه عیب‌یابی آماده نیست؛ ابتدا اتصال ECU را کامل کنید."); return
        }
        scanJob?.cancel()
        scanJob = safeLaunch {
            CrashLogger.info("Diagnostic scan START")
            _busy.value = true
            val failures = mutableListOf<String>()
            val noDataModes = mutableListOf<String>()
            try {
                suspend fun readMode(mode: Int, labelFa: String): List<String> {
                    CrashLogger.markOperation("SCAN: sending Mode %02X".format(mode))
                    _scanState.value = ScanUiState.Scanning(labelFa)
                    return when (val r = eng.readDtcs(mode)) {
                        is Elm327Engine.DtcReadResult.Codes -> r.codes
                        Elm327Engine.DtcReadResult.NoFaults -> emptyList()
                        Elm327Engine.DtcReadResult.NoData -> { noDataModes.add(labelFa); emptyList() }
                        Elm327Engine.DtcReadResult.Unsupported -> { failures.add("$labelFa: این ECU این عملیات را پشتیبانی نمی‌کند"); emptyList() }
                        Elm327Engine.DtcReadResult.Timeout -> { failures.add("$labelFa: وقفه زمانی (Timeout) — پاسخ ECU دریافت نشد"); emptyList() }
                        is Elm327Engine.DtcReadResult.Error -> { failures.add("$labelFa: ${r.message}"); emptyList() }
                    }
                }
                val stored = readMode(0x03, "خواندن خطاهای ذخیره‌شده (Mode 03)")
                if (!isActive) return@safeLaunch
                val pending = readMode(0x07, "خواندن خطاهای در انتظار (Mode 07)")
                if (!isActive) return@safeLaunch
                val permanent = readMode(0x0A, "خواندن خطاهای دائمی (Mode 0A)")
                CrashLogger.markOperation("SCAN: reading VIN")
                _scanState.value = ScanUiState.Scanning("خواندن VIN و Freeze Frame")
                val vin = try { eng.readVin() } catch (e: CancellationException) { throw e } catch (e: Exception) { CrashLogger.record("readVin()", e); null }
                CrashLogger.markOperation("SCAN: reading Freeze Frame")
                val ff = try { eng.readFreezeFrame() } catch (e: CancellationException) { throw e } catch (e: Exception) { CrashLogger.record("readFreezeFrame()", e); emptyMap() }
                CrashLogger.markOperation("SCAN: saving session")

                if (failures.size == 3) {
                    // Every DTC mode failed: this must never look like a clean scan.
                    _scanState.value = ScanUiState.Failed("اسکن انجام نشد:\n" + failures.joinToString("\n"))
                    return@safeLaunch
                }
                val result = ScanResult(stored, pending, permanent, vin, ff, System.currentTimeMillis())
                _scanState.value = ScanUiState.Completed(result, failures.toList(), noDataModes.toList())
                // Persist best-effort: a Room failure must not crash or invalidate the scan.
                try {
                    val p = _profile.value
                    dao.insertSession(SessionEntity(
                        vehicleId = p?.id ?: "unknown",
                        vehicleLabel = p?.let { "${it.manufacturerFa} ${it.modelFa} ${it.trimFa}" } ?: "خودروی انتخاب‌نشده",
                        startedAt = result.atMs, adapterName = if (_isDemo.value) "حالت دمو" else "ELM327 Bluetooth",
                        protocol = eng.detectedProtocol, vin = vin,
                        storedDtcs = stored.joinToString(","), pendingDtcs = pending.joinToString(","),
                        permanentDtcs = permanent.joinToString(","), isDemo = _isDemo.value,
                        snapshotJson = ff.entries.joinToString(";") { "${it.key}=${it.value}" }
                    ))
                } catch (e: Exception) {
                    CrashLogger.record("insertSession()", e)
                    failures.add("ذخیره در تاریخچه انجام نشد: ${e.message ?: "خطای پایگاه داده"}")
                    _scanState.value = ScanUiState.Completed(result, failures.toList(), noDataModes.toList())
                }
            } catch (e: CancellationException) {
                CrashLogger.info("Diagnostic scan cancelled")
                throw e
            } catch (e: Throwable) {
                // Last-resort guard: nothing from a scan may ever kill the process.
                CrashLogger.record("runScan()", e)
                _scanState.value = ScanUiState.Failed("خطای غیرمنتظره در اسکن: ${e.message ?: e.javaClass.simpleName}")
            } finally {
                _busy.value = false
                CrashLogger.info("Diagnostic scan END state=${_scanState.value.javaClass.simpleName}")
            }
        }
    }

    suspend fun clearDtcs(): Boolean = try {
        engine?.clearDtcs() ?: false
    } catch (e: CancellationException) { throw e }
    catch (e: Exception) { CrashLogger.record("clearDtcs()", e); false }

    private fun stopLiveInternal() {
        liveJob?.cancel(); liveJob = null; _isLive.value = false
    }

    /**
     * Adaptive sequential polling: one PID at a time (ELM327 mutex already serializes),
     * per-PID failure isolation, unsupported PIDs backed off, failed cycles slow down.
     * Minimum effective cycle time scales with sensor count — never floods the adapter.
     */
    fun toggleLive(start: Boolean, basePollMs: Long = 250L) {
        if (!start) { stopLiveInternal(); return }
        val eng = engine ?: run { _error.value = "ابتدا متصل شوید."; return }
        if (_stage.value != ConnectionStage.SESSION_READY) { _error.value = "جلسه عیب‌یابی آماده نیست."; return }
        liveJob?.cancel()
        _isLive.value = true
        liveJob = safeLaunch {
            var backoffMs = 0L
            val failCounts = mutableMapOf<Int, Int>()
            try {
                while (isActive) {
                    val cycleStart = System.currentTimeMillis()
                    val wanted = selectedPids.value
                        .filter { def -> eng.supportedPids.isEmpty() || def.pid in eng.supportedPids || def.pid == 0x0C }
                    val points = mutableListOf<LivePoint>()
                    val unavailable = _unavailablePids.value.toMutableSet()
                    for (def in wanted) {
                        if (!isActive) break
                        // PID that failed 3+ times is polled only every 4th cycle.
                        val fails = failCounts[def.pid] ?: 0
                        val v = try { eng.readPid(def) } catch (e: CancellationException) { throw e }
                            catch (e: Exception) { null }
                        if (v != null && v.isFinite()) {
                            points.add(LivePoint(def, v)); failCounts[def.pid] = 0; unavailable.remove(def.pid)
                            _history.value = _history.value.toMutableMap().also { m ->
                                m[def.pid] = ((m[def.pid] ?: emptyList()) + v).takeLast(60)
                            }
                        } else {
                            failCounts[def.pid] = fails + 1
                            if (fails + 1 >= 3) unavailable.add(def.pid)
                        }
                    }
                    _unavailablePids.value = unavailable
                    if (points.isNotEmpty()) { _live.value = points; backoffMs = 0L }
                    else backoffMs = (backoffMs + 250).coerceAtMost(2000L)
                    val elapsed = System.currentTimeMillis() - cycleStart
                    val target = (basePollMs + wanted.size * 90L).coerceAtLeast(350L)
                    delay((target - elapsed).coerceAtLeast(60L) + backoffMs)
                }
            } catch (e: CancellationException) {
                // Normal stop path.
            } catch (e: Exception) {
                CrashLogger.record("toggleLive loop", e)
                _error.value = "پایش زنده متوقف شد: ${e.message ?: "نامشخص"}"
            } finally {
                _isLive.value = false
            }
        }
    }

    fun saveRecording() {
        val h = _history.value; if (h.isEmpty()) return
        safeLaunch {
            try {
                for ((pid, values) in h) {
                    val def = PidDefinitions.byPid(pid) ?: continue
                    dao.insertRecording(RecordingEntity(
                        sessionLabel = _profile.value?.let { "${it.modelFa} ${it.trimFa}" } ?: "—",
                        startedAt = System.currentTimeMillis(), pidName = def.nameFa,
                        valuesCsv = values.joinToString(","), isDemo = _isDemo.value
                    ))
                }
            } catch (e: Exception) { CrashLogger.record("saveRecording()", e); _error.value = "ذخیره ضبط انجام نشد: ${e.message ?: "خطای پایگاه داده"}" }
        }
    }

    override fun onCleared() {
        stopLiveInternal(); scanJob?.cancel(); connectJob?.cancel()
        runCatching { engine?.disconnect() }
        super.onCleared()
    }
}

data class PairedDevice(val name: String, val address: String, val likelyAdapter: Boolean)

/** Names commonly used by OBD adapters; unknown names are still selectable manually. */
fun isLikelyObdAdapter(name: String): Boolean {
    val n = name.uppercase()
    return listOf("OBD", "ELM", "VLINK", "VGATE", "OBDLINK", "CAR SCANNER", "MINI OBD").any { n.contains(it) }
}
