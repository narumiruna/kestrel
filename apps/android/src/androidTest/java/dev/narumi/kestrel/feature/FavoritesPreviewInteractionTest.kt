package dev.narumi.kestrel.feature

import android.database.SQLException
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.data.FavoritesSortMode
import dev.narumi.kestrel.core.data.StartupPreference
import dev.narumi.kestrel.core.i18n.appString
import dev.narumi.kestrel.core.i18n.appTestContext
import dev.narumi.kestrel.core.i18n.displayNumber
import dev.narumi.kestrel.core.i18n.setAppContent
import dev.narumi.kestrel.core.library.LibraryItem
import dev.narumi.kestrel.core.library.LibraryItemKind
import dev.narumi.kestrel.core.library.LibraryItemLabel
import dev.narumi.kestrel.core.library.LibraryItemWithContent
import dev.narumi.kestrel.core.library.LibraryRepository
import dev.narumi.kestrel.core.library.LibrarySummary
import dev.narumi.kestrel.core.library.Place
import dev.narumi.kestrel.core.library.Route
import dev.narumi.kestrel.core.library.RoutePreview
import dev.narumi.kestrel.core.library.Waypoint
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.feature.favorites.FavoritesContent
import dev.narumi.kestrel.feature.favorites.FavoritesFilter
import dev.narumi.kestrel.feature.favorites.FavoritesLibrary
import dev.narumi.kestrel.feature.favorites.FavoritesToolbar
import dev.narumi.kestrel.feature.favorites.favoriteDistanceMeters
import dev.narumi.kestrel.feature.favorites.favoritePoints
import dev.narumi.kestrel.feature.favorites.visibleFavorites
import dev.narumi.kestrel.feature.map.DraftPreviewActionsCard
import dev.narumi.kestrel.feature.map.MapTargetContent
import dev.narumi.kestrel.ui.components.LocalMapThumbnailsEnabled
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class FavoritesPreviewInteractionTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun searchCanBeClearedAndFiltersExposeSelection() {
        var query = ""
        composeRule.setAppContent {
            MaterialTheme { TestFavoritesContent(onQuery = { query = it }) }
        }
        composeRule.onNodeWithText(appString(R.string.filter_all)).assertIsSelected()
        composeRule.onNode(textField).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(appString(R.string.search_favorites)).performClick()
        composeRule.onNode(textField).assertIsFocused().performTextInput("Taipei")
        composeRule.runOnIdle { assertEquals("Taipei", query) }
        composeRule.onNodeWithContentDescription(appString(R.string.clear_search)).performClick()
        composeRule.runOnIdle { assertEquals("", query) }
        composeRule.onNode(textField).assertIsDisplayed()
        composeRule.onNodeWithText(appString(R.string.nav_favorites)).assertIsDisplayed()
        composeRule.onNodeWithText(appString(R.string.favorites_search_done)).assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNode(textField).assertDoesNotExist()
        composeRule.onNodeWithText(appString(R.string.filter_routes)).performClick().assertIsSelected()
    }

    @Test
    fun sortMenuKeepsCurrentChoiceVisibleAndOnlyWritesChanges() {
        val changes = mutableListOf<FavoritesSortMode.Mode>()
        composeRule.setAppContent {
            MaterialTheme {
                FavoritesToolbar(
                    query = "",
                    searchExpanded = false,
                    onToggleSearch = {},
                    selectedFilter = FavoritesFilter.All,
                    sortMode = FavoritesSortMode.Mode.Manual,
                    resultCount = 1,
                    totalCount = 1,
                    busy = false,
                    onQueryChange = {},
                    onFilterChange = {},
                    onSortModeChange = { changes.add(it) },
                )
            }
        }
        val sort = composeRule.onNodeWithContentDescription(appString(R.string.sort_1_s, appString(R.string.sort_manual)))
        sort.performClick()
        val selected = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, appString(R.string.selected))
        composeRule.onNode(hasText(appString(R.string.sort_manual)) and selected).performClick()
        composeRule.runOnIdle { assertEquals(emptyList<FavoritesSortMode.Mode>(), changes) }
        sort.performClick()
        composeRule.onNodeWithText(appString(R.string.sort_recent)).performClick()
        composeRule.runOnIdle { assertEquals(listOf(FavoritesSortMode.Mode.Recent), changes) }
    }

    @Test
    fun largeTypeOnAShortNarrowScreenKeepsFiltersSortAndSearchReachable() {
        composeRule.setAppContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                MaterialTheme {
                    Box(Modifier.width(320.dp).height(240.dp)) {
                        TestFavoritesContent()
                    }
                }
            }
        }
        listOf(R.string.filter_all, R.string.favorites_filter_places, R.string.filter_routes).forEach { label ->
            composeRule
                .onNodeWithText(appString(label))
                .performScrollTo()
                .assertIsDisplayed()
                .assertHeightIsAtLeast(48.dp)
                .assertWidthIsAtLeast(48.dp)
        }
        composeRule.onNodeWithContentDescription(appString(R.string.sort_1_s, appString(R.string.sort_manual))).performScrollTo().performClick()
        composeRule.onNodeWithText(appString(R.string.sort_recent)).performClick()
        composeRule.onNodeWithContentDescription(appString(R.string.search_favorites)).performScrollTo().performClick()
        composeRule.onNode(textField).assertIsFocused().performTextInput("Taipei")
        composeRule.onNode(textField).performImeAction()
        composeRule.onNodeWithContentDescription(appString(R.string.favorites_close_search)).performScrollTo().performClick()
        composeRule.onNode(textField).assertDoesNotExist()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Taipei 101"))
        composeRule.onNodeWithText("Taipei 101").assertIsDisplayed()
    }

    @Test
    fun shortScreenCanScrollPastControlsToPreviewAction() {
        var previews = 0
        composeRule.setAppContent {
            MaterialTheme {
                Box(Modifier.width(320.dp).height(240.dp)) {
                    TestFavoritesContent(onApply = { previews++ })
                }
            }
        }
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Taipei 101"))
        composeRule.onNodeWithText("© OpenStreetMap contributors").assertDoesNotExist()
        composeRule.onNodeWithText("Taipei 101").assertIsDisplayed().performClick()
        composeRule.runOnIdle { assertEquals(1, previews) }
    }

    @Test
    fun errorFeedbackRemainsVisibleWithoutCoveringTheScrolledAction() {
        composeRule.setAppContent {
            MaterialTheme {
                Box(Modifier.width(320.dp).height(300.dp)) {
                    TestFavoritesContent(error = "Could not save. Try again.")
                }
            }
        }
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Taipei 101"))
        val action = composeRule.onNodeWithText("Taipei 101").assertIsDisplayed()
        val feedback = composeRule.onNodeWithText("Could not save. Try again.").assertIsDisplayed()

        assertTrue(
            "The Snackbar must not overlap the final favorite action",
            action.fetchSemanticsNode().boundsInRoot.bottom <= feedback.fetchSemanticsNode().boundsInRoot.top,
        )
    }

    @Test
    fun noMatchesOffersResetInsteadOfLeavingFavorites() {
        composeRule.setAppContent {
            CompositionLocalProvider(LocalMapThumbnailsEnabled provides true) {
                MaterialTheme { TestFavoritesContent(initialQuery = "missing") }
            }
        }
        composeRule.onNodeWithText("© OpenStreetMap contributors").assertDoesNotExist()
        composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollToIndex)).performScrollToNode(hasText(appString(R.string.clear_search_and_filters)))
        composeRule.onNodeWithText(appString(R.string.clear_search_and_filters)).performClick()
        composeRule.onNodeWithText("© OpenStreetMap contributors").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Taipei 101"))
        composeRule.onNodeWithText("Taipei 101").assertIsDisplayed()
    }

    @Test
    fun routesThenRecentThenSearchShowsCountAndClosingSearchClearsOnlyTheQuery() {
        val library = showLibrary()
        composeRule.onNodeWithText(appString(R.string.filter_routes)).performClick().assertIsSelected()
        composeRule.onNodeWithContentDescription(appString(R.string.sort_1_s, appString(R.string.sort_manual))).performClick()
        composeRule.onNodeWithText(appString(R.string.sort_recent)).performClick()
        composeRule.onNodeWithContentDescription(appString(R.string.sort_1_s, appString(R.string.sort_recent))).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(appString(R.string.search_favorites)).performClick()
        composeRule.onNode(textField).assertIsFocused().performTextInput("信義")
        composeRule.onNode(textField).performImeAction()
        val results =
            appTestContext.resources.getQuantityString(
                R.plurals.favorite_result_count,
                4,
                appTestContext.displayNumber(1, 0),
                appTestContext.displayNumber(4, 0),
            )
        composeRule.onNodeWithContentDescription(results).assertIsDisplayed()
        composeRule.onNodeWithText(appTestContext.displayNumber(1, 0), useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("Harbor").assertDoesNotExist()
        composeRule.onNodeWithContentDescription(appString(R.string.favorites_close_search)).performClick()
        composeRule.onNode(textField).assertDoesNotExist()
        composeRule.onNodeWithText(appString(R.string.filter_routes)).assertIsSelected()
        composeRule.onNodeWithText("Harbor").assertIsDisplayed()
        more(routeSummary)
        composeRule.onNodeWithText(appString(R.string.move_up)).assertDoesNotExist()
        composeRule.onNodeWithText(appString(R.string.move_down)).assertDoesNotExist()
        composeRule.onNodeWithText(appString(R.string.delete)).performClick()
        composeRule.onNodeWithText(appString(R.string.favorites_delete_cloud_route)).assertIsDisplayed()
        composeRule.onNodeWithText(appString(R.string.app_opening_will_return_to_the_last_map_view)).assertDoesNotExist()
        composeRule.onNodeWithText(appString(R.string.cancel)).performClick()
        composeRule.runOnIdle {
            assertEquals(listOf(FavoritesSortMode.Mode.Recent), library.sortWrites)
            assertTrue(library.events.isEmpty())
        }
    }

    @Test
    fun sameNameRowsPreviewOnlyTheirOwnIdAndOverflowEditsOnlyTheSelectedContent() {
        val library = showLibrary()
        val point = composeRule.onNodeWithText(pointSummary)
        point.assertHeightIsAtLeast(48.dp).performClick()
        val route = composeRule.onNodeWithText(routeSummary)
        assertEquals(appString(R.string.preview_on_map), route.fetchSemanticsNode().config[SemanticsActions.OnClick].label)
        route.performClick()
        composeRule.runOnIdle { assertEquals(listOf("preview:p1", "preview:r1"), library.events) }

        more(pointSummary)
        composeRule.onNodeWithText(appString(R.string.edit_route)).assertDoesNotExist()
        composeRule.onNodeWithText(appString(R.string.edit_coordinates)).performClick()
        composeRule.onNode(textField).performTextReplacement("91, 200")
        composeRule.onNodeWithText(appString(R.string.save)).assertIsNotEnabled()
        composeRule.onNode(textField).performTextReplacement("25.25, 121.25")
        composeRule.onNodeWithText(appString(R.string.save)).performClick()
        more(routeSummary)
        composeRule.onNodeWithText(appString(R.string.edit_coordinates)).assertDoesNotExist()
        composeRule.onNodeWithText(appString(R.string.edit_route)).performClick()
        composeRule.onNode(textField).performTextReplacement("0")
        composeRule.onNodeWithText(appString(R.string.save)).assertIsNotEnabled()
        composeRule.onNode(textField).performTextReplacement("15")
        composeRule.onNodeWithText(appString(R.string.save)).performClick()
        composeRule.runOnIdle {
            assertEquals(
                listOf("preview:p1", "preview:r1", "point:place-p1:25.25:121.25", "route:route-r1:15.0:Loop"),
                library.events,
            )
        }
    }

    @Test
    fun delayedPreviewDoesNotOverrideANewerSelection() {
        val library = showLibrary()
        val gate = CompletableDeferred<Unit>()
        library.readGate = gate
        composeRule.onNodeWithText(routeSummary).performClick()
        composeRule.runOnIdle { library.readGate = null }
        composeRule.onNodeWithText(pointSummary).performClick()
        composeRule.runOnIdle { gate.complete(Unit) }
        composeRule.runOnIdle { assertEquals(listOf("preview:p1"), library.events) }
    }

    @Test
    fun leavingTheTargetPickerOrSwitchingToCoordinatesDiscardsDelayedReads() {
        val library = RecordingLibrary()
        val previews = mutableListOf<LibraryItemWithContent>()
        showRoutePicker(library, previews)
        for (label in listOf(R.string.coordinates, R.string.map_close)) {
            val gate = CompletableDeferred<Unit>()
            composeRule.runOnIdle { library.readGate = gate }
            composeRule.onNodeWithText("Harbor").performScrollTo().performClick()
            if (label == R.string.coordinates) {
                composeRule.onNodeWithText(appString(label)).performScrollTo().performClick()
            } else {
                composeRule.onNodeWithContentDescription(appString(label)).performScrollTo().performClick()
            }
            composeRule.runOnIdle { gate.complete(Unit) }
            composeRule.runOnIdle { assertTrue(previews.isEmpty()) }
            if (label == R.string.coordinates) {
                composeRule.onNodeWithText(appString(R.string.nav_favorites)).performScrollTo().performClick()
            }
        }
        composeRule.runOnIdle { assertEquals(listOf("r2", "r2"), library.readIds) }
    }

    @Test
    fun failedReadLeavesTargetAloneAndRetryReadsLatestRevisionById() {
        val library = RecordingLibrary()
        val previews = mutableListOf<LibraryItemWithContent>()
        showRoutePicker(library, previews)
        library.failRead = true
        composeRule.onNodeWithText("Harbor").performScrollTo().performClick()
        composeRule.runOnIdle {
            assertTrue(previews.isEmpty())
            library.failRead = false
            val row = library.items.value.last()
            library.items.value =
                listOf(
                    row.copy(
                        route = row.route!!.copy(currentRevisionId = "new"),
                        waypoints = row.waypoints.map { it.copy(routeRevisionId = "new") },
                    ),
                )
        }
        composeRule.onNodeWithText("Harbor").performClick()
        composeRule.runOnIdle {
            assertEquals(listOf("r2", "r2"), library.readIds)
            assertEquals("new", previews.single().route?.currentRevisionId)
            assertTrue(previews.single().waypoints.all { it.routeRevisionId == "new" })
        }
    }

    private fun showRoutePicker(
        library: RecordingLibrary,
        previews: MutableList<LibraryItemWithContent>,
    ) {
        val row = library.items.value.last()
        val summary = LibrarySummary(row.item, row.place, row.route, row.pointCount)
        composeRule.setAppContent {
            MaterialTheme {
                MapTargetContent(
                    items = listOf(summary),
                    itemsLoading = false,
                    onApplyPoint = { error("Unexpected coordinate preview") },
                    onApplyItem = { previews.add(it) },
                    onViewAllFavorites = {},
                    reader = library,
                )
            }
        }
    }

    @Test
    fun manualMovesUseUnfilteredIndicesAndRenameWaitsForConfirmation() {
        val library = showLibrary()
        composeRule.onNodeWithText(appString(R.string.favorites_filter_places)).performClick()
        more(pointSummary)
        composeRule.onNodeWithText(appString(R.string.move_up)).assertDoesNotExist()
        composeRule.onNodeWithText(appString(R.string.move_down)).performClick()
        more(pointSummary)
        composeRule.onNodeWithText(appString(R.string.rename)).performClick()
        composeRule.onNode(textField).performTextReplacement("New name")
        composeRule.onNodeWithText(appString(R.string.cancel)).performClick()
        composeRule.runOnIdle { assertEquals(listOf("move:p1:2"), library.events) }
        more(pointSummary)
        composeRule.onNodeWithText(appString(R.string.rename)).performClick()
        composeRule.onNode(textField).performTextReplacement("  New name  ")
        composeRule.onNodeWithText(appString(R.string.rename)).performClick()
        composeRule.onNodeWithText("New name").assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(listOf("move:p1:2", "rename:p1:New name"), library.events) }
    }

    @Test
    fun syncedStartupPointDeletionCanBeCancelledAndFailedWritesAreRetryable() {
        val library = showLibrary()
        val write = CompletableDeferred<Unit>()
        composeRule.runOnIdle { library.deleteGate = write }
        more(pointSummary)
        composeRule.onNodeWithText(appString(R.string.delete)).performClick()
        composeRule.onNodeWithText(appString(R.string.this_removes_the_saved_point_here_and_from_cloud_sync)).assertIsDisplayed()
        composeRule.onNodeWithText(appString(R.string.app_opening_will_return_to_the_last_map_view)).assertIsDisplayed()
        composeRule.onNodeWithText(appString(R.string.cancel)).performClick()
        composeRule.runOnIdle { assertTrue(library.events.isEmpty()) }

        more(pointSummary)
        composeRule.onNodeWithText(appString(R.string.delete)).performClick()
        composeRule.onNodeWithText(appString(R.string.delete)).performClick()
        composeRule.onNodeWithText(appString(R.string.deleting)).assertIsNotEnabled()
        composeRule.onNodeWithText(appString(R.string.cancel)).assertIsNotEnabled()
        composeRule.onNode(hasText(pointSummary) and hasClickAction()).assertIsNotEnabled()
        composeRule.runOnIdle {
            assertEquals(listOf("delete:p1"), library.events)
            assertEquals(4, library.items.value.size)
            write.completeExceptionally(IllegalStateException("Storage unavailable"))
        }
        composeRule.onNodeWithText(appString(R.string.could_not_update_favorites_your_previous_saved_value_is_unchanged_try_ag)).assertIsDisplayed()
        composeRule.onNodeWithText(appString(R.string.delete_favorite)).assertIsDisplayed()
        composeRule.runOnIdle {
            assertEquals(4, library.items.value.size)
            library.deleteGate = null
        }
        composeRule.onNodeWithText(appString(R.string.delete)).performClick()
        composeRule.onNodeWithText(pointSummary).assertDoesNotExist()
        composeRule.onNodeWithText(routeSummary).assertIsDisplayed()
        composeRule.runOnIdle { assertEquals(listOf("delete:p1", "delete:p1"), library.events) }
    }

    private fun showLibrary(): RecordingLibrary {
        val library = RecordingLibrary()
        composeRule.setAppContent {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                MaterialTheme {
                    FavoritesLibrary(
                        libraryRepository = library,
                        startup = StartupPreference(StartupPreference.Mode.Favorite, "p1"),
                        onApplyToMap = { library.events.add("preview:${it.item.id}") },
                        onChooseOnMap = { library.events.add("choose") },
                    )
                }
            }
        }
        return library
    }

    private fun more(summary: String) {
        val label = hasContentDescription(appString(R.string.more_actions_for, "信義"))
        val details = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, summary)
        composeRule
            .onNode(label and details)
            .assertHeightIsAtLeast(48.dp)
            .assertWidthIsAtLeast(48.dp)
            .performClick()
    }

    private val textField = SemanticsMatcher.keyIsDefined(SemanticsActions.SetText)
    private val pointSummary: String
        get() = appString(R.string.favorites_place_summary, "25.00000, 121.00000")
    private val routeSummary: String
        get() =
            appString(
                R.string.route_details,
                appString(R.string.route),
                appString(R.string.display_meters, appTestContext.displayNumber(111, 0)),
                appTestContext.resources.getQuantityString(R.plurals.favorites_route_points, 2, appTestContext.displayNumber(2, 0)),
            )

    @Test
    fun pointCanBeSavedDirectlyAndSecondaryActionsStayInOverflow() {
        var saves = 0
        var clears = 0
        composeRule.setAppContent {
            MaterialTheme {
                DraftPreviewActionsCard(
                    waypointCount = 1,
                    enabled = true,
                    onUndoLast = {},
                    onClear = { clears++ },
                    onSavePreview = { saves++ },
                    onGenerate = {},
                )
            }
        }
        composeRule.onNodeWithText(appString(R.string.save_point)).assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithText(appString(R.string.clear_preview)).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(appString(R.string.more_preview_actions)).performClick()
        composeRule.runOnIdle {
            assertEquals(1, saves)
            assertEquals(0, clears)
        }
        composeRule.onNodeWithText(appString(R.string.clear_preview)).performClick()
        composeRule.runOnIdle { assertEquals(1, clears) }
    }

    @Test
    fun applyingDraftDisablesSaveUndoAndOverflow() {
        composeRule.setAppContent {
            MaterialTheme {
                DraftPreviewActionsCard(
                    waypointCount = 2,
                    enabled = false,
                    onUndoLast = {},
                    onClear = {},
                    onSavePreview = {},
                    onGenerate = {},
                )
            }
        }
        composeRule.onNodeWithText(appString(R.string.save_route)).assertIsNotEnabled()
        composeRule.onNodeWithText(appString(R.string.undo_last_waypoint)).assertIsNotEnabled()
        composeRule.onNodeWithContentDescription(appString(R.string.more_preview_actions)).assertIsNotEnabled()
    }
}

