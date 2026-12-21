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
import dev.narumi.kestrel.core.location.LocationOperationResult
import dev.narumi.kestrel.core.location.LocationService
import dev.narumi.kestrel.core.location.RuntimeState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.io.Serializable

private const val OPERATION_TIMEOUT_MILLIS = 10_000L

// Keep listening when Map leaves composition. The service only replays the latest result,
// so another player action could otherwise hide the acknowledgement for a submitted draft.
@Composable
internal fun rememberPlaybackOperations(): PlaybackOperations {
    val operations = rememberSaveable(saver = PlaybackOperations.Saver) { PlaybackOperations() }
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
            operations.finish(result)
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

    val busy get() = pending != null
    val message get() = feedback?.message
    val isError get() = feedback?.error == true
    val playerError get() = feedback?.takeIf { it.error && !it.mapOnly }?.message

    fun start(operation: PendingLocationOperation) {
        pending = operation
        feedback = null
    }

    fun finish(result: LocationOperationResult) {
        val operation = pending?.takeIf { it.requestId == result.requestId } ?: return
        if (result.succeeded && operation.submittedDraft != null) acknowledged = operation
        feedback = Feedback(result.message, error = !result.succeeded)
        pending = null
    }

    fun timeout(
        requestId: String,
        runtime: RuntimeState,
    ) {
        val operation = pending?.takeIf { it.requestId == requestId } ?: return
        feedback =
            if (operation.observedStart(runtime)) {
                acknowledged = operation
                Feedback(UiMessage(R.string.mock_changed_but_its_confirmation_was_delayed), error = false)
            } else {
                Feedback(UiMessage(R.string.kestrel_did_not_confirm_the_change_check_the_current_playback_state_and), error = true)
            }
        pending = null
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
                save = { listOf(it.pending, it.acknowledged, it.feedback) },
                restore = { values ->
                    PlaybackOperations().apply {
                        pending = values[0] as PendingLocationOperation?
                        acknowledged = values[1] as PendingLocationOperation?
                        feedback = values[2] as Feedback?
                    }
                },
            )
    }
}
