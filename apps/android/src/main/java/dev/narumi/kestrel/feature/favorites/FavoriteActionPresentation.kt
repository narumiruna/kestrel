package dev.narumi.kestrel.feature.favorites

import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.data.FavoritesSortMode
import dev.narumi.kestrel.core.i18n.UiMessage
import dev.narumi.kestrel.core.library.LibraryEntry
import dev.narumi.kestrel.core.library.LibraryItemKind
import dev.narumi.kestrel.core.library.LibraryItemWithContent
import dev.narumi.kestrel.core.library.orderedWaypoints
import dev.narumi.kestrel.core.library.primaryPoint
import dev.narumi.kestrel.core.library.routeWaypoints
import dev.narumi.kestrel.core.library.sortedFor
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.core.location.haversineMeters

internal enum class FavoritesFilter { All, Points, Routes }

internal fun FavoritesFilter.includes(kind: LibraryItemKind): Boolean =
    when (this) {
        FavoritesFilter.All -> true
        FavoritesFilter.Points -> kind == LibraryItemKind.Place
        FavoritesFilter.Routes -> kind == LibraryItemKind.Route
    }

internal fun visibleFavorites(
    items: List<LibraryEntry>,
    query: String,
    filter: FavoritesFilter,
    sortMode: FavoritesSortMode.Mode,
    locale: java.util.Locale = java.util.Locale.getDefault(),
): List<LibraryEntry> {
    val search = query.trim()
    if (search.isEmpty() && filter == FavoritesFilter.All) return items.sortedFor(sortMode, locale)
    return items
        .filter { filter.includes(it.kind) && it.name.contains(search, ignoreCase = true) }
        .sortedFor(sortMode, locale)
}

internal fun LibraryItemWithContent.favoritePoints(): List<LatLng> =
    when (kind) {
        LibraryItemKind.Place -> listOfNotNull(primaryPoint())
        LibraryItemKind.Route -> routeWaypoints()
    }

internal fun LibraryItemWithContent.favoriteDistanceMeters(): Double {
    val points = orderedWaypoints()
    return (1 until points.size).sumOf { index ->
        val start = points[index - 1]
        val end = points[index]
        haversineMeters(start.lat, start.lng, end.lat, end.lng)
    }
}

internal fun favoriteDistanceMeters(points: List<LatLng>): Double = (1 until points.size).sumOf { haversineMeters(points[it - 1], points[it]) }

internal fun favoriteDeletionMessage(
    kind: LibraryItemKind,
    synced: Boolean,
): Int =
    when (kind) {
        LibraryItemKind.Place -> {
            if (synced) R.string.this_removes_the_saved_point_here_and_from_cloud_sync else R.string.this_removes_the_saved_point_from_this_device
        }

        LibraryItemKind.Route -> {
            if (synced) R.string.favorites_delete_cloud_route else R.string.this_removes_the_saved_route_from_this_device
        }
    }

internal enum class FavoriteRowAction {
    Apply,
    EditCoordinates,
    EditRoute,
    Rename,
    MoveUp,
    MoveDown,
    Delete,
}

internal data class FavoriteRowActions(
    val direct: List<FavoriteRowAction>,
    val overflow: List<FavoriteRowAction>,
)

internal fun favoriteRowActions(
    kind: LibraryItemKind,
    canReorder: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
): FavoriteRowActions =
    FavoriteRowActions(
        direct = listOf(FavoriteRowAction.Apply),
        overflow =
            buildList {
                add(if (kind == LibraryItemKind.Place) FavoriteRowAction.EditCoordinates else FavoriteRowAction.EditRoute)
                add(FavoriteRowAction.Rename)
                if (canReorder && canMoveUp) add(FavoriteRowAction.MoveUp)
                if (canReorder && canMoveDown) add(FavoriteRowAction.MoveDown)
                add(FavoriteRowAction.Delete)
            },
    )

internal fun FavoriteRowAction.label(): Int =
    when (this) {
        FavoriteRowAction.Apply -> R.string.preview_on_map
        FavoriteRowAction.EditCoordinates -> R.string.edit_coordinates
        FavoriteRowAction.EditRoute -> R.string.edit_route
        FavoriteRowAction.Rename -> R.string.rename
        FavoriteRowAction.MoveUp -> R.string.move_up
        FavoriteRowAction.MoveDown -> R.string.move_down
        FavoriteRowAction.Delete -> R.string.delete
    }

internal fun FavoritesFilter.label(): Int =
    when (this) {
        FavoritesFilter.All -> R.string.filter_all
        FavoritesFilter.Points -> R.string.favorites_filter_places
        FavoritesFilter.Routes -> R.string.filter_routes
    }

internal fun favoriteMoreActionsLabel(name: String): UiMessage = UiMessage(R.string.more_actions_for, listOf(name))
