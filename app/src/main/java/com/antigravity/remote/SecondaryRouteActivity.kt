package com.antigravity.remote

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.antigravity.remote.model.RemoteConversation
import com.antigravity.remote.ui.screens.NativeChatScreen
import com.antigravity.remote.ui.screens.ProjectDetailScreen
import com.antigravity.remote.ui.screens.RunningConversationsScreen

internal sealed interface SecondaryRoute {
    data class Chat(val conversationId: String) : SecondaryRoute
    data class NewChat(val projectId: String?) : SecondaryRoute
    data class ProjectDetail(val projectId: String) : SecondaryRoute
    data object Running : SecondaryRoute
}

class SecondaryRouteActivity : ComponentActivity() {
    private var lastCreatedConversationId: String? = null

    companion object {
        private const val CHAT = "chat"
        private const val NEW_CHAT = "new_chat"
        private const val PROJECT = "project"
        private const val RUNNING = "running"
        private const val ID = "id"
        private const val CREATED_ID = "created_id"

        private fun routeIntent(context: Context, action: String) =
            Intent(context, SecondaryRouteActivity::class.java).setAction(action)

        fun chatIntent(context: Context, conversationId: String) =
            routeIntent(context, CHAT).putExtra(ID, conversationId)

        fun newChatIntent(context: Context, projectId: String?) =
            routeIntent(context, NEW_CHAT).putExtra(ID, projectId?.trim()?.takeIf {
                it.isNotEmpty() && it != RemoteConversation.GLOBAL_PROJECT_ID
            })

        fun projectDetailIntent(context: Context, projectId: String) =
            routeIntent(context, PROJECT).putExtra(ID, projectId)

        fun runningIntent(context: Context) = routeIntent(context, RUNNING)

        internal fun parseRoute(intent: Intent): SecondaryRoute? {
            val id = intent.getStringExtra(ID)?.takeIf { it.isNotBlank() }
            return when (intent.action) {
                CHAT -> id?.let { SecondaryRoute.Chat(it) }
                NEW_CHAT -> SecondaryRoute.NewChat(id)
                PROJECT -> id?.let { SecondaryRoute.ProjectDetail(it) }
                RUNNING -> SecondaryRoute.Running
                else -> null
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val route = parseRoute(intent) ?: return finish()
        // 新建对话原地转正后记录会话 ID，配置变更重建时直接回到该对话。
        lastCreatedConversationId = savedInstanceState?.getString(CREATED_ID)
        val openChat: (RemoteConversation) -> Unit = { startActivity(chatIntent(this, it.id)) }
        val newChat: (String?) -> Unit = { startActivity(newChatIntent(this, it)) }

        setAppContent { appState ->
            when (route) {
                SecondaryRoute.Running -> RunningConversationsScreen(
                    appState = appState, onBack = ::finish, onOpenConversation = openChat
                )
                // 新建对话与正式会话同页：首条消息直接原地进入对话，不再拉起新页面。
                is SecondaryRoute.NewChat -> {
                    // 只在首次组合时取用恢复值，后续原地转正不回传，避免重建输入状态。
                    val restoredChatId = remember { lastCreatedConversationId }
                    NativeChatScreen(
                        appState = appState, initialConversationId = restoredChatId, onBack = ::finish,
                        onOpenProject = { startActivity(projectDetailIntent(this, it)) },
                        onNewConversation = newChat,
                        initialProjectId = route.projectId,
                        onConversationCreated = { lastCreatedConversationId = it },
                        isForeground = lifecycle.currentStateAsState().value == Lifecycle.State.RESUMED
                    )
                }
                is SecondaryRoute.ProjectDetail -> ProjectDetailScreen(
                    appState = appState, projectId = route.projectId, onBack = ::finish,
                    onOpenConversation = openChat, onNewConversation = newChat
                )
                is SecondaryRoute.Chat -> NativeChatScreen(
                    appState = appState, initialConversationId = route.conversationId, onBack = ::finish,
                    onOpenProject = { startActivity(projectDetailIntent(this, it)) },
                    onNewConversation = newChat,
                    isForeground = lifecycle.currentStateAsState().value == Lifecycle.State.RESUMED
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(CREATED_ID, lastCreatedConversationId)
    }
}
