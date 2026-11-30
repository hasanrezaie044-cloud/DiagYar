package com.diagyar.app.core

/** Standard OBD-II Mode 01 PID definition with exact SAE J1979 conversion. */
data class PidDefinition(
    val pid: Int, val nameEn: String, val nameFa: String, val unit: String,
    val bytes: Int, val min: Double, val max: Double,
    val formula: (List<Int>) -> Double?
) {
    val request: String get() = "01%02X".format(pid)
}

object PidDefinitions {
    private fun a(d: List<Int>) = d.getOrNull(0)
    private fun ab(d: List<Int>): Pair<Int, Int>? =
        if (d.size >= 2) d[0] to d[1] else null

    val ALL: List<PidDefinition> = listOf(
        PidDefinition(0x04, "Engine Load", "بار موتور", "%", 1, 0.0, 100.0) { d -> a(d)?.let { it * 100.0 / 255 } },
        PidDefinition(0x05, "Coolant Temp", "دمای آب موتور", "°C", 1, -40.0, 215.0) { d -> a(d)?.let { (it - 40).toDouble() } },
        PidDefinition(0x06, "STFT Bank 1", "تریم سوخت کوتاه‌مدت بانک ۱", "%", 1, -100.0, 99.2) { d -> a(d)?.let { (it - 128) * 100.0 / 128 } },
        PidDefinition(0x07, "LTFT Bank 1", "تریم سوخت بلندمدت بانک ۱", "%", 1, -100.0, 99.2) { d -> a(d)?.let { (it - 128) * 100.0 / 128 } },
        PidDefinition(0x08, "STFT Bank 2", "تریم سوخت کوتاه‌مدت بانک ۲", "%", 1, -100.0, 99.2) { d -> a(d)?.let { (it - 128) * 100.0 / 128 } },
        PidDefinition(0x09, "LTFT Bank 2", "تریم سوخت بلندمدت بانک ۲", "%", 1, -100.0, 99.2) { d -> a(d)?.let { (it - 128) * 100.0 / 128 } },
        PidDefinition(0x0A, "Fuel Pressure (gauge)", "فشار سوخت (گیج)", "kPa", 1, 0.0, 765.0) { d -> a(d)?.let { (it * 3).toDouble() } },
        PidDefinition(0x0B, "Intake Manifold Pressure", "فشار منیفولد هوا", "kPa", 1, 0.0, 255.0) { d -> a(d)?.toDouble() },
        PidDefinition(0x0C, "Engine RPM", "دور موتور", "rpm", 2, 0.0, 16383.75) { d -> ab(d)?.let { (256 * it.first + it.second) / 4.0 } },
        PidDefinition(0x0D, "Vehicle Speed", "سرعت خودرو", "km/h", 1, 0.0, 255.0) { d -> a(d)?.toDouble() },
        PidDefinition(0x0E, "Timing Advance", "آوانس جرقه", "°", 1, -64.0, 63.5) { d -> a(d)?.let { it / 2.0 - 64 } },
        PidDefinition(0x0F, "Intake Air Temp", "دمای هوای ورودی", "°C", 1, -40.0, 215.0) { d -> a(d)?.let { (it - 40).toDouble() } },
        PidDefinition(0x10, "MAF Air Flow", "دبی هوای ورودی (MAF)", "g/s", 2, 0.0, 655.35) { d -> ab(d)?.let { (256 * it.first + it.second) / 100.0 } },
        PidDefinition(0x11, "Throttle Position", "موقعیت دریچه گاز", "%", 1, 0.0, 100.0) { d -> a(d)?.let { it * 100.0 / 255 } },
        PidDefinition(0x1F, "Run Time Since Start", "زمان از روشن شدن موتور", "s", 2, 0.0, 65535.0) { d -> ab(d)?.let { (256 * it.first + it.second).toDouble() } },
        PidDefinition(0x2F, "Fuel Level", "سطح سوخت باک", "%", 1, 0.0, 100.0) { d -> a(d)?.let { it * 100.0 / 255 } },
        PidDefinition(0x33, "Barometric Pressure", "فشار اتمسفر", "kPa", 1, 0.0, 255.0) { d -> a(d)?.toDouble() },
        PidDefinition(0x42, "Control Module Voltage", "ولتاژ ماژول کنترل (ECU)", "V", 2, 0.0, 65.535) { d -> ab(d)?.let { (256 * it.first + it.second) / 1000.0 } },
        PidDefinition(0x46, "Ambient Air Temp", "دمای محیط", "°C", 1, -40.0, 215.0) { d -> a(d)?.let { (it - 40).toDouble() } },
        PidDefinition(0x5C, "Engine Oil Temp", "دمای روغن موتور", "°C", 1, -40.0, 210.0) { d -> a(d)?.let { (it - 40).toDouble() } },
    )
    fun byPid(pid: Int): PidDefinition? = ALL.firstOrNull { it.pid == pid }

