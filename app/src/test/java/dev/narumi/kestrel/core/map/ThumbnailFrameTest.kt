package dev.narumi.kestrel.core.map

import dev.narumi.kestrel.core.library.LibraryItem
import dev.narumi.kestrel.core.library.LibraryItemKind
import dev.narumi.kestrel.core.library.LibraryItemWithContent
import dev.narumi.kestrel.core.library.Waypoint
import dev.narumi.kestrel.core.library.routeWaypoints
import dev.narumi.kestrel.core.location.LatLng
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThumbnailFrameTest {
    @Test
    fun invalidOrMissingTargetsDoNotRequestTiles() {
        assertNull(thumbnailFrame(emptyList(), 96, 96))
        assertNull(thumbnailFrame(listOf(LatLng(91.0, 0.0)), 96, 96))
        assertNull(thumbnailFrame(listOf(LatLng(Double.NaN, 0.0)), 96, 96))
        assertNull(thumbnailFrame(listOf(LatLng(1.0, 2.0)), 96, 0))
    }

    @Test
    fun pointAndRepeatedWaypointsStayCenteredAndBounded() {
        val point = LatLng(25.0, 121.0)
        val frame = requireNotNull(thumbnailFrame(listOf(point, point), 4096, 1024))
        assertEquals(512, frame.width)
        assertEquals(128, frame.height)
        assertEquals(15.0, frame.zoom, 0.0)
        assertEquals(25.0, frame.center.lat, 0.000001)
        assertEquals(List(2) { ThumbnailFrame.Pixel(256f, 64f) }, frame.line)
        assertNotEquals(frame, thumbnailFrame(listOf(point, point), 128, 512))
    }

    @Test
    fun sameNameAndChangedContentDoNotShareAnImage() {
        val route = route("a", 121.0)
        val other = route("b", 122.0)
        val frame = requireNotNull(thumbnailFrame(route.routeWaypoints(), 240, 96))
        assertEquals(1000, frame.line.size)
        assertTrue(frame.line.all { it.x in 0f..240f && it.y in 0f..96f })
        assertTrue(frame.line.zipWithNext().all { (a, b) -> a.x < b.x })
        assertNotEquals(frame, thumbnailFrame(other.routeWaypoints(), 240, 96))
        assertNotEquals(frame, thumbnailFrame(route.copy(waypoints = other.waypoints).routeWaypoints(), 240, 96))
    }

    @Test
    fun shortCrossingAtDatelineDoesNotZoomOutToTheWorld() {
        val points = listOf(LatLng(1.0, 179.99), LatLng(1.0, -179.99))
        val frame = requireNotNull(thumbnailFrame(points, 120, 72))
        assertEquals(180.0, frame.center.lng, 0.000001)
        assertTrue(frame.zoom > 10)
        assertTrue(frame.line.first().x < frame.line.last().x)
    }

    @Test
    fun leavingViewportCancelsNativeWorkAndLateCallbackCannotReplaceTheNextRow() =
        runBlocking {
            var cancelled = 0
            var image: String? = null
            lateinit var deliverOld: (String?) -> Unit
            val offscreen =
                launch(start = CoroutineStart.UNDISPATCHED) {
                    image = awaitSnapshot({ cancelled++ }) { deliverOld = it }
                }
            offscreen.cancelAndJoin()
            image = awaitSnapshot({ cancelled++ }) { it("new row") }
            deliverOld("stale")
            assertEquals("new row", image)
            assertEquals(1, cancelled)
            assertNull(awaitSnapshot<String>({ cancelled++ }) { it(null) })
            assertEquals(1, cancelled)
        }

    private fun route(
        id: String,
        longitude: Double,
    ) = LibraryItemWithContent(
        item = LibraryItem(id, kind = LibraryItemKind.Route, sortOrder = 0, createdAt = 0, updatedAt = 0),
        name = "Same name",
        kind = LibraryItemKind.Route,
        waypoints = (999 downTo 0).map { Waypoint("wp-$it", "rev-$id", it, 25.0, longitude + it * 0.00001) },
    )
}
