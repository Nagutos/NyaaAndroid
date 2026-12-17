package com.nagutos.nyaaandroid.data.repository

import com.nagutos.nyaaandroid.model.NyaaSite
import com.nagutos.nyaaandroid.model.TorrentDetail
import com.nagutos.nyaaandroid.model.TorrentUI
import com.nagutos.nyaaandroid.network.NyaaApiService
import com.nagutos.nyaaandroid.network.NyaaHtmlParser
import com.nagutos.nyaaandroid.network.NyaaNetwork
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.net.URI

/**
 * Single entry point for fetching torrent data from nyaa.si / sukebei.nyaa.si.
 *
 * Owns the network call + HTML parsing so ViewModels only deal with domain models
 * (TorrentUI / TorrentDetail). Fetching and Jsoup parsing run on Dispatchers.IO.
 */
class TorrentRepository(
    private val api: NyaaApiService = NyaaNetwork.api,
    private val io: CoroutineDispatcher = Dispatchers.IO
) {
    suspend fun getTorrents(
        query: String,
        category: String,
        page: Int,
        user: String?,
        sort: String,
        order: String,
        filter: Int = 0,
        site: NyaaSite = NyaaSite.NYAA
    ): List<TorrentUI> = withContext(io) {
        val url = "${site.baseUrl}/".toHttpUrl().newBuilder().apply {
            addQueryParameter("f", filter.toString())
            addQueryParameter("c", category)
            if (query.isNotBlank()) addQueryParameter("q", query)
            addQueryParameter("p", page.toString())
            if (!user.isNullOrBlank()) addQueryParameter("u", user)
            addQueryParameter("s", sort)
            addQueryParameter("o", order)
        }.build().toString()

        val body = api.getHtml(url)
        NyaaHtmlParser.parseTorrents(body.string(), site)
    }

    /** Fetch the raw bytes of a resource (e.g. a .torrent file) for saving to user storage. */
    suspend fun downloadBytes(url: String): ByteArray = withContext(io) {
        requireNyaaHost(url)
        api.getHtml(url).bytes()
    }

    suspend fun getDetail(url: String): TorrentDetail = withContext(io) {
        // detailUrl is absolute for new listings; older favorites may still hold a relative
        // "/view/id", which predates Sukebei support and is therefore always a nyaa.si link.
        val absolute = if (url.startsWith("http")) url else "${NyaaSite.NYAA.baseUrl}$url"
        requireNyaaHost(absolute)
        val body = api.getHtml(absolute)
        NyaaHtmlParser.parseDetail(body.string())
    }

    /**
     * Guard against fetching an arbitrary URL smuggled in through parsed HTML (a rogue listing
     * could point a detail/.torrent link at any host). We only ever talk to the known indexes.
     */
    private fun requireNyaaHost(url: String) {
        val host = runCatching { URI(url).host?.lowercase() }.getOrNull()
        require(host == "nyaa.si" || host == "sukebei.nyaa.si") {
            "Refusing request to untrusted host: $host"
        }
    }
}
