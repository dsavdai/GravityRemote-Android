package com.antigravity.remote.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.antigravity.remote.model.AntigravityModel
import com.antigravity.remote.model.OrchestratorPlannerModel
import com.antigravity.remote.model.ThinkingEffortLevel

private enum class MenuPage { EFFORT, MODELS, OTHER }

private class AbovePill(val gap: Int, val top: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val x = anchorBounds.center.x - popupContentSize.width / 2
        return IntOffset(
            x.coerceIn(gap, (windowSize.width - popupContentSize.width - gap).coerceAtLeast(gap)),
            (anchorBounds.top - gap - popupContentSize.height).coerceAtLeast(top)
        )
    }
}

@Composable
internal fun FloatingModelMenu(
    anchorTop: Int,
    selectedModel: AntigravityModel,
    selectedEffort: ThinkingEffortLevel,
    selectedOrchestratorPlanner: OrchestratorPlannerModel,
    availablePlanners: List<OrchestratorPlannerModel>,
    onSelectModel: (AntigravityModel) -> Unit,
    onSelectEffort: (ThinkingEffortLevel) -> Unit,
    onSelectOrchestratorPlanner: (OrchestratorPlannerModel) -> Unit,
    onDismiss: () -> Unit
) {
    val density = LocalDensity.current
    val gap = with(density) { 8.dp.roundToPx() }
    val top = WindowInsets.safeDrawing.getTop(density) + gap
    val maxHeight = with(density) { (anchorTop - gap - top).toDp().coerceIn(96.dp, 560.dp) }
    val current = ModelEntry(selectedModel, selectedOrchestratorPlanner.takeIf {
        selectedModel == AntigravityModel.ORCHESTRATOR
    })
    val effort = selectedModel.clampedEffort(selectedEffort, selectedOrchestratorPlanner)
    var page by remember { mutableStateOf(MenuPage.EFFORT) }

    fun choose(entry: ModelEntry) {
        onSelectModel(entry.model)
        entry.planner?.let(onSelectOrchestratorPlanner)
        onSelectEffort(entry.model.clampedEffort(selectedEffort, entry.planner ?: selectedOrchestratorPlanner))
        onDismiss()
    }

    // A non-focusable popup keeps the IME attached. Handle back in the host activity.
    BackHandler(onBack = onDismiss)
    Popup(
        popupPositionProvider = remember(gap, top) { AbovePill(gap, top) },
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false, dismissOnClickOutside = true)
    ) {
        val colors = MaterialTheme.colorScheme
        Surface(
            modifier = Modifier.width(272.dp).heightIn(max = maxHeight),
            shape = RoundedCornerShape(24.dp),
            color = colors.surfaceContainerHigh,
            border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.5f)),
            shadowElevation = 6.dp
        ) {
            AnimatedContent(targetState = page, label = "modelMenu") { target ->
                Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
                    when (target) {
                        MenuPage.EFFORT -> {
                            val levels = selectedModel.supportedEfforts(selectedOrchestratorPlanner)
                            Text(
                                "思考强度", Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant
                            )
                            if (levels.size <= 1) {
                                Text("固定强度 · ${effort.shortTitle}", Modifier.padding(18.dp))
                            } else {
                                levels.forEach { level ->
                                    MenuRow(level.shortTitle, checked = level == effort) {
                                        onSelectEffort(level)
                                        onDismiss()
                                    }
                                }
                            }
                            HorizontalDivider()
                            MenuRow("模型", current.title, Icons.Rounded.ChevronRight) { page = MenuPage.MODELS }
                        }
                        MenuPage.MODELS, MenuPage.OTHER -> {
                            val other = target == MenuPage.OTHER
                            if (other) {
                                MenuRow("其他模型", arrow = Icons.Rounded.KeyboardArrowLeft) { page = MenuPage.MODELS }
                            } else {
                                MenuRow("模型", current.title, Icons.Rounded.KeyboardArrowDown) { page = MenuPage.EFFORT }
                            }
                            HorizontalDivider()
                            val entries = if (other) {
                                AntigravityModel.claudeModels.map { ModelEntry(it) }
                            } else {
                                listOf(
                                    ModelEntry(AntigravityModel.GEMINI_4_NEON),
                                    ModelEntry(AntigravityModel.GEMINI_4_CARBON),
                                    ModelEntry(AntigravityModel.GEMINI_4_HELIUM),
                                    ModelEntry(AntigravityModel.GEMINI_4_HYDROGEN)
                                ) + availablePlanners.distinct().map { ModelEntry(AntigravityModel.ORCHESTRATOR, it) }
                            }
                            entries.forEach { entry ->
                                MenuRow(
                                    entry.title, entry.planner?.subtitle ?: entry.model.subtitle,
                                    checked = entry == current
                                ) { choose(entry) }
                            }
                            if (!other) {
                                HorizontalDivider()
                                MenuRow("其他模型", arrow = Icons.Rounded.ChevronRight) { page = MenuPage.OTHER }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuRow(
    title: String,
    subtitle: String? = null,
    arrow: ImageVector? = null,
    checked: Boolean? = null,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .semantics { if (checked != null) selected = checked }
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
            if (subtitle != null) {
                Text(
                    subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (checked == true) Icon(Icons.Rounded.Check, null, tint = colors.primary)
        if (arrow != null) Icon(arrow, null, tint = colors.onSurfaceVariant)
    }
}
