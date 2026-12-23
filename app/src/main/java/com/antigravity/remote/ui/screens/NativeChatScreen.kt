package com.antigravity.remote.ui.screens

import android.content.ClipData
import com.antigravity.remote.ui.components.ExpressiveMenuDivider
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import com.antigravity.remote.ui.components.ExpressiveMenu
import com.antigravity.remote.ui.components.ExpressiveMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.antigravity.remote.model.ArtifactItem
import com.antigravity.remote.model.ChatMessage
import com.antigravity.remote.model.ChatRole
import com.antigravity.remote.model.ConversationDetectedModel
import com.antigravity.remote.model.PendingComposerAttachment
import com.antigravity.remote.model.RemoteConversation
import com.antigravity.remote.state.AppState
import com.antigravity.remote.ui.components.DesktopTimeSeparatorRow
import com.antigravity.remote.ui.components.DesktopTurnView
import com.antigravity.remote.ui.components.LivePulseDot
import com.antigravity.remote.ui.components.MorphingComposerBar
import com.antigravity.remote.ui.components.dismissKeyboardOnScrollOrBlankTap
import com.antigravity.remote.ui.markdown.FilePreviewTarget
import com.antigravity.remote.ui.markdown.MarkdownRenderView
import com.antigravity.remote.ui.theme.AmbientCanvasBackground
import com.antigravity.remote.ui.theme.AntigravityAppIconBadge
import com.antigravity.remote.ui.theme.AntigravityColors
import com.antigravity.remote.ui.theme.ExpressiveMotion
import com.antigravity.remote.ui.theme.LocalSurfaceTokens
import com.antigravity.remote.ui.theme.SemanticAmber
import com.antigravity.remote.ui.theme.SemanticBlue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

