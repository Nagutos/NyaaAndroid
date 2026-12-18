package com.nagutos.nyaaandroid

import com.nagutos.nyaaandroid.model.NyaaSite
import com.nagutos.nyaaandroid.model.torrentIdFromUrl
import com.nagutos.nyaaandroid.network.NyaaHtmlParser
import com.nagutos.nyaaandroid.network.UnreadablePageException
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The HTML below mirrors the markup of real nyaa.si pages, cut down to what the parser reads. */
class NyaaHtmlParserTest {
    private val deviceTimeZone = TimeZone.getDefault()

    @Before
    fun useUtc() = TimeZone.setDefault(TimeZone.getTimeZone("UTC"))

    @After
    fun restoreTimeZone() = TimeZone.setDefault(deviceTimeZone)

    @Test
    fun parsesListRow() {
        val html = """
            <table class="table torrent-list"><tbody>
            <tr class="success">
              <td><a href="/?c=1_2" title="Anime - English-translated"><img></a></td>
              <td colspan="2">
                <a href="/view/123#comments" class="comments" title="4 comments">4</a>
                <a href="/view/123" title="Show">Show - 01</a>
              </td>
              <td><a href="/download/123.torrent"></a><a href="magnet:?xt=urn:btih:abc"></a></td>
              <td>1.5 GiB</td>
              <td data-timestamp="1597927415">2020-08-20 12:43</td>
              <td>10</td><td>2</td><td>300</td>
            </tr>
            </tbody></table>
        """
        val torrent = NyaaHtmlParser.parseTorrents(html, NyaaSite.NYAA).single()

        assertEquals("123", torrent.id)
        assertEquals("Show - 01", torrent.title)
        assertEquals("1_2", torrent.category)
        assertEquals("https://nyaa.si/view/123", torrent.detailUrl)
        assertEquals("2020-08-20 12:43", torrent.date)
        assertEquals(listOf(10, 2, 300), listOf(torrent.seeders, torrent.leechers, torrent.downloads))
        assertTrue(torrent.isTrusted)

        // Same number on the other index is a different torrent.
        assertEquals("sukebei-123", NyaaHtmlParser.parseTorrents(html, NyaaSite.SUKEBEI).single().id)
    }

    @Test
    fun torrentIdWorksForOldRelativeFavorites() {
        assertEquals("123", torrentIdFromUrl("/view/123"))
        assertEquals("123", torrentIdFromUrl("https://nyaa.si/view/123"))
        assertEquals("sukebei-123", torrentIdFromUrl("https://sukebei.nyaa.si/view/123"))
    }

