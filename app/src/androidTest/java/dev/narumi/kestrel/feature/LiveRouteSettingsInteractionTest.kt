package dev.narumi.kestrel.feature

import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.i18n.appString
import dev.narumi.kestrel.core.i18n.appTestContext
import dev.narumi.kestrel.core.i18n.displayNumber
import dev.narumi.kestrel.core.i18n.setAppContent
import dev.narumi.kestrel.core.location.MovementEngine
import dev.narumi.kestrel.feature.map.LiveRouteSettingsCard
import dev.narumi.kestrel.feature.map.RouteSettingsSummary
import dev.narumi.kestrel.ui.theme.KestrelTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LiveRouteSettingsInteractionTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun choicesDispatchChangesButStayOnConfirmedRuntimeValues() {
        val speeds = mutableListOf<Double>()
        val modes = mutableListOf<MovementEngine.Mode>()
        composeRule.setAppContent {
            KestrelTheme {
                Surface {
                    LiveRouteSettingsCard(
                        speedKmh = 12.0,
                        routeMode = MovementEngine.Mode.Once,
                        enabled = true,
                        onSpeedChange = { speeds += it },
                        onModeChange = { modes += it },
                    )
                }
            }
        }
        composeRule.onNodeWithText(appString(R.string.playback_loop)).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(appString(R.string.playback_settings)).assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithText(appString(R.string.speed_km_h)).assertExists()
        composeRule
            .onNodeWithText(appTestContext.displayNumber(20.0))
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.onNodeWithText(appString(R.string.playback_loop)).performScrollTo().performClick()
        composeRule.runOnIdle {
            assertEquals(listOf(20.0), speeds)
            assertEquals(listOf(MovementEngine.Mode.Loop), modes)
        }
        composeRule.onNodeWithText(appTestContext.displayNumber(12.0)).assertIsSelected()
        composeRule.onNodeWithText(appString(R.string.playback_once)).assertIsSelected()
        composeRule.onNodeWithText(appTestContext.displayNumber(20.0)).assertIsNotSelected()
        composeRule.onNodeWithText(appString(R.string.playback_loop)).assertIsNotSelected()
    }

    @Test
    fun pendingOperationDisablesSpeedAndModeChanges() {
        var enabled by mutableStateOf(true)
        composeRule.setAppContent {
            KestrelTheme {
                Surface {
                    LiveRouteSettingsCard(
                        speedKmh = 10.0,
                        routeMode = MovementEngine.Mode.PingPong,
                        enabled = enabled,
                        onSpeedChange = { error("Pending speed control must be disabled") },
                        onModeChange = { error("Pending mode control must be disabled") },
                    )
                }
            }
        }
        composeRule.onNodeWithContentDescription(appString(R.string.playback_settings)).performClick()
        composeRule.runOnIdle { enabled = false }
        composeRule.onNodeWithText(appString(R.string.applying_playback_change)).assertExists()
        listOf(5.0, 10.0, 15.0, 20.0).forEach { speed ->
            composeRule.onNodeWithText(appTestContext.displayNumber(speed)).assertIsNotEnabled()
        }
        listOf(R.string.playback_once, R.string.playback_loop, R.string.playback_ping_pong).forEach { mode ->
            composeRule.onNodeWithText(appString(mode)).assertIsNotEnabled()
        }
        composeRule.onNodeWithText(appString(R.string.playback_ping_pong)).assertIsSelected()
        Espresso.pressBack()
        composeRule.onNodeWithContentDescription(appString(R.string.playback_settings)).assertIsNotEnabled()
    }

    @Test
    fun failedLiveUpdateShowsErrorAndKeepsTheConfirmedModeForRetry() {
        var failure by mutableStateOf<String?>(null)
        var attempts = 0
        val message = appString(R.string.location_route_changed)
        composeRule.setAppContent {
            KestrelTheme {
                LiveRouteSettingsCard(
                    speedKmh = 10.0,
                    routeMode = MovementEngine.Mode.Once,
                    enabled = true,
                    onSpeedChange = { error("No speed request expected") },
                    onModeChange = {
                        attempts++
                        failure = message
                    },
                    error = failure,
                )
            }
        }
        composeRule.onNodeWithContentDescription(appString(R.string.playback_settings)).performClick()
        composeRule.onNodeWithText(appString(R.string.playback_loop)).performScrollTo().performClick()
        composeRule.onNodeWithText(message).assertExists()
        composeRule.onNodeWithText(appString(R.string.playback_once)).assertIsSelected()
        composeRule
            .onNodeWithText(appString(R.string.playback_loop))
            .assertIsNotSelected()
            .performScrollTo()
            .performClick()
        composeRule.runOnIdle { assertEquals(2, attempts) }
    }

    @Test
    fun previewChangesOnlyTheDraftAndBackClosesTheSheet() {
        var draftMode by mutableStateOf(MovementEngine.Mode.Once)
        composeRule.setAppContent {
            KestrelTheme {
                RouteSettingsSummary(
                    speedKmh = 12.0,
                    routeMode = draftMode,
                    live = false,
                    enabled = true,
                    onSpeedChange = { error("No speed change expected") },
                    onModeChange = { draftMode = it },
                )
            }
        }
        composeRule.onNodeWithContentDescription(appString(R.string.map_parity_preview_settings)).performClick()
        composeRule.onNodeWithText(appString(R.string.map_parity_preview_note)).assertExists()
        composeRule
            .onNodeWithText(appString(R.string.playback_loop))
            .performScrollTo()
            .performClick()
            .assertIsSelected()
        Espresso.pressBack()
        composeRule.onNodeWithText(appString(R.string.playback_once)).assertDoesNotExist()
        composeRule.runOnIdle { assertEquals(MovementEngine.Mode.Loop, draftMode) }
        composeRule.onNodeWithContentDescription(appString(R.string.map_parity_preview_settings)).performClick()
        composeRule.onNodeWithText(appString(R.string.playback_loop)).assertIsSelected()
        composeRule.onNodeWithText(appString(R.string.map_parity_done)).assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithText(appString(R.string.map_parity_preview_note)).assertDoesNotExist()
    }
}
