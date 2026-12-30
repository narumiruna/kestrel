package dev.narumi.kestrel.feature.favorites

import dev.narumi.kestrel.core.data.FavoritesSortMode
import dev.narumi.kestrel.core.library.LibraryItem
import dev.narumi.kestrel.core.library.LibraryItemKind
import dev.narumi.kestrel.core.library.LibraryItemWithContent
import dev.narumi.kestrel.core.library.Place
import dev.narumi.kestrel.core.library.Waypoint
import dev.narumi.kestrel.core.library.globalIndexIn
import dev.narumi.kestrel.core.location.LatLng
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class FavoritesSearchTest {
    private val items =
        listOf(
            favorite("point-1", "Taipei 101", LibraryItemKind.Place, 0, 20),
            favorite("route-1", "Taipei walk", LibraryItemKind.Route, 1, 30),
            favorite("point-2", "台北車站", LibraryItemKind.Place, 2, 10),
            favorite("point-3", "Taipei 101", LibraryItemKind.Place, 3, null),
        )

    @Test
    fun searchTrimsWhitespaceAndIgnoresCase() {
        assertEquals(listOf("point-1", "route-1", "point-3"), search("  TAIPEI  "))
    }

    @Test
    fun queryAndTypeFilterApplyTogether() {
        assertEquals(listOf("route-1"), search("taipei", FavoritesFilter.Routes))
        assertEquals(listOf("point-1", "point-3"), search("taipei", FavoritesFilter.Points))
    }

    @Test
    fun blankQueryKeepsTheWholeLibraryInTheSelectedOrder() {
        assertEquals(items.map { it.item.id }, search("  "))
        assertEquals(
            listOf("route-1", "point-1", "point-2", "point-3"),
            search("", sortMode = FavoritesSortMode.Mode.Recent),
        )
    }

    @Test
    fun searchSupportsNonLatinNamesAndNoMatches() {
        assertEquals(listOf("point-2"), search("台北"))
        assertEquals(emptyList<String>(), search("missing"))
        assertEquals(emptyList<String>(), search("台北", FavoritesFilter.Routes))
    }

    @Test
    fun duplicateNamesKeepTheirStableIdentitiesAndSortOrder() {
        assertEquals(
            listOf("point-1", "point-3", "route-1"),
            search("taipei", sortMode = FavoritesSortMode.Mode.Alphabetical),
        )
    }

    @Test
    fun filteredNeighborsResolveToOriginalIndicesForManualReordering() {
        val visible = visibleFavorites(items, "101", FavoritesFilter.All, FavoritesSortMode.Mode.Manual)
        assertEquals(0, visible.first().globalIndexIn(items))
        assertEquals(3, visible.last().globalIndexIn(items))
        assertEquals(listOf("point-1", "route-1", "point-2", "point-3"), items.map { it.item.id })
    }

    @Test
    fun clearingQueryAndFilterRestoresAllItems() {
        assertEquals(emptyList<String>(), search("missing", FavoritesFilter.Routes))
        assertEquals(items.map { it.item.id }, search("", FavoritesFilter.All))
        assertEquals(
            emptyList<LibraryItemWithContent>(),
            visibleFavorites(emptyList(), "", FavoritesFilter.All, FavoritesSortMode.Mode.Manual),
        )
    }

    @Test
    fun recentRoutesWithMatchingNamesKeepLastUsedOrderThenStableIds() {
        val routes =
            listOf(
                favorite("z", "信義", LibraryItemKind.Route, 0, 8),
                favorite("x", "信義", LibraryItemKind.Place, 1, 12),
                favorite("b", "信義", LibraryItemKind.Route, 2, 9),
                favorite("a", "信義", LibraryItemKind.Route, 3, 9),
                favorite("c", "信義", LibraryItemKind.Route, 4, null),
                favorite("y", "台北", LibraryItemKind.Route, 5, 10),
            )
        val results = visibleFavorites(routes, " 信義 ", FavoritesFilter.Routes, FavoritesSortMode.Mode.Recent, Locale.TAIWAN)
        assertEquals(listOf("a", "b", "z", "c"), results.map { it.item.id })
    }

    @Test
    fun alphabeticalOrderUsesTheRequestedLocale() {
        val names =
            listOf(
                favorite("a", "Åland", LibraryItemKind.Place, 0, null),
                favorite("z", "Zürich", LibraryItemKind.Route, 1, null),
            )

        fun sorted(locale: Locale) = visibleFavorites(names, "", FavoritesFilter.All, FavoritesSortMode.Mode.Alphabetical, locale).map { it.item.id }

        assertEquals(listOf("a", "z"), sorted(Locale.GERMAN))
        assertEquals(listOf("z", "a"), sorted(Locale.forLanguageTag("sv")))
    }

    @Test
    fun sameNameAndUpdatedPointsUseCurrentCoordinatesRatherThanNameOrIdAsGeometry() {
        val place = Place(id = "p", name = "Taipei 101", lat = 25.0, lng = 121.0, createdAt = 0, updatedAt = 0)
        val original = items.first().copy(place = place)
        val other = items.last().copy(place = place.copy(id = "q", lng = 122.0))
        val updated = original.copy(place = place.copy(lat = 26.0))
        assertEquals(listOf(LatLng(25.0, 121.0)), original.favoritePoints())
        assertEquals(listOf(LatLng(25.0, 122.0)), other.favoritePoints())
        assertEquals(listOf(LatLng(26.0, 121.0)), updated.favoritePoints())
        assertEquals(emptyList<LatLng>(), items.first().favoritePoints())
    }

    @Test
    fun thumbnailAndDistanceFollowWaypointSequenceWithoutReorderingTheSource() {
        val waypoints = (999 downTo 0).map { Waypoint("w$it", "revision", it, 0.0, it / 1000.0) }
        val route = items[1].copy(waypoints = waypoints.drop(1) + waypoints.first())
        val points = route.favoritePoints()
        assertEquals((0..999).map { LatLng(0.0, it / 1000.0) }, points)
        assertEquals(111084.0, favoriteDistanceMeters(points), 2.0)
        assertEquals(favoriteDistanceMeters(points), route.favoriteDistanceMeters(), 0.0)
        val ordered = route.copy(waypoints = waypoints.reversed())
        assertEquals(favoriteDistanceMeters(points), ordered.favoriteDistanceMeters(), 0.0)
        assertEquals(0.0, route.copy(waypoints = emptyList()).favoriteDistanceMeters(), 0.0)
        assertEquals(998, route.waypoints.first().sequence)
        assertEquals(0.0, favoriteDistanceMeters(emptyList()), 0.0)
    }

    private fun search(
        query: String,
        filter: FavoritesFilter = FavoritesFilter.All,
        sortMode: FavoritesSortMode.Mode = FavoritesSortMode.Mode.Manual,
    ): List<String> = visibleFavorites(items, query, filter, sortMode).map { it.item.id }

    private fun favorite(
        id: String,
        name: String,
        kind: LibraryItemKind,
        order: Int,
        lastUsedAt: Long?,
    ) = LibraryItemWithContent(
        item =
            LibraryItem(
                id = id,
                kind = kind,
                sortOrder = order,
                lastUsedAt = lastUsedAt,
                createdAt = 0,
                updatedAt = 0,
            ),
        name = name,
        kind = kind,
    )
}
