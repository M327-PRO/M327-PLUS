package com.m327.plus.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class XtreamApi {

    suspend fun authenticate(server: XtreamServer): XtreamAccount {
        return withContext(Dispatchers.IO) {
            val json = JSONObject(request(server, null))
            val info = json.optJSONObject("user_info")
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
        }
    }

    suspend fun getCategories(
        server: XtreamServer,
        kind: XtreamKind
    ): List<XtreamCategory> {
        return withContext(Dispatchers.IO) {
            val array = JSONArray(request(server, kind.categoryAction))

            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val id = item.optString("category_id")

                    if (id.isNotBlank()) {
                        add(
                            XtreamCategory(
                                id,
                                item.optString("category_name", "Sin nombre")
                            )
                        )
                    }
                }
            }
        }
    }

    suspend fun getContent(
        server: XtreamServer,
        kind: XtreamKind
    ): List<XtreamContent> {
        return withContext(Dispatchers.IO) {
            val array = JSONArray(request(server, kind.itemsAction))

            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue

                    val id = if (kind == XtreamKind.SERIES) {
                        item.optString("series_id")
                    } else {
                        item.optString("stream_id")
                    }

                    if (id.isBlank()) continue

                    add(
                        XtreamContent(
                            id = id,
                            name = item.optString("name").ifBlank {
                                "Contenido $id"
                            },
                            categoryId = item.optString("category_id"),
                            iconUrl = item.optString("stream_icon").ifBlank {
                                item.optString("cover")
                            },
                            containerExtension = item.optString(
                                "container_extension",
                                "mp4"
                            ),
                            kind = kind
                        )
                    )
                }
            }
        }
    }

    private fun request(
        server: XtreamServer,
        action: String?
    ): String {

        var base = server.baseUrl.trim().trimEnd('/')

        require(
            base.startsWith("https://", true) ||
            base.startsWith("http://", true)
        ) {
            "URL inválida"
        }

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

        val connection = URL(
            "$base/player_api.php?$query"
        ).openConnection() as HttpURLConnection

        try {
            connection.connectTimeout = 15000
            connection.readTimeout = 25000
            connection.requestMethod = "GET"

            connection.setRequestProperty(
                "Accept",
                "application/json"
            )

            val code = connection.responseCode

            if (code !in 200..299) {
                throw IllegalStateException("Error HTTP $code")
            }

            val body = connection.inputStream
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }

            if (body.isBlank()) {
                throw IllegalStateException("Respuesta vacía")
            }

            if (body.length > 15_000_000) {
                throw IllegalStateException("Respuesta demasiado grande")
            }

            return body

        } finally {
            connection.disconnect()
        }
    }
}
