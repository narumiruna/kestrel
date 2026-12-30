package dev.narumi.kestrel.feature.favorites

import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.i18n.UiMessage
import dev.narumi.kestrel.core.library.LibraryItemKind
import org.junit.Assert.assertEquals
import org.junit.Test

class FavoriteActionPresentationTest {
    @Test
    fun flatFiltersCoverAllKindsWithoutHidingTheDefaultList() {
        assertEquals(true, FavoritesFilter.All.includes(LibraryItemKind.Place))
        assertEquals(true, FavoritesFilter.All.includes(LibraryItemKind.Route))
        assertEquals(true, FavoritesFilter.Points.includes(LibraryItemKind.Place))
        assertEquals(false, FavoritesFilter.Points.includes(LibraryItemKind.Route))
        assertEquals(false, FavoritesFilter.Routes.includes(LibraryItemKind.Place))
        assertEquals(true, FavoritesFilter.Routes.includes(LibraryItemKind.Route))
    }

    @Test
    fun overflowHasItemSpecificAccessibleName() {
        assertEquals(
            UiMessage(R.string.more_actions_for, listOf("Taipei 101")),
            favoriteMoreActionsLabel("Taipei 101"),
        )
    }

    @Test
    fun bothKindsOnlyPreviewDirectly() {
        assertEquals(
            listOf(FavoriteRowAction.Apply),
            favoriteRowActions(LibraryItemKind.Place, false, false, false).direct,
        )
        assertEquals(
            listOf(FavoriteRowAction.Apply),
            favoriteRowActions(LibraryItemKind.Route, false, false, false).direct,
        )
    }

    @Test
    fun overflowHasOneKindSpecificEditAndForbidsMovesOutsideManualOrder() {
        assertEquals(
            listOf(FavoriteRowAction.EditCoordinates, FavoriteRowAction.Rename, FavoriteRowAction.Delete),
            favoriteRowActions(LibraryItemKind.Place, false, true, true).overflow,
        )
        assertEquals(
            listOf(FavoriteRowAction.EditRoute, FavoriteRowAction.Rename, FavoriteRowAction.Delete),
            favoriteRowActions(LibraryItemKind.Route, false, true, true).overflow,
        )
    }

    @Test
    fun deletionExplainsThatOnlySyncedPointsAreDeletedFromTheCloud() {
        assertEquals(R.string.this_removes_the_saved_point_from_this_device, favoriteDeletionMessage(LibraryItemKind.Place, false))
        assertEquals(R.string.this_removes_the_saved_point_here_and_from_cloud_sync, favoriteDeletionMessage(LibraryItemKind.Place, true))
        assertEquals(R.string.this_removes_the_saved_route_from_this_device, favoriteDeletionMessage(LibraryItemKind.Route, false))
        assertEquals(R.string.favorites_delete_cloud_route, favoriteDeletionMessage(LibraryItemKind.Route, true))
    }

    @Test
    fun manualSortAddsPositionAwareReorderActions() {
        assertEquals(
            listOf(FavoriteRowAction.EditRoute, FavoriteRowAction.Rename, FavoriteRowAction.MoveDown, FavoriteRowAction.Delete),
            favoriteRowActions(LibraryItemKind.Route, true, false, true).overflow,
        )
        assertEquals(
            listOf(FavoriteRowAction.EditRoute, FavoriteRowAction.Rename, FavoriteRowAction.MoveUp, FavoriteRowAction.Delete),
            favoriteRowActions(LibraryItemKind.Route, true, true, false).overflow,
        )
        assertEquals(
            listOf(
                FavoriteRowAction.EditRoute,
                FavoriteRowAction.Rename,
                FavoriteRowAction.MoveUp,
                FavoriteRowAction.MoveDown,
                FavoriteRowAction.Delete,
            ),
            favoriteRowActions(LibraryItemKind.Route, true, true, true).overflow,
        )
    }
}
