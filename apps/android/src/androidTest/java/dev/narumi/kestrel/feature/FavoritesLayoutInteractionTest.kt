package dev.narumi.kestrel.feature

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.data.FavoritesSortMode
import dev.narumi.kestrel.core.i18n.appString
import dev.narumi.kestrel.core.i18n.setAppContent
import dev.narumi.kestrel.core.library.LibraryItem
import dev.narumi.kestrel.core.library.LibraryItemKind
import dev.narumi.kestrel.core.library.LibraryItemWithContent
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.core.location.MovementEngine
import dev.narumi.kestrel.core.location.RuntimeState
import dev.narumi.kestrel.feature.favorites.FavoritesContent
import dev.narumi.kestrel.feature.favorites.FavoritesFilter
import dev.narumi.kestrel.feature.favorites.FavoritesToolbar
import dev.narumi.kestrel.ui.components.LocalMapThumbnailsEnabled
import dev.narumi.kestrel.ui.components.PlaybackStatusBar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class FavoritesLayoutInteractionTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun toolbarShowsSelectionsAndDisablesSortingWhileSaving() {
        composeRule.setAppContent {
            var filter by remember { mutableStateOf(FavoritesFilter.All) }
            var sort by remember { mutableStateOf(FavoritesSortMode.Mode.Manual) }
            var busy by remember { mutableStateOf(false) }
            MaterialTheme {
                FavoritesToolbar(
                    query = "",
                    searchExpanded = false,
                    onToggleSearch = {},
                    selectedFilter = filter,
                    sortMode = sort,
                    resultCount = 1,
                    totalCount = 1,
                    busy = busy,
                    onQueryChange = {},
                    onFilterChange = { filter = it },
                    onSortModeChange = {
                        sort = it
                        busy = true
                    },
                )
            }
        }

        composeRule.onNodeWithText(appString(R.string.filter_all)).assertIsSelected()
        composeRule.onNodeWithText(appString(R.string.favorites_filter_places)).performClick().assertIsSelected()
        composeRule
            .onNodeWithContentDescription(appString(R.string.sort_1_s, appString(R.string.sort_manual)))
            .assertTextEquals(appString(R.string.sort_manual))
            .assertTouchHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
            .performClick()
        composeRule.onNodeWithText(appString(R.string.sort_alphabetical)).performClick()
        composeRule
            .onNodeWithContentDescription(appString(R.string.sort_1_s, appString(R.string.sort_alphabetical)))
            .assertTextEquals(appString(R.string.name))
            .assertIsNotEnabled()
    }

    @Test
    fun compactPlaybackKeepsDirectAccessibleActionsAndBusyGuard() {
        var mapViews = 0
        var pauses = 0
        var resumes = 0
        var stops = 0
        composeRule.setAppContent {
            var runtime by remember { mutableStateOf(playingRoute) }
            var busy by remember { mutableStateOf(false) }
            MaterialTheme {
                PlaybackStatusBar(
                    runtime = runtime,
                    busy = busy,
                    error = null,
                    onViewMap = { mapViews++ },
                    onPause = {
                        pauses++
                        runtime = runtime.copy(paused = true)
                    },
                    onResume = {
                        resumes++
                        runtime = runtime.copy(paused = false)
                    },
                    onStop = {
                        stops++
                        busy = true
                    },
                    modifier = Modifier.width(320.dp).testTag("playback"),
                    favoriteName = "Park loop",
                )
            }
        }

        composeRule.onNodeWithTag("playback").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("Park loop").assertTouchHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithContentDescription(appString(R.string.pause)).assertTouchHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithText(appString(R.string.map_parity_paused)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(appString(R.string.resume)).assertTouchHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithText(appString(R.string.map_parity_playing)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(appString(R.string.stop)).assertTouchHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithContentDescription(appString(R.string.pause)).assertIsNotEnabled()
        composeRule.onNodeWithContentDescription(appString(R.string.stop)).assertIsNotEnabled()
        composeRule.runOnIdle {
            assertEquals(listOf(1, 1, 1, 1), listOf(mapViews, pauses, resumes, stops))
        }
    }

    @Test
    fun shortViewportScrollsFromControlsToLastFavoriteWithoutLosingPlayback() {
        val items =
            List(20) { index ->
                LibraryItemWithContent(
                    item =
                        LibraryItem(
                            id = "item-$index",
                            kind = LibraryItemKind.Place,
                            sortOrder = index,
                            createdAt = 0,
                            updatedAt = 0,
                        ),
                    name = "Favorite $index",
                    kind = LibraryItemKind.Place,
                )
            }
        composeRule.setAppContent {
            MaterialTheme {
                CompositionLocalProvider(LocalInspectionMode provides true, LocalMapThumbnailsEnabled provides true) {
                    Column(Modifier.size(width = 320.dp, height = 360.dp)) {
                        FavoritesContent(
                            modifier = Modifier.weight(1f),
                            items = items,
                            visibleItems = items,
                            loading = false,
                            query = "",
                            selectedFilter = FavoritesFilter.All,
                            sortMode = FavoritesSortMode.Mode.Manual,
                            operationMessage = null,
                            operationError = null,
                            operationBusy = false,
                            onQueryChange = {},
                            onFilterChange = {},
                            onSortModeChange = {},
                            onClearFilters = {},
                            onChooseOnMap = {},
                            onApply = {},
                            onRename = {},
                            onEdit = {},
                            onMove = { _, _ -> },
                            onDelete = {},
                        )
                        PlaybackStatusBar(
                            runtime = playingRoute,
                            busy = false,
                            error = null,
                            onViewMap = {},
                            onPause = {},
                            onResume = {},
                            onStop = {},
                            modifier = Modifier.testTag("bottom-player"),
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithText("Favorite 0").assertIsDisplayed().assertTouchHeightIsAtLeast(48.dp)
        val credit = composeRule.onNodeWithText("© OpenStreetMap contributors").assertIsDisplayed()
        val creditBounds = credit.fetchSemanticsNode().boundsInRoot
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Favorite 19"))
        val last = composeRule.onNodeWithText("Favorite 19").assertIsDisplayed()
        assertTrue(last.fetchSemanticsNode().boundsInRoot.bottom <= creditBounds.top)
        assertEquals(creditBounds, credit.fetchSemanticsNode().boundsInRoot)
        assertTrue(
            creditBounds.bottom <=
                composeRule
                    .onNodeWithTag("bottom-player")
                    .fetchSemanticsNode()
                    .boundsInRoot.top,
        )
        composeRule.onNodeWithContentDescription(appString(R.string.pause)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(appString(R.string.stop)).assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasContentDescription(appString(R.string.search_favorites)))
        composeRule.onNodeWithContentDescription(appString(R.string.search_favorites)).assertIsDisplayed().assertTouchHeightIsAtLeast(48.dp)
    }
}

/** Material 3 can draw a 40dp control while retaining its 48dp touch target. */
private fun SemanticsNodeInteraction.assertTouchHeightIsAtLeast(minimum: Dp): SemanticsNodeInteraction =
    apply {
        val node = fetchSemanticsNode()
        val height = with(node.layoutInfo.density) { node.touchBoundsInRoot.height.toDp() }
        assertTrue("Touch height is $height, expected at least $minimum", height >= minimum - 0.5.dp)
    }

private val playingRoute =
    RuntimeState.Route(
        waypoints = listOf(LatLng(25.0, 121.0), LatLng(25.1, 121.1)),
        speedKmh = 12.0,
        mode = MovementEngine.Mode.Loop,
        paused = false,
        playbackId = "playing-route",
    )
