package dev.narumi.kestrel.feature.map

import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.core.location.MovementEngine
import dev.narumi.kestrel.core.location.RuntimeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapWorkflowPresentationTest {
    @Test
    fun workspaceUsesSidePanelAtMediumAndExpandedWidths() {
        assertEquals(MapWorkspaceMode.BottomSheet, mapWorkspaceMode(320f))
        assertEquals(MapWorkspaceMode.BottomSheet, mapWorkspaceMode(599.9f))
        assertEquals(MapWorkspaceMode.SidePanel, mapWorkspaceMode(600f))
        assertEquals(MapWorkspaceMode.SidePanel, mapWorkspaceMode(840f))
    }

    @Test
    fun collapsedSheetScalesWithTextAndStaysInsideTheViewport() {
        assertEquals(200f, mapSheetPeekHeightDp(1f, 600f), 0f)
        assertEquals(300f, mapSheetPeekHeightDp(1.5f, 600f), 0f)
        assertEquals(200f, mapSheetPeekHeightDp(0.85f, 600f), 0f)
        assertEquals(240f, mapSheetPeekHeightDp(1.5f, 240f), 0f)
    }

    @Test
    fun phaseKeepsSetupAndActiveReplacementStateExplicit() {
        assertEquals(
            MapWorkflowPhase.Setup,
            mapWorkflowPhase(MapSetupStep.Permissions, RuntimeState.Idle, 0),
        )
        assertEquals(
            MapWorkflowPhase.Empty,
            mapWorkflowPhase(MapSetupStep.Ready, RuntimeState.Idle, 0),
        )
        assertEquals(
            MapWorkflowPhase.Draft,
            mapWorkflowPhase(MapSetupStep.Ready, RuntimeState.Idle, 2),
        )
        assertEquals(
            MapWorkflowPhase.Active,
            mapWorkflowPhase(MapSetupStep.Ready, RuntimeState.Single(LatLng(1.0, 2.0)), 0),
        )
        assertEquals(
            MapWorkflowPhase.ReplacementPreview,
            mapWorkflowPhase(MapSetupStep.Ready, RuntimeState.Single(LatLng(1.0, 2.0)), 1),
        )
    }

    @Test
    fun everyPointAndRoutePairRequiresTheExactReviewedStateWithNoRequestInFlight() {
        val points = listOf(LatLng(1.0, 2.0), LatLng(2.0, 3.0))
        val route = RuntimeState.Route(points, 10.0, MovementEngine.Mode.Once, paused = true, playbackId = "active")
        val draft = MapDraft(points, 20.0, MovementEngine.Mode.PingPong)
        val currentMocks = listOf(RuntimeState.Single(points.first()), route)
        val drafts = listOf(draft.copy(waypoints = points.takeLast(1)), draft)
        for (current in currentMocks) {
            for (reviewed in drafts) {
                assertTrue(reviewed.canStart(current, current, reviewed, operationPending = false))
                assertFalse(reviewed.canStart(current, current, reviewed, operationPending = true))
                assertFalse(reviewed.canStart(current, RuntimeState.Idle, reviewed, operationPending = false))
                assertFalse(reviewed.canStart(current, current, reviewed.copy(waypoints = emptyList()), operationPending = false))
            }
        }
        assertFalse(draft.canStart(route, route.copy(playbackId = "new"), draft, false))
        assertFalse(draft.canStart(route, route.copy(paused = false), draft, false))
        assertFalse(draft.canStart(route, route.copy(speedKmh = 20.0), draft, false))
        assertFalse(draft.canStart(route, route, draft.copy(routeMode = MovementEngine.Mode.Once), false))
        assertFalse(draft.canStart(route, route, draft.copy(speedKmh = 5.0), false))
        assertFalse(draft.canStart(RuntimeState.Idle, route, draft, false))
    }

    @Test
    fun delayedReplacementCannotClearANewerDraftOrMistakeOldPlaybackForSuccess() {
        val points = listOf(LatLng(1.0, 2.0), LatLng(2.0, 3.0))
        val draft = MapDraft(points, 20.0, MovementEngine.Mode.Loop)
        val previous = RuntimeState.Route(points, 20.0, draft.routeMode, paused = true, playbackId = "original")
        val pending = PendingLocationOperation("request", draft, previousPlaybackId = previous.playbackId)
        assertTrue(pending.clearsDraft(draft))
        assertFalse(pending.clearsDraft(draft.copy(waypoints = points.reversed())))
        assertFalse(pending.clearsDraft(draft.copy(speedKmh = 15.0)))
        assertFalse(pending.observedStart(previous))
        assertFalse(pending.observedStart(previous.copy(paused = false)))
        assertFalse(pending.observedStart(previous.copy(playbackId = "new", speedKmh = 5.0)))
        assertTrue(pending.observedStart(previous.copy(playbackId = "new")))
        val point = points.first()
        val samePoint = PendingLocationOperation("point", draft.copy(waypoints = listOf(point)), previousPoint = point)
        assertFalse(samePoint.observedStart(RuntimeState.Single(point)))
        assertFalse(PendingLocationOperation("stop").clearsDraft(draft))
    }

    @Test
    fun delayedOutcomeCanBeReconciledAgainstAuthoritativeRuntime() {
        val point = LatLng(1.0, 2.0)
        assertEquals(
            true,
            runtimeMatchesDraft(RuntimeState.Single(point), listOf(point), 20.0, MovementEngine.Mode.Once),
        )
        assertEquals(
            false,
            runtimeMatchesDraft(RuntimeState.Single(point), listOf(LatLng(3.0, 4.0)), 20.0, MovementEngine.Mode.Once),
        )
        val route = listOf(LatLng(0.0, 0.0), LatLng(1.0, 1.0))
        assertEquals(
            true,
            runtimeMatchesDraft(
                RuntimeState.Route(route, 12.0, MovementEngine.Mode.Loop, paused = true, playbackId = "test-playback"),
                route,
                12.0,
                MovementEngine.Mode.Loop,
            ),
        )
    }
}
