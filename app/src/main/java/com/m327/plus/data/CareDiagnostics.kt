package com.m327.plus.data

import android.content.Context
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CareDiagnostics(context: Context) {
    private val file = File(
        context.applicationContext.filesDir,
        "m327_care.log"
    )

    @Synchronized
    fun log(event: String, detail: String = "") {
        val safe = redact(detail).take(500)
        val line = "${SimpleDateFormat(
            "yyyy-MM-dd HH:mm:ss",
            Locale.US
        ).format(Date())} | ${event.take(80)} | $safe\n"

        try {
            file.appendText(line, Charsets.UTF_8)

            if (file.length() > MAX_LOG_BYTES) {
                val tail = file.readLines()
                    .takeLast(MAX_LINES)
                    .joinToString("\n", postfix = "\n")

                file.writeText(tail, Charsets.UTF_8)
            }
        } catch (_: Exception) {
        }
    }

    fun read(): String = try {
        if (file.exists()) file.readText(Charsets.UTF_8)
        else "Sin registros todavía."
    } catch (_: Exception) {
        "No se pudieron leer los registros."
    }

    fun clear() {
        try {
            file.delete()
        } catch (_: Exception) {
        }
    }

    fun deviceInfo(): String =
        "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}"

    fun logFile(): File = file

    private fun redact(input: String): String {
        var value = input

        value = value.replace(
            Regex("(?i)(password|passwd|username|user|token|authorization|api[_-]?key)(\\s*[=:]\\s*)[^\\s&;,]+"),
            "$1$2[REDACTED]"
        )

        value = value.replace(
            Regex("(?i)(https?://[^/\\s]+)/(live|movie|series)/[^/\\s]+/[^/\\s]+/"),
            "$1/$2/[REDACTED]/[REDACTED]/"
        )

        value = value.replace(
            Regex("(https?://[^\\s?]+)\\?[^\\s]+"),
            "$1?[REDACTED]"
        )

        return value
    }

    private companion object {
        const val MAX_LOG_BYTES = 256 * 1024L
        const val MAX_LINES = 1000
    }
}
