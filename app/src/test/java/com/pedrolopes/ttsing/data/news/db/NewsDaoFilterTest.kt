package com.pedrolopes.ttsing.data.news.db

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pedrolopes.ttsing.data.news.YouTube
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A feed's title filter against a real database: what it hides, and what the lists then show. */
@RunWith(RobolectricTestRunner::class)
class NewsDaoFilterTest {

    private lateinit var db: NewsDatabase
    private val dao get() = db.newsDao()
    private val channel = "https://www.youtube.com/feeds/videos.xml?channel_id=x"
    private val other = "https://example.com/feed"

    @Before
    fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), NewsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            dao.upsertFeed(FeedEntity(channel, "Channel", null, null, folder = "Health"))
            dao.upsertFeed(FeedEntity(other, "Other", null, null, folder = "Health"))
        }
    }

    @After
    fun close() = db.close()

    private fun story(id: String, title: String, publishedAt: Long, feedUrl: String = channel, kind: YouTube.Kind? = null) =
        ArticleEntity(id = id, feedUrl = feedUrl, title = title, link = "https://example.com/$id", summary = null, publishedAt = publishedAt, kind = kind)

    private fun shownIn(feedUrl: String) = runBlocking { dao.observeArticles(feedUrl).first().map { it.id } }
    private fun latest(perFeed: Int = 40) = runBlocking { dao.observeLatest(perFeed, 100).first().map { it.id } }
    private fun latestInGroup(perFeed: Int = 40) = runBlocking { dao.observeLatestInFolder("Health", perFeed, 100).first().map { it.id } }

    @Test
    fun `setting a filter hides the stories it doesn't match in every list, and clearing it shows them again`() = runBlocking {
        dao.upsertArticles(listOf(story("a", "Análises Renais #1", 3), story("b", "Live de sexta", 2), story("c", "ANALISES RENAIS #2", 1)))
        dao.upsertArticle(story("o", "Elsewhere", 4, feedUrl = other))

        dao.setFilter(channel, onlyTitles = "analises renais", hideTitles = null, hiddenKinds = null)
        assertEquals(listOf("a", "c"), shownIn(channel))
        assertEquals(listOf("o", "a", "c"), latest())
        assertEquals(listOf("o", "a", "c"), latestInGroup())
        assertEquals(listOf("o"), shownIn(other))

        dao.setFilter(channel, onlyTitles = null, hideTitles = null, hiddenKinds = null)
        assertEquals(listOf("a", "b", "c"), shownIn(channel))
        assertEquals(listOf("o", "a", "b", "c"), latest())
    }

    @Test
    fun `a story stored after the filter is set is judged as it goes in`() = runBlocking {
        dao.setFilter(channel, onlyTitles = null, hideTitles = "corte", hiddenKinds = null)
        assertTrue(dao.upsertArticlesIfSubscribed(channel, listOf(story("a", "Um corte", 2), story("b", "O episódio", 1))))
        assertTrue(dao.article("a")!!.hidden)
        assertFalse(dao.article("b")!!.hidden)
        assertEquals(listOf("b"), shownIn(channel))
    }

    @Test
    fun `the per-feed cap counts only shown stories`() = runBlocking {
        // The three newest are hidden; with a cap of 2, the two shown ones behind them still make the list.
        dao.upsertArticles(
            listOf(
                story("h1", "Live 1", 10), story("h2", "Live 2", 9), story("h3", "Live 3", 8),
                story("s1", "Análises Renais #2", 7), story("s2", "Análises Renais #1", 6),
            ),
        )
        dao.setFilter(channel, onlyTitles = "Análises Renais", hideTitles = null, hiddenKinds = null)
        assertEquals(listOf("s1", "s2"), latest(perFeed = 2))
        assertEquals(listOf("s1", "s2"), latestInGroup(perFeed = 2))
    }

    @Test
    fun `a rename can bring a story into the filter`() = runBlocking {
        dao.setFilter(channel, onlyTitles = "Análises Renais", hideTitles = null, hiddenKinds = null)
        dao.upsertArticlesIfSubscribed(channel, listOf(story("a", "Ao vivo", 1)))
        assertEquals(emptyList<String>(), shownIn(channel))

        dao.setFeedTitle("a", from = "Ao vivo", title = "Análises Renais #4", isVideo = true)
        assertEquals(listOf("a"), shownIn(channel))

        dao.setFeedTitle("a", from = "Análises Renais #4", title = "Ao vivo de novo", isVideo = true)
        assertEquals(emptyList<String>(), shownIn(channel))
    }

    @Test
    fun `a page's headline is judged by the filter too`() = runBlocking {
        dao.setFilter(other, onlyTitles = null, hideTitles = "patrocinado", hiddenKinds = null)
        dao.upsertArticlesIfSubscribed(other, listOf(story("p", "Feed title", 1, feedUrl = other)))
        assertEquals(listOf("p"), shownIn(other))

        dao.updateFetched("p", contentHtml = "<p>Body</p>", fetchedAt = 2, textLength = 500, title = "Patrocinado: a story", imageUrl = null, issue = null)
        assertEquals(emptyList<String>(), shownIn(other))
        assertEquals("<p>Body</p>", dao.article("p")!!.contentHtml)
    }

    @Test
    fun `hidden stories aren't prefetched`() = runBlocking {
        dao.upsertArticles(listOf(story("a", "Análises Renais", 2), story("b", "Live", 1)))
        dao.setFilter(channel, onlyTitles = "Análises Renais", hideTitles = null, hiddenKinds = null)
        assertEquals(listOf("a"), dao.articlesToPrefetch(channel, 10))
    }

    @Test
    fun `a filter over more stories than one statement takes still reaches them all`() = runBlocking {
        dao.upsertArticles((1..1200).map { story("s$it", if (it % 2 == 0) "Keep $it" else "Drop $it", it.toLong()) })
        dao.setFilter(channel, onlyTitles = "keep", hideTitles = null, hiddenKinds = null)
        assertEquals(600, shownIn(channel).size)
        dao.setFilter(channel, onlyTitles = null, hideTitles = null, hiddenKinds = null)
        assertEquals(1200, shownIn(channel).size)
    }

    @Test
    fun `hiding a kind hides that kind's uploads, and showing it brings them back`() = runBlocking {
        dao.upsertArticles(
            listOf(
                story("v", "A video", 3, kind = YouTube.Kind.VIDEO),
                story("s", "A short", 2, kind = YouTube.Kind.SHORT),
                story("l", "A live", 1, kind = YouTube.Kind.LIVE),
            ),
        )
        dao.setFilter(channel, onlyTitles = null, hideTitles = null, hiddenKinds = "SHORT")
        assertEquals(listOf("v", "l"), shownIn(channel))
        assertEquals(listOf("v", "l"), latest())

        dao.setFilter(channel, onlyTitles = null, hideTitles = null, hiddenKinds = "SHORT,LIVE")
        assertEquals(listOf("v"), shownIn(channel))

        dao.setFilter(channel, onlyTitles = null, hideTitles = null, hiddenKinds = null)
        assertEquals(listOf("v", "s", "l"), shownIn(channel))
    }

    @Test
    fun `an upload stored after a kind is hidden is hidden as it goes in`() = runBlocking {
        dao.setFilter(channel, onlyTitles = null, hideTitles = null, hiddenKinds = "SHORT")
        dao.upsertArticlesIfSubscribed(channel, listOf(story("s", "A short", 2, kind = YouTube.Kind.SHORT), story("v", "A video", 1, kind = YouTube.Kind.VIDEO)))
        assertEquals(listOf("v"), shownIn(channel))
    }

    @Test
    fun `an upload that learns it is a live goes when lives are hidden`() = runBlocking {
        dao.setFilter(channel, onlyTitles = null, hideTitles = null, hiddenKinds = "LIVE")
        // Stored before kinds were known: taken for a video until a refresh says otherwise.
        dao.upsertArticlesIfSubscribed(channel, listOf(story("x", "Ao vivo", 1)))
        assertEquals(listOf("x"), shownIn(channel))

        dao.setKind("x", YouTube.Kind.LIVE)
        assertEquals(YouTube.Kind.LIVE, dao.article("x")!!.kind)
        assertEquals(emptyList<String>(), shownIn(channel))
        assertEquals(YouTube.Kind.LIVE, dao.storedStories(channel).single().kind)
    }

    @Test
    fun `a renamed upload is still judged by its kind`() = runBlocking {
        dao.setFilter(channel, onlyTitles = null, hideTitles = null, hiddenKinds = "SHORT")
        dao.upsertArticlesIfSubscribed(channel, listOf(story("s", "Um corte", 1, kind = YouTube.Kind.SHORT)))
        dao.setFeedTitle("s", from = "Um corte", title = "Outro corte", isVideo = true)
        assertEquals("Outro corte", dao.article("s")!!.title)
        assertEquals(emptyList<String>(), shownIn(channel))
    }
}
