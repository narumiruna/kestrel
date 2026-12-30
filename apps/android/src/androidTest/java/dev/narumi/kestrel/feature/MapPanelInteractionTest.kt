package dev.narumi.kestrel.feature

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.i18n.appString
import dev.narumi.kestrel.core.i18n.appTestContext
import dev.narumi.kestrel.core.i18n.displayNumber
import dev.narumi.kestrel.core.i18n.setAppContent
import dev.narumi.kestrel.core.i18n.waypointCount
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.core.location.MovementEngine
import dev.narumi.kestrel.core.location.RuntimeState
import dev.narumi.kestrel.feature.map.MapDraft
import dev.narumi.kestrel.feature.map.MapSheet
import dev.narumi.kestrel.feature.map.MapTargetSearchBar
import dev.narumi.kestrel.feature.map.MapTools
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MapPanelInteractionTest {
    @get:Rule val composeRule = createComposeRule()

    private val route = RuntimeState.Route(List(4) { LatLng(1.0, it.toDouble()) }, 12.0, MovementEngine.Mode.Once, true, "paused")

    @Test
    fun searchAndEmptyPanelChooseATargetWhileShuffleOnlyGenerates() {
        var selections = 0
        var generations = 0
        composeRule.setAppContent {
            MaterialTheme {
                Column {
                    MapTargetSearchBar(onClick = { selections++ })
                    MapTools(
                        hasDraft = false,
                        enabled = true,
                        folded = false,
                        onUndoLast = null,
                        onGenerate = { generations++ },
                        onToggleMap = null,
                    )
                    TestPanel(onPrimary = { selections++ })
                }
            }
        }
        composeRule.onNodeWithText(appString(R.string.map_parity_pick_title)).assertExists()
        composeRule.onNodeWithText(appString(R.string.map_parity_pick_hint)).assertExists()
        composeRule.onNodeWithText(appString(R.string.map_parity_search)).assertHeightIsAtLeast(57.dp).performClick()
        composeRule
            .onNodeWithText(appString(R.string.map_parity_choose))
            .performScrollTo()
            .assertHeightIsAtLeast(54.dp)
            .performClick()
        composeRule.runOnIdle {
            assertEquals(2, selections)
            assertEquals(0, generations)
        }
        composeRule
            .onNodeWithContentDescription(appString(R.string.generate_random_route))
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.runOnIdle { assertEquals(1, generations) }
    }

    @Test
    fun cancellingAReplacementReturnsToPausedPlaybackWithoutSendingAServiceCommand() {
        var draftCount by mutableStateOf(3)
        var stops = 0
        var resumes = 0
        var replacements = 0
        composeRule.setAppContent {
            MaterialTheme {
                TestPanel(
                    runtime = route,
                    count = draftCount,
                    onPrimary = { resumes++ },
                    onStop = { stops++ },
                    onReplace = { replacements++ },
                    onCancelPreview = { draftCount = 0 },
                )
            }
        }
        composeRule.onNodeWithContentDescription(appString(R.string.map_parity_preview_settings)).assertExists()
        composeRule.onNodeWithContentDescription(appString(R.string.playback_settings)).assertExists()
        composeRule.onNodeWithContentDescription(appString(R.string.resume)).assertExists()
        composeRule.onNodeWithText(appString(R.string.map_parity_compare)).assertExists()
        composeRule.onNodeWithText(appTestContext.waypointCount(3)).assertExists()
        composeRule.onNodeWithText(appString(R.string.cancel_preview)).performScrollTo().performClick()
        composeRule.onNodeWithText(appString(R.string.map_parity_paused)).assertExists()
        composeRule.onNodeWithText(appTestContext.waypointCount(4)).assertExists()
        composeRule.onNodeWithText(appString(R.string.resume)).assertExists()
        composeRule.onNodeWithContentDescription(appString(R.string.playback_settings)).assertExists()
        composeRule.onNodeWithContentDescription(appString(R.string.map_parity_preview_settings)).assertDoesNotExist()
        composeRule.runOnIdle {
            assertEquals(0, stops)
            assertEquals(0, resumes)
            assertEquals(0, replacements)
        }
    }

    @Test
    fun expandedRouteKeepsPlayBesideSettingsAndMovesTheWaypointCountInside() {
        var starts = 0
        composeRule.setAppContent {
            MaterialTheme {
                TestPanel(count = 3, draftName = "Park", onPrimary = { starts++ })
            }
        }
        val settings = composeRule.onNodeWithContentDescription(appString(R.string.map_parity_preview_settings))
        val play = composeRule.onNodeWithContentDescription(appString(R.string.play_route))
        val count = composeRule.onNodeWithText(appTestContext.waypointCount(3), substring = true)
        composeRule.onNodeWithText(appString(R.string.preview)).assertExists()
        composeRule.onNodeWithText(appString(R.string.play_route)).assertDoesNotExist()
        count.assertDoesNotExist()
        val settingsBounds = settings.getUnclippedBoundsInRoot()
        val playBounds = play.assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp).getUnclippedBoundsInRoot()
        assertTrue(playBounds.left > settingsBounds.right)
        assertTrue((playBounds.top + playBounds.bottom) / 2 in settingsBounds.top..settingsBounds.bottom)
        settings.performClick()
        count.assertExists()
        composeRule.onNodeWithText(appString(R.string.map_parity_done)).performClick()
        count.assertDoesNotExist()
        composeRule.runOnIdle { assertEquals(0, starts) }
        play.performClick()
        composeRule.runOnIdle { assertEquals(1, starts) }
    }

    @Test
    fun previewStatsShareTheTitleRowAndWrapBelowLongNamesAtLargeTextSizes() {
        var large by mutableStateOf(false)
        val longName = "Riverside running route from the station to the park"
        val distance = appString(R.string.display_kilometers, appTestContext.displayNumber(2.02, 2))
        val duration = appString(R.string.map_parity_duration, distance, appTestContext.displayNumber(6, 0))
        composeRule.setAppContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale = if (large) 2f else 1f)) {
                MaterialTheme {
                    Box(Modifier.width(if (large) 320.dp else 411.dp)) {
                        TestPanel(count = 3, draftName = if (large) longName else "Park")
                    }
                }
            }
        }
        val title = composeRule.onNodeWithText("Park").getUnclippedBoundsInRoot()
        val stats = composeRule.onNodeWithText(duration)
        val initial = stats.getUnclippedBoundsInRoot()
        assertTrue(initial.left > title.right)
        assertTrue(initial.top < title.bottom && title.top < initial.bottom)
        composeRule.runOnIdle { large = true }
        stats.performScrollTo().assertIsDisplayed()
        val wrapped = composeRule.onNodeWithText(longName).getUnclippedBoundsInRoot()
        assertTrue(stats.getUnclippedBoundsInRoot().top >= wrapped.bottom)
        composeRule.onNodeWithContentDescription(appString(R.string.play_route)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun foldedPreviewKeepsItsNameAndActionAndRestoresSettingsWhenExpanded() {
        var folded by mutableStateOf(false)
        var starts = 0
        val name = "Riverside"
        composeRule.setAppContent {
            MaterialTheme {
                TestPanel(count = 2, draftName = name, folded = folded, onPrimary = { starts++ })
            }
        }
        val settings = composeRule.onNodeWithContentDescription(appString(R.string.map_parity_preview_settings))
        settings.assertExists()
        composeRule.runOnIdle { folded = true }
        settings.assertDoesNotExist()
        composeRule.onNodeWithText(name).assertExists()
        composeRule.onNodeWithText(appString(R.string.play_route)).assertHeightIsAtLeast(48.dp).performClick()
        composeRule.runOnIdle {
            assertEquals(1, starts)
            folded = false
        }
        settings.assertExists()
    }

    @Test
    fun playingRouteAndReplacementHaveIndependentSettings() {
        var pending by mutableStateOf(false)
        val liveChanges = mutableListOf<Double>()
        val draftChanges = mutableListOf<Double>()
        composeRule.setAppContent {
            MaterialTheme {
                TestPanel(
                    runtime = route.copy(paused = false),
                    count = 2,
                    pending = pending,
                    onPlayingSpeedChange = { liveChanges += it },
                    onSpeedChange = { draftChanges += it },
                )
            }
        }
        val live = composeRule.onNodeWithContentDescription(appString(R.string.playback_settings))
        val preview = composeRule.onNodeWithContentDescription(appString(R.string.map_parity_preview_settings))
        val done = composeRule.onNodeWithText(appString(R.string.map_parity_done))
        live.performScrollTo().performClick()
        composeRule.onNodeWithText(appTestContext.displayNumber(12.0)).assertIsSelected()
        composeRule.onNodeWithText(appString(R.string.playback_once)).assertIsSelected()
        composeRule.onNodeWithText(appTestContext.displayNumber(5.0)).performScrollTo().performClick()
        done.performClick()
        preview.performScrollTo().performClick()
        composeRule.onNodeWithText(appTestContext.displayNumber(20.0)).assertIsSelected()
        composeRule.onNodeWithText(appString(R.string.playback_loop)).assertIsSelected()
        composeRule.onNodeWithText(appTestContext.displayNumber(15.0)).performScrollTo().performClick()
        done.performClick()
        composeRule.runOnIdle {
            assertEquals(listOf(5.0), liveChanges)
            assertEquals(listOf(15.0), draftChanges)
            pending = true
        }
        live.assertIsNotEnabled()
        preview.assertIsNotEnabled()
    }

    @Test
    fun pointPreviewKeepsLiveSettingsSeparateFromTheDraft() {
        composeRule.setAppContent {
            MaterialTheme {
                TestPanel(runtime = route, count = 1)
            }
        }
        composeRule.onNodeWithText(appString(R.string.map_parity_point_preview)).assertExists()
        composeRule.onNodeWithContentDescription(appString(R.string.map_parity_preview_settings)).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(appString(R.string.playback_settings)).assertExists()
        composeRule.onNodeWithText(appString(R.string.map_parity_compare)).assertExists()
    }

    @Test
    fun setupAndPendingRequestsDisableThePrimaryAction() {
        var ready by mutableStateOf(false)
        var pending by mutableStateOf(false)
        var count by mutableStateOf(0)
        var runtime by mutableStateOf<RuntimeState>(RuntimeState.Idle)
        composeRule.setAppContent {
            MaterialTheme {
                TestPanel(runtime, count, ready, pending)
            }
        }
        composeRule.onNodeWithText(appString(R.string.finish_setup_above)).assertIsNotEnabled()
        composeRule.runOnIdle { ready = true }
        composeRule.onNodeWithText(appString(R.string.map_parity_choose)).assertExists()
        composeRule.runOnIdle { count = 1 }
        composeRule.onNodeWithText(appString(R.string.mock_this_point)).assertExists()
        composeRule.onNodeWithText("25.00000, 121.00000").assertExists()
        composeRule.runOnIdle { count = 2 }
        composeRule.onNodeWithContentDescription(appString(R.string.play_route)).assertExists()
        composeRule.runOnIdle { ready = false }
        composeRule.onNodeWithContentDescription(appString(R.string.play_route)).assertDoesNotExist()
        composeRule.onNodeWithText(appString(R.string.finish_setup_above)).assertIsNotEnabled()
        composeRule.runOnIdle {
            ready = true
            pending = true
        }
        composeRule.onNodeWithContentDescription(appString(R.string.applying)).assertIsNotEnabled()
        composeRule.onNodeWithContentDescription(appString(R.string.map_parity_preview_settings)).assertIsNotEnabled()
        composeRule.onNodeWithContentDescription(appString(R.string.save_route)).assertIsNotEnabled()
        composeRule.onNodeWithContentDescription(appString(R.string.clear_preview)).assertIsNotEnabled()
        composeRule.runOnIdle {
            pending = false
            count = 0
            runtime = RuntimeState.Single(LatLng(26.0, 120.0))
        }
        composeRule.onNodeWithText("26.00000, 120.00000").assertExists()
        composeRule.onNodeWithText(appString(R.string.stop)).assertExists()
        composeRule.runOnIdle { runtime = route.copy(paused = false) }
        composeRule.onNodeWithText(appString(R.string.pause)).assertExists()
        composeRule.runOnIdle { pending = true }
        composeRule.onNodeWithText(appString(R.string.applying)).assertIsNotEnabled()
        composeRule.onNodeWithText(appString(R.string.stop)).assertIsNotEnabled()
    }

    @Composable
    private fun TestPanel(
        runtime: RuntimeState = RuntimeState.Idle,
        count: Int = 0,
        ready: Boolean = true,
        pending: Boolean = false,
        draftName: String? = null,
        folded: Boolean = false,
        onPlayingSpeedChange: (Double) -> Unit = { error("Unexpected playback change") },
        onSpeedChange: (Double) -> Unit = { error("Unexpected draft change") },
        onPrimary: () -> Unit = { error("Unexpected action") },
        onStop: () -> Unit = { error("Unexpected stop") },
        onReplace: () -> Unit = { error("Unexpected replacement") },
        onCancelPreview: () -> Unit = { error("Unexpected cancellation") },
    ) {
        MapSheet(
            runtime = runtime,
            draft = MapDraft(List(count) { LatLng(25.0, 121.0 + it * 0.01) }, 20.0, MovementEngine.Mode.Loop),
            ready = ready,
            draftName = draftName,
            folded = folded,
            operationPending = pending,
            feedbackMessage = null,
            feedbackIsError = false,
            onPlayingSpeedChange = onPlayingSpeedChange,
            onSpeedChange = onSpeedChange,
            onModeChange = {},
            onPrimary = onPrimary,
            onStop = onStop,
            onUndoLast = { error("Must cancel the entire draft") },
            onClear = { error("Unexpected clear") },
            onSavePreview = {},
            onGenerate = { error("Generation belongs to the map toolbar") },
            onReplace = onReplace,
            onCancelPreview = onCancelPreview,
        )
    }
}
