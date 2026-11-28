package com.m327.plus.data

data class XtreamServer(
    val id: String,
    val name: String,
    val baseUrl: String,
    val username: String,
    val password: String
)

data class XtreamAccount(
    val status: String,
    val expiryDate: String,
    val maxConnections: String,
    val activeConnections: String
)

data class XtreamCategory(
    val id: String,
    val name: String
)

data class XtreamContent(
    val id: String,
    val name: String,
    val categoryId: String,
    val iconUrl: String,
    val containerExtension: String,
    val kind: XtreamKind
)

enum class XtreamKind(
    val categoryAction: String,
    val itemsAction: String
) {
    LIVE("get_live_categories", "get_live_streams"),
    MOVIE("get_vod_categories", "get_vod_streams"),
    SERIES("get_series_categories", "get_series")
}
