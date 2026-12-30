package dev.narumi.kestrel.feature.map

import dev.narumi.kestrel.core.location.LatLng
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class RoutePreviewCameraTest {
    @Test
    fun fitsBothEndsInsteadOfCenteringOnFirstPoint() {
        val points = listOf(LatLng(25.0, 121.0), LatLng(25.0, 121.06))
        val camera = requireNotNull(routePreviewCamera(points, 360, 470))
        assertEquals(121.03, camera.lng, 0.000001)
        val width = 512.0 * Math.pow(2.0, camera.zoom) * 0.06 / 360.0
        assertEquals(264.0, width, 0.01)
        assertTrue(camera.zoom < requireNotNull(routePreviewCamera(points, 720, 470)).zoom)
    }

    @Test
    fun includesNearbyPlaybackWithoutLosingADistantPreview() {
        val draft = listOf(LatLng(25.03, 121.52), LatLng(25.03, 121.54))
        val nearby = listOf(LatLng(25.02, 121.53), LatLng(25.03, 121.53))
        val target = requireNotNull(routePreviewCamera(draft, 380, 450, nearby))
        assertEquals(25.025, target.lat, 0.000001)
        val distant = listOf(LatLng(35.0, 140.0), LatLng(35.2, 140.0))
        assertEquals(routePreviewCamera(draft, 380, 450), routePreviewCamera(draft, 380, 450, distant))
    }

    @Test
    fun takesShortPathAndKeepsRepeatedPointsFinite() {
        val point = LatLng(25.0, 179.99)
        val camera = requireNotNull(routePreviewCamera(listOf(point, LatLng(25.0, -179.99)), 320, 200))
        assertEquals(180.0, abs(camera.lng), 0.000001)
        assertEquals(15.0, requireNotNull(routePreviewCamera(listOf(point, point), 360, 470)).zoom, 0.0)
        assertNull(routePreviewCamera(emptyList(), 360, 470))
        assertNull(routePreviewCamera(listOf(point), 0, 0))
    }
}
