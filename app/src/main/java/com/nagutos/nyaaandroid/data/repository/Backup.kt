package com.nagutos.nyaaandroid.data.repository

import com.nagutos.nyaaandroid.data.local.entity.FavoriteTorrent
import com.nagutos.nyaaandroid.data.local.entity.SavedSearch
import org.json.JSONArray
import org.json.JSONObject

/**
 * Favorites and saved searches as a JSON file the user keeps, since cloud backup is off
 * (allowBackup="false"). The file comes back from anywhere on import: every field is checked.
 */
data class Backup(val favorites: List<FavoriteTorrent>, val searches: List<SavedSearch>)

private const val FORMAT = "nyaaandroid-backup"
private const val VERSION = 1

fun Backup.toJson(): String = JSONObject()
    .put("format", FORMAT)
    .put("version", VERSION)
    .put("favorites", JSONArray(favorites.map {
        JSONObject()
            .put("id", it.id)
            .put("title", it.title)
            .put("category", it.category)
            .put("size", it.size)
            .put("date", it.date)
            .put("seeders", it.seeders)
            .put("leechers", it.leechers)
            .put("detailUrl", it.detailUrl)
            .put("addedAt", it.addedAt)
    }))
    .put("searches", JSONArray(searches.map {
        JSONObject()
            .put("label", it.label)
            .put("query", it.query)
            .put("category", it.category)
            .put("sort", it.sort)
            .put("order", it.order)
            .put("site", it.site)
            .put("filter", it.filter)
            .put("user", it.user)
            .put("alerts", it.alerts)
            .put("createdAt", it.createdAt)
    }))
    .toString(2)

/**
 * Reads a file written by [toJson]. Throws [IllegalArgumentException] for a file that is not
 * a backup; drops single entries that are malformed or point outside Nyaa and Sukebei.
 */
fun parseBackup(text: String): Backup {
    val root = runCatching { JSONObject(text) }.getOrNull()
    require(root != null && root.optString("format") == FORMAT) { "Not a NyaaAndroid backup" }
    require(root.optInt("version") in 1..VERSION) { "Backup from a newer version of the app" }

    val favorites = root.optJSONArray("favorites").objects().mapNotNull { o ->
        runCatching {
            FavoriteTorrent(
                id = o.getString("id"),
                title = o.getString("title"),
                category = o.optString("category"),
                size = o.optString("size"),
                date = o.optString("date"),
                seeders = o.optString("seeders", "0"),
                leechers = o.optString("leechers", "0"),
                detailUrl = o.getString("detailUrl"),
                addedAt = o.optLong("addedAt", System.currentTimeMillis())
            )
        }.getOrNull()?.takeIf { it.id.isNotBlank() && isNyaaDetailUrl(it.detailUrl) }
    }

    val sites = setOf("NYAA", "SUKEBEI")
    val searches = root.optJSONArray("searches").objects().mapNotNull { o ->
        runCatching {
            SavedSearch(
                label = o.getString("label"),
                query = o.optString("query"),
                category = o.optString("category", "0_0"),
                sort = o.optString("sort", "id"),
                order = o.optString("order", "desc"),
                site = o.optString("site", "NYAA"),
                filter = o.optInt("filter", 0),
                user = o.optString("user"),
                alerts = o.optBoolean("alerts", true),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }.getOrNull()?.takeIf { it.label.isNotBlank() && it.site in sites && it.filter in 0..2 }
    }
    return Backup(favorites, searches)
}

/** Same hosts TorrentRepository agrees to fetch; "/view/" is the pre-Sukebei relative form. */
private fun isNyaaDetailUrl(url: String) =
    url.startsWith("/view/") || url.startsWith("https://nyaa.si/") || url.startsWith("https://sukebei.nyaa.si/")

private fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