    /** Parse PID-support bitmask PIDs (00,20,40...) into the set of supported PIDs. */
    fun parseSupported(basePid: Int, data: List<Int>): Set<Int> {
        val out = mutableSetOf<Int>()
        if (data.size < 4) return out
        for (byteIdx in 0..3) for (bit in 0..7) {
            if (data[byteIdx] and (0x80 shr bit) != 0) out.add(basePid + byteIdx * 8 + bit + 1)
        }
        return out
    }
}

object ElmParser {
    val ERROR_TOKENS = listOf("NO DATA", "ERROR", "UNABLE TO CONNECT", "CAN ERROR", "BUS STOPPED", "BUFFER FULL", "?")

    fun cleanLines(raw: String): List<String> =
        raw.replace(">", "").split('\r', '\n').map { it.trim() }.filter { it.isNotEmpty() }

    fun isError(raw: String): String? {
        val up = raw.uppercase()
        return ERROR_TOKENS.firstOrNull { up.contains(it) }
    }

    /** Extract data bytes of a positive response, e.g. "41 0C 1A F8" -> [0x1A,0xF8] for mode 01 PID 0C. */
    fun responseBytes(raw: String, expectedMode: Int, expectedPid: Int? = null): List<Int>? {
        for (line in cleanLines(raw)) {
            val hex = line.replace(" ", "").uppercase()
            if (hex.startsWith("7F")) return null // negative response
            if (!hex.matches(Regex("[0-9A-F]+")) || hex.length % 2 != 0 || hex.length < 4) continue
            val bytes = hex.chunked(2).map { it.toInt(16) }
            if (bytes[0] != expectedMode + 0x40) continue
            if (expectedPid != null) {
                if (bytes.size < 2 || bytes[1] != expectedPid) continue
                return bytes.drop(2)
            }
            return bytes.drop(1)
        }
        return null
    }

    /** Decode DTC bytes (2 bytes per code) from modes 03/07/0A (responses 43/47/4A). */
    fun decodeDtcBytes(bytes: List<Int>): List<String> {
        val families = charArrayOf('P', 'C', 'B', 'U')
        val codes = mutableListOf<String>()
        var i = 0
        while (i + 1 < bytes.size + 1 && i + 1 <= bytes.lastIndex) {
            val b1 = bytes[i]; val b2 = bytes[i + 1]
            if (b1 == 0 && b2 == 0) { i += 2; continue }
            val family = families[(b1 shr 6) and 0x3]
            val d1 = (b1 shr 4) and 0x3
            val code = "%c%d%X%02X".format(java.util.Locale.US, family, d1, b1 and 0xF, b2)
            codes.add(code)
            i += 2
        }
        // One fault reported twice in a single response is still one fault.
        return codes.distinct()
    }

    fun parseDtcs(raw: String, mode: Int): List<String> {
        val bytes = responseBytes(raw, mode) ?: return emptyList()
        // First byte after mode response may be a count byte on some ECUs; SAE format has none.
        return decodeDtcBytes(bytes)
    }

