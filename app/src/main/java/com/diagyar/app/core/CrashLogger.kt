package com.diagyar.app.core

import android.content.Context
import android.util.Log
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Persistent diagnostic crash logger (Phase 4).
 * - Caught failures (scan, ELM, parsing, Bluetooth, coroutines, Room) are appended
 *   with full stack traces to app-private storage: files/diaglog/diag.log
 * - A default uncaught-exception handler records the exact fatal stack trace to
 *   files/diaglog/last_crash.txt, then chains to the previous handler.
 * No credentials or personal data are ever written.
 */
object CrashLogger {
    private const val TAG = "DiagYarDiag"
    @Volatile private var logFile: File? = null
    @Volatile private var crashFile: File? = null
    @Volatile private var installed = false

    fun init(context: Context) {
        if (installed) return
        installed = true
        val dir = File(context.filesDir, "diaglog").apply { mkdirs() }
        logFile = File(dir, "diag.log")
        crashFile = File(dir, "last_crash.txt")
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            record("UNCAUGHT on thread ${thread.name}", throwable)
            writeCrash(throwable)
            previous?.uncaughtException(thread, throwable)
        }
        info("DiagLogger initialized")
    }

    fun info(message: String) {
        Log.i(TAG, message)
        append("INFO", message, null)
    }

    fun record(where: String, throwable: Throwable) {
        Log.e(TAG, "Failure at: $where", throwable)
        append("ERROR", where, throwable)
    }

    fun lastCrashText(): String? = runCatching {
        crashFile?.takeIf { it.exists() && it.length() > 0 }?.readText()?.takeLast(6000)
    }.getOrNull()

    fun recentLogText(): String = runCatching {
        logFile?.takeIf { it.exists() }?.readText()?.takeLast(6000) ?: ""
    }.getOrDefault("")

    fun clear() { runCatching { logFile?.delete(); crashFile?.delete() } }

    private fun writeCrash(t: Throwable) {
        runCatching {
            crashFile?.writeText("${timestamp()}\n${stack(t)}")
        }
    }

    @Synchronized
    private fun append(level: String, message: String, t: Throwable?) {
        val f = logFile ?: return
        runCatching {
            // Keep the file bounded (~200 KB ring by truncation).
            if (f.length() > 200_000) f.writeText("")
            f.appendText("${timestamp()} [$level] $message\n")
            if (t != null) f.appendText(stack(t) + "\n")
        }
    }

    private fun stack(t: Throwable): String {
        val sw = StringWriter()
        t.printStackTrace(PrintWriter(sw))
        return sw.toString().take(4000)
    }

    private fun timestamp(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
}
