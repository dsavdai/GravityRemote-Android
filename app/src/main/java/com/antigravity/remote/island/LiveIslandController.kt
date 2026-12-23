package com.antigravity.remote.island

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.antigravity.remote.model.ConnectionHealth
import com.antigravity.remote.push.TaskAlertNotifier
import com.antigravity.remote.state.AppState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** AppState and the service share a single, main-thread notification session. */
internal class LiveIslandController(
    private val context: Context,
    private val state: AppState,
    private val scope: CoroutineScope
) {
    private val manager = context.getSystemService(NotificationManager::class.java)!!
    var taskAlertsAllowed by mutableStateOf(false)
        private set
    var allowed by mutableStateOf(false)
        private set
    var promotionAllowed by mutableStateOf<Boolean?>(null)
        private set
    var promotable by mutableStateOf<Boolean?>(null)
    var postedAsPromoted by mutableStateOf<Boolean?>(null)
        private set
    var testing by mutableStateOf(false)
        private set
    private var connectionDismissed by mutableStateOf(false)
    val paused get() = connectionDismissed
    val content = MutableStateFlow<IslandContent?>(null)
    private var previous: Input? = null
    private var dismissed = emptySet<String>()
    // 已连接卡片只停留一次，不常驻；出现任务后收起也不再复现。
    private var connectionAutoHidden = false
    private var autoHideJob: Job? = null

    internal data class Input(
        val host: String?, val tasks: List<IslandTask>, val enabled: Boolean,
        val foreground: Boolean, val test: Boolean,
        val health: ConnectionHealth = ConnectionHealth.Idle,
        val hostLabel: String = ""
    ) {
        val connecting get() = health is ConnectionHealth.Connecting || health is ConnectionHealth.Reconnecting
        val online get() = host != null && (connecting || health.isConnected)
    }

    private fun currentInput(): Input {
        val enabled = state.preferences.liveIslandEnabled && allowed
        val host = state.selectedHost
        val label = state.studioOverview?.hostname?.takeIf { it.isNotBlank() }
            ?: host?.name?.takeIf { it.isNotBlank() }
            ?: (host?.normalizedBaseUrl ?: host?.normalizedRemoteUrl)?.let { android.net.Uri.parse(it).host }
        return Input(host?.id, if (enabled) state.liveTasks else emptyList(),
            enabled, state.isSceneActive, testing, state.directHealth, label.orEmpty())
    }

    fun observe() {
        scope.launch {
            snapshotFlow { currentInput() }.collect { update(it) }
        }
    }

    fun refreshPermissions() {
        val appAllowed = (Build.VERSION.SDK_INT < 33 ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            manager.areNotificationsEnabled()
        taskAlertsAllowed = appAllowed &&
            manager.getNotificationChannel(TaskAlertNotifier.CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
        allowed = appAllowed &&
            manager.getNotificationChannel(LiveIslandNotificationBuilder.CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
        promotionAllowed = if (Build.VERSION.SDK_INT >= 36) manager.canPostPromotedNotifications() else null
        if (content.value != null) checkPostedNotification()
    }

    fun checkPostedNotification() {
        if (Build.VERSION.SDK_INT < 36) return
        val activeId = LiveIslandService.NOTIFICATION_ID
        postedAsPromoted = runCatching {
            manager.activeNotifications.firstOrNull { it.id == activeId }
                ?.notification?.let { it.flags and Notification.FLAG_PROMOTED_ONGOING != 0 }
        }.getOrNull()
    }

    internal fun update(input: Input) {
        val last = previous
        previous = input
        // 仅在断连重连或切换主机时重置自动收起标记，重新展示一次 10 秒已连接卡片。
        if (last != null && (input.online != last.online || last.host != input.host)) {
            clearDismissal()
        }
        if (paused) {
            if (!input.enabled || input.tasks.any { it.id !in dismissed }) {
                clearDismissal()
            } else {
                // A later run in a finished conversation should count as a new task.
                dismissed = input.tasks.mapTo(mutableSetOf()) { it.id }
            }
        }
        // 活跃任务全部完成：直接下岛，不回到常驻连接态，也不再重放 10 秒已连接卡片。
        if (last != null && last.tasks.isNotEmpty() && input.tasks.isEmpty()) {
            connectionAutoHidden = true
        }
        if (input.tasks.isNotEmpty()) cancelAutoHide()
        when {
            !input.enabled -> {
                testing = false
                stop()
            }
            input.test -> {
                cancelAutoHide()
                publish(IslandContent.demo, input.foreground)
            }
            paused -> stop()
            input.tasks.isNotEmpty() -> publish(IslandContent.from(input.tasks), input.foreground)
            !input.online -> stop()
            input.connecting -> {
                cancelAutoHide()
                connectionAutoHidden = false
                publish(IslandContent.connection(input.hostLabel, true), input.foreground)
            }
            input.health is ConnectionHealth.Connected && !connectionAutoHidden -> {
                publish(IslandContent.connection(input.hostLabel, false), input.foreground)
                if (content.value != null) scheduleAutoHide()
            }
            else -> stop()
        }
    }

    fun test(active: Boolean) {
        refreshPermissions()
        testing = active && allowed && state.preferences.liveIslandEnabled
        update(currentInput())
    }

    fun disconnect() {
        dismissed = previous?.tasks.orEmpty().mapTo(mutableSetOf()) { it.id }
        connectionDismissed = true
        testing = false
        stop()
    }

    private fun clearDismissal() {
        dismissed = emptySet()
        connectionDismissed = false
        connectionAutoHidden = false
        cancelAutoHide()
    }

    fun resume() {
        clearDismissal()
        update(currentInput())
    }

    private fun scheduleAutoHide() {
        if (autoHideJob?.isActive == true) return
        autoHideJob = scope.launch {
            delay(CONNECTED_LINGER_MS)
            connectionAutoHidden = true
            if (previous?.tasks.isNullOrEmpty()) stop()
        }
    }

    private fun cancelAutoHide() {
        autoHideJob?.cancel()
        autoHideJob = null
    }

    private fun publish(next: IslandContent, foreground: Boolean) {
        val start = content.value == null
        // Android restricts new foreground services while the activity is in the background.
        if (start && !foreground) return
        content.value = next
        if (start) {
            try {
                context.startForegroundService(Intent(context, LiveIslandService::class.java))
            } catch (_: RuntimeException) {
                disconnect()
                state.showBanner("无法启动实时通知，请检查系统后台限制")
            }
        }
    }

    private fun stop() {
        cancelAutoHide()
        postedAsPromoted = null
        content.value = null
    }

    companion object {
        /** 已连接卡片停留时长，超时自动下岛。 */
        internal const val CONNECTED_LINGER_MS = 10_000L
    }
}
