package com.pedrolopes.ttsing.data.news

/**
 * YouTube channels publish Atom feeds (`youtube.com/feeds/videos.xml?channel_id=…`, which a
 * channel's own page advertises, so pasting the channel address works). Their entries are
 * videos, not stories: there is no text to fetch or read aloud, so they open in a player.
 */
object YouTube {

    /**
     * What a channel posts. YouTube also lists each kind of a channel's uploads as a playlist
     * of its own, with a feed of its own: the channel id with `UC` swapped for [playlistPrefix].
     * The three don't overlap, and each carries its own latest 15, where the channel's feed
     * carries the latest 15 of all three together.
     */
    enum class Kind(val playlistPrefix: String, val label: String) {
        VIDEO("UULF", "Videos"),
        SHORT("UUSH", "Shorts"),
        LIVE("UULV", "Lives"),
    }

    /** The video id behind a watch, shorts or youtu.be link; null for anything else. */
    fun videoId(link: String): String? = VIDEO_LINK.find(link)?.groupValues?.get(1)

    /** The channel id (`UC…`) of a channel's feed; null for any other address. */
    fun channelId(feedUrl: String): String? = CHANNEL_FEED.find(feedUrl.trim())?.groupValues?.get(1)

    /** The feed of only the [kind] uploads of channel [channelId]. */
    fun kindFeedUrl(channelId: String, kind: Kind): String =
        "https://www.youtube.com/feeds/videos.xml?playlist_id=${kind.playlistPrefix}${channelId.removePrefix("UC")}"

    /**
     * What a link alone says about its video: a Short, or nothing, since a live stream's link
     * is a watch link like any video's.
     */
    fun kindOfLink(link: String): Kind? = if (SHORTS_LINK.containsMatchIn(link)) Kind.SHORT else null

    private val VIDEO_LINK = Regex(
        """^https?://(?:(?:www\.|m\.)?youtube\.com/(?:watch\?(?:.*&)?v=|shorts/)|youtu\.be/)([\w-]{11})""",
    )

    private val SHORTS_LINK = Regex("""^https?://(?:www\.|m\.)?youtube\.com/shorts/""")

    private val CHANNEL_FEED = Regex(
        """^https?://(?:www\.|m\.)?youtube\.com/feeds/videos\.xml\?(?:.*&)?channel_id=(UC[\w-]{22})(?:&|$)""",
    )
}
