package com.pedrolopes.ttsing.data.news

import com.pedrolopes.ttsing.data.news.db.FeedEntity
import java.text.Normalizer
import java.util.Locale

/**
 * Which of a feed's stories the user wants to see, by phrases in their titles: one channel's
 * single series, say, out of everything it posts. A title must contain one of [onlyTitles]
 * (when there are any) and none of [hideTitles]; hiding wins.
 *
 * Phrases match anywhere in the title, ignoring case and accents, so "analises renais" finds
 * "ANÁLISES RENAIS #12".
 */
class FeedFilter(onlyTitles: List<String> = emptyList(), hideTitles: List<String> = emptyList()) {

    private val only = onlyTitles.map(::matchKey).filter { it.isNotEmpty() }
    private val hide = hideTitles.map(::matchKey).filter { it.isNotEmpty() }

    fun hides(title: String): Boolean {
        val key = matchKey(title)
        return hide.any { it in key } || (only.isNotEmpty() && only.none { it in key })
    }

    companion object {
        fun of(feed: FeedEntity) = FeedFilter(phrases(feed.onlyTitles), phrases(feed.hideTitles))

        /** The phrases in what the user typed: comma-separated, blanks dropped. */
        fun phrases(text: String?): List<String> =
            text.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }

        /** [text] as stored on the feed: its phrases, tidied, or null when there are none. */
        fun stored(text: String): String? = phrases(text).takeIf { it.isNotEmpty() }?.joinToString(", ")

        private fun matchKey(text: String): String =
            Normalizer.normalize(text, Normalizer.Form.NFD)
                .replace(MARKS, "")
                .lowercase(Locale.ROOT)
                .replace(SPACES, " ")
                .trim()

        private val MARKS = Regex("\\p{Mn}+")
        private val SPACES = Regex("[\\s\\p{Z}]+")
    }
}
