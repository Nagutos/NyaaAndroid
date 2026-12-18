package com.nagutos.nyaaandroid.model

/**
 * The two sibling nyaa indexes the app can browse. Sukebei is the adult (18+) instance and
 * has its own category taxonomy; everything else (list/detail HTML layout) is identical, so
 * a single [baseUrl] switch drives the whole app.
 *
 * [baseUrl] has no trailing slash so it concatenates cleanly with relative paths ("/view/...").
 */
enum class NyaaSite(val baseUrl: String) {
    NYAA("https://nyaa.si"),
    SUKEBEI("https://sukebei.nyaa.si");

    companion object {
        /** The index a torrent url belongs to. Old favorites hold relative urls, always nyaa.si. */
        fun fromUrl(url: String): NyaaSite =
            if (url.startsWith(SUKEBEI.baseUrl, ignoreCase = true)) SUKEBEI else NYAA
    }
}

/**
 * Unique id for a torrent page url. Each index numbers its torrents separately, so Sukebei ids
 * carry a prefix. Favorites are stored under this id (see MIGRATION_3_4).
 */
private val DETAIL_LINK = Regex("""https?://(sukebei\.)?nyaa\.si/view/(\d+)""", RegexOption.IGNORE_CASE)

/** The first torrent page link in [text] (a shared message may hold more than the link), as an https url. */
fun detailUrlIn(text: String): String? = DETAIL_LINK.find(text)?.let { match ->
    val site = if (match.groupValues[1].isEmpty()) NyaaSite.NYAA else NyaaSite.SUKEBEI
    "${site.baseUrl}/view/${match.groupValues[2]}"
}

fun torrentIdFromUrl(url: String): String {
    val number = url.substringAfterLast("/")
    return if (NyaaSite.fromUrl(url) == NyaaSite.SUKEBEI) "sukebei-$number" else number
}
