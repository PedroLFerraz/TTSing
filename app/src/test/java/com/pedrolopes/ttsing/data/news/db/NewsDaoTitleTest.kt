package com.pedrolopes.ttsing.data.news.db

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** [NewsDao.setFeedTitle] against a real database: a rename that lost a race must not land. */
@RunWith(RobolectricTestRunner::class)
class NewsDaoTitleTest {

    private lateinit var db: NewsDatabase
    private val dao get() = db.newsDao()
    private val feed = "https://www.youtube.com/feeds/videos.xml?channel_id=x"

    @Before
    fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), NewsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        runBlocking { dao.upsertFeed(FeedEntity(feed, "Channel", null, null)) }
    }

    @After
    fun close() = db.close()

    private fun titleAfterRename(
        stored: String = "Old",
        from: String = "Old",
        isVideo: Boolean = false,
        fetchedAt: Long = 0,
        lastOpenedAt: Long = 0,
    ): String = runBlocking {
        dao.upsertArticle(
            ArticleEntity(
                id = "a",
                feedUrl = feed,
                title = stored,
                link = "https://example.com/a",
                summary = null,
                fetchedAt = fetchedAt,
                lastOpenedAt = lastOpenedAt,
            ),
        )
        dao.setFeedTitle("a", from = from, title = "New", isVideo = isVideo, hidden = false)
        dao.article("a")!!.title
    }

    @Test
    fun `a video is renamed even once opened`() {
        assertEquals("New", titleAfterRename(isVideo = true, fetchedAt = 1, lastOpenedAt = 1))
    }

    @Test
    fun `a story not yet fetched or opened is renamed`() {
        assertEquals("New", titleAfterRename())
    }

    @Test
    fun `a title changed since it was read is kept`() {
        // A page fetch renamed the story between the refresh's snapshot and its write.
        assertEquals("Page headline", titleAfterRename(stored = "Page headline", from = "Old"))
    }

    @Test
    fun `a video whose title changed since it was read keeps it`() {
        assertEquals("Page headline", titleAfterRename(stored = "Page headline", from = "Old", isVideo = true, fetchedAt = 1, lastOpenedAt = 1))
    }

    @Test
    fun `a story fetched meanwhile keeps its title`() {
        assertEquals("Old", titleAfterRename(fetchedAt = 1))
    }

    @Test
    fun `a story opened meanwhile keeps its title`() {
        assertEquals("Old", titleAfterRename(lastOpenedAt = 1))
    }
}