    // ------------------------------------------------------------------
    // Mode 09 PID 02 (VIN) parsing.
    //
    // Root cause of the old failure: the previous parser only accepted
    // lines starting with "4902" and any string of >= 11 chars. ELM327
    // adapters (especially CAN) actually answer 0902 like:
    //     014
    //     0: 49 02 01 31 44 34
    //     1: 47 50 30 30 52 35
    // so every line was skipped and the VIN was always lost. Legacy
    // protocols instead repeat "49 02 <seq>" per message, and header-on
    // adapters prefix CAN headers and ISO-TP PCI bytes. The parser below
    // normalizes all of these into payload bytes, rebuilds candidates
    // with several strategies and accepts a candidate ONLY when it is a
    // strictly valid VIN (exactly 17 chars, SAE charset without I/O/Q).
    // Partial, duplicated, out-of-order or conflicting answers yield
    // null ("ECU did not provide a usable VIN"), never a corrupted VIN.
    // ------------------------------------------------------------------

    /** SAE VIN charset: A-Z and 0-9, never I, O or Q; exactly 17 chars. */
    private val VIN_PATTERN = Regex("^[A-HJ-NPR-Z0-9]{17}$")

    fun isValidVin(vin: String?): Boolean = vin != null && VIN_PATTERN.matches(vin)

    /**
     * Mode 09 PID-support check against a 0900 response.
     * Returns true/false only when a parseable bitmask came back; null
     * when inconclusive (timeout, NO DATA, clone quirk). Callers must
     * treat null as "unknown" and still try the VIN request — 09 00 is
     * not implemented reliably by every clone adapter.
     */
    fun mode09PidSupported(raw: String, pid: Int): Boolean? {
        val data = responseBytes(raw, 0x09, 0x00) ?: return null
        if (data.size < 4) return null
        return pid in PidDefinitions.parseSupported(0x00, data)
    }

    private val FRAME_NUMBER = Regex("^(\\d+)\\s*:\\s*(.*)$")
    private val CAN_HEADERS = listOf("7E8", "7E9", "7EA", "7EB", "7EC", "7ED", "7EE", "7EF")

    /** One raw ELM line -> payload bytes with all transport metadata stripped. */
    private fun vinLineBytes(line: String): List<Int>? {
        var s = line.trim().uppercase()
        FRAME_NUMBER.find(s)?.let { s = it.groupValues[2] }
        if (s.contains(' ')) {
            val tokens = s.split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (tokens.isEmpty()) return null
            // Tokenized CAN header, e.g. "7E8 10 14 49 02 ..." -> drop it.
            val body = if (tokens.size > 1 && tokens[0].length == 3 &&
                tokens[0].all { it in "0123456789ABCDEF" }) tokens.drop(1) else tokens
            s = body.joinToString("")
        }
        // Continuous CAN header, e.g. "7E81014490201..." -> drop 3 nibbles.
        if (s.length > 10 && CAN_HEADERS.any { s.startsWith(it) } && !s.startsWith("4902")) s = s.drop(3)
        if (s.length < 2 || s.length % 2 != 0 || !s.all { it in "0123456789ABCDEF" }) return null
        var bytes = s.chunked(2).map { it.toInt(16) }
        // ISO-TP PCI byte(s) some header-on adapters print: single frame
        // 0x0L, first frame 0x10 + length byte, consecutive frame 0x2N.
        // VIN payload bytes are always >= 0x30, so this cannot eat data.
        if (bytes.size >= 2) {
            when (bytes[0] and 0xF0) {
                0x00, 0x20 -> bytes = bytes.drop(1)
                0x10 -> bytes = bytes.drop(2)
            }
        }
        return bytes
    }

    private fun indexOfPair(bytes: List<Int>, a: Int, b: Int): Int {
        for (i in 0 until bytes.size - 1) if (bytes[i] == a && bytes[i + 1] == b) return i
        return -1
    }

