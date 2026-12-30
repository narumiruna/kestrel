package dev.narumi.kestrel.feature.favorites

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.data.FavoritesSortMode
import dev.narumi.kestrel.core.library.LibraryEntry
import dev.narumi.kestrel.core.library.LibraryReader
import dev.narumi.kestrel.ui.components.KestrelEmptyState
import dev.narumi.kestrel.ui.components.KestrelIcons
import dev.narumi.kestrel.ui.components.MapThumbnailCredit
import dev.narumi.kestrel.ui.components.rememberThumbnailRenderer

@Suppress("LongParameterList", "LongMethod")
@Composable
internal fun FavoritesContent(
    items: List<LibraryEntry>,
    visibleItems: List<LibraryEntry>,
    loading: Boolean,
    query: String,
    selectedFilter: FavoritesFilter,
    sortMode: FavoritesSortMode.Mode,
    operationMessage: String?,
    operationError: String?,
    operationBusy: Boolean,
    onQueryChange: (String) -> Unit,
    onFilterChange: (FavoritesFilter) -> Unit,
    onSortModeChange: (FavoritesSortMode.Mode) -> Unit,
    onClearFilters: () -> Unit,
    onChooseOnMap: () -> Unit,
    onApply: (LibraryEntry) -> Unit,
    onRename: (LibraryEntry) -> Unit,
    onEdit: (LibraryEntry) -> Unit,
    onMove: (LibraryEntry, Int) -> Unit,
    onDelete: (LibraryEntry) -> Unit,
    modifier: Modifier = Modifier,
    activeItemId: String? = null,
    reader: LibraryReader? = null,
) {
    val resources = LocalResources.current
    var searching by rememberSaveable { mutableStateOf(false) }
    val searchExpanded = searching || query.isNotEmpty()

    fun closeSearch() {
        searching = false
        onQueryChange("")
    }

    BackHandler(enabled = searchExpanded && !loading && items.isNotEmpty()) { closeSearch() }
    val renderer = if (!loading && visibleItems.isNotEmpty()) rememberThumbnailRenderer() else null
    val listState = rememberFavoritesListState(loading)
    val previews = visibleRoutes(reader, visibleItems, listState, renderer != null)
    val indicesById =
        remember(items) {
            buildMap(items.size) {
                items.forEachIndexed { index, item -> put(item.item.id, index) }
            }
        }
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 13.dp),
            ) {
                item(key = "header") {
                    if (loading || items.isEmpty()) {
                        FavoritesHeading(resultCount = 0, totalCount = if (loading) null else 0)
                        Text(
                            text = resources.getString(R.string.your_places_your_next_route),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.favoritesMuted,
                        )
                    } else {
                        FavoritesToolbar(
                            query = query,
                            searchExpanded = searchExpanded,
                            onToggleSearch = { if (searchExpanded) closeSearch() else searching = true },
                            selectedFilter = selectedFilter,
                            sortMode = sortMode,
                            resultCount = visibleItems.size,
                            totalCount = items.size,
                            busy = operationBusy,
                            onQueryChange = {
                                searching = true
                                onQueryChange(it)
                            },
                            onFilterChange = onFilterChange,
                            onSortModeChange = onSortModeChange,
                        )
                    }
                }
                when {
                    loading -> {
                        item(key = "loading") { FavoritesLoading() }
                    }

                    items.isEmpty() -> {
                        item(key = "empty") {
                            FavoritesEmptyResults(emptyLibrary = true, onAction = onChooseOnMap)
                        }
                    }

                    visibleItems.isEmpty() -> {
                        item(key = "no-matches") {
                            FavoritesEmptyResults(emptyLibrary = false) {
                                searching = false
                                onClearFilters()
                            }
                        }
                    }

                    else -> {
                        itemsIndexed(visibleItems, key = { _, item -> item.rowKey() }) { index, item ->
                            val previousIndex =
                                visibleItems
                                    .getOrNull(index - 1)
                                    ?.item
                                    ?.id
                                    ?.let(indicesById::get)
                            val nextIndex =
                                visibleItems
                                    .getOrNull(index + 1)
                                    ?.item
                                    ?.id
                                    ?.let(indicesById::get)
                            FavoriteRow(
                                item = item,
                                renderer = renderer,
                                preview = previews[item.route?.currentRevisionId],
                                playing = item.item.id == activeItemId,
                                enabled = !operationBusy,
                                canReorder = sortMode == FavoritesSortMode.Mode.Manual,
                                canMoveUp = previousIndex != null,
                                canMoveDown = nextIndex != null,
                                onApply = { onApply(item) },
                                onRename = { onRename(item) },
                                onEdit = { onEdit(item) },
                                onMoveUp = { previousIndex?.let { onMove(item, it) } },
                                onMoveDown = { nextIndex?.let { onMove(item, it) } },
                                onDelete = { onDelete(item) },
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.favoritesDivider)
                        }
                    }
                }
            }
            if (!loading && visibleItems.isNotEmpty()) {
                MapThumbnailCredit(modifier = Modifier.align(Alignment.CenterHorizontally))
            }
            FavoritesFeedback(
                message = operationError ?: operationMessage,
                isError = operationError != null,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun rememberFavoritesListState(loading: Boolean): LazyListState {
    val saved = rememberLazyListState()
    // Measuring just the loading rows would clamp the restored scroll position to the top.
    return if (loading) remember { LazyListState() } else saved
}

@Composable
private fun FavoritesFeedback(
    message: String?,
    isError: Boolean,
    modifier: Modifier = Modifier,
) {
    val hostState = remember { SnackbarHostState() }
    LaunchedEffect(message, isError) {
        hostState.currentSnackbarData?.dismiss()
        message?.let {
            hostState.showSnackbar(
                message = it,
                withDismissAction = true,
                duration = if (isError) SnackbarDuration.Indefinite else SnackbarDuration.Short,
            )
        }
    }
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        Snackbar(
            snackbarData = data,
            modifier =
                Modifier.padding(16.dp).semantics {
                    liveRegion = if (isError) LiveRegionMode.Assertive else LiveRegionMode.Polite
                },
        )
    }
}

@Composable
private fun FavoritesLoading() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CircularProgressIndicator()
        Text(stringResource(R.string.loading_favorites))
    }
}

@Composable
private fun FavoritesEmptyResults(
    emptyLibrary: Boolean,
    onAction: () -> Unit,
) {
    val resources = LocalResources.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        KestrelEmptyState(
            icon = if (emptyLibrary) KestrelIcons.FavoriteOutlined else KestrelIcons.Search,
            title = if (emptyLibrary) resources.getString(R.string.no_favorites_yet) else resources.getString(R.string.no_matching_favorites),
            message =
                if (emptyLibrary) {
                    resources.getString(R.string.choose_a_point_or_route_on_the_map_then_save_its_preview)
                } else {
                    resources.getString(R.string.try_another_name_or_clear_your_search_and_filters)
                },
        )
        Button(onClick = onAction) {
            Text(if (emptyLibrary) resources.getString(R.string.choose_on_map) else resources.getString(R.string.clear_search_and_filters))
        }
    }
}
