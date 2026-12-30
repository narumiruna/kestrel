package dev.narumi.kestrel.feature.favorites

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import dev.narumi.kestrel.core.library.LibraryEntry
import dev.narumi.kestrel.core.library.LibraryItemWithContent
import dev.narumi.kestrel.core.library.LibraryReader
import dev.narumi.kestrel.core.library.RoutePreview
import dev.narumi.kestrel.core.location.LatLng
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

internal fun LibraryEntry.rowKey() = "favorite:${item.id}"

private const val ROUTES_PER_BATCH = 32

@OptIn(ExperimentalCoroutinesApi::class)
internal fun Flow<List<String>>.visiblePreviews(
    includePoints: Boolean,
    observe: (List<String>, Boolean) -> Flow<Map<String, RoutePreview>>,
): Flow<Map<String, RoutePreview>> =
    flatMapLatest { visible ->
        val ids = visible.distinct()
        when {
            ids.isEmpty() -> {
                flowOf(emptyMap())
            }

            ids.size <= ROUTES_PER_BATCH -> {
                observe(ids, includePoints)
            }

            else -> {
                combine(ids.chunked(ROUTES_PER_BATCH).map { observe(it, includePoints) }) { batches ->
                    buildMap { batches.forEach { putAll(it) } }
                }
            }
        }
    }.buffer(0)

@Composable
internal fun visibleRoutes(
    reader: LibraryReader?,
    entries: List<LibraryEntry>,
    state: LazyListState,
    includePoints: Boolean,
): Map<String, RoutePreview> {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    if (reader == null || entries.isEmpty() || !lifecycle.isAtLeast(Lifecycle.State.STARTED)) return emptyMap()
    val revisions = remember(entries) { entries.associate { it.rowKey() to it.route?.currentRevisionId } }
    val previews =
        remember(reader, revisions, state, includePoints) {
            snapshotFlow {
                state.layoutInfo.visibleItemsInfo.mapNotNull { revisions[it.key] }
            }.visiblePreviews(includePoints, reader::observeRoutePreviews)
        }
    return key(reader, revisions, includePoints) { previews.collectAsStateWithLifecycle(emptyMap()).value }
}

internal fun LibraryEntry.previewDistance(preview: RoutePreview?): Double? =
    when {
        this is LibraryItemWithContent -> favoriteDistanceMeters()
        pointCount < 2 -> 0.0
        else -> preview?.meters
    }

internal fun LibraryEntry.thumbnailPoints(preview: RoutePreview?): List<LatLng> =
    when (this) {
        is LibraryItemWithContent -> favoritePoints()
        else -> place?.let { listOf(LatLng(it.lat, it.lng)) } ?: preview?.points.orEmpty()
    }
