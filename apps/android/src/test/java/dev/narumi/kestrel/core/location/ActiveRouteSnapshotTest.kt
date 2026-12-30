package dev.narumi.kestrel.core.location

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class ActiveRouteSnapshotTest {
    private val points = listOf(LatLng(0.0, 0.0), LatLng(0.0, 0.001))
    private val length = haversineMeters(points.first(), points.last())

    @Test
    fun pushedProgressChangesWithoutChangingRuntimeOrEarlierSamples() {
        val route = route()
        val runtime = route.toRuntimeState(paused = false)
        val start = route.toProgress()
        route.engine.advance(0.25)
        val pushed = route.progressAfterPush(start)
        assertEquals(RouteProgress(runtime.playbackId, 0f), start)
        assertEquals(RouteProgress(runtime.playbackId, 0.25f), pushed)
        assertEquals(runtime, route.toRuntimeState(paused = false))

        val updated = route.withSettings(route.playbackId, speedKmh = 18.0, mode = null)
        assertEquals(pushed, updated.toProgress())
        updated.engine.advance(1.0)
        assertEquals(RouteProgress(runtime.playbackId, (0.25 + 5.0 / length).toFloat()), updated.progressAfterPush(pushed))
    }

    @Test
    fun restoredReversePlaybackReportsPositionAndRejectsLateSamplesFromTheOriginal() {
        val original = route()
        original.engine.advance(1.25)
        val saved = original.toRouteState()
        val restored = route(saved.progressMeters, saved.forward)
        val current = restored.toProgress()
        assertNotEquals(original.playbackId, restored.playbackId)
        assertEquals(RouteProgress(restored.playbackId, 0.75f), current)

        original.engine.advance(0.5)
        assertSame(current, original.progressAfterPush(current))
        assertNull(original.progressAfterPush(null))
        restored.engine.advance(0.25)
        assertEquals(RouteProgress(restored.playbackId, 0.5f), restored.progressAfterPush(current))
    }

    @Test
    fun zeroLengthRouteDoesNotPublishAnArtificialStartOrFinish() {
        val repeated = listOf(points.first(), points.first())
        val engine = MovementEngine(repeated, speedMps = 1.0)
        val route = ActiveRouteSnapshot.create(engine, repeated, 3.6, MovementEngine.Mode.Once)
        assertNull(route.toProgress())
        engine.advance(1.0)
        assertNull(route.progressAfterPush(null))
    }

    private fun route(
        progressMeters: Double = 0.0,
        forward: Boolean = true,
    ): ActiveRouteSnapshot {
        val mode = MovementEngine.Mode.PingPong
        val engine = MovementEngine(points, length, mode, progressMeters, forward)
        return ActiveRouteSnapshot.create(engine, points, length * 3.6, mode)
    }

    @Test
    fun buildsConsistentRouteStateFromCapturedRoute() {
        val originalStart = LatLng(25.0, 121.0)
        val originalEnd = LatLng(25.1, 121.1)
        val waypoints = mutableListOf(originalStart, originalEnd)
        val engine =
            MovementEngine(
                waypoints = waypoints,
                speedMps = 5.0,
                mode = MovementEngine.Mode.Loop,
            )
        val snapshot =
            ActiveRouteSnapshot.create(
                engine = engine,
                waypoints = waypoints,
                speedKmh = 18.0,
                mode = MovementEngine.Mode.Loop,
            )

        waypoints[0] = LatLng(0.0, 0.0)
        val first = snapshot.toRouteState(progressMeters = 12.5, forward = false)
        val second = snapshot.toRouteState(progressMeters = 25.0, forward = true)

        assertSame(engine, snapshot.engine)
        assertArrayEquals(doubleArrayOf(originalStart.lat, originalEnd.lat), first.lats, 0.0)
        assertArrayEquals(doubleArrayOf(originalStart.lng, originalEnd.lng), first.lngs, 0.0)
        assertEquals(18.0, first.speedKmh, 0.0)
        assertEquals(MovementEngine.Mode.Loop.name, first.mode)
        assertEquals(12.5, first.progressMeters, 0.0)
        assertEquals(false, first.forward)
        assertSame(first.lats, second.lats)
        assertSame(first.lngs, second.lngs)
    }
}
