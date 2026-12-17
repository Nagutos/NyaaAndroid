package com.nagutos.nyaaandroid

import com.nagutos.nyaaandroid.model.TorrentFile
import com.nagutos.nyaaandroid.ui.components.visibleFileRows
import org.junit.Assert.assertEquals
import org.junit.Test

class FileTreeTest {
    private val tree = listOf(
        TorrentFile("a", "", true, listOf(TorrentFile("b", "", true, listOf(TorrentFile("c", "1 B", false))))),
        TorrentFile("d", "1 B", false)
    )

    private fun names(open: Set<String>) = visibleFileRows(tree, open).map { "${it.depth}${it.file.name}" }

    @Test
    fun showsOnlyTheContentOfOpenFolders() {
        assertEquals(listOf("0a", "0d"), names(emptySet()))
        assertEquals(listOf("0a", "1b", "0d"), names(setOf("0")))
        assertEquals(listOf("0a", "1b", "2c", "0d"), names(setOf("0", "0/0")))
        // Inner folder open but its parent closed: stays hidden.
        assertEquals(listOf("0a", "0d"), names(setOf("0/0")))
    }
}
