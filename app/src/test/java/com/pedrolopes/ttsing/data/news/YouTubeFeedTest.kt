package com.pedrolopes.ttsing.data.news

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A YouTube channel feed, trimmed to the parts that matter, as YouTube serves it. */
class YouTubeFeedTest {

    private val feed = """<?xml version="1.0" encoding="UTF-8"?>
        <feed xmlns:yt="http://www.youtube.com/xml/schemas/2015" xmlns:media="http://search.yahoo.com/mrss/" xmlns="http://www.w3.org/2005/Atom">
         <link rel="self" href="http://www.youtube.com/feeds/videos.xml?channel_id=UCHnyfMqiRRG1u-2MsSQLbXA"/>
         <id>yt:channel:HnyfMqiRRG1u-2MsSQLbXA</id>
         <title>Veritasium</title>
         <link rel="alternate" href="https://www.youtube.com/channel/UCHnyfMqiRRG1u-2MsSQLbXA"/>
         <entry>
          <id>yt:video:dQw4w9WgXcQ</id>
          <yt:videoId>dQw4w9WgXcQ</yt:videoId>
          <title>Why the sky is blue</title>
          <link rel="alternate" href="https://www.youtube.com/watch?v=dQw4w9WgXcQ"/>
          <published>2026-10-01T15:00:06+00:00</published>
          <media:group>
           <media:title>Why the sky is blue</media:title>
           <media:content url="https://www.youtube.com/v/dQw4w9WgXcQ?version=3" type="application/x-shockwave-flash" width="640" height="390"/>
           <media:thumbnail url="https://i2.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg" width="480" height="360"/>
           <media:description>Rayleigh scattering, explained.
0:00 Intro</media:description>
          </media:group>
         </entry>
        </feed>"""

    @Test
    fun `channel feed parses into a video with thumbnail and description`() {
        val parsed = RssParser.parse(feed)!!
        assertEquals("Veritasium", parsed.title)
        val video = parsed.items.single()
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", video.link)
        assertEquals("https://i2.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg", video.imageUrl)
        assertEquals("Rayleigh scattering, explained.\n0:00 Intro", video.summary)
        assertEquals("dQw4w9WgXcQ", YouTube.videoId(video.link))
    }