@Composable
private fun TestFavoritesContent(
    initialQuery: String = "",
    error: String? = null,
    onQuery: (String) -> Unit = {},
    onApply: () -> Unit = {},
) {
    var query by remember { mutableStateOf(initialQuery) }
    var filter by remember { mutableStateOf(FavoritesFilter.All) }
    val items =
        listOf(
            LibraryItemWithContent(
                item =
                    LibraryItem(
                        id = "point-1",
                        kind = LibraryItemKind.Place,
                        sortOrder = 0,
                        createdAt = 0,
                        updatedAt = 0,
                    ),
                name = "Taipei 101",
                kind = LibraryItemKind.Place,
            ),
        )
    CompositionLocalProvider(LocalInspectionMode provides true) {
        FavoritesContent(
            items = items,
            visibleItems = visibleFavorites(items, query, filter, FavoritesSortMode.Mode.Manual),
            loading = false,
            query = query,
            selectedFilter = filter,
            sortMode = FavoritesSortMode.Mode.Manual,
            operationMessage = null,
            operationError = error,
            operationBusy = false,
            onQueryChange = {
                query = it
                onQuery(it)
            },
            onFilterChange = { filter = it },
            onSortModeChange = {},
            onClearFilters = {
                query = ""
                filter = FavoritesFilter.All
            },
            onChooseOnMap = {},
            onApply = { onApply() },
            onRename = {},
            onEdit = {},
            onMove = { _, _ -> },
            onDelete = {},
        )
    }
}