    /**
     * Reassemble and strictly validate a VIN from a raw 0902 response.
     * Returns null for unsupported / incomplete / corrupt answers.
     */
    fun parseVin(raw: String): String? {
        if (raw.isBlank()) return null
        if (raw.uppercase().contains("NO DATA")) return null
        val iso = VinIsoTp.parse(raw)
        if (iso.recognized) return iso.vin
        val lines = cleanLines(raw)
        // Numbered-frame integrity: when the adapter numbers frames they
        // must be exactly 0..n-1, each once; a gap or duplicate means a
        // frame was lost or repeated and any rebuild would be corrupt.
        val frameNumbers = lines.mapNotNull { l ->
            FRAME_NUMBER.find(l.trim().uppercase())?.groupValues?.get(1)?.toIntOrNull()
        }
        if (frameNumbers.isNotEmpty() && frameNumbers.sorted() != (0 until frameNumbers.size).toList()) return null

        val entries = lines.mapNotNull { l ->
            val num = FRAME_NUMBER.find(l.trim().uppercase())?.groupValues?.get(1)?.toIntOrNull()
            val bytes = vinLineBytes(l) ?: return@mapNotNull null
            num to bytes
        }
        if (entries.isEmpty()) return null
        // With numbered frames present, noise lines (echo, SEARCHING...)
        // are ignored and frames are reassembled in numeric order.
        val segmentsInOrder = if (entries.any { it.first != null })
            entries.filter { it.first != null }.sortedBy { it.first ?: 0 }.map { it.second }
        else entries.map { it.second }
        val stream = segmentsInOrder.flatten()

        val candidates = linkedSetOf<String>()
        fun addCandidate(bytes: List<Int>) {
            if (bytes.size < 17) return
            val text = buildString {
                bytes.take(17).forEach { b -> append(if (b in 0x20..0x7E) b.toChar() else ' ') }
            }
            if (isValidVin(text)) candidates.add(text)
        }

        // Strategy A: one continuous stream containing "49 02" — CAN
        // numbered frames, single-line answers, header/PCI-cleaned lines.
        // The byte after 49 02 is the SAE item count (usually 0x01).
        val idx = indexOfPair(stream, 0x49, 0x02)
        if (idx >= 0) {
            val payload = stream.drop(idx + 2)
            addCandidate(payload.drop(1))
            addCandidate(payload)
        }

        // Strategy B: legacy multi-message answers where every message
        // repeats "49 02 <sequence>" followed by a slice of the VIN.
        val segments = segmentsInOrder.filter { it.size >= 2 && it[0] == 0x49 && it[1] == 0x02 }
            .map { it.drop(2) }
        if (segments.size > 1 && segments.all { it.size < 18 }) {
            // Legacy repeated messages have a 1-based sequence; never join gaps/duplicates.
            val sequences = segments.mapNotNull { it.firstOrNull() }
            if (sequences != (1..segments.size).toList()) return null
        }
        if (segments.isNotEmpty()) {
            // Two different ECUs answering with two different complete
            // VINs is a conflict: trust neither.
            val complete = segments.mapNotNull { seg ->
                listOf(seg.drop(1), seg).map { b ->
                    buildString { b.take(17).forEach { x -> append(if (x in 0x20..0x7E) x.toChar() else ' ') } }
                }.firstOrNull { isValidVin(it) }
            }.distinct()
            if (complete.size > 1) return null
            complete.firstOrNull()?.let { candidates.add(it) }
            addCandidate(segments.flatMap { it.drop(1) })
            if (segments.size == 1) addCandidate(segments[0])
            else addCandidate(segments.first().drop(1) + segments.drop(1).flatten())
        }

        // Accept only one unambiguous answer; conflicting reconstructions
        // are rejected rather than guessed.
        return candidates.singleOrNull()
    }

