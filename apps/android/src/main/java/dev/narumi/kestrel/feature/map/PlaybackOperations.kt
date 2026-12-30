package dev.narumi.kestrel.feature.map

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.i18n.UiMessage
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.core.location.LocationOperationResult
import dev.narumi.kestrel.core.location.LocationService
import dev.narumi.kestrel.core.location.RuntimeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.io.Serializable

private const val OPERATION_TIMEOUT_MILLIS = 10_000L

// Keep listening when Map leaves composition. The service only replays the latest result,
// so another player action could otherwise hide the acknowledgement for a submitted draft.
@Composable
internal fun rememberPlaybackOperations(): PlaybackOperations {
    val operations = rememberSaveable(saver = PlaybackOperations.Saver) { PlaybackOperations() }
    LaunchedEffect(operations.message, operations.isError) {
        if (operations.message != null && !operations.isError) {
            delay(4_000)
            operations.dismissSuccess()
        }
    }
    val requestId = operations.pending?.requestId
    LaunchedEffect(requestId) {
        if (requestId == null) return@LaunchedEffect
        val result =
            withTimeoutOrNull(OPERATION_TIMEOUT_MILLIS) {
                LocationService.operationResults.first { it.requestId == requestId }
            }
        if (result == null) {
            operations.timeout(requestId, LocationService.runtimeState.value)
        } else {
            operations.finish(result, LocationService.runtimeState.value)
        }
    }
    return operations
}

internal class PlaybackOperations {
    var pending by mutableStateOf<PendingLocationOperation?>(null)
        private set
    var acknowledged by mutableStateOf<PendingLocationOperation?>(null)
        private set
    private var feedback by mutableStateOf<Feedback?>(null)
    private var source by mutableStateOf<PlaybackSource?>(null)

    fun favoriteId(runtime: RuntimeState): String? = source?.takeIf { it.matches(runtime) }?.id

    fun clearSourceIfIdle(runtime: RuntimeState) {
        if (runtime == RuntimeState.Idle) source = null
    }

    fun dismissSuccess() {
        if (!isError) feedback = null
    }

    val busy get() = pending != null
    val message get() = feedback?.message
    val isError get() = feedback?.error == true
    val playerError get() = feedback?.takeIf { it.error && !it.mapOnly }?.message

    fun start(operation: PendingLocationOperation) {
        pending = operation
        feedback = null
    }

    fun finish(
        result: LocationOperationResult,
        runtime: RuntimeState = RuntimeState.Idle,
    ) {
        val operation = pending?.takeIf { it.requestId == result.requestId } ?: return
        if (result.succeeded && operation.submittedDraft != null) acknowledge(operation, runtime)
        // The live status and controls already confirm success. An extra row would move the map and its buttons.
        feedback = if (result.succeeded) null else Feedback(result.message, error = true)
        pending = null
    }

    fun timeout(
        requestId: String,
        runtime: RuntimeState,
    ) {
        val operation = pending?.takeIf { it.requestId == requestId } ?: return
        feedback =
            if (operation.observedStart(runtime)) {
                acknowledge(operation, runtime)
                Feedback(UiMessage(R.string.mock_changed_but_its_confirmation_was_delayed), error = false)
            } else {
                Feedback(UiMessage(R.string.kestrel_did_not_confirm_the_change_check_the_current_playback_state_and), error = true)
            }
        pending = null
    }

    private fun acknowledge(
        operation: PendingLocationOperation,
        runtime: RuntimeState,
    ) {
        acknowledged = operation
        val draft = operation.submittedDraft ?: return
        source =
            draft.favoriteId
                ?.takeIf { runtimeMatchesDraft(runtime, draft.waypoints, draft.speedKmh, draft.routeMode) }
                ?.let { PlaybackSource(it, (runtime as? RuntimeState.Route)?.playbackId, (runtime as? RuntimeState.Single)?.point) }
    }

    private data class PlaybackSource(
        val id: String,
        val playbackId: String?,
        val point: LatLng?,
    ) : Serializable {
        fun matches(runtime: RuntimeState): Boolean =
            when (runtime) {
                RuntimeState.Idle -> false
                is RuntimeState.Route -> runtime.playbackId == playbackId
                is RuntimeState.Single -> runtime.point == point
            }

        private companion object {
            private const val serialVersionUID = 1L
        }
    }

    fun consumeDraft(draft: MapDraft): Boolean {
        val submitted = acknowledged ?: return false
        acknowledged = null
        return submitted.clearsDraft(draft)
    }

    fun mapFeedback(
        message: UiMessage,
        error: Boolean,
    ) {
        feedback = Feedback(message, error = error, mapOnly = true)
    }

    private data class Feedback(
        val message: UiMessage,
        val error: Boolean,
        val mapOnly: Boolean = false,
    ) : Serializable {
        private companion object {
            private const val serialVersionUID = 1L
        }
    }

    companion object {
        val Saver =
            listSaver<PlaybackOperations, Any?>(
                save = { listOf(it.pending, it.acknowledged, it.feedback, it.source) },
                restore = { values ->
                    PlaybackOperations().apply {
                        pending = values[0] as PendingLocationOperation?
                        acknowledged = values[1] as PendingLocationOperation?
                        feedback = values[2] as Feedback?
                        source = values.getOrNull(3) as PlaybackSource?
                    }
                },
            )
    }
}
