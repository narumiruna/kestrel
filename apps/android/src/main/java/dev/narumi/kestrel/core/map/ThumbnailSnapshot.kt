package dev.narumi.kestrel.core.map

import android.content.Context
import android.graphics.Bitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.android.MapLibre
import org.maplibre.android.WellKnownTileServer
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.Style
import org.maplibre.android.snapshotter.MapSnapshotter
import kotlin.coroutines.resume

// A snapshotter owns a native rendering thread and graphics context. Share one per visible surface.
internal class ThumbnailRenderer(
    private val context: Context,
    scope: CoroutineScope,
) {
    private val slot = SnapshotSlot<MapSnapshotter>(scope)

    suspend fun snapshot(frame: ThumbnailFrame): Bitmap? =
        slot.render({ create(frame) }) { snapshotter ->
            val position =
                CameraPosition
                    .Builder()
                    .target(LatLng(frame.center.lat, frame.center.lng))
                    .zoom(frame.zoom)
                    .build()
            snapshotter.setSize(frame.width, frame.height)
            snapshotter.setCameraPosition(position)
            awaitSnapshot(snapshotter::cancel) { finish ->
                snapshotter.start({ finish(it.bitmap) }, { finish(null) })
            }
        }

    fun clear() = slot.clear()

    private fun create(frame: ThumbnailFrame): MapSnapshotter {
        MapLibre.getInstance(context, null, WellKnownTileServer.MapLibre)
        // The containing list or comparison shows a single visible, linked attribution.
        val options =
            MapSnapshotter
                .Options(frame.width, frame.height)
                .withStyleBuilder(Style.Builder().fromJson(OSM_RASTER_STYLE_JSON))
                .withLogo(false)
                .withAttribution(false)
        return MapSnapshotter(context, options)
    }
}

// Confined to the UI thread. A row owns its place in the queue; the surface owns the active render.
internal class SnapshotSlot<T : Any>(
    private val scope: CoroutineScope,
) {
    private val mutex = Mutex()
    private var cached: T? = null
    private var active: Job? = null

    suspend fun <R : Any> render(
        create: () -> T,
        block: suspend (T) -> R?,
    ): R? {
        mutex.lock()
        // Scrolling a row offscreen drops the result without tearing down a running native renderer.
        val request =
            scope.async {
                try {
                    val renderer = cached ?: create()
                    cached = null
                    withTimeoutOrNull(10_000L) {
                        val result = block(renderer)
                        // MapLibre resets both success and error callbacks. A tile error need not create a new thread.
                        cached = renderer
                        result
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: IllegalStateException) {
                    cached = null
                    null
                }
            }
        active = request
        request.invokeOnCompletion { error ->
            // A canceled native request can still post a callback. Never reuse that renderer.
            if (error != null) cached = null
            active = null
            mutex.unlock()
        }
        return request.await()
    }

    fun clear() {
        cached = null
        active?.cancel()
    }
}

// The snapshotter must be cancelled on its creating thread, even if the waiting job
// was cancelled elsewhere. Completed snapshots reset their own callbacks.
internal suspend fun <T> awaitSnapshot(
    cancel: () -> Unit,
    start: ((T?) -> Unit) -> Unit,
): T? {
    var finished = false
    try {
        return suspendCancellableCoroutine { continuation ->
            start { result ->
                if (continuation.isActive && !finished) {
                    finished = true
                    continuation.resume(result)
                }
            }
        }
    } finally {
        if (!finished) cancel()
    }
}
