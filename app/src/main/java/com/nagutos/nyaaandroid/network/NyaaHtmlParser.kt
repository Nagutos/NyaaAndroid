package com.nagutos.nyaaandroid.network

import com.nagutos.nyaaandroid.model.Comment
import com.nagutos.nyaaandroid.model.NyaaSite
import com.nagutos.nyaaandroid.model.TorrentFile
import com.nagutos.nyaaandroid.model.TorrentDetail
import com.nagutos.nyaaandroid.model.TorrentUI
import com.nagutos.nyaaandroid.model.torrentIdFromUrl
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

        // 3. Magnet Link
        val links = cells[2].select("a")
        val magnet = links.find { it.attr("href").startsWith("magnet") }?.attr("href")
            ?: links.first()?.attr("href") ?: ""

        // 4. Miscellaneous information
        val size = cells[3].text()
        // Prefer the epoch timestamp (rendered local) over the raw UTC text.
        val date = cells[4].attr("data-timestamp").toLongOrNull()
            ?.let { formatTimestamp(it) } ?: cells[4].text()
        val seeders = cells[5].text().toIntOrNull() ?: 0
        val leechers = cells[6].text().toIntOrNull() ?: 0
        val downloads = cells[7].text().toIntOrNull() ?: 0

        val fullCategoryLabel = getCategoryLabel(categoryId, site)

        // Nyaa flags each row with a Bootstrap contextual class:
        // "success" = trusted uploader (green), "danger" = remake (red).
        val isTrusted = row.hasClass("success")
        val isRemake = row.hasClass("danger")

        return TorrentUI(
            id = id,
            title = title,
            category = fullCategoryLabel,
            size = size,
            date = date,
            seeders = seeders,
            leechers = leechers,
            downloads = downloads,
            linkUrl = magnet,
            detailUrl = detailUrl,
            isTrusted = isTrusted,
            isRemake = isRemake
        )
    }

    private fun getCategoryLabel(id: String, site: NyaaSite): String {
        if (site == NyaaSite.SUKEBEI) return getSukebeiCategoryLabel(id)
        return when (id) {
            // --- 1. ANIME ---
            "1_1" -> "Anime - AMV"
            "1_2" -> "Anime - English"
            "1_3" -> "Anime - Non-English"
            "1_4" -> "Anime - Raw"

            // --- 2. AUDIO ---
            "2_1" -> "Audio - Lossless"
            "2_2" -> "Audio - Lossy"

            // --- 3. LITTÉRATURE ---
            "3_1" -> "Literature - English"
            "3_2" -> "Literature - Non-English"
            "3_3" -> "Literature - Raw"

            // --- 4. LIVE ACTION ---
            "4_1" -> "Live Action - English"
            "4_2" -> "Live Action - Idol/PV"
            "4_3" -> "Live Action - Non-English"
            "4_4" -> "Live Action - Raw"

            // --- 5. IMAGES ---
            "5_1" -> "Pictures - Graphics"
            "5_2" -> "Pictures - Photos"

            // --- 6. LOGICIELS ---
            "6_1" -> "Software - Apps"
            "6_2" -> "Software - Games"

            else -> "Other"
        }
    }

    /** Sukebei (18+) taxonomy — a different category tree from the main nyaa index. */
    private fun getSukebeiCategoryLabel(id: String): String {
        return when (id) {
            // --- 1. ART ---
            "1_1" -> "Art - Anime"
            "1_2" -> "Art - Doujinshi"
            "1_3" -> "Art - Games"
            "1_4" -> "Art - Manga"
            "1_5" -> "Art - Pictures"

            // --- 2. REAL LIFE ---
            "2_1" -> "Real Life - Photobooks"
            "2_2" -> "Real Life - Videos"

            else -> "Other"
        }
    }

    // --- PARSING DETAIL ---
    fun parseDetail(html: String): TorrentDetail {
        val doc = Jsoup.parse(html)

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
            category = getRowData("Category"),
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