internal class RecordingLibrary : LibraryRepository {
    val events = mutableListOf<String>()
    val sortWrites = mutableListOf<FavoritesSortMode.Mode>()
    var deleteGate: CompletableDeferred<Unit>? = null
    var readGate: CompletableDeferred<Unit>? = null
    val readIds = mutableListOf<String>()
    var failRead = false
    val items =
        MutableStateFlow(
            listOf(
                point("p1", "信義", 0),
                route("r1", "信義", 1),
                point("p2", "Garden", 2),
                route("r2", "Harbor", 3),
            ),
        )
    override val summaries =
        items.map { rows ->
            rows.map { LibrarySummary(it.item, it.place?.copy(name = it.name), it.route?.copy(name = it.name), it.pointCount) }
        }
    override val sortMode = MutableStateFlow(FavoritesSortMode())

    override suspend fun renameItem(
        itemId: String,
        newName: String,
    ) {
        events.add("rename:$itemId:$newName")
        items.value = items.value.map { if (it.item.id == itemId) it.copy(name = newName) else it }
    }

    override suspend fun removeItem(itemId: String) {
        events.add("delete:$itemId")
        deleteGate?.await()
        items.value = items.value.filterNot { it.item.id == itemId }
    }

    override suspend fun updatePlace(
        placeId: String,
        lat: Double,
        lng: Double,
    ) {
        events.add("point:$placeId:$lat:$lng")
    }

