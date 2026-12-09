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

    @Test
    fun `hidden kinds are hidden whatever the title`() {
        val noShorts = FeedFilter(hiddenKinds = setOf(YouTube.Kind.SHORT))
        assertTrue(noShorts.hides("Análises Renais", YouTube.Kind.SHORT))
        assertFalse(noShorts.hides("Análises Renais", YouTube.Kind.VIDEO))
        assertFalse(noShorts.hides("Análises Renais", YouTube.Kind.LIVE))
    }

    @Test
    fun `an upload of no known kind goes with the videos`() {
        assertTrue(FeedFilter(hiddenKinds = setOf(YouTube.Kind.VIDEO)).hides("Old upload", null))
        assertFalse(FeedFilter(hiddenKinds = setOf(YouTube.Kind.LIVE)).hides("Old upload", null))
    }

    @Test
    fun `kinds and titles filter together`() {
        val filter = FeedFilter(onlyTitles = listOf("Análises Renais"), hiddenKinds = setOf(YouTube.Kind.SHORT))
        assertFalse(filter.hides("ANÁLISES RENAIS | 09/11/2026", YouTube.Kind.LIVE))
        assertTrue(filter.hides("ANÁLISES RENAIS (corte)", YouTube.Kind.SHORT))
        assertTrue(filter.hides("Outra live", YouTube.Kind.LIVE))
    }

    @Test
    fun `kinds are stored by name, in order, and unknown names are skipped`() {
        assertEquals("SHORT,LIVE", FeedFilter.stored(setOf(YouTube.Kind.LIVE, YouTube.Kind.SHORT)))
        assertNull(FeedFilter.stored(emptySet<YouTube.Kind>()))
        assertEquals(setOf(YouTube.Kind.SHORT, YouTube.Kind.LIVE), FeedFilter.kinds("SHORT, LIVE,PODCAST"))
        assertEquals(emptySet<YouTube.Kind>(), FeedFilter.kinds(null))
        val feed = FeedEntity("u", "Feed", null, null, hiddenKinds = "SHORT")
        assertTrue(FeedFilter.of(feed).hides("Anything", YouTube.Kind.SHORT))
    }
}
