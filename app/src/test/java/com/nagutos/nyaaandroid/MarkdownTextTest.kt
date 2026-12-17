package com.nagutos.nyaaandroid

import com.nagutos.nyaaandroid.ui.components.proxifyImageUrl
import com.nagutos.nyaaandroid.ui.components.sanitizeNyaaMarkdown
import com.nagutos.nyaaandroid.ui.components.unproxifyImageUrl
import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownTextTest {
    @Test
    fun imagesGoThroughTheProxy() {
        assertEquals("https://i0.wp.com/h.example/a.jpg?ssl=1", proxifyImageUrl("https://h.example/a.jpg"))
        assertEquals("https://i0.wp.com/h.example/a.jpg?x=1&ssl=1", proxifyImageUrl("//h.example/a.jpg?x=1"))
        assertEquals("https://i0.wp.com/h.example/a.jpg", proxifyImageUrl("http://h.example/a.jpg"))
        // Already proxied: applying it twice changes nothing.
        assertEquals("https://i0.wp.com/h.example/a.jpg?ssl=1", proxifyImageUrl("https://i0.wp.com/h.example/a.jpg?ssl=1"))
    }

    @Test
    fun proxiedImagesGiveBackTheirOriginalUrl() {
        for (url in listOf("https://h.example/a.jpg", "https://h.example/a.jpg?x=1", "http://h.example/a.jpg")) {
            assertEquals(url, unproxifyImageUrl(proxifyImageUrl(url)))
        }
        assertEquals(null, unproxifyImageUrl("https://h.example/a.jpg"))
    }

    @Test
    fun codeBlocksAreLeftIntact() {
        val markdown = "text\n```\n| ![a](u) | b |\n| c | d |\n```"
        assertEquals(markdown, sanitizeNyaaMarkdown(markdown))
    }

    @Test
    fun imageTitleIsLeftIntact() {
        val markdown = "![a](https://h.example/a.jpg \"title\")"
        assertEquals(markdown, sanitizeNyaaMarkdown(markdown))
    }

    @Test
    fun textTableKeepsEmptyCellsAndGetsABlankLineBefore() {
        assertEquals("intro\n\n| a | |\n|---|---|\n| b | c |", sanitizeNyaaMarkdown("intro\n| a | |\n|---|---|\n| b | c |"))
    }

    @Test
    fun imageTableIsStackedVertically() {
        assertEquals("\n![a](u)\n\n![b](v)\n", sanitizeNyaaMarkdown("| ![a](u) | ![b](v) |\n|---|---|"))
    }
}
