package dev.narumi.kestrel.feature

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.i18n.appString
import dev.narumi.kestrel.core.i18n.setAppContent
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.core.location.MovementEngine
import dev.narumi.kestrel.core.location.RuntimeState
import dev.narumi.kestrel.feature.map.MapDraft
import dev.narumi.kestrel.feature.map.MapPlaybackControls
import dev.narumi.kestrel.feature.map.MapSheet
import dev.narumi.kestrel.feature.map.RunState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MapPanelInteractionTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun cancellingAReplacementReturnsToPausedPlaybackWithoutSendingAServiceCommand() {
        var draftCount by mutableStateOf(3)
        var stops = 0
        var resumes = 0
        var replacements = 0
        composeRule.setAppContent {
            MaterialTheme {
                MapSheet(
                    runtime = RuntimeState.Route(List(4) { LatLng(1.0, it.toDouble()) }, 12.0, MovementEngine.Mode.Once, true, "paused"),
                    draft = MapDraft(List(draftCount) { LatLng(2.0, it.toDouble()) }, 20.0, MovementEngine.Mode.Loop),
                    ready = true,
                    operationPending = false,
                    feedbackMessage = null,
                    feedbackIsError = false,
                    onSpeedChange = {},
                    onModeChange = {},
                    onPrimary = { resumes++ },
                    onStop = { stops++ },
                    onUndoLast = { error("Must cancel the entire draft") },
                    onClear = { error("Unexpected clear") },
                    onSavePreview = {},
                    onGenerate = {},
                    onReplace = { replacements++ },
                    onCancelPreview = { draftCount = 0 },
                )
            }
        }
        composeRule.onNodeWithText(appString(R.string.preview_route_settings)).assertExists()
        composeRule.onNodeWithText(appString(R.string.playback_settings)).assertDoesNotExist()
        composeRule.onNodeWithText(appString(R.string.replace_current_mock)).assertExists()
        composeRule.onNodeWithText(appString(R.string.cancel_preview)).performScrollTo().performClick()
        composeRule.onNodeWithText(appString(R.string.route_paused)).assertExists()
        composeRule.onNodeWithText(appString(R.string.resume)).assertExists()
        composeRule.onNodeWithText(appString(R.string.playback_settings)).assertExists()
        composeRule.onNodeWithText(appString(R.string.preview_route_settings)).assertDoesNotExist()
        composeRule.runOnIdle {
            assertEquals(0, stops)
            assertEquals(0, resumes)
            assertEquals(0, replacements)
        }
    }

    @Test
    fun setupAndPendingRequestsDisableThePrimaryAction() {
        var ready by mutableStateOf(false)
        var pending by mutableStateOf(false)
        var count by mutableStateOf(0)
        var state by mutableStateOf(RunState.Idle)
        composeRule.setAppContent {
            MaterialTheme {
                MapPlaybackControls(
                    runState = state,
                    waypointCount = count,
                    point = LatLng(25.0, 121.0),
                    ready = ready,
                    operationPending = pending,
                    onPrimary = { error("Unexpected action") },
                    onStop = { error("Unexpected stop") },
                )
            }
        }
        composeRule.onNodeWithText(appString(R.string.finish_setup_above)).assertIsNotEnabled()
        composeRule.runOnIdle { ready = true }
        composeRule.onNodeWithText(appString(R.string.generate_random_route)).assertExists()
        composeRule.runOnIdle { count = 1 }
        composeRule.onNodeWithText(appString(R.string.mock_this_point)).assertExists()
        composeRule.onNodeWithText("25.00000, 121.00000").assertExists()
        composeRule.runOnIdle { count = 2 }
        composeRule.onNodeWithText(appString(R.string.play_route)).assertExists()
        composeRule.runOnIdle { state = RunState.Single }
        composeRule.onNodeWithText(appString(R.string.stop_mock)).assertExists()
        composeRule.runOnIdle { state = RunState.RoutePlaying }
        composeRule.onNodeWithText(appString(R.string.pause)).assertExists()
        composeRule.runOnIdle { pending = true }
        composeRule.onNodeWithText(appString(R.string.applying)).assertIsNotEnabled()
        composeRule.onNodeWithText(appString(R.string.stop)).assertIsNotEnabled()
    }
}
