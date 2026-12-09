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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Collections

/** A YouTube channel read through its kind feeds, against a stand-in network and a real database. */
@RunWith(RobolectricTestRunner::class)
class NewsRepositoryChannelTest {

    private lateinit var db: NewsDatabase
    private val dao get() = db.newsDao()
    private val channel = "UCZYyHef3eBoBEztAOY_Fe_g"
    private val feedUrl = "https://www.youtube.com/feeds/videos.xml?channel_id=$channel"
    private val responses = mutableMapOf<String, HttpFetcher.Result>()
    private val requested: MutableList<String> = Collections.synchronizedList(mutableListOf())

    private val news by lazy {
        NewsRepository(dao, CoroutineScope(Dispatchers.Unconfined)) { url ->
            requested += url
            responses[url] ?: HttpFetcher.Result.Failure("HTTP 404", 404)
        }
    }

    @Before
    fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), NewsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun close() = db.close()

    private val yesterday = Instant.now().minus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS).toString()

    /** A feed as YouTube serves it, with one entry per (video id, link). */
    private fun atom(title: String, vararg uploads: Pair<String, String>) = HttpFetcher.Result.Success(
        """<?xml version="1.0" encoding="UTF-8"?>
        <feed xmlns:yt="http://www.youtube.com/xml/schemas/2015" xmlns="http://www.w3.org/2005/Atom">
         <title>$title</title>
         <link rel="alternate" href="https://www.youtube.com/channel/$channel"/>
         ${uploads.joinToString("") { (id, link) -> "<entry><id>yt:video:$id</id><title>Upload $id</title><link rel=\"alternate\" href=\"$link\"/><published>$yesterday</published></entry>" }}
        </feed>""",
        "https://www.youtube.com/feeds/videos.xml",
    )

    private fun kindFeed(kind: YouTube.Kind) = YouTube.kindFeedUrl(channel, kind)
    private val live = "lllllllllll" to "https://www.youtube.com/watch?v=lllllllllll"
    private val short = "sssssssssss" to "https://www.youtube.com/shorts/sssssssssss"

    private fun serveKindFeeds() {
        // MBL TV has no videos list at all: that one is a 404.
        responses[kindFeed(YouTube.Kind.SHORT)] = atom("Short videos", short)
        responses[kindFeed(YouTube.Kind.LIVE)] = atom("Live streams", live)
    }

    private fun storyId(videoId: String) = NewsRepository.articleId(feedUrl, "yt:video:$videoId")

    private fun subscribe(hiddenKinds: String? = null) = runBlocking {
        dao.upsertFeed(FeedEntity(feedUrl, "MBL TV", "https://www.youtube.com/channel/$channel", null, hiddenKinds = hiddenKinds))
    }

    @Test
    fun `a channel is refreshed from its kind feeds, keeping its name`() = runBlocking {
        subscribe(hiddenKinds = "SHORT")
        serveKindFeeds()

        val result = news.refresh(feedUrl)

        assertEquals(0, result.failedFeeds)
        assertEquals(2, result.newStories)
        assertEquals(YouTube.Kind.entries.map(::kindFeed).toSet(), requested.toSet())
        val feed = dao.feed(feedUrl)!!
        assertEquals("MBL TV", feed.title)
        assertTrue(feed.lastRefreshedAt > 0)
        assertEquals(YouTube.Kind.LIVE, dao.article(storyId("lllllllllll"))!!.kind)
        assertEquals(YouTube.Kind.SHORT, dao.article(storyId("sssssssssss"))!!.kind)
        // Shorts are hidden on this channel.
        assertEquals(listOf(storyId("lllllllllll")), news.observeArticles(feedUrl).first().map { it.id })
    }

    @Test
    fun `an upload stored before kinds learns its kind on refresh`() = runBlocking {
        subscribe(hiddenKinds = "LIVE")
        // Stored from the channel's own feed: a watch link, so taken for a video.
        dao.upsertArticlesIfSubscribed(
            feedUrl,
            listOf(ArticleEntity(id = storyId("lllllllllll"), feedUrl = feedUrl, title = "Upload lllllllllll", link = live.second, summary = null, isRead = true)),
        )
        assertEquals(1, news.observeArticles(feedUrl).first().size)
        serveKindFeeds()

        news.refresh(feedUrl)

        val stored = dao.article(storyId("lllllllllll"))!!
        assertEquals(YouTube.Kind.LIVE, stored.kind)
        assertTrue(stored.hidden)
        assertTrue("read state survives", stored.isRead)
        assertFalse(news.observeArticles(feedUrl).first().any { it.id == storyId("lllllllllll") })
    }

    @Test
    fun `a channel none of whose kind feeds can be read fails and is left as it was`() = runBlocking {
        subscribe()
        YouTube.Kind.entries.forEach { responses[kindFeed(it)] = HttpFetcher.Result.Failure("Unable to resolve host") }

        val result = news.refresh(feedUrl)

        assertEquals(1, result.failedFeeds)
        assertEquals("Unable to resolve host", result.firstError)
        assertEquals(0L, dao.feed(feedUrl)!!.lastRefreshedAt)
    }

    @Test
    fun `a new channel takes its name from its own feed and its uploads from the kind feeds`() = runBlocking {
        responses[feedUrl] = atom("MBL TV", live)
        serveKindFeeds()

        val added = news.addFeed(feedUrl) as NewsRepository.AddResult.Added

        assertEquals("MBL TV", added.feed.title)
        assertEquals(2, added.articleCount)
        assertEquals(YouTube.Kind.SHORT, dao.article(storyId("sssssssssss"))!!.kind)
        assertEquals(YouTube.Kind.LIVE, dao.article(storyId("lllllllllll"))!!.kind)
    }

    @Test
    fun `a new channel whose kind feeds can't be read keeps what its own feed had`() = runBlocking {
        responses[feedUrl] = atom("MBL TV", live, short)
        YouTube.Kind.entries.forEach { responses[kindFeed(it)] = HttpFetcher.Result.Failure("timeout") }

        val added = news.addFeed(feedUrl) as NewsRepository.AddResult.Added

        assertEquals(2, added.articleCount)
        // From the channel's own feed a Short is known by its link; a live isn't known yet.
        assertEquals(YouTube.Kind.SHORT, dao.article(storyId("sssssssssss"))!!.kind)
        assertEquals(null, dao.article(storyId("lllllllllll"))!!.kind)
    }
}
