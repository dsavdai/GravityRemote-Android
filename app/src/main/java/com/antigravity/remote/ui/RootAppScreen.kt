package com.antigravity.remote.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.antigravity.remote.SecondaryRouteActivity
import com.antigravity.remote.state.AppState
import com.antigravity.remote.state.MainTab
import com.antigravity.remote.ui.components.MainNavigationBar
import com.antigravity.remote.ui.components.predictiveBackOverlay
import com.antigravity.remote.ui.screens.ConversationsScreen
import com.antigravity.remote.ui.screens.SettingsScreen
import com.antigravity.remote.ui.screens.WorkspaceScreen
import com.antigravity.remote.ui.theme.LocalSurfaceTokens
import com.antigravity.remote.ui.theme.SemanticGreen
import com.antigravity.remote.ui.theme.SemanticRed

@Composable
internal fun AppFrame(appState: AppState, content: @Composable () -> Unit) {
    val tokens = LocalSurfaceTokens.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.canvasBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
    ) {
        content()

        AnimatedVisibility(
            visible = appState.bannerMessage != null,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 60.dp, start = 20.dp, end = 20.dp)
        ) {
            appState.bannerMessage?.let { msg ->
                val isError = msg.contains("失败") || msg.contains("异常") || msg.contains("无法") ||
                    msg.contains("不可达") || msg.contains("未送达") || msg.contains("需在")
                val isSuccess = !isError && (msg.startsWith("已") || msg.contains("成功"))
                val icon = when {
                    isError -> Icons.Rounded.ErrorOutline
                    isSuccess -> Icons.Rounded.CheckCircle
                    else -> Icons.Rounded.Info
                }
                val tint = when {
                    isError -> SemanticRed
                    isSuccess -> SemanticGreen
                    else -> tokens.accentColor
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier
                        .shadow(8.dp, CircleShape)
                        .clip(CircleShape)
                        .background(tokens.pillSurface)
                        .border(0.8.dp, tokens.pillBorder, CircleShape)
                        .padding(horizontal = 14.dp, vertical = 9.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = msg,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = tokens.primaryText
                    )
                }
            }
        }
    }
}

@Composable
fun RootAppScreen(appState: AppState) {
    val context = LocalContext.current
    val stateHolder = rememberSaveableStateHolder()
    val density = LocalDensity.current
    val imeInsets = WindowInsets.ime
    val navBarInsets = WindowInsets.navigationBars

    // Only invalidate the route when IME visibility changes.
    val isImeOpen by remember(density) {
        derivedStateOf {
            val imeBottom = imeInsets.getBottom(density)
            val navBottom = navBarInsets.getBottom(density)
            imeBottom > navBottom + with(density) { 48.dp.roundToPx() }
        }
    }
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (!isImeOpen) {
                MainNavigationBar(
                    selectedTab = appState.selectedTab,
                    onSelectTab = { appState.selectedTab = it },
                    conversationsBadgeCount = appState.attentionBadgeCount
                )
            }
        }
    ) { innerPadding ->
        val tabBack = predictiveBackOverlay(
            enabled = appState.selectedTab != MainTab.WORKSPACE
        ) { appState.selectedTab = MainTab.WORKSPACE }
        Box(
            Modifier.fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .then(tabBack)
        ) {
            stateHolder.SaveableStateProvider(key = appState.selectedTab.name) {
                when (appState.selectedTab) {
                    MainTab.WORKSPACE -> WorkspaceScreen(
                        appState = appState,
                        onOpenRunningConversations = { context.startActivity(SecondaryRouteActivity.runningIntent(context)) },
                        onNavigateToConversation = { conv -> context.startActivity(SecondaryRouteActivity.chatIntent(context, conv.id)) }
                    )

                    MainTab.CONVERSATIONS -> ConversationsScreen(
                        appState = appState,
                        onOpenConversation = { conv -> context.startActivity(SecondaryRouteActivity.chatIntent(context, conv.id)) },
                        onOpenProjectDetail = { projectId ->
                            context.startActivity(SecondaryRouteActivity.projectDetailIntent(context, projectId))
                        },
                        onNewConversation = { projectId ->
                            context.startActivity(SecondaryRouteActivity.newChatIntent(context, projectId))
                        }
                    )

                    MainTab.SETTINGS -> SettingsScreen(appState)
                }
            }
        }
    }
}
