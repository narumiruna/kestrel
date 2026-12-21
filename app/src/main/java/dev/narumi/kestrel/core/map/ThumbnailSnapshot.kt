package dev.narumi.kestrel.core.map

import android.content.Context
import android.graphics.Bitmap
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import org.maplibre.android.MapLibre
import org.maplibre.android.WellKnownTileServer
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.Style
import org.maplibre.android.snapshotter.MapSnapshotter
import kotlin.coroutines.resume

private val snapshotSlots = Semaphore(2)

internal suspend fun thumbnailSnapshot(
    context: Context,
    frame: ThumbnailFrame,
): Bitmap? =
    snapshotSlots.withPermit {
        withTimeoutOrNull(10_000L) {
            try {
                MapLibre.getInstance(context.applicationContext, null, WellKnownTileServer.MapLibre)
                val position =
                    CameraPosition
                        .Builder()
                        .target(LatLng(frame.center.lat, frame.center.lng))
                        .zoom(frame.zoom)
                        .build()
                // The containing list or comparison shows a single visible, linked attribution.
                val options =
                    MapSnapshotter
                        .Options(frame.width, frame.height)
                        .withStyleBuilder(Style.Builder().fromJson(OSM_RASTER_STYLE_JSON))
                        .withCameraPosition(position)
                        .withLogo(false)
                        .withAttribution(false)
                val snapshotter = MapSnapshotter(context.applicationContext, options)
                awaitSnapshot(snapshotter::cancel) { finish ->
                    snapshotter.start({ finish(it.bitmap) }, { finish(null) })
                }
            } catch (_: IllegalStateException) {
                null
            }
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
