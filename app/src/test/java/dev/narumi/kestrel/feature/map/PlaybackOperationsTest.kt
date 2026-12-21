package dev.narumi.kestrel.feature.map

import androidx.compose.runtime.saveable.SaverScope
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.i18n.UiMessage
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.core.location.LocationOperationAction
import dev.narumi.kestrel.core.location.LocationOperationResult
import dev.narumi.kestrel.core.location.MovementEngine
import dev.narumi.kestrel.core.location.RuntimeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.Serializable

class PlaybackOperationsTest {
    private val draft = MapDraft(listOf(LatLng(1.0, 2.0), LatLng(2.0, 3.0)), 12.0, MovementEngine.Mode.Once)
    private val request = PendingLocationOperation("replace", draft, previousPlaybackId = "initial")
    private val message = UiMessage(R.string.route_playing)
    private val success = LocationOperationResult(request.requestId, LocationOperationAction.StartRoute, true, message)

    @Test
    fun pauseFromAnotherTabDoesNotLoseAnAcknowledgedReplacement() {
        val operations = PlaybackOperations()
        operations.start(request)
        operations.finish(success)
        operations.start(PendingLocationOperation("pause"))
        val restored = restore(operations)
        restored.timeout(request.requestId, RuntimeState.Idle)
        restored.finish(success)
        assertTrue(restored.busy)
        restored.finish(LocationOperationResult("pause", LocationOperationAction.Pause, true, UiMessage(R.string.route_paused)))
        assertFalse(restored.busy)
        assertNull(restored.playerError)
        assertTrue(restored.consumeDraft(draft))
        assertFalse(restored.consumeDraft(draft))
    }

    @Test
    fun favoriteTracksTheAcknowledgedPlaybackNotItsNameOrGeometry() {
        val ops = PlaybackOperations()
        val active = RuntimeState.Route(draft.waypoints, draft.speedKmh, draft.routeMode, false, "new")
        ops.start(request.copy(submittedDraft = draft.copy(favoriteId = "first")))
        assertNull(ops.favoriteId(active))
        ops.finish(success, active)
        assertNull(ops.message)
        val restored = restore(ops)
        assertEquals("first", restored.favoriteId(active.copy(paused = true, speedKmh = 10.0)))
        assertNull(restored.favoriteId(active.copy(playbackId = "other")))
        assertFalse(restored.consumeDraft(draft.copy(favoriteId = "other")))
        restored.start(request.copy(submittedDraft = draft.copy(favoriteId = "failed")))
        restored.finish(success.copy(succeeded = false), active)
        assertEquals("first", restored.favoriteId(active))
        restored.clearSourceIfIdle(RuntimeState.Idle)
        assertNull(restored.favoriteId(active))
    }

    @Test
    fun returningToAnEditedDraftConsumesTheOldResultWithoutClearingEitherLater() {
        val operations = PlaybackOperations()
        operations.start(request)
        operations.finish(success)
        assertFalse(operations.consumeDraft(draft.copy(speedKmh = 20.0)))
        assertFalse(operations.consumeDraft(draft))
    }

    @Test
    fun failurePreservesPreviewAndAMapOnlyMessageIsNotAPlayerError() {
        val operations = PlaybackOperations()
        val failure = UiMessage(R.string.location_failed_previous_active)
        operations.start(request)
        operations.finish(success.copy(succeeded = false, message = failure))
        assertFalse(operations.busy)
        assertFalse(operations.consumeDraft(draft))
        assertEquals(failure, restore(operations).playerError)
        operations.mapFeedback(UiMessage(R.string.could_not_save_the_favorite_check_storage_and_try_again), error = true)
        assertTrue(operations.isError)
        assertNull(operations.playerError)
    }

    @Test
    fun timeoutOnlyAcknowledgesTheNewPlaybackAndIgnoresALateReply() {
        val operations = PlaybackOperations()
        val previous = RuntimeState.Route(draft.waypoints, draft.speedKmh, draft.routeMode, false, "initial")
        operations.start(request)
        operations.timeout(request.requestId, previous)
        operations.finish(success)
        assertTrue(operations.isError)
        assertFalse(operations.consumeDraft(draft))
        operations.start(request.copy(requestId = "retry"))
        assertNull(operations.playerError)
        operations.timeout("retry", previous.copy(playbackId = "new"))
        assertFalse(operations.isError)
        assertEquals(R.string.mock_changed_but_its_confirmation_was_delayed, operations.message?.resourceId)
        assertTrue(operations.consumeDraft(draft))
    }

    private fun restore(operations: PlaybackOperations): PlaybackOperations =
        with(PlaybackOperations.Saver) {
            val scope = SaverScope { it is Serializable }
            requireNotNull(restore(requireNotNull(scope.save(operations))))
        }
}
