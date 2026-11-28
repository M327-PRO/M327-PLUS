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
 * Xtream API client.
 *
 * JSON arrays are parsed item-by-item. This avoids creating a second,
 * enormous String/JSONArray copy of the server catalogue in memory.
 */
class XtreamApi {

    companion object {
        // Absolute safety ceiling. The stream is stopped before allocating beyond it.
        private const val MAX_RESPONSE_BYTES = 128L * 1024L * 1024L
        private const val MAX_AUTH_BYTES = 1024L * 1024L
        private const val MAX_ITEMS = 20_000
    }

    suspend fun authenticate(server: XtreamServer): XtreamAccount =
        withContext(Dispatchers.IO) {
            val connection = openConnection(server, null)
            try {
                val reader = JsonReader(
                    InputStreamReader(
                        LimitedInputStream(connection.inputStream, MAX_AUTH_BYTES),
                        Charsets.UTF_8
                    )
                )
                reader.use {
                    var result: XtreamAccount? = null
                    it.beginObject()
                    while (it.hasNext()) {
                        when (it.nextName()) {
                            "user_info" -> {
                                var auth = 0
                                var status = "Desconocido"
                                var expiry = ""
                                var maxConnections = ""
                                var activeConnections = ""
                                if (it.peek() == JsonToken.NULL) {
                                    it.nextNull()
                                } else {
                                    it.beginObject()
                                    while (it.hasNext()) {
                                        when (it.nextName()) {
                                            "auth" -> auth = readString(it).toIntOrNull() ?: 0
                                            "status" -> status = readString(it)
                                            "exp_date" -> expiry = readString(it)
                                            "max_connections" -> maxConnections = readString(it)
                                            "active_cons" -> activeConnections = readString(it)
                                            else -> it.skipValue()
                                        }
                                    }
                                    it.endObject()
                                }
                                result = if (auth == 1) {
                                    XtreamAccount(
                                        status = status,
                                        expiryDate = expiry,
                                        maxConnections = maxConnections,
                                        activeConnections = activeConnections
                                    )
                                } else {
                                    throw IllegalStateException("Autenticación rechazada")
                                }
                            }
                            else -> it.skipValue()
                        }
                    }
                    it.endObject()
                    result ?: throw IllegalStateException("Respuesta Xtream inválida")
                }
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
            val reader = JsonReader(
                InputStreamReader(
                    LimitedInputStream(connection.inputStream, MAX_RESPONSE_BYTES),
                    Charsets.UTF_8
                )
            )
            reader.use {
                it.beginArray()
                while (it.hasNext()) {
                    if (result.size >= MAX_ITEMS) {
                        throw IllegalStateException(
                            "El servidor devolvió más de $MAX_ITEMS categorías; se detuvo la carga para proteger la memoria."
                        )
                    }
                    var id = ""
                    var name = "Sin nombre"
                    it.beginObject()
                    while (it.hasNext()) {
                        when (it.nextName()) {
                            "category_id" -> id = readString(it)
                            "category_name" -> name = readString(it)
                            else -> it.skipValue()
                        }
                    }
                    it.endObject()
                    if (id.isNotBlank()) result.add(XtreamCategory(id, name))
                }
                it.endArray()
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
            val reader = JsonReader(
                InputStreamReader(
                    LimitedInputStream(connection.inputStream, MAX_RESPONSE_BYTES),
                    Charsets.UTF_8
                )
            )
            reader.use {
                it.beginArray()
                while (it.hasNext()) {
                    if (result.size >= MAX_ITEMS) {
                        throw IllegalStateException(
                            "El servidor devolvió más de $MAX_ITEMS elementos en ${kind.name}; se detuvo la carga para proteger la memoria."
                        )
                    }

                    var id = ""
                    var name = ""
                    var categoryId = ""
                    var iconUrl = ""
                    var extension = "mp4"

                    it.beginObject()
                    while (it.hasNext()) {
                        when (it.nextName()) {
                            "series_id" -> {
                                if (kind == XtreamKind.SERIES) id = readString(it)
                                else it.skipValue()
                            }
                            "stream_id" -> {
                                if (kind != XtreamKind.SERIES) id = readString(it)
                                else it.skipValue()
                            }
                            "name" -> name = readString(it)
                            "category_id" -> categoryId = readString(it)
                            "stream_icon", "cover" -> {
                                val value = readString(it)
                                if (value.isNotBlank()) iconUrl = value
                            }
                            "container_extension" -> {
                                extension = readString(it).ifBlank { "mp4" }
                            }
                            else -> it.skipValue()
                        }
                    }
                    it.endObject()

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
                it.endArray()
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
            base = base.removeSuffix("/player_api.php")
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

    private fun readString(reader: JsonReader): String =
        when (reader.peek()) {
            JsonToken.STRING, JsonToken.NUMBER -> reader.nextString()
            JsonToken.BOOLEAN -> reader.nextBoolean().toString()
            JsonToken.NULL -> {
                reader.nextNull()
                ""
            }
            else -> {
                reader.skipValue()
                ""
            }
        }

    private class LimitedInputStream(
        input: InputStream,
        private val maxBytes: Long
    ) : FilterInputStream(input) {
        private var bytesRead = 0L

        override fun read(): Int {
            val value = super.read()
            if (value >= 0) count(1)
            return value
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            val value = super.read(buffer, offset, length)
            if (value > 0) count(value.toLong())
            return value
        }

        private fun count(amount: Long) {
            bytesRead += amount
            if (bytesRead > maxBytes) {
                throw IllegalStateException(
                    "La respuesta del servidor supera el límite seguro de 128 MB."
                )
            }
        }
    }
}
