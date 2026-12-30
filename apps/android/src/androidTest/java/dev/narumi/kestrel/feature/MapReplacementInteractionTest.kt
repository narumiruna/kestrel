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
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.i18n.appString
import dev.narumi.kestrel.core.i18n.appTestContext
import dev.narumi.kestrel.core.i18n.setAppContent
import dev.narumi.kestrel.core.i18n.speed
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.core.location.MovementEngine
import dev.narumi.kestrel.core.location.RuntimeState
import dev.narumi.kestrel.feature.map.ConfirmReplaceMockDialog
import dev.narumi.kestrel.feature.map.MapDraft
import dev.narumi.kestrel.feature.map.currentMockSummary
import dev.narumi.kestrel.feature.map.summary
import dev.narumi.kestrel.ui.components.LocalMapThumbnailsEnabled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    private fun showComparison(
        activeName: String? = null,
        draftName: String? = null,
    ) {
        composeRule.setAppContent {
            CompositionLocalProvider(LocalInspectionMode provides true, LocalMapThumbnailsEnabled provides true) {
                MaterialTheme {
                    ConfirmReplaceMockDialog(
                        current = current,
                        draft = draft,
                        onConfirm = { confirmations++ },
                        onDismiss = { dismissals++ },
                        activeName = activeName,
                        draftName = draftName,
                    )
                }
            }
        }
    }

    @Test
    fun changedPlaybackOrDraftRequiresAnotherReviewAndDoubleActivationSubmitsOnce() {
        showComparison()
        composeRule.onNodeWithText(currentLabel(R.string.map_parity_paused)).assertExists()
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
        composeRule.onNodeWithText(currentLabel(R.string.map_parity_mocking)).assertExists()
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

    @Test
    fun namedRoutesStillShowBothSummariesAndBackDoesNotReplacePlayback() {
        current = route.copy(paused = false)
        showComparison(activeName = "Harbor", draftName = "Park")
        val consequence = composeRule.onNodeWithText(appString(R.string.the_current_mock_keeps_running_unless_you_confirm))
        val label = composeRule.onNodeWithText(currentLabel(R.string.map_parity_playing))
        assertTrue(consequence.fetchSemanticsNode().boundsInRoot.top < label.fetchSemanticsNode().boundsInRoot.top)
        composeRule.onNodeWithText("Harbor").assertExists()
        composeRule.onNodeWithText(appTestContext.speed(12.0), substring = true).assertExists()
        composeRule.onNodeWithText(appString(R.string.playback_once), substring = true).assertExists()
        composeRule.onNodeWithText("Park").assertExists()
        composeRule.onNodeWithText(appTestContext.speed(20.0), substring = true).assertExists()
        composeRule.onNodeWithText(appString(R.string.playback_loop), substring = true).assertExists()
        val back = composeRule.onNodeWithText(appString(R.string.map_replacement_back)).performScrollTo().assertHeightIsAtLeast(48.dp)
        val replace = composeRule.onNodeWithText(appString(R.string.replace_current_mock)).assertHeightIsAtLeast(48.dp)
        assertTrue(back.fetchSemanticsNode().boundsInRoot.right <= replace.fetchSemanticsNode().boundsInRoot.left)
        composeRule.onNodeWithText("© OpenStreetMap contributors").assertIsDisplayed()
        back.performClick()
        composeRule.runOnIdle {
            assertEquals(0, confirmations)
            assertEquals(1, dismissals)
        }
    }

    @Test
    fun closeLeavesPausedPlaybackAndDraftAlone() {
        val originalDraft = draft
        showComparison()
        composeRule
            .onNodeWithContentDescription(appString(R.string.map_close))
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.runOnIdle {
            assertEquals(0, confirmations)
            assertEquals(1, dismissals)
            assertEquals(route, current)
            assertEquals(originalDraft, draft)
        }
    }

    private fun currentLabel(status: Int) = "${appString(R.string.map_current)} · ${appString(status)}"

    private fun requireReview() {
        composeRule.onNodeWithText(appString(R.string.map_comparison_changed)).assertExists()
        composeRule.onNodeWithText(appString(R.string.replace_current_mock)).assertDoesNotExist()
        composeRule.onNodeWithText(appString(R.string.map_review_changes)).performScrollTo().performClick()
        composeRule.onNodeWithText(appString(R.string.replace_current_mock)).assertExists()
        composeRule.runOnIdle { assertEquals(0, confirmations) }
    }
}
