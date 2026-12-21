package dev.narumi.kestrel.feature

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.i18n.appString
import dev.narumi.kestrel.core.i18n.appTestContext
import dev.narumi.kestrel.core.i18n.setAppContent
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.core.location.MovementEngine
import dev.narumi.kestrel.core.location.RuntimeState
import dev.narumi.kestrel.feature.map.ConfirmReplaceMockDialog
import dev.narumi.kestrel.feature.map.MapDraft
import dev.narumi.kestrel.feature.map.currentMockSummary
import dev.narumi.kestrel.feature.map.summary
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MapReplacementInteractionTest {
    @get:Rule val composeRule = createComposeRule()

    private val points = listOf(LatLng(1.0, 2.0), LatLng(3.0, 4.0))
    private val route = RuntimeState.Route(points, 12.0, MovementEngine.Mode.Once, paused = true, playbackId = "original")
    private var current by mutableStateOf<RuntimeState>(route)
    private var draft by mutableStateOf(MapDraft(points, 20.0, MovementEngine.Mode.Loop))
    private var confirmations = 0
    private var dismissals = 0

    private fun showComparison() {
        composeRule.setAppContent {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                MaterialTheme {
                    ConfirmReplaceMockDialog(
                        current = current,
                        draft = draft,
                        onConfirm = { confirmations++ },
                        onDismiss = { dismissals++ },
                    )
                }
            }
        }
    }

    @Test
    fun changedPlaybackOrDraftRequiresAnotherReviewAndDoubleActivationSubmitsOnce() {
        showComparison()
        composeRule.onNodeWithText(appString(R.string.route_paused)).assertExists()
        composeRule.onNodeWithText(appString(R.string.map_cancel_keeps_paused)).assertExists()
        composeRule.onNodeWithText(appString(R.string.the_current_mock_keeps_running_unless_you_confirm)).assertDoesNotExist()
        composeRule.onNodeWithText(currentMockSummary(appTestContext, route)).assertExists()
        composeRule.onNodeWithText(draft.summary(appTestContext)).assertExists()
        composeRule.runOnIdle { current = route.copy(playbackId = "different") }
        requireReview()
        composeRule.runOnIdle { draft = draft.copy(waypoints = listOf(points.last())) }
        composeRule.onNodeWithText(appString(R.string.point_summary, "3.00000, 4.00000")).assertExists()
        requireReview()
        val button = composeRule.onNodeWithText(appString(R.string.replace_current_mock)).performScrollTo().assertHeightIsAtLeast(48.dp)
        composeRule.onAllNodesWithText("© OpenStreetMap contributors").assertCountEquals(1)
        composeRule.onNodeWithText("© OpenStreetMap contributors").assertIsDisplayed()
        val activate = requireNotNull(button.fetchSemanticsNode().config[SemanticsActions.OnClick].action)
        composeRule.runOnIdle {
            activate()
            activate()
            assertEquals(1, confirmations)
            assertEquals(0, dismissals)
        }
        button.assertIsNotEnabled()
    }

    @Test
    fun pointComparisonRemainsReadableWithoutTilesAndBackOnlyDismisses() {
        current = RuntimeState.Single(points.first())
        draft = draft.copy(waypoints = listOf(points.last()))
        showComparison()
        composeRule.onNodeWithText(appString(R.string.map_current)).assertExists()
        composeRule.onNodeWithText(appString(R.string.map_cancel_keeps_paused)).assertDoesNotExist()
        composeRule.onNodeWithText(appString(R.string.the_current_mock_keeps_running_unless_you_confirm)).assertExists()
        composeRule.onNodeWithText(appString(R.string.point_summary, "1.00000, 2.00000")).assertExists()
        composeRule.onNodeWithText(appString(R.string.map_after_replacement)).assertExists()
        composeRule.onNodeWithText(appString(R.string.point_summary, "3.00000, 4.00000")).assertExists()
        composeRule.runOnIdle { draft = draft.copy(waypoints = points) }
        requireReview()
        composeRule.onNodeWithText(draft.summary(appTestContext)).assertExists()
        Espresso.pressBack()
        composeRule.runOnIdle {
            assertEquals(0, confirmations)
            assertEquals(1, dismissals)
            assertEquals(points, draft.waypoints)
        }
    }

    private fun requireReview() {
        composeRule.onNodeWithText(appString(R.string.map_comparison_changed)).assertExists()
        composeRule.onNodeWithText(appString(R.string.replace_current_mock)).assertDoesNotExist()
        composeRule.onNodeWithText(appString(R.string.map_review_changes)).performScrollTo().performClick()
        composeRule.onNodeWithText(appString(R.string.replace_current_mock)).assertExists()
        composeRule.runOnIdle { assertEquals(0, confirmations) }
    }
}
