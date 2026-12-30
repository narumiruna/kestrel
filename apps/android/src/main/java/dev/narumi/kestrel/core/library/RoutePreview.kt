package dev.narumi.kestrel.core.library

import dev.narumi.kestrel.core.library.db.RoutePoint
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.core.location.haversineMeters

data class RoutePreview(
    val meters: Double,
    val points: List<LatLng>,
)

// The ORDER BY in observeRoutePoints keeps each revision contiguous and in sequence.
internal fun routePreviews(
    rows: List<RoutePoint>,
    includePoints: Boolean,
): Map<String, RoutePreview> =
    buildMap {
        var start = 0
        while (start < rows.size) {
            val revision = rows[start].revisionId
            var end = start + 1
            var meters = 0.0
            while (end < rows.size && rows[end].revisionId == revision) {
                val a = rows[end - 1]
                val b = rows[end]
                meters += haversineMeters(a.lat, a.lng, b.lat, b.lng)
                end++
            }
            val points = if (includePoints) rows.subList(start, end).map { LatLng(it.lat, it.lng) } else emptyList()
            put(revision, RoutePreview(meters, points))
            start = end
        }
    }
