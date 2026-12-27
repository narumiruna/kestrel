package dev.narumi.kestrel.core.library

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.narumi.kestrel.core.library.db.KestrelDatabase
import dev.narumi.kestrel.core.location.LatLng
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryLabelsTest {
    @Test
    fun selectedLabelsFollowItemIdsAcrossRenamesAndRemoval() =
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val database = Room.inMemoryDatabaseBuilder(context, KestrelDatabase::class.java).build()
            try {
                val dao = database.libraryDao()
                var nextId = 0
                val uuid = { "local-${nextId++}" }
                val place = buildPlaceLibraryRows("Same", 25.0, 121.0, null, emptyList(), 0, 1L, uuid)
                val route =
                    buildRouteLibraryRows(
                        name = "Same",
                        waypoints = List(1000) { LatLng(25.0, 121.0 + it * 0.00001) },
                        defaultSpeedKmh = 5.0,
                        mode = "Once",
                        description = null,
                        sortOrder = 1,
                        now = 1L,
                        uuidFactory = uuid,
                    )
                dao.insertPlaceWithLibraryItem(place.place, place.item)
                dao.insertRouteWithLibraryItem(route.route, route.revision, route.waypoints, route.item)
                assertEquals(2, dao.countLibraryItems())
                val pointLabel = LibraryItemLabel(place.item.id, "Same", LibraryItemKind.Place)
                val routeLabel = LibraryItemLabel(route.item.id, "Same", LibraryItemKind.Route)
                val selected = dao.observeLibraryItemLabels(listOf(place.item.id, route.item.id))
                assertEquals(setOf(pointLabel, routeLabel), selected.first().toSet())
                assertEquals(listOf(routeLabel), dao.observeLibraryItemLabels(listOf(route.item.id, "missing")).first())
                dao.renameRoute(route.route.id, "Updated", 2L)
                dao.deletePlace(place.place.id)
                assertEquals(listOf(routeLabel.copy(name = "Updated")), selected.first())
                assertEquals(1, dao.countLibraryItems())
            } finally {
                database.close()
            }
        }
}
