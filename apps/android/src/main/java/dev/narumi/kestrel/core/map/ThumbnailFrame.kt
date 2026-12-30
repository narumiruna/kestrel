package dev.narumi.kestrel.core.map

import dev.narumi.kestrel.core.location.LatLng
import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.atan
import kotlin.math.log2
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sinh
import kotlin.math.tan

private const val MAX_EDGE = 512
private const val MAX_LATITUDE = 85.05112878
private const val MAP_WORLD_SIZE = 512.0

internal data class ThumbnailFrame(
    val width: Int,
    val height: Int,
    val center: LatLng,
    val zoom: Double,
    val line: List<Pixel>,
) {
    data class Pixel(
        val x: Float,
        val y: Float,
    )
}

// MapLibre's flat, north-up Web Mercator camera. Fit both axes with space for the start marker.
// Retain the projected line so an offline or cancelled base map never hides the route.
internal fun thumbnailFrame(
    points: List<LatLng>,
    width: Int,
    height: Int,
): ThumbnailFrame? {
    if (width <= 0 || height <= 0 || points.isEmpty()) return null
    if (points.any { it.lat !in -90.0..90.0 || it.lng !in -180.0..180.0 }) return null
    val ratio = min(1.0, MAX_EDGE.toDouble() / maxOf(width, height))
    val w = (width * ratio).roundToInt().coerceAtLeast(1)
    val h = (height * ratio).roundToInt().coerceAtLeast(1)
    val longitudes = DoubleArray(points.size) { points[it].lng }
    val wrapped = DoubleArray(points.size) { index -> longitudes[index].let { if (it < 0) it + 360 else it } }
    val x = if (wrapped.span() < longitudes.span()) wrapped else longitudes
    val y = DoubleArray(points.size) { -asinh(tan(Math.toRadians(points[it].lat.coerceIn(-MAX_LATITUDE, MAX_LATITUDE)))) * 180 / PI }
    val cx = (x.min() + x.max()) / 2
    val cy = (y.min() + y.max()) / 2
    val scale = min(w / x.span(), h / y.span()) * 0.72
    val zoom = log2(scale * 360 / MAP_WORLD_SIZE).coerceAtMost(15.0)
    val pixelsPerDegree = Math.pow(2.0, zoom) * MAP_WORLD_SIZE / 360
    val center = LatLng(Math.toDegrees(atan(sinh(-Math.toRadians(cy)))), if (cx > 180) cx - 360 else cx)
    val line =
        points.indices.map { index ->
            ThumbnailFrame.Pixel(
                (w / 2.0 + (x[index] - cx) * pixelsPerDegree).toFloat(),
                (h / 2.0 + (y[index] - cy) * pixelsPerDegree).toFloat(),
            )
        }
    return ThumbnailFrame(w, h, center, zoom, line)
}

private fun DoubleArray.span(): Double = max() - min()
