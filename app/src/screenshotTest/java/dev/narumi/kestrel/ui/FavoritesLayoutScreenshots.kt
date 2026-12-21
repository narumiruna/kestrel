package dev.narumi.kestrel.ui

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import dev.narumi.kestrel.core.data.FavoritesSortMode
import dev.narumi.kestrel.core.library.LibraryItem
import dev.narumi.kestrel.core.library.LibraryItemKind
import dev.narumi.kestrel.core.library.LibraryItemWithContent
import dev.narumi.kestrel.core.library.Place
import dev.narumi.kestrel.core.library.Route
import dev.narumi.kestrel.core.library.Waypoint
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.core.location.MovementEngine
import dev.narumi.kestrel.core.location.RuntimeState
import dev.narumi.kestrel.feature.favorites.FavoritesContent
import dev.narumi.kestrel.feature.favorites.FavoritesFilter
import dev.narumi.kestrel.ui.components.PlaybackStatusBar
import dev.narumi.kestrel.ui.theme.KestrelTheme

@PreviewTest
@Preview(name = "Favorites playing", widthDp = 360, heightDp = 560, showBackground = true)
@Preview(name = "Favorites playing dark", widthDp = 360, heightDp = 560, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Favorites playing narrow large text", widthDp = 320, heightDp = 480, fontScale = 1.5f)
@Preview(name = "Favorites playing tall", widthDp = 412, heightDp = 820, fontScale = 1.3f)
@Preview(name = "Favorites playing short landscape", widthDp = 600, heightDp = 240)
@Composable
fun FavoritesPlayingScreenshot() {
    KestrelTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize()) {
                FavoritesContent(
                    modifier = Modifier.weight(1f),
                    items = layoutPreviewItems,
                    visibleItems = layoutPreviewItems,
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
                    runtime =
                        RuntimeState.Route(
                            waypoints = listOf(LatLng(25.0, 121.0), LatLng(25.1, 121.1)),
                            speedKmh = 12.0,
                            mode = MovementEngine.Mode.Loop,
                            paused = false,
                            playbackId = "playing-route",
                        ),
                    busy = false,
                    error = null,
                    onViewMap = {},
                    onPause = {},
                    onResume = {},
                    onStop = {},
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }
    }
}

internal val layoutPreviewItems =
    listOf(
        LibraryItemWithContent(
            item = LibraryItem("route", kind = LibraryItemKind.Route, routeId = "r", sortOrder = 0, createdAt = 0, updatedAt = 0),
            name = "Saved point 1",
            kind = LibraryItemKind.Route,
            route = Route("r", name = "Saved point 1", defaultSpeedKmh = 12.0, mode = "Loop", currentRevisionId = "rev", createdAt = 0, updatedAt = 0),
            waypoints =
                listOf(
                    Waypoint("end", "rev", 2, 25.035, 121.566),
                    Waypoint("start", "rev", 0, 25.033, 121.564),
                    Waypoint("turn", "rev", 1, 25.035, 121.564),
                ),
        ),
    ) +
        List(10) { index ->
            LibraryItemWithContent(
                item =
                    LibraryItem(
                        id = "item-$index",
                        kind = LibraryItemKind.Place,
                        placeId = "place-$index",
                        sortOrder = index,
                        createdAt = 0,
                        updatedAt = 0,
                    ),
                name = if (index == 1) "Extended circuit • West entrance, community garden and riverside pavilion" else "Saved point ${index + 1}",
                kind = LibraryItemKind.Place,
                place =
                    Place(
                        id = "place-$index",
                        name = "Saved point ${index + 1}",
                        lat = 25.03398,
                        lng = 121.56454,
                        createdAt = 0,
                        updatedAt = 0,
                    ),
            )
        }
