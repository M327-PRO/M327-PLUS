package com.m327.plus.data

import android.net.Uri
import android.util.JsonReader
import android.util.JsonToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FilterInputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * Xtream API client with bounded, streaming JSON parsing.
 *
 * Content endpoints are parsed item-by-item. The response is never copied
 * into one giant String, which avoids the previous readText() OOM failure.
 */
class XtreamApi {

    companion object {
        // A defensive ceiling for unusually large or malformed server responses.
        private const val MAX_RESPONSE_BYTES = 96L * 1024L * 1024L
        // Prevent one provider response from creating an unbounded in-memory catalog.
        private const val MAX_ITEMS_PER_SECTION = 6000
        private const val MAX_AUTH_BYTES = 1024L * 1024L
    }

    suspend fun authenticate(server: XtreamServer): XtreamAccount =
        withContext(Dispatchers.IO) {
            val connection = openConnection(server, null)
            try {
                val text = connection.inputStream.use {
                    readUtf8Limited(it, MAX_AUTH_BYTES)
                }
                val info = org.json.JSONObject(text).optJSONObject("user_info")
                    ?: throw IllegalStateException("Respuesta Xtream inválida")
                if (info.optInt("auth", 0) != 1) {
                    throw IllegalStateException("Autenticación rechazada")
                }
                XtreamAccount(
                    status = info.optString("status", "Desconocido"),
                    expiryDate = info.optString("exp_date", ""),
                    maxConnections = info.optString("max_connections", ""),
                    activeConnections = info.optString("active_cons", "")
                )
            } finally {
                connection.disconnect()
            }
        }

    suspend fun getCategories(
        server: XtreamServer,
        kind: XtreamKind
    ): List<XtreamCategory> = withContext(Dispatchers.IO) {
        val connection = openConnection(server, kind.categoryAction)
        try {
            val result = ArrayList<XtreamCategory>()
            val limited = LimitedInputStream(connection.inputStream, MAX_RESPONSE_BYTES)
            JsonReader(InputStreamReader(limited, Charsets.UTF_8)).use { reader ->
                reader.beginArray()
                while (reader.hasNext() && result.size < MAX_ITEMS_PER_SECTION) {
                    var id = ""
                    var name = "Sin nombre"
                    reader.beginObject()
                    while (reader.hasNext()) {
                        when (reader.nextName()) {
                            "category_id" -> id = readValueAsString(reader)
                            "category_name" -> name = readValueAsString(reader)
                            else -> reader.skipValue()
                        }
                    }
                    reader.endObject()
                    if (id.isNotBlank()) result.add(XtreamCategory(id, name))
                }
                // Consume no more objects than the cap; close() releases the stream.
            }
            result
        } finally {
            connection.disconnect()
        }
    }

    suspend fun getContent(
        server: XtreamServer,
        kind: XtreamKind
    ): List<XtreamContent> = withContext(Dispatchers.IO) {
        val connection = openConnection(server, kind.itemsAction)
        try {
            val result = ArrayList<XtreamContent>()
            val limited = LimitedInputStream(connection.inputStream, MAX_RESPONSE_BYTES)
            JsonReader(InputStreamReader(limited, Charsets.UTF_8)).use { reader ->
                reader.beginArray()
                while (reader.hasNext() && result.size < MAX_ITEMS_PER_SECTION) {
                    var id = ""
                    var name = ""
                    var categoryId = ""
                    var iconUrl = ""
                    var extension = "mp4"

                    reader.beginObject()
                    while (reader.hasNext()) {
                        when (reader.nextName()) {
                            "series_id" -> if (kind == XtreamKind.SERIES) {
                                id = readValueAsString(reader)
                            } else reader.skipValue()

                            "stream_id" -> if (kind != XtreamKind.SERIES) {
                                id = readValueAsString(reader)
                            } else reader.skipValue()

                            "name" -> name = readValueAsString(reader)
                            "category_id" -> categoryId = readValueAsString(reader)
                            "stream_icon", "cover" -> {
                                val value = readValueAsString(reader)
                                if (value.isNotBlank()) iconUrl = value
                            }
                            "container_extension" -> {
                                extension = readValueAsString(reader).ifBlank { "mp4" }
                            }
                            else -> reader.skipValue()
                        }
                    }
                    reader.endObject()

                    if (id.isNotBlank()) {
                        result.add(
                            XtreamContent(
                                id = id,
                                name = name.ifBlank { "Contenido $id" },
                                categoryId = categoryId,
                                iconUrl = iconUrl,
                                containerExtension = extension,
                                kind = kind
                            )
                        )
                    }
                }
            }
            result
        } finally {
            connection.disconnect()
        }
    }

    private fun openConnection(
        server: XtreamServer,
        action: String?
    ): HttpURLConnection {
        var base = server.baseUrl.trim().trimEnd('/')
        require(
            base.startsWith("https://", true) ||
                base.startsWith("http://", true)
        ) { "URL inválida" }

        if (base.endsWith("/player_api.php", true)) {
            base = base.dropLast("/player_api.php".length)
        }

        val query = buildString {
            append("username=")
            append(Uri.encode(server.username))
            append("&password=")
            append(Uri.encode(server.password))
            if (action != null) {
                append("&action=")
                append(Uri.encode(action))
            }
        }

        val connection = (URL("$base/player_api.php?$query")
            .openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 30000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Accept-Encoding", "identity")
            instanceFollowRedirects = true
        }

        val code = connection.responseCode
        if (code !in 200..299) {
            connection.disconnect()
            throw IllegalStateException("Error HTTP $code")
        }
        return connection
    }

    private fun readValueAsString(reader: JsonReader): String {
        return when (reader.peek()) {
            JsonToken.STRING, JsonToken.NUMBER -> reader.nextString()
            JsonToken.NULL -> {
                reader.nextNull()
                ""
            }
            JsonToken.BOOLEAN -> reader.nextBoolean().toString()
            else -> {
                reader.skipValue()
                ""
            }
        }
    }

    private fun readUtf8Limited(input: InputStream, maxBytes: Long): String {
        val output = StringBuilder()
        val buffer = CharArray(4096)
        InputStreamReader(LimitedInputStream(input, maxBytes), Charsets.UTF_8).use { reader ->
            while (true) {
                val count = reader.read(buffer)
                if (count < 0) break
                output.append(buffer, 0, count)
            }
        }
        return output.toString().also {
            if (it.isBlank()) throw IllegalStateException("Respuesta vacía")
        }
    }

    private class LimitedInputStream(
        input: InputStream,
        private val maxBytes: Long
    ) : FilterInputStream(input) {
        private var count = 0L

        override fun read(): Int {
            val value = super.read()
            if (value >= 0) addCount(1)
            return value
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            val value = super.read(buffer, offset, length)
            if (value > 0) addCount(value.toLong())
            return value
        }

        private fun addCount(amount: Long) {
            count += amount
            if (count > maxBytes) {
                throw IllegalStateException(
                    "La respuesta del servidor supera el límite seguro de 96 MB."
                )
            }
        }
    }
}
