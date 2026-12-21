package dev.narumi.kestrel.feature.options

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.data.MockPlaybackSettings
import dev.narumi.kestrel.core.data.RandomRoutePreference
import dev.narumi.kestrel.core.data.StartupPreference
import dev.narumi.kestrel.core.i18n.appString
import dev.narumi.kestrel.core.i18n.appTestContext
import dev.narumi.kestrel.core.i18n.setAppContent
import dev.narumi.kestrel.core.library.LibraryItem
import dev.narumi.kestrel.core.library.LibraryItemKind
import dev.narumi.kestrel.core.library.LibraryItemWithContent
import dev.narumi.kestrel.core.library.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.text.NumberFormat

class OptionsDraftInteractionTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun recoverySurvivesRestorationWithoutWritingAndRetriesOnlyAfterSave() {
        val writes = mutableListOf<Int>()
        var visible by mutableStateOf(true)
        var saved by mutableStateOf(MockPlaybackSettings())
        val failure = appString(R.string.options_save_failure)
        rule.setAppContent {
            val holder = rememberSaveableStateHolder()
            if (visible) {
                holder.SaveableStateProvider("settings") {
                    var expanded by rememberSaveable { mutableStateOf(false) }
                    var error by remember { mutableStateOf<String?>(null) }
                    MockPlaybackSettingsCard(
                        settings = saved,
                        expanded = expanded,
                        onExpandedChange = { expanded = it },
                        saving = false,
                        error = error,
                        onSave = { seconds, success ->
                            writes += seconds
                            if (writes.size == 1) {
                                error = failure
                            } else {
                                saved = MockPlaybackSettings(seconds)
                                success()
                            }
                        },
                    )
                }
            }
        }