    @Test
    fun `video links are recognised and ordinary ones are not`() {
        assertEquals("dQw4w9WgXcQ", YouTube.videoId("https://www.youtube.com/shorts/dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", YouTube.videoId("https://youtu.be/dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", YouTube.videoId("https://m.youtube.com/watch?feature=share&v=dQw4w9WgXcQ"))
        assertNull(YouTube.videoId("https://www.youtube.com/channel/UCHnyfMqiRRG1u-2MsSQLbXA"))
        assertNull(YouTube.videoId("https://www.theverge.com/watch?v=dQw4w9WgXcQ"))
    }

    @Test
    fun `a channel's feed gives its channel id, other addresses none`() {
        assertEquals("UCHnyfMqiRRG1u-2MsSQLbXA", YouTube.channelId("https://www.youtube.com/feeds/videos.xml?channel_id=UCHnyfMqiRRG1u-2MsSQLbXA"))
        assertEquals("UCHnyfMqiRRG1u-2MsSQLbXA", YouTube.channelId("http://youtube.com/feeds/videos.xml?hl=en&channel_id=UCHnyfMqiRRG1u-2MsSQLbXA"))
        assertNull(YouTube.channelId("https://www.youtube.com/feeds/videos.xml?playlist_id=UULFHnyfMqiRRG1u-2MsSQLbXA"))
        assertNull(YouTube.channelId("https://www.youtube.com/channel/UCHnyfMqiRRG1u-2MsSQLbXA"))
        assertNull(YouTube.channelId("https://example.com/feeds/videos.xml?channel_id=UCHnyfMqiRRG1u-2MsSQLbXA"))
        assertNull(YouTube.channelId("https://www.youtube.com/feeds/videos.xml?channel_id=UCtooShort"))
    }

    @Test
    fun `each kind has a feed of its own`() {
        val channel = "UCHnyfMqiRRG1u-2MsSQLbXA"
        assertEquals("https://www.youtube.com/feeds/videos.xml?playlist_id=UULFHnyfMqiRRG1u-2MsSQLbXA", YouTube.kindFeedUrl(channel, YouTube.Kind.VIDEO))
        assertEquals("https://www.youtube.com/feeds/videos.xml?playlist_id=UUSHHnyfMqiRRG1u-2MsSQLbXA", YouTube.kindFeedUrl(channel, YouTube.Kind.SHORT))
        assertEquals("https://www.youtube.com/feeds/videos.xml?playlist_id=UULVHnyfMqiRRG1u-2MsSQLbXA", YouTube.kindFeedUrl(channel, YouTube.Kind.LIVE))
    }

    @Test
    fun `a shorts link says Short, a watch link says nothing`() {
        assertEquals(YouTube.Kind.SHORT, YouTube.kindOfLink("https://www.youtube.com/shorts/0PFOp-3L1mE"))
        assertNull(YouTube.kindOfLink("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertNull(YouTube.kindOfLink("https://example.com/shorts/0PFOp-3L1mE"))
    }

    /** A kind feed as YouTube serves it: a playlist named for the kind, of uploads with ids as in the channel feed. */
    private fun kindFeed(title: String, vararg videos: Pair<String, String>) = """<?xml version="1.0" encoding="UTF-8"?>
        <feed xmlns:yt="http://www.youtube.com/xml/schemas/2015" xmlns:media="http://search.yahoo.com/mrss/" xmlns="http://www.w3.org/2005/Atom">
         <id>yt:playlist:UULFHnyfMqiRRG1u-2MsSQLbXA</id>
         <title>$title</title>
         ${videos.joinToString("") { (id, link) -> "<entry><id>yt:video:$id</id><title>Upload $id</title><link rel=\"alternate\" href=\"$link\"/><published>2026-12-01T15:00:06+00:00</published></entry>" }}
        </feed>"""

    private fun ok(body: String) = HttpFetcher.Result.Success(body, "https://www.youtube.com/feeds/videos.xml")

    @Test
    fun `a channel's kind feeds come together, each upload tagged with its kind`() {
        val uploads = NewsRepository.mergeKindFeeds(
            mapOf(
                YouTube.Kind.VIDEO to ok(kindFeed("Videos", "vvvvvvvvvvv" to "https://www.youtube.com/watch?v=vvvvvvvvvvv")),
                YouTube.Kind.SHORT to ok(kindFeed("Short videos", "sssssssssss" to "https://www.youtube.com/shorts/sssssssssss")),
                YouTube.Kind.LIVE to ok(kindFeed("Live streams", "lllllllllll" to "https://www.youtube.com/watch?v=lllllllllll")),
            ),
        )
        assertNull(uploads.error)
        assertEquals(
            listOf("yt:video:vvvvvvvvvvv" to YouTube.Kind.VIDEO, "yt:video:sssssssssss" to YouTube.Kind.SHORT, "yt:video:lllllllllll" to YouTube.Kind.LIVE),
            uploads.items.map { it.guid to it.kind },
        )
    }

    @Test
    fun `a kind feed that isn't there has nothing in it`() {
        val uploads = NewsRepository.mergeKindFeeds(
            mapOf(
                YouTube.Kind.VIDEO to ok(kindFeed("Videos", "vvvvvvvvvvv" to "https://www.youtube.com/watch?v=vvvvvvvvvvv")),
                YouTube.Kind.SHORT to HttpFetcher.Result.Failure("HTTP 404", 404),
                YouTube.Kind.LIVE to HttpFetcher.Result.Failure("HTTP 404", 404),
            ),
        )
        assertNull(uploads.error)
        assertEquals(listOf(YouTube.Kind.VIDEO), uploads.items.map { it.kind })
    }

    @Test
    fun `a channel fails only when none of its kind feeds could be read`() {
        val offline = HttpFetcher.Result.Failure("Unable to resolve host")
        val uploads = NewsRepository.mergeKindFeeds(YouTube.Kind.entries.associateWith { offline })
        assertEquals("Unable to resolve host", uploads.error)
        assertEquals(emptyList<FeedItem>(), uploads.items)

        val gone = NewsRepository.mergeKindFeeds(YouTube.Kind.entries.associateWith { HttpFetcher.Result.Failure("HTTP 404", 404) })
        assertEquals("Channel not found", gone.error)

        val partly = NewsRepository.mergeKindFeeds(
            mapOf(
                YouTube.Kind.VIDEO to ok(kindFeed("Videos", "vvvvvvvvvvv" to "https://www.youtube.com/watch?v=vvvvvvvvvvv")),
                YouTube.Kind.SHORT to offline,
                YouTube.Kind.LIVE to offline,
            ),
        )
        assertNull(partly.error)
        assertEquals(1, partly.items.size)
    }
}
