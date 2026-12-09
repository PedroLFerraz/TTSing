package com.pedrolopes.ttsing.data.news

import com.pedrolopes.ttsing.data.news.db.FeedEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedFilterTest {

    @Test
    fun `no phrases hide nothing`() {
        assertFalse(FeedFilter().hides("Anything at all"))
    }

    @Test
    fun `only-show keeps titles with one of its phrases, ignoring case and accents`() {
        val filter = FeedFilter(onlyTitles = listOf("analises renais", "Entrevista"))
        assertFalse(filter.hides("ANÁLISES RENAIS #12: o rim policístico"))
        assertFalse(filter.hides("Uma entrevista com o Dr. Fulano"))
        assertTrue(filter.hides("Live de sexta: perguntas e respostas"))
    }

    @Test
    fun `phrases match across spacing`() {
        assertFalse(FeedFilter(onlyTitles = listOf("análises  renais")).hides("Análises Renais"))
    }

    @Test
    fun `hide drops titles with any of its phrases`() {
        val filter = FeedFilter(hideTitles = listOf("trailer", "#shorts"))
        assertTrue(filter.hides("Official Trailer"))
        assertTrue(filter.hides("Wait for it #Shorts"))
        assertFalse(filter.hides("The full review"))
    }

    @Test
    fun `hide wins over only-show`() {
        val filter = FeedFilter(onlyTitles = listOf("Análises Renais"), hideTitles = listOf("corte"))
        assertTrue(filter.hides("Análises Renais (corte)"))
        assertFalse(filter.hides("Análises Renais #3"))
    }

    @Test
    fun `phrases are split on commas, trimmed, and blanks dropped`() {
        assertEquals(listOf("Análises Renais", "Entrevista"), FeedFilter.phrases(" Análises Renais ,, Entrevista, "))
        assertEquals(emptyList<String>(), FeedFilter.phrases(null))
        assertEquals("Análises Renais, Entrevista", FeedFilter.stored(" Análises Renais ,, Entrevista, "))
        assertNull(FeedFilter.stored(" , "))
    }

    @Test
    fun `a phrase of nothing but accents doesn't turn the filter on`() {
        assertFalse(FeedFilter(onlyTitles = listOf("́")).hides("Anything"))
    }

    @Test
    fun `a feed's filter comes from its stored phrases`() {
        val feed = FeedEntity("u", "Feed", null, null, onlyTitles = "Análises Renais", hideTitles = "corte")
        val filter = FeedFilter.of(feed)
        assertFalse(filter.hides("Análises Renais #3"))
        assertTrue(filter.hides("Análises Renais (corte)"))
        assertTrue(filter.hides("Outra coisa"))
    }
}
