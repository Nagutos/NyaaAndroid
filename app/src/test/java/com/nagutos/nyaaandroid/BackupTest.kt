package com.nagutos.nyaaandroid

import com.nagutos.nyaaandroid.data.local.entity.FavoriteTorrent
import com.nagutos.nyaaandroid.data.local.entity.SavedSearch
import com.nagutos.nyaaandroid.data.repository.Backup
import com.nagutos.nyaaandroid.data.repository.parseBackup
import com.nagutos.nyaaandroid.data.repository.toJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupTest {

    private val favorite = FavoriteTorrent(
        id = "123", title = "One Piece", category = "1_2", size = "1.4 GiB", date = "2026-12-15",
        seeders = "221", leechers = "12", detailUrl = "https://nyaa.si/view/123", addedAt = 42L
    )
    private val search = SavedSearch(
        id = 7, label = "OP", query = "one piece", category = "1_2", sort = "seeders",
        order = "asc", site = "SUKEBEI", filter = 2, user = "group", alerts = false, createdAt = 99L
    )

    @Test
    fun `export then import gives back the same data`() {
        val back = parseBackup(Backup(listOf(favorite), listOf(search)).toJson())
        assertEquals(listOf(favorite), back.favorites)
        // The database id is not exported: an import gets a fresh one.
        assertEquals(listOf(search.copy(id = 0)), back.searches)
    }

    @Test
    fun `refuses a file that is not a backup`() {
        assertThrows(IllegalArgumentException::class.java) { parseBackup("{\"favorites\":[]}") }
        assertThrows(IllegalArgumentException::class.java) { parseBackup("not json") }
    }

    @Test
    fun `refuses a backup from a newer version`() {
        assertThrows(IllegalArgumentException::class.java) {
            parseBackup("{\"format\":\"nyaaandroid-backup\",\"version\":99}")
        }
    }

    @Test
    fun `drops entries that are malformed or point outside Nyaa`() {
        val json = """
            {"format":"nyaaandroid-backup","version":1,
             "favorites":[
               {"id":"1","title":"ok","detailUrl":"https://sukebei.nyaa.si/view/1"},
               {"id":"2","title":"old","detailUrl":"/view/2"},
               {"id":"3","title":"evil","detailUrl":"https://evil.example/view/3"},
               {"id":"4","detailUrl":"https://nyaa.si/view/4"}
             ],
             "searches":[
               {"label":"ok"},
               {"label":"bad site","site":"OTHER"},
               {"label":"bad filter","filter":5},
               {"query":"no label"}
             ]}
        """
        val back = parseBackup(json)
        assertEquals(listOf("1", "2"), back.favorites.map { it.id })
        assertEquals(listOf("ok"), back.searches.map { it.label })
    }
}
