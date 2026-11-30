package com.diagyar.app.core

/** Strict ISO-TP reassembly for header-on 11-bit and 29-bit CAN responses.
 * Frames are kept per ECU and never mixed; gaps, duplicates and length truncation fail closed. */
object VinIsoTp {
    data class Outcome(val recognized: Boolean, val vin: String?)
    fun parse(raw: String): Outcome {
        val groups = linkedMapOf<String, MutableList<List<Int>>>()
        for (line in ElmParser.cleanLines(raw)) {
            // Some ELMs show a single-nibble CAN DLC after a spaced header.
            val tokens = line.trim().uppercase().split(Regex("\\s+"))
            val normalized = if (tokens.size > 2 && (tokens[0].length == 3 || tokens[0].length == 8) &&
                tokens[1].length == 1 && tokens[1][0] in '0'..'8') listOf(tokens[0]) + tokens.drop(2) else tokens
            val s = normalized.joinToString("")
            val idLength = when {
                s.length >= 5 && s.take(3).matches(Regex("7E[8-F]")) -> 3
                s.length >= 10 && s.take(8).matches(Regex("18DA[0-9A-F]{4}")) -> 8
                else -> continue
            }
            val body = s.drop(idLength)
            if (body.length < 2 || body.length % 2 != 0 || !body.matches(Regex("[0-9A-F]+"))) continue
            groups.getOrPut(s.take(idLength)) { mutableListOf() }.add(body.chunked(2).map { it.toInt(16) })
        }
        if (groups.isEmpty()) return Outcome(false, null)
        val vins = mutableSetOf<String>()
        for (frames in groups.values) {
            val first = frames.firstOrNull() ?: continue
            if (first.isEmpty()) continue
            val type = first[0] shr 4
            val len: Int
            val payload: MutableList<Int>
            when (type) {
                1 -> {
                    if (first.size < 2) continue
                    len = ((first[0] and 15) shl 8) or first[1]
                    if (len < 20 || len > 4095) continue
                    payload = first.drop(2).toMutableList()
                    var seq = 1
                    var ok = true
                    for (f in frames.drop(1)) {
                        if (f.isEmpty() || f[0] != (0x20 or (seq and 15))) { ok = false; break }
                        payload.addAll(f.drop(1)); seq++
                    }
                    if (!ok || payload.size < len) continue
                }
                0 -> {
                    len = first[0] and 15
                    if (frames.size != 1 || first.size - 1 < len) continue
                    payload = first.drop(1).toMutableList()
                }
                else -> continue
            }
            val b = payload.take(len)
            if (b.size < 20 || b[0] != 0x49 || b[1] != 0x02 || b[2] != 0x01) continue
            val vin = b.drop(3).take(17).map { it.toChar() }.joinToString("")
            if (ElmParser.isValidVin(vin)) vins.add(vin)
        }
        return Outcome(true, vins.singleOrNull())
    }
}
