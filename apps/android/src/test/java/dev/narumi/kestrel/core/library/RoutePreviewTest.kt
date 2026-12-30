package dev.narumi.kestrel.core.library

import dev.narumi.kestrel.core.library.db.RoutePoint
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.core.location.haversineMeters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutePreviewTest {
    private val rows =
        listOf(
            RoutePoint("a", 0, 0.0, 179.99),
            RoutePoint("a", 1, 0.0, -179.99),
            RoutePoint("a", 2, 0.0, -179.99),
            RoutePoint("b", 0, 45.0, 0.0),
        )

    @Test
    fun thumbnailsOffRetainOnlyDistancesAndNeverConnectRevisions() {
        val result = routePreviews(rows, includePoints = false)
        assertEquals(setOf("a", "b"), result.keys)
        assertTrue(result.values.all { it.points.isEmpty() })
        assertEquals(haversineMeters(0.0, 179.99, 0.0, -179.99), result.getValue("a").meters, 0.0)
        assertEquals(0.0, result.getValue("b").meters, 0.0)
        assertTrue(routePreviews(emptyList(), true).isEmpty())
    }

    @Test
    fun geometryFollowsSequenceIncludingRepeatedPointsAndSameRevisionUpdates() {
        val before = routePreviews(rows, true).getValue("a")
        assertEquals(rows.take(3).map { LatLng(it.lat, it.lng) }, before.points)
        val after = routePreviews(rows.drop(1), true).getValue("a")
        assertEquals(before.points.drop(1), after.points)
        assertEquals(0.0, after.meters, 0.0)
        assertEquals(before.meters, routePreviews(rows, false).getValue("a").meters, 0.0)
    }
}
