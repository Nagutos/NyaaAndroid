package com.nagutos.nyaaandroid.network

import com.nagutos.nyaaandroid.model.Comment
import com.nagutos.nyaaandroid.model.NyaaSite
import com.nagutos.nyaaandroid.model.TorrentFile
import com.nagutos.nyaaandroid.model.TorrentDetail
import com.nagutos.nyaaandroid.model.TorrentUI
import com.nagutos.nyaaandroid.model.torrentIdFromUrl
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Neither a result list nor "No results found": Nyaa changed its layout, or sent another page. */
class UnreadablePageException : Exception("Nyaa page could not be read")

object NyaaHtmlParser {

    /**
     * Nyaa exposes each date both as a UTC string ("2026-04-10 21:42 UTC") and as a
     * `data-timestamp` epoch (seconds). We render the epoch in the device's local
     * timezone so the displayed time matches the user's clock instead of staying in UTC.
     * A fresh formatter per call keeps this thread-safe (SimpleDateFormat is not).
     */
    private fun formatTimestamp(epochSeconds: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(epochSeconds * 1000))

    fun parseTorrents(html: String, site: NyaaSite = NyaaSite.NYAA): List<TorrentUI> {
        val doc = Jsoup.parse(html)
        // Without this check a page the app cannot read would show as a search without results.
        if (doc.selectFirst("table.torrent-list") == null) {
            if (doc.select("h3").any { it.text() == "No results found" }) return emptyList()
            throw UnreadablePageException()
        }
        val rows = doc.select("table.torrent-list tbody tr")

        return rows.mapNotNull { row ->
            try {
                parseRow(row, site)
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
    }

    private fun parseRow(row: Element, site: NyaaSite): TorrentUI {
        val cells = row.select("td")

        // 1. Retrieve the category ID (e.g., “1_2”) via the link
        val categoryLink = cells[0].select("a").attr("href")
        val categoryId = categoryLink.substringAfter("c=")

        // 2. Title and ID
        val titleLinks = cells[1].select("a:not(.comments)")
        val titleElement = titleLinks.last()
        val title = titleElement?.text() ?: "Unknown"
        val relativeDetail = titleElement?.attr("href") ?: ""
        // Absolute so the detail screen (and favorites) target the right host regardless of
        // which index the row came from.
        val detailUrl = if (relativeDetail.startsWith("http")) relativeDetail else "${site.baseUrl}$relativeDetail"
        val id = torrentIdFromUrl(detailUrl)

        // 3. Miscellaneous information
        val size = cells[3].text()
        // Prefer the epoch timestamp (rendered local) over the raw UTC text.
        val date = cells[4].attr("data-timestamp").toLongOrNull()
            ?.let { formatTimestamp(it) } ?: cells[4].text()
        val seeders = cells[5].text().toIntOrNull() ?: 0
        val leechers = cells[6].text().toIntOrNull() ?: 0
        val downloads = cells[7].text().toIntOrNull() ?: 0

        // Nyaa flags each row with a Bootstrap contextual class:
        // "success" = trusted uploader (green), "danger" = remake (red).
        val isTrusted = row.hasClass("success")
        val isRemake = row.hasClass("danger")

        return TorrentUI(
            id = id,
            title = title,
            // The code ("1_2"): the app names it in the user's language.
            category = categoryId,
            size = size,
            date = date,
            seeders = seeders,
            leechers = leechers,
            downloads = downloads,
            detailUrl = detailUrl,
            isTrusted = isTrusted,
            isRemake = isRemake
        )
    }

    private val RSS_DATE get() = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US)

    /** Nyaa's RSS feed of a search (`?page=rss`), newest first. */
    fun parseRss(xml: String): List<TorrentUI> {
        val doc = Jsoup.parse(xml, "", Parser.xmlParser())
        if (doc.selectFirst("rss > channel") == null) throw UnreadablePageException()
        return doc.select("item").mapNotNull { item ->
            fun field(name: String) = item.selectFirst(name)?.text()?.trim().orEmpty()
            val detailUrl = field("guid").takeIf { it.startsWith("https://") } ?: return@mapNotNull null
            TorrentUI(
                id = torrentIdFromUrl(detailUrl),
                title = field("title"),
                category = field("nyaa|categoryId"),
                size = field("nyaa|size"),
                date = runCatching { formatTimestamp(RSS_DATE.parse(field("pubDate"))!!.time / 1000) }
                    .getOrDefault(field("pubDate")),
                seeders = field("nyaa|seeders").toIntOrNull() ?: 0,
                leechers = field("nyaa|leechers").toIntOrNull() ?: 0,
                downloads = field("nyaa|downloads").toIntOrNull() ?: 0,
                detailUrl = detailUrl,
                isTrusted = field("nyaa|trusted") == "Yes",
                isRemake = field("nyaa|remake") == "Yes"
            )
        }
    }

    // --- PARSING DETAIL ---
    fun parseDetail(html: String): TorrentDetail {
        val doc = Jsoup.parse(html)
        if (doc.selectFirst("h3.panel-title") == null) throw UnreadablePageException()

        fun getRowData(label: String): String {
            return doc.select("div:containsOwn($label) + div").first()?.text()?.trim() ?: ""
        }

        val comments = doc.select("div[id^=com-]").map { element ->
            val avatarUrl = element.select("div.col-md-2 img").attr("src")
                .let { if (it.startsWith("//")) "https:$it" else it }
            val user = element.select("div.col-md-2 a").text()
            // wholeText keeps the line breaks the comment's Markdown relies on.
            val content = element.selectFirst("div.comment-content")?.wholeText()?.trim() ?: ""
            // The first timestamp is the post date; an edited comment has a second one.
            val dateElement = element.selectFirst("small[data-timestamp]")
            val date = dateElement?.attr("data-timestamp")?.toLongOrNull()
                ?.let { formatTimestamp(it) } ?: (dateElement?.text() ?: "")
            Comment(user, date, content, avatarUrl)
        }

        val element = doc.select("#torrent-description").first()
        val descriptionRaw = element?.wholeText() ?: ""

        // Scope the submitter to the info-panel row, not the whole page: comments also
        // contain /user/ links, and picking the first one on an anonymous torrent showed
        // a random commenter as the uploader. An anonymous upload has no link here, so we
        // return an empty string and let the UI show the localized "Anonymous" label.
        val submitterName = doc.select("div:containsOwn(Submitter:) + div")
            .first()?.selectFirst("a[href^=/user/]")?.text()?.trim() ?: ""

        // Date row: convert the epoch timestamp to local time (falls back to the UTC text).
        val dateCell = doc.select("div:containsOwn(Date:) + div").first()
        val submittedDate = dateCell?.attr("data-timestamp")?.toLongOrNull()
            ?.let { formatTimestamp(it) } ?: (dateCell?.text()?.trim() ?: "")

        return TorrentDetail(
            title = doc.select("h3.panel-title").first()?.text()?.replace("File details", "")?.trim() ?: "Unknown",
            // The code from the subcategory link, else the English name (older layouts, tests).
            category = doc.select("div:containsOwn(Category:) + div a[href*='c=']").last()
                ?.attr("href")?.substringAfter("c=") ?: getRowData("Category"),
            magnetLink = doc.select("a[href^=magnet:]").attr("href"),
            torrentFile = doc.select("a[href$=.torrent]").attr("href"),
            descriptionHtml = descriptionRaw,
            infoHash = doc.select("kbd").first()?.text() ?: "",
            submitter = submitterName,
            date = submittedDate,
            completed = getRowData("Completed"),
            totalSize = getRowData("File size"),
            seeders = doc.select("span[style*=color: green]").first()?.text() ?: "0",
            leechers = doc.select("span[style*=color: red]").first()?.text() ?: "0",
            fileTree = doc.select(".torrent-file-list > ul").first()?.let { parseRecursive(it) } ?: emptyList(),
            comments = comments
        )
    }

    private fun parseRecursive(ulElement: Element): List<TorrentFile> {
        return ulElement.children().filter { it.tagName() == "li" }.map { li ->
            val isDir = li.select("i.fa-folder, i.fa-folder-open").isNotEmpty()

            val fullLiText = li.text()

            val size = li.children().firstOrNull { it.hasClass("file-size") }?.text()?.trim() ?: ""

            var name = li.ownText().trim()

            if (name.isEmpty()) {
                val childrenText = li.select("ul").first()?.text() ?: ""
                name = fullLiText.replace(childrenText, "").replace(size, "").trim()
            }

            name = name.removePrefix("[-]").removePrefix("[+]").trim()

            val children = if (isDir) {
                li.select("> ul").first()?.let { parseRecursive(it) } ?: emptyList()
            } else {
                emptyList()
            }

            TorrentFile(name, size, isDir, children)
        }
    }
}