package com.diagyar.app.core

import java.io.InputStream

/**
 * Offline English reference titles for OBD-II codes, bundled from the
 * OBDex open dataset (data: CC0 1.0 Universal; https://github.com/
 * foerbsnavi/OBDex). This is a REFERENCE layer only: the verified
 * Persian explanations in [DtcDatabase] always take precedence, and a
 * reference title is never presented as a Persian explanation. When
 * neither exists, the app shows the honest "no verified explanation"
 * message instead of inventing one.
 */
object DtcReference {
    @Volatile private var titles: Map<String, String> = emptyMap()

    val size: Int get() = titles.size

    /** TSV: one "CODE<TAB>English title" per line. Malformed lines are skipped. */
    fun parse(text: String): Map<String, String> =
        text.lineSequence().mapNotNull { line ->
            val parts = line.split('\t', limit = 2)
            if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank())
                parts[0].trim() to parts[1].trim()
            else null
        }.toMap()

    fun load(stream: InputStream) {
        titles = parse(stream.bufferedReader(Charsets.UTF_8).readText())
    }

    /** English reference title for a code, or null. Lookup-only normalization. */
    fun titleFor(code: String): String? =
        DtcDatabase.normalizeCode(code)?.let { titles[it] }

    /** Test hook / manual install. */
    fun install(map: Map<String, String>) { titles = map }
}
