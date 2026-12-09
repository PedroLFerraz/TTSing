package com.pedrolopes.ttsing.ui.reader

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Back in the reader: the contents first, then the book. */
@RunWith(RobolectricTestRunner::class)
class ContentsDrawerTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var drawerState: DrawerState
    private var leftBook = false

    private fun showReader(initial: DrawerValue) {
        compose.setContent {
            // Stands in for the nav host above the reader, which pops it on Back.
            BackHandler { leftBook = true }
            drawerState = rememberDrawerState(initial)
            ContentsDrawer(drawerState, contents = { Text("Contents") }) { Text("Page") }
        }
        compose.waitForIdle()
    }

    private fun pressBack() {
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    @Test
    fun `Back with the contents open closes them and stays in the book`() {
        showReader(DrawerValue.Open)
        pressBack()
        assertTrue("the contents should close", drawerState.isClosed)
        assertFalse("Back should not have left the book", leftBook)
    }

    @Test
    fun `Back with the contents closed leaves the book`() {
        showReader(DrawerValue.Closed)
        pressBack()
        assertTrue(leftBook)
    }
}
