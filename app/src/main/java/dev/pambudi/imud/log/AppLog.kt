package dev.pambudi.imud.log

import android.content.Context
import android.util.Log
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Small file log kept on the phone, so a failed snapshot can be explained later.
 * Two files rotate at [MAX_BYTES]: app.log (current) and app.log.1 (previous).
 * Lines look like: `2026-12-17 10:02:03.120 W snap#12: retry 2/6 after timeout`.
 */
object AppLog {
    private const val MAX_BYTES = 512 * 1024L
    private const val TAG = "imud"
    private val lock = Any()
    private var dir: File? = null

    fun init(context: Context) {
        synchronized(lock) {
            if (dir != null) return
            dir = File(context.filesDir, "logs").apply { mkdirs() }
        }
    }

    fun i(tag: String, message: String) = write('I', tag, message)
    fun w(tag: String, message: String) = write('W', tag, message)
    fun e(tag: String, message: String, error: Throwable? = null) =
        write('E', tag, if (error == null) message else "$message\n${stack(error)}")

    private fun stack(t: Throwable): String = StringWriter().also { t.printStackTrace(PrintWriter(it)) }.toString().trimEnd()

    private fun write(level: Char, tag: String, message: String) {
        when (level) {
            'E' -> Log.e(TAG, "$tag: $message")
            'W' -> Log.w(TAG, "$tag: $message")
            else -> Log.i(TAG, "$tag: $message")
        }
        synchronized(lock) {
            val d = dir ?: return
            runCatching {
                val file = File(d, "app.log")
                if (file.length() > MAX_BYTES) {
                    val old = File(d, "app.log.1")
                    old.delete()
                    file.renameTo(old)
                }
                val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
                File(d, "app.log").appendText("$stamp $level $tag: ${message.replace("\n", "\n    ")}\n")
            }
        }
    }

    /** Last [limit] lines, oldest first. Continuation lines of a stack trace stay with their entry. */
    fun lines(limit: Int = 3000): List<String> = synchronized(lock) {
        val d = dir ?: return emptyList()
        val all = listOf(File(d, "app.log.1"), File(d, "app.log"))
            .filter { it.exists() }
            .flatMap { f -> runCatching { f.readLines() }.getOrDefault(emptyList()) }
        all.takeLast(limit)
    }

    fun clear() {
        synchronized(lock) {
            val d = dir ?: return
            File(d, "app.log").delete()
            File(d, "app.log.1").delete()
        }
    }

    /** Copies the log into cache/exports (served by the FileProvider) and returns the copy. */
    fun exportFile(context: Context): File = synchronized(lock) {
        val out = File(context.cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
        val file = File(out, "imud-log-$stamp.txt")
        file.writeText(lines(Int.MAX_VALUE).joinToString("\n"))
        file
    }
}