// An inline tool can become a tall question without changing any list or segment counts.
@Composable
internal fun FollowWaitingQuestion(messages: List<ChatMessage>, listState: LazyListState) {
    val pending = messages.lastOrNull { it.role == ChatRole.ASSISTANT }
        ?.toolCalls?.lastOrNull { it.askQuestion?.status == "waiting" }
    LaunchedEffect(pending?.id, pending?.askQuestion) {
        if (pending == null) return@LaunchedEffect
        androidx.compose.runtime.withFrameNanos { }
        val anchor = listState.layoutInfo.totalItemsCount - 1
        if (anchor >= 0) listState.scrollToItem(anchor)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NativeChatScreen(
    appState: AppState,
    initialConversationId: String?,
    onBack: () -> Unit,
    onOpenProject: ((String) -> Unit)? = null,
    onNewConversation: ((String?) -> Unit)? = null,
    isForeground: Boolean = true,
    initialProjectId: String? = null,
    onConversationCreated: ((String) -> Unit)? = null
) {
    val tokens = LocalSurfaceTokens.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    // 新建对话与正式会话共用一个容器：首条消息发出后只切换会话 ID，不重启页面、不重挂输入框。
    var activeConversationId by remember(initialConversationId) { mutableStateOf(initialConversationId) }
    val isNewChat = activeConversationId == null
    // 空态下的只读查询占位，绝不以空串身份写入任何会话状态。
    val conversationId = activeConversationId.orEmpty()
    var newChatProjectId by remember {
        mutableStateOf(
            initialProjectId?.takeIf { it.isNotBlank() && it != RemoteConversation.GLOBAL_PROJECT_ID }
                ?: appState.preferences.defaultNewChatProjectId
        )
    }
    var showProjectPicker by remember { mutableStateOf(false) }
    var showCreateProjectSheet by remember { mutableStateOf(false) }
    var isCreatingConversation by remember { mutableStateOf(false) }

    val liveConversation = appState.conversations.firstOrNull { it.id == conversationId }
        ?: RemoteConversation(id = conversationId)
    var selectDsh by remember(initialConversationId) { mutableStateOf(false) }
    val isDsh = if (isNewChat) selectDsh else liveConversation.isDshEngine
    var resumeCommand by remember(conversationId) { mutableStateOf<String?>(null) }
    val projectId = if (isNewChat) {
        newChatProjectId ?: RemoteConversation.GLOBAL_PROJECT_ID
    } else {
        liveConversation.projectIdOrGlobal
    }
    val projectObj = appState.project(projectId)
    val projectName = if (isNewChat) appState.projectDisplayName(newChatProjectId)
        else appState.projectDisplayName(liveConversation)

    val messages = appState.messages(conversationId)
    val visibleMessages = remember(messages) {
        messages.filterNot { it.role == ChatRole.ASSISTANT && !it.hasVisibleAssistantContent }
    }
    val isStreaming = appState.isStreaming(conversationId)
    val isConversationBusy = isStreaming || isCreatingConversation || liveConversation.runState.isActive
    val isLoadingHistory = appState.isLoadingHistory(conversationId)
    val historyError = appState.historyError(conversationId)
    val detectedModel = appState.detectedModel(conversationId)
    // 固定媒体加载闭包引用，杜绝流式每次重组重建 lambda 引发图片闪重下
    val stableLoadMediaData: suspend (String) -> ByteArray? = remember(appState) {
        { uri -> appState.fetchMediaData(uri) }
    }
    // 全会话单蓝点仲裁：仅最后一条活跃助手气泡拥有运行态流光权限
    val activeStreamingMessageId = remember(visibleMessages, isConversationBusy) {
        if (!isConversationBusy) null
        else visibleMessages.lastOrNull { m ->
            m.role == ChatRole.ASSISTANT && (m.isStreaming || m.isThinkingActive || m.isWorkingPlaceholder)
        }?.id ?: visibleMessages.lastOrNull { it.role == ChatRole.ASSISTANT }?.id
    }

    var draft by remember(initialConversationId) { mutableStateOf("") }
    var pendingAttachments by remember(initialConversationId) { mutableStateOf<List<PendingComposerAttachment>>(emptyList()) }
    var selectedModel by remember(initialConversationId) { mutableStateOf(appState.preferences.defaultModel) }
    var selectedPlanner by remember(initialConversationId) { mutableStateOf(appState.preferences.defaultOrchestratorPlanner) }
    var selectedEffort by remember(initialConversationId) {
        mutableStateOf(
            appState.preferences.defaultModel.clampedEffort(
                appState.preferences.defaultEffort,
                appState.preferences.defaultOrchestratorPlanner
            )
        )
    }
    var hasUserOverriddenModel by remember(initialConversationId) { mutableStateOf(false) }

    // 5 大原生预览与交互弹窗 + 项目联动弹窗
    var selectedArtifact by remember { mutableStateOf<ArtifactItem?>(null) }
    var selectedFilePreview by remember { mutableStateOf<FilePreviewTarget?>(null) }
    var selectedDiffReview by remember { mutableStateOf<DiffReviewRequest?>(null) }
    var selectedMediaLightbox by remember { mutableStateOf<MediaLightboxTarget?>(null) }
    var selectedSubagentPreview by remember { mutableStateOf<SubagentPreviewTarget?>(null) }
    var showProjectFileBrowser by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameDraft by remember { mutableStateOf("") }
    var showMoreMenu by remember { mutableStateOf(false) }

    var shouldAutoFollowBottom by remember { mutableStateOf(true) }
    var pendingScrollNonce by remember { mutableIntStateOf(0) }
    var hasCompletedInitialLoad by remember(initialConversationId) { mutableStateOf(false) }

    // 精确基于可视末项底部像素偏移判定是否在底部，避免阅读超长单条回复上半部分时被反拽回底部
    val isNearBottom by remember {
        derivedStateOf {
            val layout = listState.layoutInfo
            val total = layout.totalItemsCount
            if (total == 0) return@derivedStateOf true
            val lastVisible = layout.visibleItemsInfo.lastOrNull() ?: return@derivedStateOf true
            if (lastVisible.index < total - 2) return@derivedStateOf false
            val itemBottom = lastVisible.offset + lastVisible.size
            val viewportBottom = layout.viewportEndOffset
            (itemBottom - viewportBottom) <= 140
        }
    }

    LaunchedEffect(listState.isScrollInProgress, isNearBottom) {
        if (listState.isScrollInProgress && !isNearBottom) {
            shouldAutoFollowBottom = false
        } else if (!listState.isScrollInProgress && isNearBottom) {
            shouldAutoFollowBottom = true
        }
    }

    fun applyDetected(det: ConversationDetectedModel) {
        selectedModel = det.model
        selectedPlanner = det.orchestratorPlanner
        selectedEffort = det.model.clampedEffort(det.effort, det.orchestratorPlanner)
    }

    if (isForeground && !isNewChat) DisposableEffect(conversationId) {
        appState.activeConversationId = conversationId
        appState.viewingConversationId = conversationId
        onDispose {
            if (appState.viewingConversationId == conversationId) {
                appState.viewingConversationId = null
            }
        }
    }

    LaunchedEffect(activeConversationId, isForeground) {
        val target = activeConversationId ?: return@LaunchedEffect
        if (!isForeground) return@LaunchedEffect
        hasUserOverriddenModel = false
        detectedModel?.let { applyDetected(it) }
        appState.markConversationViewed(target)
        val histJob = async { appState.loadConversationHistory(target) }
        val telJob = async { appState.loadConversationTelemetry(target) }
        histJob.await()
        telJob.await()
        appState.markConversationViewed(target)
        hasCompletedInitialLoad = true
    }

    LaunchedEffect(Unit) {
        if (isNewChat && appState.projects.isEmpty()) {
            appState.refreshProjects(includeSidecars = false, force = false)
        }
    }

    LaunchedEffect(visibleMessages.size, liveConversation.updatedEpochMs) {
        if (isForeground && hasCompletedInitialLoad && appState.isSceneActive && liveConversation.hasUnread) {
            appState.markConversationViewed(conversationId)
        }
    }

    LaunchedEffect(detectedModel) {
        if (!hasUserOverriddenModel && detectedModel != null) {
            applyDetected(detectedModel)
        }
    }

    FollowWaitingQuestion(visibleMessages, listState)
    val lastMsg = visibleMessages.lastOrNull()
    LaunchedEffect(
        visibleMessages.size,
        lastMsg?.id,
        lastMsg?.content?.length,
        lastMsg?.thinking?.length,
        lastMsg?.toolCalls?.size,
        lastMsg?.timelineSegments?.size,
        lastMsg?.planSteps?.size,
        lastMsg?.artifacts?.size,
        isConversationBusy,
        hasCompletedInitialLoad
    ) {
        val totalItems = listState.layoutInfo.totalItemsCount
        if (visibleMessages.isNotEmpty() && shouldAutoFollowBottom && !listState.isScrollInProgress && totalItems > 0) {
            listState.scrollToItem(totalItems - 1)
        }
    }

    LaunchedEffect(pendingScrollNonce) {
        if (pendingScrollNonce > 0) {
            shouldAutoFollowBottom = true
            val totalItems = listState.layoutInfo.totalItemsCount
            if (totalItems > 0) {
                listState.animateScrollToItem(totalItems - 1)
            }
        }
    }

    fun sendCurrentDraft() {
        val trimmed = draft.trim()
        val files = pendingAttachments
        if ((trimmed.isEmpty() && files.isEmpty()) || isCreatingConversation) return
        draft = ""
        pendingAttachments = emptyList()
        shouldAutoFollowBottom = true
        pendingScrollNonce += 1
        val existingId = activeConversationId
        if (existingId != null) {
            appState.sendNativeMessage(
                text = trimmed,
                conversationId = existingId,
                model = selectedModel,
                effort = selectedEffort,
                orchestratorPlanner = selectedPlanner,
                attachments = files
            )
            return
        }
        // 新建对话：原地创建会话并绑定 ID，输入框与页面容器全程不重建。
        isCreatingConversation = true
        scope.launch {
            val created = appState.createConversation(
                title = null,
                projectId = newChatProjectId,
                model = selectedModel,
                effort = selectedModel.clampedEffort(selectedEffort, selectedPlanner),
                orchestratorPlanner = selectedPlanner,
                initialPrompt = trimmed,
                initialAttachments = files,
                engine = if (selectDsh) "dsh" else null
            )
            isCreatingConversation = false
            if (created != null) {
                activeConversationId = created.id
                onConversationCreated?.invoke(created.id)
            } else {
                if (draft.isEmpty()) draft = trimmed
                if (pendingAttachments.isEmpty()) pendingAttachments = files
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                windowInsets = TopAppBarDefaults.windowInsets,
                title = {
                    Column(
                        modifier = Modifier.heightIn(min = 48.dp).clickable(enabled = isNewChat || onOpenProject != null) {
                            if (isNewChat) showProjectPicker = true else onOpenProject?.invoke(projectId)
                        }
                    ) {
                        Text(
                            text = if (isNewChat) "新对话" else liveConversation.displayTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = tokens.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            when {
                                liveConversation.needsDecision -> {
                                    LivePulseDot(color = SemanticBlue, size = 5.dp)
                                    Text(
                                        text = liveConversation.attentionLabel ?: "等待你的决策",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = tokens.infoText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                liveConversation.isStandby -> {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(SemanticAmber)
                                    )
                                    Text(
                                        text = liveConversation.attentionLabel ?: "后台待命中",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = SemanticAmber,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                else -> {
                                    Icon(
                                        imageVector = if (projectId == RemoteConversation.GLOBAL_PROJECT_ID) Icons.Rounded.Public else Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = if (projectId == RemoteConversation.GLOBAL_PROJECT_ID) tokens.tertiaryText else tokens.accentText,
                                        modifier = Modifier.size(11.5.dp)
                                    )
                                    Text(
                                        text = projectName,
                                        fontSize = 11.5.sp,
                                        color = tokens.secondaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回",
                            tint = tokens.primaryText
                        )
                    }
                },
                actions = {
                    if (!isNewChat && isDsh) {
                        val sessionId = liveConversation.dshSessionId
                        TextButton(
                            enabled = !sessionId.isNullOrBlank(),
                            onClick = { resumeCommand = "dsh tui --resume $sessionId" }
                        ) { Text("DSH") }
                    }
                    if (!isNewChat && onNewConversation != null) {
                        IconButton(onClick = { onNewConversation(null) }) {
                            Icon(Icons.Rounded.AddComment, contentDescription = "新建对话")
                        }
                    }
                    if (!isNewChat) Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "更多选项",
                                tint = tokens.primaryText
                            )
                        }
                        ExpressiveMenu(
                            expanded = showMoreMenu,
                            onDismissRequest = { showMoreMenu = false }
                        ) {
                            ExpressiveMenuItem(
                                text = { Text("重命名会话") },
                                leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    renameDraft = liveConversation.displayTitle
                                    showRenameDialog = true
                                }
                            )
                            if (onOpenProject != null) {
                                ExpressiveMenuItem(
                                    text = { Text("查看所属项目") },
                                    leadingIcon = { Icon(Icons.Rounded.Folder, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        onOpenProject(projectId)
                                    }
                                )
                            }
                            if (onNewConversation != null) {
                                ExpressiveMenuItem(
                                    text = { Text("在此项目新建对话") },
                                    leadingIcon = { Icon(Icons.Rounded.AddComment, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        onNewConversation(projectId)
                                    }
                                )
                            }
                            if (projectObj?.hasValidFolder == true) {
                                ExpressiveMenuItem(
                                    text = { Text("浏览项目文件") },
                                    leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
                                    onClick = {
                                        showMoreMenu = false
                                        showProjectFileBrowser = true
                                    }
                                )
                            }
                            ExpressiveMenuDivider()
                            ExpressiveMenuItem(
                                text = { Text(if (liveConversation.isPinned) "取消置顶" else "置顶会话") },
                                leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    scope.launch {
                                        appState.updateConversationAnnotations(
                                            conversationId,
                                            pinned = !liveConversation.isPinned
                                        )
                                    }
                                }
                            )
                            ExpressiveMenuItem(
                                text = { Text(if (liveConversation.isStarred) "取消星标" else "星标会话") },
                                leadingIcon = { Icon(Icons.Rounded.Star, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    scope.launch {
                                        appState.updateConversationAnnotations(
                                            conversationId,
                                            starred = !liveConversation.isStarred
                                        )
                                    }
                                }
                            )
                            ExpressiveMenuDivider()
                            ExpressiveMenuItem(
                                text = { Text("刷新对话记录") },
                                leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                                onClick = {
                                    showMoreMenu = false
                                    scope.launch {
                                        val h = async { appState.loadConversationHistory(conversationId, force = true) }
                                        val t = async { appState.loadConversationTelemetry(conversationId) }
                                        h.await()
                                        t.await()
                                    }
                                }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            AmbientCanvasBackground()

            // 使用 WindowInsets.ime.union(WindowInsets.navigationBars) 彻底修复键盘弹起双倍留白缝隙！
            var composerCardHeight by remember { mutableStateOf(124.dp) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding())
                    .consumeWindowInsets(PaddingValues(top = innerPadding.calculateTopPadding()))
                    .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = composerCardHeight)
                        .dismissKeyboardOnScrollOrBlankTap()
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (visibleMessages.isEmpty()) {
                            item(key = "chat-empty-or-loading") {
                                if (isLoadingHistory && !hasCompletedInitialLoad) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 72.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        LivePulseDot(color = MaterialTheme.colorScheme.primary, size = 8.dp)
                                        Text(
                                            text = "正在同步对话记录…",
                                            fontSize = 13.5.sp,
                                            color = tokens.secondaryText
                                        )
                                    }
                                } else if (historyError != null && !isLoadingHistory) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 64.dp, bottom = 24.dp, start = 20.dp, end = 20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = AntigravityColors.DangerRed,
                                            modifier = Modifier.size(36.dp)
                                        )
                                        Text(
                                            text = "无法加载对话记录",
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = tokens.primaryText
                                        )
                                        Text(
                                            text = historyError,
                                            fontSize = 13.sp,
                                            color = tokens.secondaryText,
                                            textAlign = TextAlign.Center
                                        )
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    val h = async { appState.loadConversationHistory(conversationId, force = true) }
                                                    val t = async { appState.loadConversationTelemetry(conversationId) }
                                                    h.await()
                                                    t.await()
                                                }
                                            },
                                            shape = CircleShape,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = tokens.primaryActionBg,
                                                contentColor = tokens.primaryActionContent
                                            )
                                        ) {
                                            Text("重试加载", fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 48.dp, bottom = 24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        if (isNewChat) {
                                            SingleChoiceSegmentedButtonRow {
                                                listOf("Antigravity", "DSH").forEachIndexed { index, label ->
                                                    SegmentedButton(
                                                        selected = selectDsh == (index == 1),
                                                        onClick = { selectDsh = index == 1 },
                                                        enabled = !isCreatingConversation && pendingAttachments.isEmpty(),
                                                        shape = SegmentedButtonDefaults.itemShape(index, 2)
                                                    ) { Text(label) }
                                                }
                                            }
                                        }
                                        if (!isDsh) AntigravityAppIconBadge(size = 46.dp)
                                        else Text("DSH CLI · 完全访问，无需审批", style = MaterialTheme.typography.labelMedium)
                                        Text(
                                            text = if (isNewChat) "新对话" else liveConversation.displayTitle,
                                            fontSize = 19.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = tokens.primaryText,
                                            textAlign = TextAlign.Center
                                        )
                                        Row(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(tokens.subtleFill)
                                                .heightIn(min = 48.dp).clickable(enabled = isNewChat || onOpenProject != null) {
                                                    if (isNewChat) showProjectPicker = true else onOpenProject?.invoke(projectId)
                                                }
                                                .padding(horizontal = 12.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (projectId == RemoteConversation.GLOBAL_PROJECT_ID) Icons.Rounded.Public else Icons.Rounded.Folder,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = projectName,
                                                fontSize = 12.sp,
                                                color = tokens.secondaryText
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            itemsIndexed(visibleMessages, key = { _, m -> m.id }) { idx, msg ->
                                val prevMsg = visibleMessages.getOrNull(idx - 1)
                                // 绝不拆分紧邻的 user -> assistant 问答对，仅在新回合或长间隔处显示时间分割线
                                val showSep = remember(idx, msg.role, msg.createdAt, prevMsg?.role, prevMsg?.createdAt) {
                                    if (msg.createdAt <= 1_000_000L) false
                                    else if (idx == 0) true
                                    else if (prevMsg != null && prevMsg.role == ChatRole.USER && msg.role == ChatRole.ASSISTANT) false
                                    else {
                                        val prevTs = prevMsg?.createdAt ?: 0L
                                        prevTs > 1_000_000L && (msg.createdAt - prevTs) >= 600_000L
                                    }
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    if (showSep) {
                                        DesktopTimeSeparatorRow(epochMs = msg.createdAt)
                                    }
                                    DesktopTurnView(
                                        alwaysExpandThinking = appState.preferences.alwaysExpandThinking,
                                        message = msg,
                                        conversationId = conversationId,
                                        isConversationRunning = isConversationBusy && msg.id == activeStreamingMessageId,
                                        showCodeLineNumbers = appState.preferences.showCodeLineNumbers,
                                        loadMediaData = stableLoadMediaData,
                                        onQuestion = { tool, answers, cancel ->
                                            appState.submitQuestionAnswers(conversationId, tool, answers, cancel)
                                        },
                                        onDecideApproval = { approvalId, dec ->
                                            appState.resolveApproval(conversationId, msg.id, approvalId, dec)
                                        },
                                        onOpenArtifact = { selectedArtifact = it },
                                        onOpenFile = { selectedFilePreview = it },
                                        onOpenTurnDiff = { summary, uri ->
                                            selectedDiffReview = DiffReviewRequest.Turn(conversationId, summary, uri)
                                        },
                                        onOpenStepDiff = { tool ->
                                            tool.stepIndex?.let { sIdx ->
                                                selectedDiffReview = DiffReviewRequest.Step(
                                                    conversationId = conversationId,
                                                    stepIndex = sIdx,
                                                    fileUri = tool.fileUri,
                                                    fileName = tool.summary
                                                )
                                            }
                                        },
                                        onOpenMedia = { uri, title ->
                                            selectedMediaLightbox = MediaLightboxTarget(uri = uri, title = title)
                                        },
                                        onOpenSubagent = { subId, title ->
                                            selectedSubagentPreview = SubagentPreviewTarget(subId, title)
                                        },
                                        onRetryUserMessage = {
                                            appState.retryFailedMessage(conversationId, msg.id)
                                        }
                                    )
                                }
                            }
                        }

                        // 远端运行中且尾部尚无活跃助手气泡时展示轻量 Working 呼吸点
                        val tailIsActiveAssistant = visibleMessages.lastOrNull()?.let {
                            it.role == ChatRole.ASSISTANT && (it.isStreaming || it.isThinkingActive || it.isWorkingPlaceholder)
                        } == true
                        if (isConversationBusy && !tailIsActiveAssistant) {
                            item(key = "remote-working-indicator") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(vertical = 4.dp)
                                ) {
                                    LivePulseDot(color = MaterialTheme.colorScheme.primary, size = 6.5.dp)
                                    Text(
                                        text = "正在处理中…",
                                        fontSize = 13.5.sp,
                                        color = tokens.secondaryText
                                    )
                                }
                            }
                        }

                        item(key = "chat-bottom-anchor") {
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }

                    // 回到底部圆形浮钮
                    androidx.compose.animation.AnimatedVisibility(
                        visible = visibleMessages.isNotEmpty() && !isNearBottom,
                        enter = scaleIn(animationSpec = ExpressiveMotion.fastSpatial(), initialScale = 0.8f) + fadeIn(ExpressiveMotion.effects()),
                        exit = scaleOut(animationSpec = ExpressiveMotion.spatial(), targetScale = 0.8f) + fadeOut(ExpressiveMotion.effects()),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .shadow(6.dp, CircleShape)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer)
                                .clickable { pendingScrollNonce += 1 },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDownward,
                                contentDescription = "回到底部",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                MorphingComposerBar(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    onComposerCardHeightChanged = { composerCardHeight = it },
                    text = draft,
                    onTextChange = { draft = it },
                    selectedModel = selectedModel,
                    onSelectModel = { m ->
                        hasUserOverriddenModel = true
                        selectedModel = m
                        selectedEffort = m.clampedEffort(selectedEffort, selectedPlanner)
                    },
                    selectedEffort = selectedEffort,
                    onSelectEffort = { e ->
                        hasUserOverriddenModel = true
                        selectedEffort = e
                    },
                    selectedOrchestratorPlanner = selectedPlanner,
                    onSelectOrchestratorPlanner = { p ->
                        hasUserOverriddenModel = true
                        selectedPlanner = p
                        selectedEffort = p.clampedEffort(selectedEffort)
                    },
                    placeholder = "输入信息",
                    isStreaming = isConversationBusy,
                    isDshEngine = isDsh,
                    allowQueueWhileStreaming = !isDsh,
                    showContextButton = !isNewChat && !isDsh,
                    autoFocus = isNewChat,
                    availablePlanners = appState.availableOrchestratorPlanners,
                    telemetry = appState.telemetry(conversationId),
                    fallbackStudioOverview = appState.studioOverview,
                    attachments = pendingAttachments,
                    onAttachmentsChange = if (isDsh) null else { files -> pendingAttachments = files },
                    onInsertCompact = {
                        val trimmedStart = draft.trimStart()
                        draft = when {
                            trimmedStart.isEmpty() -> "/compact "
                            trimmedStart.startsWith("/compact") -> draft
                            else -> "/compact $trimmedStart"
                        }
                    },
                    onOpenContextSheet = {
                        scope.launch { appState.loadConversationTelemetry(conversationId) }
                    },
                    onSend = { sendCurrentDraft() },
                    onStop = { if (!isNewChat) appState.cancelNativeStream(conversationId) }
                )
            }
        }
    }

    // 1. 产物文档弹窗（支持 fileUri 懒加载全文 + weight(1f) 滚动约束）
    selectedArtifact?.let { artifact ->
        ArtifactViewerSheet(
            artifact = artifact,
            appState = appState,
            onOpenFile = { target ->
                selectedArtifact = null
                selectedFilePreview = target
            },
            onOpenImage = { uri ->
                selectedArtifact = null
                selectedMediaLightbox = MediaLightboxTarget(uri = uri)
            },
            onDismiss = { selectedArtifact = null }
        )
    }

    // 2. 代码与 Markdown 预览弹窗
    selectedFilePreview?.let { target ->
        FilePreviewSheet(
            target = target,
            appState = appState,
            onOpenNestedFile = { nested -> selectedFilePreview = nested },
            onOpenImage = { uri ->
                selectedFilePreview = null
                selectedMediaLightbox = MediaLightboxTarget(uri = uri)
            },
            onDismiss = { selectedFilePreview = null }
        )
    }

    // 3. Diff 审查弹窗
    selectedDiffReview?.let { req ->
        DiffReviewSheet(
            request = req,
            appState = appState,
            onOpenFullFile = { target ->
                selectedDiffReview = null
                selectedFilePreview = target
            },
            onDismiss = { selectedDiffReview = null }
        )
    }

    // 4. 全屏缩放图片灯箱
    selectedMediaLightbox?.let { target ->
        MediaLightboxSheet(
            target = target,
            appState = appState,
            onDismiss = { selectedMediaLightbox = null }
        )
    }

    // 5. 子代理快照弹窗
    selectedSubagentPreview?.let { target ->
        SubagentSessionSheet(
            target = target,
            appState = appState,
            onOpenFile = { fileTarget ->
                selectedSubagentPreview = null
                selectedFilePreview = fileTarget
            },
            onOpenArtifact = { art ->
                selectedSubagentPreview = null
                selectedArtifact = art
            },
            onOpenDiff = { diffReq ->
                selectedSubagentPreview = null
                selectedDiffReview = diffReq
            },
            onOpenMedia = { mediaTarget ->
                selectedSubagentPreview = null
                selectedMediaLightbox = mediaTarget
            },
            onDismiss = { selectedSubagentPreview = null }
        )
    }

    // 项目文件树浏览器
    if (showProjectFileBrowser && projectObj?.primaryPath != null) {
        ProjectFileBrowserSheet(
            appState = appState,
            projectTitle = projectObj.name,
            rootPath = projectObj.primaryPath,
            onOpenFile = { target ->
                showProjectFileBrowser = false
                selectedFilePreview = target
            },
            onDismiss = { showProjectFileBrowser = false }
        )
    }

    resumeCommand?.let { command ->
        val clipboard = LocalClipboard.current.nativeClipboard
        AlertDialog(
            onDismissRequest = { resumeCommand = null },
            title = { Text("在电脑端继续") },
            text = { Text(command) },
            confirmButton = {
                TextButton(onClick = {
                    clipboard.setPrimaryClip(ClipData.newPlainText("DSH", command))
                    resumeCommand = null
                }) { Text("复制命令") }
            },
            dismissButton = { TextButton(onClick = { resumeCommand = null }) { Text("关闭") } }
        )
    }

    // 重命名弹窗
    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("重命名会话") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    label = { Text("会话标题") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = renameDraft.trim().isNotEmpty(),
                    onClick = {
                        val nextTitle = renameDraft.trim()
                        if (nextTitle.isNotEmpty()) {
                            showRenameDialog = false
                            scope.launch {
                                appState.updateConversationAnnotations(conversationId, title = nextTitle)
                            }
                        }
                    }
                ) {
                    Text("保存", color = tokens.accentColor)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("取消") }
            }
        )
    }

    // 新建对话的目标项目选择与就地新建项目
    if (isNewChat && showProjectPicker) {
        QuickProjectPickerSheet(
            appState = appState,
            selectedProjectId = newChatProjectId,
            onSelectProject = { pid ->
                newChatProjectId = pid
                appState.updatePreferences { it.withDefaultNewChatProject(pid) }
                showProjectPicker = false
            },
            onCreateProject = {
                showProjectPicker = false
                showCreateProjectSheet = true
            },
            onDismiss = { showProjectPicker = false }
        )
    }

    if (isNewChat && showCreateProjectSheet) {
        ProjectEditorSheet(
            appState = appState,
            existingProject = null,
            onDismiss = { showCreateProjectSheet = false },
            onSaved = { created ->
                newChatProjectId = created.id
                appState.updatePreferences { it.withDefaultNewChatProject(created.id) }
                showCreateProjectSheet = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArtifactViewerSheet(
    artifact: ArtifactItem,
    appState: AppState,
    onOpenFile: (FilePreviewTarget) -> Unit,
    onOpenImage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalSurfaceTokens.current
    val clipboard = LocalClipboard.current.nativeClipboard
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var loadedContent by remember(artifact.id) { mutableStateOf(artifact.content) }
    var loading by remember(artifact.id) {
        mutableStateOf(artifact.content.isBlank() && !artifact.fileUri.isNullOrBlank())
    }

    LaunchedEffect(artifact.id, artifact.fileUri) {
        if (loadedContent.isBlank() && !artifact.fileUri.isNullOrBlank()) {
            loading = true
            try {
                val res = appState.fetchFilePreview(artifact.fileUri)
                loadedContent = res.content
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            } finally {
                loading = false
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = tokens.cardSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = artifact.title.ifBlank { "产物文档" },
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = tokens.primaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (loadedContent.isNotBlank()) {
                    IconButton(
                        onClick = {
                            clipboard.setPrimaryClip(ClipData.newPlainText(null, loadedContent))
                            appState.showBanner("已复制产物内容")
                        }
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "复制")
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭")
                }
            }
            HorizontalDivider(color = tokens.cardBorder)

            when {
                loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }

                loadedContent.isBlank() -> {
                    Text(
                        text = artifact.summary?.takeIf { it.isNotBlank() } ?: "暂无文档正文内容",
                        fontSize = 14.sp,
                        color = tokens.secondaryText,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 12.dp)
                    ) {
                        MarkdownRenderView(
                            text = loadedContent,
                            showCodeLineNumbers = appState.preferences.showCodeLineNumbers,
                            onOpenFile = onOpenFile,
                            onOpenImage = onOpenImage,
                            loadMediaData = { uri -> appState.fetchMediaData(uri) }
                        )
                    }
                }
            }
        }
    }
}
