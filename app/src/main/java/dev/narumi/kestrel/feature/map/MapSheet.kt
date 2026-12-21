package dev.narumi.kestrel.feature.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.narumi.kestrel.core.location.MovementEngine
import dev.narumi.kestrel.core.location.RuntimeState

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
) {
    val context = LocalContext.current
    val render = reconcileMapRender(runtime, draft.waypoints, draft.speedKmh, draft.routeMode)
    val runState = render.runState
    val draftWaypointCount = draft.waypoints.size
    val replacing = runState != RunState.Idle && draftWaypointCount > 0
    val previewSettings = shouldShowRouteSettings(runState, draftWaypointCount, replacing)
    val scroll = key(replacing, runState == RunState.Idle, feedbackIsError) { rememberScrollState() }
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .verticalScroll(scroll)
                .padding(horizontal = 16.dp)
                .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (feedbackIsError && feedbackMessage != null) MapFeedbackCard(feedbackMessage, isError = true)
        if (replacing) {
            ReplacementPreviewCard(
                currentSummary = currentMockSummary(context, runtime),
                previewSummary = draft.summary(context),
                applying = operationPending,
                onReplace = onReplace,
                onUndoLast = onUndoLast,
                onCancelPreview = onCancelPreview,
                ready = ready,
            )
        } else {
            MapPlaybackControls(
                runState = runState,
                waypointCount = render.waypoints.size,
                point = (runtime as? RuntimeState.Single)?.point ?: draft.waypoints.singleOrNull(),
                ready = ready,
                operationPending = operationPending,
                onPrimary = onPrimary,
                onStop = onStop,
            )
        }
        if (previewSettings) {
            key(draft.waypoints) {
                RouteSettingsSummary(draft.speedKmh, draft.routeMode, false, !operationPending, onSpeedChange, onModeChange)
            }
        } else if (runtime is RuntimeState.Route) {
            key(runtime.playbackId) {
                LiveRouteSettingsCard(
                    speedKmh = render.speedKmh,
                    routeMode = render.routeMode,
                    enabled = !operationPending,
                    onSpeedChange = onPlayingSpeedChange,
                    onModeChange = onPlayingModeChange,
                    error = feedbackMessage.takeIf { feedbackIsError },
                )
            }
        }
        if (replacing) {
            ActiveMockActions(runState, !operationPending, onPrimary, onStop)
        } else if (draftWaypointCount > 0) {
            DraftPreviewActionsCard(
                waypointCount = draftWaypointCount,
                enabled = !operationPending,
                onUndoLast = onUndoLast,
                onClear = onClear,
                onSavePreview = onSavePreview,
                onGenerate = onGenerate,
            )
        }
        if (!feedbackIsError && feedbackMessage != null) MapFeedbackCard(feedbackMessage, isError = false)
    }
}
