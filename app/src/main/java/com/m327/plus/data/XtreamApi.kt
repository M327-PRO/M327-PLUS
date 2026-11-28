package com.m327.plus.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class XtreamApi {

    suspend fun authenticate(server: XtreamServer): XtreamAccount =
        withContext(Dispatchers.IO) {
            val json = getJsonObject(server, null)
            val info = json.optJSONObject("user_info")
                ?: error("Respuesta Xtream sin user_info")

            if (info.optInt("auth", 0) != 1) {
                error("Autenticación rechazada por el servidor")
            }

            XtreamAccount(
                status = info.optString("status", "Desconocido"),
                expiryDate = info.optString("exp_date", ""),
                maxConnections = info.optString("max_connections", ""),
                activeConnections = info.optString("active_cons", "")
            )
        }

    suspend fun getCategories(
        server: XtreamServer,
        kind: XtreamKind
    ): List<XtreamCategory> = withContext(Dispatchers.IO) {

        val array = getJsonArray(server, kind.categoryAction)

        buildList {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val id = item.optString("category_id")

                if (id.isNotBlank()) {
                    add(
                        XtreamCategory(
                            id = id,
                            name = item.optString(
                                "category_name",
                                "Sin nombre"
                            )
                        )
                    )
                }
            }
        }
    }

    suspend fun getContent(
        server: XtreamServer,
        kind: XtreamKind
    ): List<XtreamContent> = withContext(Dispatchers.IO) {

        val array = getJsonArray(server, kind.itemsAction)

        buildList {
            for (i in 0 until array.length()) {

                val item = array.optJSONObject(i) ?: continue

                val id = when (kind) {
                    XtreamKind.SERIES ->
                        item.optString("series_id")

                    else ->
                        item.optString("stream_id")
                }

                if (id.isBlank()) continue

                add(
                    XtreamContent(
                        id = id,
                        name = item.optString("name")
                            .ifBlank { "Contenido $id" },
                        categoryId = item.optString("category_id"),
                        iconUrl = item.optString("stream_icon")
                            .ifBlank {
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

    private fun getJsonObject(
        server: XtreamServer,
        action: String?
    ): JSONObject {
        return try {
            JSONObject(request(server, action))
        } catch (e: Exception) {
            throw IllegalStateException(
                "Respuesta JSON no válida: ${e.message}"
            )
        }
    }

    private fun getJsonArray(
        server: XtreamServer,
        action: String
    ): JSONArray {
        return try {
            JSONArray(request(server, action))
        } catch (e: Exception) {
            throw IllegalStateException(
                "Respuesta de catálogo no válida: ${e.message}"
            )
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
            "La URL debe comenzar con http:// o https://"
        }

        if (base.endsWith("/player_api.php", true)) {
            base = base.removeSuffix("/player_api.php")
        }

        val query = buildString {
            append("username=")
            append(Uri.encode(server.username))

            append("&password="
