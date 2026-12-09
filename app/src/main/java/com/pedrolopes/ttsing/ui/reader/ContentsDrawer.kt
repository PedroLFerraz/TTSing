package com.pedrolopes.ttsing.ui.reader

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.DrawerState
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.runtime.Composable
import com.pedrolopes.ttsing.ui.theme.Ink

/**
 * The reader's table of contents, sliding in over [content]. Given the state, the sheet handles
 * Back itself: Back closes the contents, not the book.
 */
@Composable
fun ContentsDrawer(
    drawerState: DrawerState,
    contents: @Composable ColumnScope.() -> Unit,
    content: @Composable () -> Unit,
) {
    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(drawerState = drawerState, drawerContainerColor = Ink.Surface, content = contents)
        },
        content = content,
    )
}