        rule.onNodeWithText(seconds(5)).assertHeightIsAtLeast(48.dp).performClick()
        rule.onNodeWithText(seconds(1)).performScrollTo().performClick()
        rule.onNodeWithText(appString(R.string.options_decrease_second)).assertIsNotEnabled()
        rule.runOnIdle { visible = false }
        rule.waitForIdle()
        rule.runOnIdle { visible = true }
        rule.onNodeWithText(appString(R.string.options_selected_value, seconds(1))).assertIsSelected()
        tap(R.string.options_cancel)
        rule.onNodeWithText(seconds(5)).performClick()
        rule.onNodeWithText(appString(R.string.options_selected_value, seconds(5))).assertIsSelected()
        rule.runOnIdle { assertTrue(writes.isEmpty()) }
        rule.onNodeWithText(seconds(1)).performScrollTo().performClick()
        tap(R.string.options_save_changes)
        rule.onNodeWithText(failure).assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Assertive))
        rule.runOnIdle { assertEquals(5, saved.progressWriteIntervalSeconds) }
        tap(R.string.options_save_changes)
        rule.onNodeWithText(seconds(1)).assertExists()
        rule.onNodeWithText(failure).assertDoesNotExist()
        rule.runOnIdle { assertEquals(listOf(1, 1), writes) }
    }

    @Test
    fun neighborhoodIsEditableAndLongTripDoesNotResetLastUsedValues() {
        val writes = mutableListOf<Triple<String, String, Boolean>>()
        rule.setAppContent {
            var points by remember { mutableStateOf("") }
            var spacing by remember { mutableStateOf("") }
            var expanded by remember { mutableStateOf(false) }
            RandomRouteDefaultsCard(
                pointCount = points,
                spacingMeters = spacing,
                preference = RandomRoutePreference(lastPointCount = 8, lastSpacingMeters = 45.0),
                expanded = expanded,
                onExpandedChange = { expanded = it },
                onPointCountChange = { points = it },
                onSpacingMetersChange = { spacing = it },
                saving = false,
                error = null,
                onSave = { reset, success ->
                    writes += Triple(points, spacing, reset)
                    success()
                },
            )
        }
        rule.onNodeWithText(appString(R.string.options_random_route_title)).performClick()
        tap(R.string.settings_neighborhood, number(20), number(50))
        rule.onNodeWithText(appString(R.string.options_estimated_distance, appString(R.string.options_distance_meters, number(950)))).assertExists()
        val pointField = rule.onNodeWithText(appString(R.string.options_point_count))
        pointField.performScrollTo().performTextReplacement("1001")
        rule.onNodeWithText(appString(R.string.options_save_changes)).assertIsNotEnabled()
        pointField.performTextReplacement("23")
        tap(R.string.options_save_changes)
        rule.onNodeWithText(appString(R.string.options_random_route_title)).performClick()
        tap(R.string.options_use_recommended)
        rule.onNodeWithText(appString(R.string.settings_reset_effect)).assertExists()
        tap(R.string.settings_long_trip, number(100), number(500))
        rule.onNodeWithText(appString(R.string.settings_reset_effect)).assertDoesNotExist()
        tap(R.string.options_save_changes)
        rule.onNodeWithText(appString(R.string.options_random_route_title)).performClick()
        tap(R.string.options_use_recommended)
        rule.runOnIdle { assertEquals(listOf(Triple("23", "50", false), Triple("100", "500", false)), writes) }
        tap(R.string.options_save_changes)
        rule.runOnIdle { assertEquals(Triple("100", "500", true), writes.single { it.third }) }
    }

    @Test
    fun sameNameFavoritesRequireAnExplicitStableIdAndDeletionCannotSelectTheOtherItem() {
        val place = favorite("point", LibraryItemKind.Place)
        val route = favorite("route", LibraryItemKind.Route)
        var items by mutableStateOf(listOf(place, route))
        val writes = mutableListOf<StartupPreference>()
        rule.setAppContent {
            var expanded by remember { mutableStateOf(false) }
            var saved by remember { mutableStateOf(StartupPreference()) }
            StartupPreferenceCard(
                items = items,
                itemsLoading = false,
                startup = saved,
                expanded = expanded,
                onExpandedChange = { expanded = it },
                saving = false,
                error = null,
                onSave = { preference, success ->
                    saved = preference
                    writes += preference
                    success()
                },
            )
        }
        rule.onNodeWithText(appString(R.string.options_startup_title)).performClick()
        tap(R.string.options_a_favorite)
        rule.onAllNodesWithText("Home").assertCountEquals(2)
        val pointChoice = rule.onNodeWithText(appString(R.string.options_startup_place_effect), substring = true)
        val routeChoice = rule.onNodeWithText(appString(R.string.options_startup_route_effect), substring = true)
        pointChoice.assertIsNotSelected()
        routeChoice.assertIsNotSelected()
        rule.onNodeWithText(appString(R.string.options_save_changes)).assertIsNotEnabled()
        routeChoice.performScrollTo().performClick().assertIsSelected()
        pointChoice.assertIsNotSelected()
        rule.runOnIdle { assertTrue(writes.isEmpty()) }
        tap(R.string.options_save_changes)
        rule.onNodeWithText(appString(R.string.settings_preview_only, "Home")).performClick()
        rule.runOnIdle { items = listOf(place) }
        rule.onNodeWithText(appString(R.string.options_save_changes)).assertIsNotEnabled()
        pointChoice.assertIsNotSelected()
        tap(R.string.options_cancel)
        rule.onNodeWithText(appString(R.string.options_last_map_position)).assertExists()
        rule.runOnIdle { assertEquals(listOf(StartupPreference(StartupPreference.Mode.Favorite, "route")), writes) }
    }

    private fun favorite(
        id: String,
        kind: LibraryItemKind,
    ): LibraryItemWithContent =
        LibraryItemWithContent(
            item = LibraryItem(id = id, kind = kind, sortOrder = 0, createdAt = 0L, updatedAt = 0L),
            name = "Home",
            kind = kind,
            place =
                if (kind == LibraryItemKind.Place) {
                    Place(id = "place", name = "Home", lat = 1.0, lng = 2.0, createdAt = 0L, updatedAt = 0L)
                } else {
                    null
                },
        )

    private fun tap(
        id: Int,
        vararg arguments: Any,
    ) {
        rule.onNodeWithText(appString(id, *arguments)).performScrollTo().performClick()
    }

    private fun number(value: Int): String = NumberFormat.getNumberInstance(appTestContext.resources.configuration.locales[0]).format(value)

    private fun seconds(value: Int): String = appString(R.string.settings_seconds, number(value))
}
