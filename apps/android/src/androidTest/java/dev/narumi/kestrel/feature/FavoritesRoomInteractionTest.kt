package dev.narumi.kestrel.feature

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.room.Room
import dev.narumi.kestrel.core.data.StartupPreference
import dev.narumi.kestrel.core.i18n.appTestContext
import dev.narumi.kestrel.core.i18n.setAppContent
import dev.narumi.kestrel.core.library.LibraryItemWithContent
import dev.narumi.kestrel.core.library.LibraryRepository
import dev.narumi.kestrel.core.library.LibrarySummary
import dev.narumi.kestrel.core.library.buildRouteLibraryRows
import dev.narumi.kestrel.core.library.db.KestrelDatabase
import dev.narumi.kestrel.core.library.db.LibraryDao
import dev.narumi.kestrel.core.library.routePreviews
import dev.narumi.kestrel.core.library.toDomain
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.feature.favorites.FavoritesLibrary
import dev.narumi.kestrel.ui.components.LocalMapThumbnailsEnabled
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

class FavoritesRoomInteractionTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun scrollingChangesBoundRevisionsAndLeavingCancelsTheRoomObserver() {
        val queries = CopyOnWriteArrayList<List<Any?>>()
        val selections = CopyOnWriteArrayList<Any?>()
        val database =
            Room
                .inMemoryDatabaseBuilder(appTestContext, KestrelDatabase::class.java)
                .setQueryCallback({ sql, args ->
                    if ("FROM waypoints WHERE route_revision_id IN" in sql) queries.add(args.toList())
                    if ("FROM library_items WHERE id =" in sql) selections.add(args.single())
                }, { it.run() })
                .build()
        var shown by mutableStateOf(true)
        try {
            val dao = database.libraryDao()
            var id = 0
            val points = listOf(LatLng(0.0, 0.0), LatLng(0.0, 1.0))
            val rows = List(40) { buildRouteLibraryRows("R$it", points, 5.0, "Once", null, it, 0L) { "id-${id++}" } }
            runBlocking { rows.forEach { dao.insertRouteWithLibraryItem(it.route, it.revision, it.waypoints, it.item) } }
            val library = ObservedLibrary(dao)
            val applied = CopyOnWriteArrayList<String>()
            rule.setAppContent {
                if (shown) {
                    CompositionLocalProvider(LocalMapThumbnailsEnabled provides false) {
                        FavoritesLibrary(library, StartupPreference(), { applied.add(it.item.id) }, {})
                    }
                }
            }
            rule.waitUntil(5000) { queries.any { rows.first().revision.id in it } }
            assertTrue(queries.none { rows.last().revision.id in it })
            rule.onNode(hasScrollAction()).performScrollToIndex(rows.size)
            rule.waitUntil(5000) { queries.last().contains(rows.last().revision.id) && library.observers.get() == 1 }
            assertTrue(queries.all { it.size in 1..32 })
            assertTrue(rows.first().revision.id !in queries.last())
            assertTrue(selections.isEmpty())
            val targets = rows.takeLast(2)
            rule.onNodeWithText(targets.first().route.name).performClick()
            rule.waitUntil(5000) { library.firstRead.isCompleted }
            rule.onNodeWithText(targets.last().route.name).performClick()
            library.release.complete(Unit)
            rule.waitUntil(5000) { applied.isNotEmpty() }
            rule.runOnIdle {
                assertEquals(targets.map { it.item.id }, library.requests)
                // Room can reset the parent SELECT while it loads @Relation children.
                assertEquals(library.requests, selections.distinct())
                assertEquals(listOf(rows.last().item.id), applied)
                shown = false
            }
            rule.waitUntil(5000) { library.observers.get() == 0 }
        } finally {
            rule.runOnIdle { shown = false }
            rule.waitForIdle()
            database.close()
        }
    }

    private class ObservedLibrary(
        private val dao: LibraryDao,
    ) : LibraryRepository by RecordingLibrary() {
        val observers = AtomicInteger()
        val firstRead = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val requests = mutableListOf<String>()

        override val summaries =
            dao.observeLibrarySummaries().map { list ->
                list.map { LibrarySummary(it.item.toDomain(), null, it.route!!.toDomain(), it.pointCount) }
            }

        override fun observeRoutePreviews(
            revisionIds: List<String>,
            includePoints: Boolean,
        ) = dao
            .observeRoutePoints(revisionIds)
            .map { routePreviews(it, includePoints) }
            .onStart { observers.incrementAndGet() }
            .onCompletion { observers.decrementAndGet() }

        override suspend fun getItem(itemId: String): LibraryItemWithContent? {
            requests.add(itemId)
            val item = dao.getLibraryItem(itemId)?.toDomain()
            if (firstRead.complete(Unit)) release.await()
            return item
        }
    }
}
