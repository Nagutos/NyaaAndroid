package com.nagutos.nyaaandroid

import com.nagutos.nyaaandroid.alerts.newReleases
import com.nagutos.nyaaandroid.alerts.number
import com.nagutos.nyaaandroid.model.TorrentUI
import org.junit.Assert.assertEquals
import org.junit.Test

class ReleaseAlertsTest {
    private fun torrent(id: String) = TorrentUI(id, id, "", "", "", 0, 0, null, "")

    @Test
    fun `reads the torrent number on both sites`() {
        assertEquals(2198350L, torrent("2198350").number())
        assertEquals(42L, torrent("sukebei-42").number())
    }

    @Test
    fun `the first check only records, later ones report what is newer`() {
        val page = listOf(torrent("30"), torrent("20"), torrent("10"))
        assertEquals(emptyList<TorrentUI>(), newReleases(page, lastSeen = null))
        assertEquals(listOf("30"), newReleases(page, lastSeen = 20).map { it.id })
        assertEquals(listOf("30", "20", "10"), newReleases(page, lastSeen = 0).map { it.id })
    }
}
