package com.pedrolopes.ttsing.ui.news

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.pedrolopes.ttsing.data.news.YouTube
import com.pedrolopes.ttsing.data.news.db.FeedEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The filter dialog hands what was typed and picked to Save, and Clear resets it all. */
@RunWith(RobolectricTestRunner::class)
class FeedFilterDialogTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var saved: Triple<String, String, Set<YouTube.Kind>>? = null
    private val channel = "https://www.youtube.com/feeds/videos.xml?channel_id=UCZYyHef3eBoBEztAOY_Fe_g"

    private fun show(feed: FeedEntity) {
        compose.setContent {
            FeedFilterDialog(feed = feed, onDismiss = {}, onSave = { only, hide, kinds -> saved = Triple(only, hide, kinds) })
        }
        compose.waitForIdle()
    }

    private val fields get() = compose.onAllNodes(hasSetTextAction())

    @Test
    fun `Save hands over what was typed`() {
        show(FeedEntity("u", "MBL TV", null, null))
        fields[0].performTextInput("Análises Renais")
        fields[1].performTextInput("corte")
        compose.onNodeWithText("Save", ignoreCase = true).performClick()
        assertEquals(Triple("Análises Renais", "corte", emptySet<YouTube.Kind>()), saved)
    }

    @Test
    fun `the dialog opens on the feed's filter, and Save keeps an edit to it`() {
        show(FeedEntity("u", "MBL TV", null, null, onlyTitles = "Análises Renais"))
        fields[0].performTextReplacement("Análises Renais, ANArquia")
        compose.onNodeWithText("Save", ignoreCase = true).performClick()
        assertEquals(Triple("Análises Renais, ANArquia", "", emptySet<YouTube.Kind>()), saved)
    }

    @Test
    fun `Clear is offered only for a filtered feed`() {
        show(FeedEntity("u", "MBL TV", null, null))
        compose.onAllNodesWithText("Clear", ignoreCase = true).assertCountEquals(0)
        assertNull(saved)
    }

    @Test
    fun `Clear resets the lists and the kinds`() {
        show(FeedEntity(channel, "MBL TV", null, null, onlyTitles = "Análises Renais", hideTitles = "corte", hiddenKinds = "SHORT"))
        compose.onNodeWithText("Clear", ignoreCase = true).performClick()
        assertEquals(Triple("", "", emptySet<YouTube.Kind>()), saved)
    }

    @Test
    fun `a channel's kinds can be turned off and back on`() {
        show(FeedEntity(channel, "MBL TV", null, null, hiddenKinds = "LIVE"))
        compose.onNodeWithText("Shorts", ignoreCase = true).performClick()
        compose.onNodeWithText("Lives", ignoreCase = true).performClick()
        compose.onNodeWithText("Save", ignoreCase = true).performClick()
        assertEquals(Triple("", "", setOf(YouTube.Kind.SHORT)), saved)
    }

    @Test
    fun `only a YouTube channel offers kinds`() {
        show(FeedEntity("https://example.com/feed", "A blog", null, null))
        compose.onAllNodesWithText("Shorts", ignoreCase = true).assertCountEquals(0)
    }
}
