package com.nagutos.nyaaandroid

import com.nagutos.nyaaandroid.model.NyaaSite
import com.nagutos.nyaaandroid.ui.helpers.findCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CategoryTest {
    private fun code(category: String, site: NyaaSite = NyaaSite.NYAA) = findCategory(category, site)?.second?.code

    @Test
    fun `finds a category by its code, on its own site`() {
        assertEquals("1_2", code("1_2"))
        // Same code, other category: Sukebei's 1_2 is Doujinshi.
        assertEquals("Art - Doujinshi", findCategory("1_2", NyaaSite.SUKEBEI)?.second?.nyaaName)
    }

    @Test
    fun `finds older favorites by the English name they stored`() {
        assertEquals("1_3", code("Anime - Non-English"))                 // from the list
        assertEquals("1_2", code("Anime - English-translated"))          // from the detail page
        assertEquals("4_2", code("Live Action - Idol/Promotional Video"))
        assertEquals("6_1", code("Software - Applications"))
        assertEquals("2_1", code("Real Life - Photobook and Pictures", NyaaSite.SUKEBEI))
    }

    @Test
    fun `an unknown category has none`() {
        assertNull(code("Other"))
        assertNull(code("9_9"))
    }
}