    @Test
    fun parsesDetailPage() {
        val detail = NyaaHtmlParser.parseDetail(
            """
            <h3 class="panel-title">Show - 01</h3>
            <div class="row"><div class="col-md-1">Category:</div><div class="col-md-5"><a href="/?c=1_0">Anime</a> - <a href="/?c=1_4">Raw</a></div>
              <div class="col-md-1">Date:</div><div class="col-md-5" data-timestamp="1597927415">2020-08-20 12:43 UTC</div></div>
            <div class="row"><div class="col-md-1">Submitter:</div><div class="col-md-5">Anonymous</div>
              <div class="col-md-1">Seeders:</div><div class="col-md-5"><span style="color: green;">7</span></div></div>
            <div class="row"><div class="col-md-1">File size:</div><div class="col-md-5">1.5 GiB</div></div>
            <a href="/download/123.torrent">Download</a><a href="magnet:?xt=urn:btih:abc">Magnet</a>
            <div id="torrent-description">line 1&#10;line 2</div>
            <div class="torrent-file-list panel-body"><ul>
              <li><a href="" class="folder"><i class="fa fa-folder-open"></i>Season 1</a>
                <ul><li><i class="fa fa-file"></i>01.mkv <span class="file-size">(1.5 GiB)</span></li></ul></li>
            </ul></div>
            <div id="com-1"><div class="col-md-2"><a href="/user/bob">bob</a></div>
              <small data-timestamp="1597927415">2020-08-20 12:43 UTC</small>
              <div class="comment-content">&gt;quote&#10;&#10;reply</div></div>
            <div id="com-2"><div class="col-md-2"><a href="/user/eve">eve</a></div>
              <small data-timestamp="1597927415">2020-08-20 12:43 UTC</small>
              <small data-timestamp="1597999999.0" title="2020-08-21 08:53:19">(edited)</small>
              <div class="comment-content">hi</div></div>
            """
        )

        assertEquals("Show - 01", detail.title)
        assertEquals("1_4", detail.category)
        assertEquals("1.5 GiB", detail.totalSize)
        assertEquals("7", detail.seeders)
        assertEquals("/download/123.torrent", detail.torrentFile)
        assertEquals("magnet:?xt=urn:btih:abc", detail.magnetLink)
        assertEquals("line 1\nline 2", detail.descriptionHtml)
        // Anonymous upload: a commenter must not be mistaken for the uploader.
        assertEquals("", detail.submitter)

        val folder = detail.fileTree.single()
        assertEquals("Season 1", folder.name)
        assertEquals("01.mkv", folder.children.single().name)
        assertEquals("(1.5 GiB)", folder.children.single().size)

        assertEquals(listOf("bob", "eve"), detail.comments.map { it.user })
        assertEquals(">quote\n\nreply", detail.comments[0].content)
        // Post date for both, not the edit date and never blank.
        assertEquals(listOf("2020-08-20 12:43", "2020-08-20 12:43"), detail.comments.map { it.date })
    }

    @Test
    fun `no results is an empty list, an unknown page is an error`() {
        assertEquals(emptyList<Any>(), NyaaHtmlParser.parseTorrents("<h3>No results found</h3>"))
        assertThrows(UnreadablePageException::class.java) { NyaaHtmlParser.parseTorrents("<h1>Just a moment...</h1>") }
        assertThrows(UnreadablePageException::class.java) { NyaaHtmlParser.parseDetail("<h1>Just a moment...</h1>") }
    }

    @Test
    fun `reads the RSS feed`() {
        // An item as nyaa.si sends it.
        val xml = """
            <rss xmlns:atom="http://www.w3.org/2005/Atom" xmlns:nyaa="https://nyaa.si/xmlns/nyaa" version="2.0">
            <channel><title>Nyaa</title>
            <item>
              <title>[AnoZu] One Piece S23E09 1080p</title>
              <link>https://nyaa.si/download/2197819.torrent</link>
              <guid isPermaLink="true">https://nyaa.si/view/2197819</guid>
              <pubDate>Thu, 20 Aug 2020 12:43:35 -0000</pubDate>
              <nyaa:seeders>215</nyaa:seeders><nyaa:leechers>4</nyaa:leechers><nyaa:downloads>877</nyaa:downloads>
              <nyaa:categoryId>1_2</nyaa:categoryId><nyaa:size>1.4 GiB</nyaa:size>
              <nyaa:trusted>Yes</nyaa:trusted><nyaa:remake>No</nyaa:remake>
            </item>
            </channel></rss>
        """
        val torrent = NyaaHtmlParser.parseRss(xml).single()

        assertEquals("2197819", torrent.id)
        assertEquals("[AnoZu] One Piece S23E09 1080p", torrent.title)
        assertEquals("https://nyaa.si/view/2197819", torrent.detailUrl)
        assertEquals("1_2", torrent.category)
        assertEquals("1.4 GiB", torrent.size)
        assertEquals("2020-08-20 12:43", torrent.date) // UTC, see setUp
        assertEquals(listOf(215, 4, 877), listOf(torrent.seeders, torrent.leechers, torrent.downloads))
        assertTrue(torrent.isTrusted && !torrent.isRemake)
        assertThrows(UnreadablePageException::class.java) { NyaaHtmlParser.parseRss("<html><h1>Just a moment...</h1></html>") }
    }
}