    override suspend fun updateRouteParams(
        routeId: String,
        speedKmh: Double,
        mode: String,
    ) {
        events.add("route:$routeId:$speedKmh:$mode")
    }

    override suspend fun reorderItem(
        itemId: String,
        toIndex: Int,
    ) {
        events.add("move:$itemId:$toIndex")
    }

    override suspend fun setSortMode(mode: FavoritesSortMode.Mode) {
        sortWrites.add(mode)
        sortMode.value = FavoritesSortMode(mode)
    }

    override suspend fun getItem(itemId: String): LibraryItemWithContent? {
        readIds.add(itemId)
        readGate?.await()
        if (failRead) throw SQLException("Read failed")
        return items.value.firstOrNull { it.item.id == itemId }
    }

    override fun observeRoutePreviews(
        revisionIds: List<String>,
        includePoints: Boolean,
    ) = items.map { rows ->
        rows.filter { it.route?.currentRevisionId in revisionIds }.associate {
            it.route!!.currentRevisionId to RoutePreview(it.favoriteDistanceMeters(), if (includePoints) it.favoritePoints() else emptyList())
        }
    }

    override fun observeLabels(itemIds: List<String>) =
        items.map { rows ->
            rows.filter { it.item.id in itemIds }.map { LibraryItemLabel(it.item.id, it.name, it.kind) }
        }

