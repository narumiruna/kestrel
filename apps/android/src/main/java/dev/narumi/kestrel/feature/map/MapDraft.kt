package dev.narumi.kestrel.feature.map

import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.core.location.MovementEngine
import dev.narumi.kestrel.core.location.RuntimeState

internal data class MapDraft(
    val waypoints: List<LatLng>,
    val speedKmh: Double,
    val routeMode: MovementEngine.Mode,
    val favoriteId: String? = null,
) : java.io.Serializable {
    // Compare with the live service and editable draft again at click time, not just at composition.
    fun canStart(
        expectedRuntime: RuntimeState,
        currentRuntime: RuntimeState,
        currentDraft: MapDraft,
        operationPending: Boolean,
    ): Boolean = !operationPending && waypoints.isNotEmpty() && expectedRuntime == currentRuntime && this == currentDraft
}

internal data class PendingLocationOperation(
    val requestId: String,
    val submittedDraft: MapDraft? = null,
    val previousPlaybackId: String? = null,
    val previousPoint: LatLng? = null,
) : java.io.Serializable {
    fun clearsDraft(currentDraft: MapDraft): Boolean = submittedDraft == currentDraft

    // An identical point or a settings change on the old playback is not evidence of a successful start.
    fun observedStart(runtime: RuntimeState): Boolean {
        val draft = submittedDraft ?: return false
        val changed =
            when (runtime) {
                RuntimeState.Idle -> false
                is RuntimeState.Single -> runtime.point != previousPoint
                is RuntimeState.Route -> runtime.playbackId != previousPlaybackId
            }
        return changed && runtimeMatchesDraft(runtime, draft.waypoints, draft.speedKmh, draft.routeMode)
    }
}

internal fun currentPlaybackId(
    rendered: RuntimeState.Route?,
    current: RuntimeState,
): String? = rendered?.playbackId?.takeIf { current is RuntimeState.Route && it == current.playbackId }
