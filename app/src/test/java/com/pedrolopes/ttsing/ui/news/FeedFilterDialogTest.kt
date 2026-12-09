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
import com.pedrolopes.ttsing.data.news.db.FeedEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The filter dialog hands what was typed to Save, and Clear empties both lists. */
@RunWith(RobolectricTestRunner::class)
class FeedFilterDialogTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var saved: Pair<String, String>? = null

    private fun show(feed: FeedEntity) {
        compose.setContent {
            FeedFilterDialog(feed = feed, onDismiss = {}, onSave = { only, hide -> saved = only to hide })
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
        assertEquals("Análises Renais" to "corte", saved)
    }

    @Test
    fun `the dialog opens on the feed's filter, and Save keeps an edit to it`() {
        show(FeedEntity("u", "MBL TV", null, null, onlyTitles = "Análises Renais"))
        fields[0].performTextReplacement("Análises Renais, ANArquia")
        compose.onNodeWithText("Save", ignoreCase = true).performClick()
        assertEquals("Análises Renais, ANArquia" to "", saved)
    }

    @Test
    fun `Clear is offered only for a filtered feed`() {
        show(FeedEntity("u", "MBL TV", null, null))
        compose.onAllNodesWithText("Clear", ignoreCase = true).assertCountEquals(0)
        assertNull(saved)
    }

    @Test
    fun `Clear empties both lists`() {
        show(FeedEntity("u", "MBL TV", null, null, onlyTitles = "Análises Renais", hideTitles = "corte"))
        compose.onNodeWithText("Clear", ignoreCase = true).performClick()
        assertEquals("" to "", saved)
    }
}
