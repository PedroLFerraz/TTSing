package com.pedrolopes.ttsing.data.news

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pedrolopes.ttsing.data.news.db.ArticleEntity
import com.pedrolopes.ttsing.data.news.db.FeedEntity
import com.pedrolopes.ttsing.data.news.db.NewsDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** [NewsRepository.setFilter]: what the dialog's fields become on the feed, and on its list. */
@RunWith(RobolectricTestRunner::class)
class NewsRepositoryFilterTest {

    private lateinit var db: NewsDatabase
    private lateinit var news: NewsRepository
    private val feed = "https://www.youtube.com/feeds/videos.xml?channel_id=x"

    @Before
    fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), NewsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        news = NewsRepository(db.newsDao(), CoroutineScope(Dispatchers.Unconfined))
        runBlocking {
            db.newsDao().upsertFeed(FeedEntity(feed, "MBL TV", null, null))
            db.newsDao().upsertArticles(
                listOf("a" to "CRISE NA DIREITA | ANÁLISES RENAIS | 08/12/2026", "b" to "URGENTE | MBL News | 07/12/26").map { (id, title) ->
                    ArticleEntity(id = id, feedUrl = feed, title = title, link = "https://www.youtube.com/watch?v=$id", summary = null)
                },
            )
        }
    }

    @After
    fun close() = db.close()

    private fun shown() = runBlocking { news.observeArticles(feed).first().map { it.id } }

    @Test
    fun `phrases are stored tidied, and the list follows`() = runBlocking {
        news.setFilter(feed, onlyTitles = "  Análises Renais ,, ", hideTitles = "")
        val stored = news.feed(feed)!!
        assertEquals("Análises Renais", stored.onlyTitles)
        assertNull(stored.hideTitles)
        assertEquals(listOf("a"), shown())
    }

    @Test
    fun `fields left with only commas and spaces clear the filter`() = runBlocking {
        news.setFilter(feed, onlyTitles = "Análises Renais", hideTitles = "corte")
        news.setFilter(feed, onlyTitles = " , ", hideTitles = "   ")
        val stored = news.feed(feed)!!
        // Both null is what takes the "Filtered" mark off the feed's row.
        assertNull(stored.onlyTitles)
        assertNull(stored.hideTitles)
        assertEquals(setOf("a", "b"), shown().toSet())
    }
}
