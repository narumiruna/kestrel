package dev.narumi.kestrel.feature.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.location.MovementEngine
import dev.narumi.kestrel.core.location.RuntimeState

private class MapSubject(
    runtime: RuntimeState,
    draft: MapDraft,
    draftName: String?,
    activeName: String?,
) {
    val render = reconcileMapRender(runtime, draft.waypoints, draft.speedKmh, draft.routeMode)
    val preview = draft.waypoints.isNotEmpty()
    val replacing = runtime != RuntimeState.Idle && preview
    val empty = runtime == RuntimeState.Idle && !preview
    val state = if (preview) RunState.Idle else render.runState
    val name = if (preview) draftName else activeName
    val speedKmh = if (preview) draft.speedKmh else render.speedKmh
    val points =
        when {
            preview -> draft.waypoints
            runtime is RuntimeState.Single -> listOf(runtime.point)
            else -> render.waypoints
        }
    val previewSettings = shouldShowRouteSettings(render.runState, draft.waypoints.size, replacing)

    fun showInlinePlay(ready: Boolean) = previewSettings && !replacing && ready

    fun showDraftActions(sidePanel: Boolean) = preview && !replacing && !sidePanel
}

@Suppress("LongParameterList")
@Composable
internal fun MapSheet(
    runtime: RuntimeState,
    draft: MapDraft,
    ready: Boolean,
    operationPending: Boolean,
    feedbackMessage: String?,
    feedbackIsError: Boolean,
    onSpeedChange: (Double) -> Unit,
    onModeChange: (MovementEngine.Mode) -> Unit,
    onPrimary: () -> Unit,
    onStop: () -> Unit,
    onUndoLast: () -> Unit,
    onClear: () -> Unit,
    onSavePreview: () -> Unit,
    onGenerate: () -> Unit,
    onReplace: () -> Unit,
    onCancelPreview: () -> Unit,
    onPlayingSpeedChange: (Double) -> Unit = {},
    onPlayingModeChange: (MovementEngine.Mode) -> Unit = {},
    draftName: String? = null,
    activeName: String? = null,
    sidePanel: Boolean = false,
    folded: Boolean = false,
) {
    val target = MapSubject(runtime, draft, draftName, activeName)
    val render = target.render
    val points = target.points
    val compact = folded && !target.empty && !target.replacing
    val inlinePlay = target.showInlinePlay(ready)
    val enabled = !operationPending
    val title = target.name ?: stringResource(if (points.size == 1) R.string.map_parity_point else R.string.map_parity_custom_route)
    val actions: @Composable (Modifier) -> Unit = { modifier ->
        MapPlaybackControls(render.runState, points.size, ready, operationPending, onPrimary, onStop, modifier, compact)
    }
    val liveSettings: @Composable () -> Unit = {
        if (runtime is RuntimeState.Route && !target.previewSettings) {
            key(runtime.playbackId) {
                LiveRouteSettingsCard(render.speedKmh, render.routeMode, enabled, onPlayingSpeedChange, onPlayingModeChange, feedbackMessage.takeIf { feedbackIsError })
            }
        }
    }
    val subject: @Composable () -> Unit = {
        val showDraftActions = target.showDraftActions(sidePanel)
        MapTaskHeader(
            state = target.state,
            title = title,
            points = points,
            speedKmh = target.speedKmh,
            playbackId = (runtime as? RuntimeState.Route)?.playbackId?.takeUnless { target.preview },
            inlinePreview = inlinePlay,
            enabled = enabled,
            onSave = onSavePreview.takeIf { showDraftActions && draftName == null },
            onClear = onClear.takeIf { showDraftActions },
        )
        if (target.previewSettings) {
            key(draft.waypoints) {
                if (inlinePlay) {
                    RoutePreviewControls(draft, enabled, onSpeedChange, onModeChange, onPrimary)
                } else {
                    RouteSettingsSummary(draft.speedKmh, draft.routeMode, false, enabled, onSpeedChange, onModeChange)
                }
            }
        } else if (!target.replacing) {
            liveSettings()
        }
    }
    MapPanel(target.empty, compact, sidePanel, target.replacing, inlinePlay, feedbackMessage, feedbackIsError) {
        when {
            target.empty -> {
                MapPanelTitle(stringResource(R.string.map_parity_pick_title))
                MapHintPill(Modifier.padding(top = 8.dp, bottom = 14.dp))
                actions(Modifier.fillMaxWidth())
            }

            compact -> {
                CompactMapPanel(title, mapStatusLabel(target.state, points.size > 1), actions)
            }

            target.replacing -> {
                ReplacementPreviewCard(
                    currentSummary = activeName ?: currentMockSummary(LocalContext.current, runtime),
                    currentStatus = "${mapStatusLabel(render.runState, runtime is RuntimeState.Route)} · ${stringResource(R.string.map_current)}",
                    replaceLabel = stringResource(R.string.map_parity_compare),
                    applying = operationPending,
                    onReplace = onReplace,
                    onUndoLast = onUndoLast.takeIf { sidePanel },
                    onCancelPreview = onCancelPreview,
                    ready = ready,
                    currentActions = { ActiveMockActions(render.runState, enabled, onPrimary, onStop) },
                    currentSettings = liveSettings,
                    previewContent = subject,
                )
            }

            else -> {
                subject()
                if (!inlinePlay) actions(Modifier.fillMaxWidth().padding(top = 12.dp))
                if (target.preview && sidePanel) {
                    DraftPreviewActionsCard(points.size, enabled, onUndoLast, onClear, onSavePreview, onGenerate)
                }
            }
        }
    }
}

@Composable
private fun MapPanel(
    empty: Boolean,
    compact: Boolean,
    sidePanel: Boolean,
    replacing: Boolean,
    inlinePlay: Boolean,
    feedbackMessage: String?,
    feedbackIsError: Boolean,
    content: @Composable () -> Unit,
) {
    val scroll = key(empty, compact, replacing, feedbackIsError) { rememberScrollState() }
    val inset =
        when {
            compact -> 18.dp
            inlinePlay && LocalWindowInfo.current.containerSize.width < with(LocalDensity.current) { 356.dp.roundToPx() } -> 12.dp
            else -> 20.dp
        }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = if (sidePanel) RectangleShape else RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        shadowElevation = if (sidePanel) 0.dp else 6.dp,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(scroll)
                    .padding(horizontal = inset)
                    .padding(bottom = if (compact) 13.dp else 18.dp),
        ) {
            if (empty || compact || sidePanel) {
                Box(Modifier.heightIn(min = if (compact) 13.dp else 23.dp))
            } else {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 10.dp, bottom = 14.dp)
                        .size(width = 38.dp, height = 4.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(2.dp)),
                )
            }
            if (feedbackIsError && feedbackMessage != null) MapFeedbackCard(feedbackMessage, isError = true)
            content()
            if (!feedbackIsError && feedbackMessage != null) MapFeedbackCard(feedbackMessage, isError = false)
        }
    }
}

@Composable
private fun CompactMapPanel(
    title: String,
    status: String,
    actions: @Composable (Modifier) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(modifier = Modifier.weight(1f)) {
            Text(status, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(title, style = MaterialTheme.typography.titleSmall, fontSize = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        actions(Modifier.widthIn(max = 176.dp))
    }
}
