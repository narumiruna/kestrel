package dev.narumi.kestrel.feature.map

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import dev.narumi.kestrel.core.data.CameraSnapshot
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.core.map.thumbnailFrame
import kotlin.math.log2
import kotlin.math.min

internal fun routePreviewCamera(
    points: List<LatLng>,
    widthDp: Int,
    heightDp: Int,
    currentRoute: List<LatLng> = emptyList(),
): CameraSnapshot? {
    val preview = fitRoute(points, widthDp, heightDp) ?: return null
    if (currentRoute.isEmpty()) return preview
    // Include the active route only if the preview remains at least half its original size.
    val comparison = fitRoute(points + currentRoute, widthDp, heightDp)
    return comparison?.takeIf { it.zoom >= preview.zoom - 1.0 } ?: preview
}

private fun fitRoute(
    points: List<LatLng>,
    widthDp: Int,
    heightDp: Int,
): CameraSnapshot? {
    // Use the same antimeridian-aware projection as the list. Reserve space for
    // the search field and map controls, then fit at fractional zoom.
    val frame = thumbnailFrame(points, widthDp, heightDp) ?: return null
    val width = frame.line.maxOf { it.x } - frame.line.minOf { it.x }
    val height = frame.line.maxOf { it.y } - frame.line.minOf { it.y }
    val availableWidth = maxOf(widthDp - 96, widthDp / 2)
    val availableHeight = maxOf(heightDp - 180, heightDp / 3)
    val scale = min(availableWidth / width.toDouble(), availableHeight / height.toDouble())
    val zoom = (frame.zoom + log2(scale)).coerceIn(0.0, 15.0)
    return CameraSnapshot(frame.center.lat, frame.center.lng, zoom)
}

/** Keep the observed viewport separate from a camera move that has not completed. */
internal class MapCameraState(
    viewport: CameraSnapshot? = null,
    target: CameraSnapshot? = null,
) {
    var viewport by mutableStateOf(viewport)
        private set
    var target by mutableStateOf(target)
        private set

    val initialCamera: CameraSnapshot?
        get() = target ?: viewport

    fun moveTo(target: CameraSnapshot?) {
        this.target = target
    }

    fun onIdle(viewport: CameraSnapshot) {
        this.viewport = viewport
    }

    fun onMoveEnded(
        target: CameraSnapshot,
        viewport: CameraSnapshot,
    ) {
        if (this.target != target) return
        this.viewport = viewport
        this.target = null
    }

    companion object {
        val Saver =
            listSaver<MapCameraState, CameraSnapshot?>(
                save = { listOf(it.viewport, it.target) },
                restore = { MapCameraState(viewport = it[0], target = it[1]) },
            )
    }
}
