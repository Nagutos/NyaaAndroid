package com.nagutos.nyaaandroid

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.nagutos.nyaaandroid.alerts.checkSavedSearches
import com.nagutos.nyaaandroid.data.local.entity.SavedSearch
import com.nagutos.nyaaandroid.data.repository.TorrentRepository
import com.nagutos.nyaaandroid.network.NyaaApiService
import com.nagutos.nyaaandroid.utils.ThemePreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class ReleaseAlertsWorkTest {

    private val requested = mutableListOf<String>()

    /** Nyaa is unreachable for the "broken" search and lists torrent 42 for any other. */
    private val api = object : NyaaApiService {
        override suspend fun getHtml(url: String): ResponseBody {
            requested += url
            if ("q=broken" in url) throw IOException("unreachable")
            assertTrue("alerts read the RSS feed", "page=rss" in url)
            return """
                <rss version="2.0"><channel><item>
                  <title>New release</title><guid isPermaLink="true">https://nyaa.si/view/42</guid>
                </item></channel></rss>
            """.toResponseBody()
        }
    }

    @Test
    fun `a failing search does not stop the others from being checked`() = runTest {
        val preferences = ThemePreferences(ApplicationProvider.getApplicationContext<Application>())
        preferences.setLastSeenRelease(2, 0)
        val searches = listOf(
            SavedSearch(id = 1, label = "broken", query = "broken", category = "0_0"),
            SavedSearch(id = 2, label = "works", query = "works", category = "0_0"),
            SavedSearch(id = 3, label = "muted", query = "muted", category = "0_0", alerts = false)
        )
        val notified = mutableListOf<String>()

        val allChecked = checkSavedSearches(
            searches, TorrentRepository(api, Dispatchers.Unconfined), preferences
        ) { search, fresh -> notified += "${search.label}: ${fresh.single().title}" }

        assertEquals(listOf("works: New release"), notified)
        assertFalse(allChecked) // the broken search is retried later
        assertFalse("a muted search is not even fetched", requested.any { "q=muted" in it })
    }
}
