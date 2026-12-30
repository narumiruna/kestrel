package dev.narumi.kestrel.core.library

import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.narumi.kestrel.core.library.db.KestrelDatabase
import dev.narumi.kestrel.core.location.LatLng
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(AndroidJUnit4::class)
class LibrarySummariesTest {
    @Test
    fun summariesDoNotFetchGeometryAndVisibleRevisionsRefresh() =
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val queries = CopyOnWriteArrayList<String>()
            val database =
                Room
                    .inMemoryDatabaseBuilder(context, KestrelDatabase::class.java)
                    .setQueryCallback({ sql, _ -> queries.add(sql) }, { it.run() })
                    .build()
            try {
                val dao = database.libraryDao()
                var nextId = 0
                val uuid = { "local-${nextId++}" }
                val summaries = dao.observeLibrarySummaries()
                assertTrue(summaries.first().isEmpty())
                val rows =
                    List(5) { index ->
                        buildRouteLibraryRows("Same", List(100) { LatLng(0.0, it / 100.0) }, 5.0, "Once", null, index, 0L, uuid)
                    }
                rows.reversed().forEach { dao.insertRouteWithLibraryItem(it.route, it.revision, it.waypoints.reversed(), it.item) }
                queries.clear()
                val records = summaries.first()
                assertEquals(rows.map { it.item.id }, records.map { it.item.id })
                assertTrue(records.all { it.pointCount == 100 })
                assertTrue(queries.none { it.contains("waypoints") && it.contains("lat") })
                val visible = dao.observeRoutePoints(rows.take(2).map { it.revision.id })
                val points = visible.first()
                assertEquals(200, points.size)
                assertEquals((0 until 100).toList(), points.filter { it.revisionId == rows[0].revision.id }.map { it.sequence })
                assertEquals(1, queries.count { it.contains("waypoints") && it.contains("lat") })
                val row = rows.first()
                withTimeout(5000) {
                    var updated = false
                    visible.first { current ->
                        if (!updated) {
                            updated = true
                            database.withTransaction {
                                dao.deleteWaypointsForRouteRevision(row.revision.id)
                                dao.insertWaypoints(row.waypoints.map { it.copy(lat = 1.0) })
                            }
                            false
                        } else {
                            current.any { it.lat == 1.0 }
                        }
                    }
                }
                assertEquals(
                    1.0,
                    dao
                        .getLibraryItem(row.item.id)!!
                        .route!!
                        .waypoints
                        .first()
                        .lat,
                    0.0,
                )
                dao.deleteRoute(row.route.id)
                assertEquals(4, summaries.first().size)
                assertEquals(100, visible.first().size)
            } finally {
                database.close()
            }
        }
}
