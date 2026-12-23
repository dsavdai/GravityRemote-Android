package com.antigravity.remote.ui.components

import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.antigravity.remote.state.MainTab

@Composable
fun MainNavigationBar(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    conversationsBadgeCount: Int = 0
) {
    val colors = MaterialTheme.colorScheme
    NavigationBar(
        containerColor = colors.surfaceContainer,
        windowInsets = NavigationBarDefaults.windowInsets
    ) {
        MainTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selectedTab,
                onClick = { onSelectTab(tab) },
                icon = {
                    BadgedBox(badge = {
                        if (tab == MainTab.CONVERSATIONS && conversationsBadgeCount > 0) {
                            Badge { Text(if (conversationsBadgeCount > 99) "99+" else conversationsBadgeCount.toString()) }
                        }
                    }) {
                        AgyGlyph(kind = tabGlyphKind(tab), size = 24.dp, tint = LocalContentColor.current, strokeWidth = 2f)
                    }
                },
                label = { Text(tab.title) },
                colors = NavigationBarItemDefaults.colors(
                    indicatorColor = colors.secondaryContainer,
                    selectedIconColor = colors.onSecondaryContainer
                )
            )
        }
    }
}

private fun tabGlyphKind(tab: MainTab): AgyIconKind = when (tab) {
    MainTab.WORKSPACE -> AgyIconKind.WORKSPACE_TAB
    MainTab.CONVERSATIONS -> AgyIconKind.THREADS_TAB
    MainTab.SETTINGS -> AgyIconKind.SETTINGS_TAB
}