    /** Detect OBD protocol number from ATDPN / ATDP response. */
    fun parseProtocol(raw: String): Pair<String, String>? {
        val line = cleanLines(raw).firstOrNull { it.isNotBlank() } ?: return null
        val num = line.uppercase().removePrefix("A").trim().toIntOrNull(16)
        val names = mapOf(
            0 to "Automatic", 1 to "SAE J1850 PWM", 2 to "SAE J1850 VPW", 3 to "ISO 9141-2",
            4 to "ISO 14230-4 KWP (5 baud)", 5 to "ISO 14230-4 KWP (fast)", 6 to "ISO 15765-4 CAN (11bit 500k)",
            7 to "ISO 15765-4 CAN (29bit 500k)", 8 to "ISO 15765-4 CAN (11bit 250k)",
            9 to "ISO 15765-4 CAN (29bit 250k)", 10 to "SAE J1939 CAN", 11 to "USER1 CAN", 12 to "USER2 CAN"
        )
        return if (num != null && names.containsKey(num)) num.toString() to names[num]!! else (num?.toString() ?: "?") to line
    }
}

/** Safety helpers: values crossing into Compose must always be finite and in range. */
object ValueSafety {
    fun isValid(v: Double?): Boolean = v != null && v.isFinite()
    /** Progress fraction for gauges/indicators: always finite in [0,1], never NaN. */
    fun fraction(value: Double, min: Double, max: Double): Float {
        if (!value.isFinite() || !min.isFinite() || !max.isFinite()) return 0f
        val range = max - min
        if (range <= 0.0) return 0f
        return ((value - min) / range).toFloat().coerceIn(0f, 1f)
    }
    /** Sanitize a sensor reading against its declared plausibility range. */
    fun sanitize(value: Double?, def: PidDefinition): Double? {
        if (!isValid(value)) return null
        val v = value!!
        // Allow 5% tolerance beyond the SAE range before rejecting as corrupt.
        val tol = (def.max - def.min) * 0.05 + 1.0
        return if (v < def.min - tol || v > def.max + tol) null else v
    }
}

/**
 * Safe Persian digit conversion.
 *
 * ROOT-CAUSE NOTE (v1.2.0 crash, Samsung SM-S711B / Android 16):
 * String.format() under a Persian/Arabic default locale ALREADY localizes
 * digits, e.g. "%.0f".format(1728.0) -> "۱۷۲۸". A formatter that then does
 * `if (c.isDigit()) digits[c - '0']` explodes: Char.isDigit() is true for
 * Persian digits (U+06F0..U+06F9) but (c - '0') is ~1728, indexing a
 * 10-element array -> ArrayIndexOutOfBoundsException on the main thread.
 *
 * This implementation is immune: it formats with Locale.US (always ASCII)
 * and maps ONLY the three known digit blocks, character by character.
 * A whole number is never used as an array index.
 */
object PersianNumbers {
    private const val FA_DIGITS = "۰۱۲۳۴۵۶۷۸۹" // U+06F0..U+06F9

    /** Converts any ASCII / Arabic-Indic / Persian digits in [text] to Persian digits. Null/empty safe. */
    fun convert(text: String?): String {
        if (text.isNullOrEmpty()) return text ?: ""
        val sb = StringBuilder(text.length)
        for (c in text) {
            sb.append(
                when {
                    c in '0'..'9' -> FA_DIGITS[c - '0']
                    c in '٠'..'٩' -> FA_DIGITS[c - '٠'] // Arabic-Indic U+0660..U+0669
                    c in '۰'..'۹' -> FA_DIGITS[c - '۰'] // Persian U+06F0..U+06F9 (idempotent)
                    c == '.' -> '٫'
                    else -> c // sign, spaces, separators and letters preserved untouched
                }
            )
        }
        return sb.toString()
    }

    /** Formats a number with Locale.US first (guaranteed ASCII digits), then converts safely. */
    fun format(value: Double, decimals: Int = 0): String {
        if (!value.isFinite()) return "ـــ"
        val ascii = String.format(java.util.Locale.US, "%.${decimals}f", value)
        return convert(ascii)
    }
}
