package com.pedrolopes.ttsing.data.news

import com.pedrolopes.ttsing.data.news.db.FeedEntity
import java.text.Normalizer
import java.util.Locale

/**
 * Which of a feed's stories the user wants to see: one channel's single series out of
 * everything it posts, say, or its videos without its Shorts.
 *
 * By title, a story must contain one of [onlyTitles] (when there are any) and none of
 * [hideTitles]; hiding wins. Phrases match anywhere in the title, ignoring case and accents,
 * so "analises renais" finds "ANÁLISES RENAIS #12". By kind, a YouTube channel's uploads of
 * the [hiddenKinds] are hidden.
 */
class FeedFilter(
    onlyTitles: List<String> = emptyList(),
    hideTitles: List<String> = emptyList(),
    private val hiddenKinds: Set<YouTube.Kind> = emptySet(),
) {

    private val only = onlyTitles.map(::matchKey).filter { it.isNotEmpty() }
    private val hide = hideTitles.map(::matchKey).filter { it.isNotEmpty() }

    /**
     * [kind] is null for anything but a YouTube upload, and for one stored before kinds were
     * known that isn't a Short ([YouTube.kindOfLink]): most likely a video, so it goes with them.
     */
    fun hides(title: String, kind: YouTube.Kind? = null): Boolean {
        if (hiddenKinds.isNotEmpty() && (kind ?: YouTube.Kind.VIDEO) in hiddenKinds) return true
        val key = matchKey(title)
        return hide.any { it in key } || (only.isNotEmpty() && only.none { it in key })
    }

    companion object {
        fun of(feed: FeedEntity) = FeedFilter(phrases(feed.onlyTitles), phrases(feed.hideTitles), kinds(feed.hiddenKinds))

        /** The phrases in what the user typed: comma-separated, blanks dropped. */
        fun phrases(text: String?): List<String> =
            text.orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }

        /** [text] as stored on the feed: its phrases, tidied, or null when there are none. */
        fun stored(text: String): String? = phrases(text).takeIf { it.isNotEmpty() }?.joinToString(", ")

        /** Kinds as stored on the feed: their names, comma-separated, or null for none. */
        fun stored(kinds: Set<YouTube.Kind>): String? =
            YouTube.Kind.entries.filter { it in kinds }.takeIf { it.isNotEmpty() }?.joinToString(",") { it.name }

        /** The kinds stored on a feed; names this version doesn't know are skipped. */
        fun kinds(stored: String?): Set<YouTube.Kind> =
            phrases(stored).mapNotNull { name -> YouTube.Kind.entries.firstOrNull { it.name == name } }.toSet()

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
