package com.nagutos.nyaaandroid

import com.nagutos.nyaaandroid.model.detailUrlIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DetailLinkTest {
    @Test
    fun `finds the torrent page link in shared text`() {
        assertEquals("https://nyaa.si/view/123", detailUrlIn("https://nyaa.si/view/123"))
        assertEquals("https://nyaa.si/view/123", detailUrlIn("Look at this: http://NYAA.si/view/123#comments !"))
        assertEquals("https://sukebei.nyaa.si/view/7", detailUrlIn("https://sukebei.nyaa.si/view/7"))
    }

    @Test
    fun `ignores other links`() {
        assertNull(detailUrlIn("https://nyaa.si/?q=one+piece"))
        assertNull(detailUrlIn("https://evilnyaa.si/view/123"))
        assertNull(detailUrlIn("https://nyaa.si.example.com/view/123"))
        assertNull(detailUrlIn("no link here"))
    }
}