    override suspend fun countItems(): Int = items.value.size

    override suspend fun touchItem(itemId: String) {
        events.add("touch:$itemId")
    }

    override suspend fun addPlace(
        name: String,
        lat: Double,
        lng: Double,
        description: String?,
        tags: List<String>,
    ): String = error("Unexpected place creation")

    override suspend fun addRoute(
        name: String,
        waypoints: List<LatLng>,
        defaultSpeedKmh: Double,
        mode: String,
        description: String?,
    ): String = error("Unexpected route creation")

    private fun point(
        id: String,
        name: String,
        order: Int,
    ): LibraryItemWithContent {
        val place = Place(id = "place-$id", name = name, lat = 25.0 + order, lng = 121.0, createdAt = 0, updatedAt = 0)
        return LibraryItemWithContent(
            item =
                LibraryItem(
                    id = id,
                    remoteId = "cloud-$id",
                    kind = LibraryItemKind.Place,
                    placeId = place.id,
                    sortOrder = order,
                    createdAt = 0,
                    updatedAt = 0,
                ),
            name = name,
            kind = LibraryItemKind.Place,
            place = place,
        )
    }

    private fun route(
        id: String,
        name: String,
        order: Int,
    ): LibraryItemWithContent {
        val route =
            Route(
                id = "route-$id",
                name = name,
                defaultSpeedKmh = 12.0,
                mode = "Loop",
                currentRevisionId = "rev-$id",
                createdAt = 0,
                updatedAt = 0,
            )
        return LibraryItemWithContent(
            item =
                LibraryItem(
                    id = id,
                    remoteId = "cloud-$id",
                    kind = LibraryItemKind.Route,
                    routeId = route.id,
                    sortOrder = order,
                    lastUsedAt = order.toLong(),
                    createdAt = 0,
                    updatedAt = 0,
                ),
            name = name,
            kind = LibraryItemKind.Route,
            route = route,
            waypoints =
                listOf(
                    Waypoint("b", route.currentRevisionId, 1, order / 1000.0, 0.0),
                    Waypoint("a", route.currentRevisionId, 0, 0.0, 0.0),
                ),
        )
    }
}
