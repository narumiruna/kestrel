package dev.narumi.kestrel.core.map

import android.graphics.drawable.Drawable
import android.widget.FrameLayout
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.doOnPreDraw
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LifecycleStartEffect
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.data.CameraSnapshot
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.ui.theme.MapTrace
import org.maplibre.android.MapLibre
import org.maplibre.android.WellKnownTileServer
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import kotlin.math.abs
import kotlin.math.round
import org.maplibre.android.geometry.LatLng as MlLatLng

private val EMPTY_FEATURES = FeatureCollection.fromFeatures(emptyList<Feature>())

private const val SOURCE_MOCK = "kestrel-mock"
private const val LAYER_MOCK = "kestrel-mock-layer"
private const val LAYER_MOCK_HALO = "kestrel-mock-halo-layer"
private const val SOURCE_LINE = "kestrel-line"
private const val LAYER_LINE = "kestrel-line-layer"
private const val SOURCE_WAYPOINTS = "kestrel-waypoints"
private const val LAYER_WAYPOINTS = "kestrel-waypoints-layer"
private const val SOURCE_PREVIEW_LINE = "kestrel-preview-line"
private const val LAYER_PREVIEW_LINE = "kestrel-preview-line-layer"
private const val LAYER_COMPARISON_LINE = "kestrel-comparison-line-layer"
private const val ROUTE_DIRECTION = "kestrel-route-direction"
private const val SOURCE_PREVIEW_WAYPOINTS = "kestrel-preview-waypoints"
private const val LAYER_PREVIEW_WAYPOINTS = "kestrel-preview-waypoints-layer"
private const val SOURCE_PREVIEW_POINT = "kestrel-preview-point"
private const val LAYER_PREVIEW_POINT = "kestrel-preview-point-layer"
private const val SOURCE_ME = "kestrel-me"
private const val LAYER_ME_HALO = "kestrel-me-halo-layer"
private const val LAYER_ME = "kestrel-me-layer"

private data class MapColors(
    val primary: Int,
    val trace: Int,
    val current: Int,
    val pin: Drawable,
    val direction: Drawable,
    val onPrimary: Int,
)

private data class MapListeners(
    val click: MapLibreMap.OnMapClickListener,
    val longClick: MapLibreMap.OnMapLongClickListener,
)

@Composable
fun KestrelMap(
    modifier: Modifier = Modifier,
    initialCenter: LatLng = LatLng(25.0330, 121.5654),
    initialZoom: Double = 11.0,
    initialCamera: CameraSnapshot? = null,
    mockLocation: LatLng? = null,
    currentRoute: List<LatLng> = emptyList(),
    previewRoute: List<LatLng> = emptyList(),
    previewPoint: LatLng? = null,
    myLocation: LatLng? = null,
    cameraTarget: CameraSnapshot? = null,
    onMapClick: (LatLng) -> Unit = {},
    onMapLongClick: (LatLng) -> Unit = {},
    onCameraIdle: (CameraSnapshot) -> Unit = {},
    onCameraMoveEnded: (CameraSnapshot, CameraSnapshot) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val currentMapClick by rememberUpdatedState(onMapClick)
    val currentMapLongClick by rememberUpdatedState(onMapLongClick)
    val currentCameraIdle by rememberUpdatedState(onCameraIdle)
    val currentCameraMoveEnded by rememberUpdatedState(onCameraMoveEnded)
    val colorScheme = MaterialTheme.colorScheme
    val resources = LocalResources.current
    val colors =
        remember(colorScheme, resources) {
            MapColors(
                primary = colorScheme.primary.toArgb(),
                trace = MapTrace.toArgb(),
                current = 0xFF116F62.toInt(),
                pin = resources.getDrawable(R.drawable.map_preview_pin, context.theme),
                direction = resources.getDrawable(R.drawable.map_route_direction, context.theme),
                onPrimary = android.graphics.Color.WHITE,
            )
        }
    val container = remember(context) { FrameLayout(context) }
    val listeners =
        remember {
            MapListeners(
                click =
                    MapLibreMap.OnMapClickListener { point ->
                        currentMapClick(LatLng(point.latitude, point.longitude))
                        true
                    },
                longClick =
                    MapLibreMap.OnMapLongClickListener { point ->
                        currentMapLongClick(LatLng(point.latitude, point.longitude))
                        true
                    },
            )
        }
    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleRef by remember { mutableStateOf<Style?>(null) }

    BindMapLifecycle(
        container = container,
        initialCenter = initialCamera?.let { LatLng(it.lat, it.lng) } ?: initialCenter,
        initialZoom = initialCamera?.zoom ?: initialZoom,
        colors = colors,
        listeners = listeners,
        onCameraIdle = { currentCameraIdle(it) },
        onMapReady = { mapRef = it },
        onStyleReady = { styleRef = it },
        onDisposeMap = {
            mapRef = null
            styleRef = null
        },
    )
    UpdatePointSource(styleRef, SOURCE_MOCK, mockLocation)
    UpdatePointSource(styleRef, SOURCE_PREVIEW_POINT, previewPoint ?: previewRoute.firstOrNull())
    val comparing = (mockLocation != null || currentRoute.isNotEmpty()) && (previewPoint != null || previewRoute.isNotEmpty())
    UpdateComparison(styleRef, comparing, colors)
    UpdatePointSource(styleRef, SOURCE_ME, myLocation)
    val cameraMap = mapRef
    UpdateCamera(cameraMap, cameraTarget, isMapActive = { mapRef === cameraMap }) { target, viewport ->
        currentCameraMoveEnded(target, viewport)
    }
    UpdateRoute(styleRef, currentRoute, SOURCE_LINE, SOURCE_WAYPOINTS)
    UpdateRoute(styleRef, previewRoute, SOURCE_PREVIEW_LINE, SOURCE_PREVIEW_WAYPOINTS)

    AndroidView(modifier = modifier, factory = { container })
}

@Composable
private fun BindMapLifecycle(
    container: FrameLayout,
    initialCenter: LatLng,
    initialZoom: Double,
    colors: MapColors,
    listeners: MapListeners,
    onCameraIdle: (CameraSnapshot) -> Unit,
    onMapReady: (MapLibreMap) -> Unit,
    onStyleReady: (Style) -> Unit,
    onDisposeMap: () -> Unit,
) {
    var camera by remember {
        mutableStateOf(
            CameraPosition
                .Builder()
                .target(MlLatLng(initialCenter.lat, initialCenter.lng))
                .zoom(initialZoom)
                .build(),
        )
    }
    // Dispose synchronously on stop: Compose can stop drawing frames before a state change removes an AndroidView.
    LifecycleStartEffect(container) {
        MapLibre.getInstance(container.context, null, WellKnownTileServer.MapLibre)
        val mapView = MapView(container.context)
        var map: MapLibreMap? = null
        var cameraListener: MapLibreMap.OnCameraIdleListener? = null
        mapView.onCreate(null)
        mapView.onStart()
        // On restart the window can still be hidden at ON_START. Attach the SurfaceView
        // only when this window can draw, or the replacement map can remain blank.
        val attachment = container.doOnPreDraw { container.addView(mapView) }
        mapView.getMapAsync { readyMap ->
            if (mapView.isDestroyed) return@getMapAsync
            map = readyMap
            onMapReady(readyMap)
            readyMap.setPrefetchZoomDelta(0)
            readyMap.setTileCacheEnabled(false)
            readyMap.cameraPosition = camera
            readyMap.setStyle(Style.Builder().fromJson(OSM_RASTER_STYLE_JSON)) { style ->
                if (mapView.isDestroyed) return@setStyle
                addMapLayers(style, colors)
                onStyleReady(style)
            }
            readyMap.addOnMapClickListener(listeners.click)
            readyMap.addOnMapLongClickListener(listeners.longClick)
            val readyCameraListener = createCameraListener(readyMap, onCameraIdle)
            cameraListener = readyCameraListener
            readyMap.addOnCameraIdleListener(readyCameraListener)
        }
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> mapView.onResume()
                    Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                    else -> Unit
                }
            }
        lifecycle.addObserver(observer)
        onStopOrDispose {
            attachment.removeListener()
            map?.let { camera = it.cameraPosition }
            map?.removeOnMapClickListener(listeners.click)
            map?.removeOnMapLongClickListener(listeners.longClick)
            cameraListener?.let { map?.removeOnCameraIdleListener(it) }
            lifecycle.removeObserver(observer)
            // Destruction can cancel a move. Keep its pending target for the replacement view.
            onDisposeMap()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onPause()
            mapView.onStop()
            container.removeView(mapView)
            mapView.onDestroy()
        }
    }
}

private fun addMapLayers(
    style: Style,
    colors: MapColors,
) {
    style.addImage(ROUTE_DIRECTION, colors.direction)
    addRouteLayers(style, colors)
    addPreviewLayers(style, colors)
    addMyLocationLayers(style, colors)
    addMockLayers(style, colors)
}

private fun addRouteLayers(
    style: Style,
    colors: MapColors,
) {
    addPath(style, SOURCE_LINE, LAYER_LINE, colors)
    addStops(style, SOURCE_WAYPOINTS, LAYER_WAYPOINTS, colors)
}

private fun addPath(
    style: Style,
    source: String,
    layer: String,
    colors: MapColors,
) {
    style.addSource(GeoJsonSource(source, routeGeometryOptions()))
    style.addLayer(
        LineLayer("$layer-casing", source).withProperties(
            PropertyFactory.lineColor(colors.onPrimary),
            PropertyFactory.lineWidth(8.5f),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )

    fun trace(id: String) =
        LineLayer(id, source).withProperties(
            PropertyFactory.lineColor(colors.trace),
            PropertyFactory.lineWidth(5f),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        )
    style.addLayer(trace(layer))
    if (layer == LAYER_PREVIEW_LINE) {
        style.addLayer(
            trace(LAYER_COMPARISON_LINE).withProperties(
                PropertyFactory.lineDasharray(arrayOf(2f, 1.2f)),
                PropertyFactory.visibility(Property.NONE),
            ),
        )
    }
    style.addLayer(
        SymbolLayer("$layer-direction", source).withProperties(
            PropertyFactory.iconImage(ROUTE_DIRECTION),
            PropertyFactory.symbolPlacement(Property.SYMBOL_PLACEMENT_LINE),
            PropertyFactory.symbolSpacing(90f),
            PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
            PropertyFactory.iconKeepUpright(false),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
        ),
    )
}

private fun addStops(
    style: Style,
    source: String,
    layer: String,
    colors: MapColors,
) {
    style.addSource(GeoJsonSource(source, routeGeometryOptions()))
    style.addLayer(
        CircleLayer(layer, source).withProperties(
            PropertyFactory.circleRadius(3.5f),
            PropertyFactory.circleColor(colors.onPrimary),
            PropertyFactory.circleStrokeColor(colors.trace),
            PropertyFactory.circleStrokeWidth(2f),
        ),
    )
}

private fun addPreviewLayers(
    style: Style,
    colors: MapColors,
) {
    addPath(style, SOURCE_PREVIEW_LINE, LAYER_PREVIEW_LINE, colors)
    addStops(style, SOURCE_PREVIEW_WAYPOINTS, LAYER_PREVIEW_WAYPOINTS, colors)
    style.addSource(GeoJsonSource(SOURCE_PREVIEW_POINT))
    style.addImage(LAYER_PREVIEW_POINT, colors.pin)
    style.addLayer(
        SymbolLayer(LAYER_PREVIEW_POINT, SOURCE_PREVIEW_POINT).withProperties(
            PropertyFactory.iconImage(LAYER_PREVIEW_POINT),
            PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
        ),
    )
}

@Composable
private fun UpdateComparison(
    style: Style?,
    comparing: Boolean,
    colors: MapColors,
) {
    LaunchedEffect(style, comparing, colors) {
        if (style == null) return@LaunchedEffect
        val live = if (comparing) colors.current else colors.trace
        style.getLayer(LAYER_LINE)?.setProperties(PropertyFactory.lineColor(live))
        style.getLayer(LAYER_WAYPOINTS)?.setProperties(PropertyFactory.circleStrokeColor(live))
        style.getLayer(LAYER_MOCK)?.setProperties(PropertyFactory.circleColor(live))
        style.getLayer(LAYER_MOCK_HALO)?.setProperties(PropertyFactory.circleColor(live))
        style.getLayer(LAYER_PREVIEW_LINE)?.setProperties(PropertyFactory.visibility(if (comparing) Property.NONE else Property.VISIBLE))
        style.getLayer(LAYER_COMPARISON_LINE)?.setProperties(PropertyFactory.visibility(if (comparing) Property.VISIBLE else Property.NONE))
    }
}

private fun addMockLayers(
    style: Style,
    colors: MapColors,
) {
    style.addSource(GeoJsonSource(SOURCE_MOCK))
    style.addLayer(
        CircleLayer(LAYER_MOCK_HALO, SOURCE_MOCK).withProperties(
            PropertyFactory.circleRadius(22f),
            PropertyFactory.circleColor(colors.trace),
            PropertyFactory.circleOpacity(0.18f),
        ),
    )
    style.addLayer(
        CircleLayer(LAYER_MOCK, SOURCE_MOCK).withProperties(
            PropertyFactory.circleRadius(10f),
            PropertyFactory.circleColor(colors.trace),
            PropertyFactory.circleStrokeColor(colors.onPrimary),
            PropertyFactory.circleStrokeWidth(3f),
        ),
    )
    style.addLayer(
        CircleLayer("$LAYER_MOCK-center", SOURCE_MOCK).withProperties(
            PropertyFactory.circleRadius(3f),
            PropertyFactory.circleColor(colors.onPrimary),
        ),
    )
}

private fun addMyLocationLayers(
    style: Style,
    colors: MapColors,
) {
    style.addSource(GeoJsonSource(SOURCE_ME))
    style.addLayer(
        CircleLayer(LAYER_ME_HALO, SOURCE_ME).withProperties(
            PropertyFactory.circleRadius(18f),
            PropertyFactory.circleColor(colors.primary),
            PropertyFactory.circleOpacity(0.18f),
        ),
    )
    style.addLayer(
        CircleLayer(LAYER_ME, SOURCE_ME).withProperties(
            PropertyFactory.circleRadius(7f),
            PropertyFactory.circleColor(colors.primary),
            PropertyFactory.circleStrokeColor(colors.onPrimary),
            PropertyFactory.circleStrokeWidth(2f),
        ),
    )
}

private fun createCameraListener(
    map: MapLibreMap,
    onCameraIdle: (CameraSnapshot) -> Unit,
) = MapLibreMap.OnCameraIdleListener {
    onCameraIdle(map.cameraSnapshot())
}

@Composable
private fun UpdatePointSource(
    style: Style?,
    sourceId: String,
    location: LatLng?,
) {
    LaunchedEffect(location, style) {
        val source = style?.getSourceAs<GeoJsonSource>(sourceId) ?: return@LaunchedEffect
        if (location == null) {
            source.setGeoJson(EMPTY_FEATURES)
        } else {
            source.setGeoJson(Point.fromLngLat(location.lng, location.lat))
        }
    }
}

private fun MapLibreMap.cameraSnapshot(): CameraSnapshot {
    val position = cameraPosition
    return CameraSnapshot(position.target?.latitude ?: 0.0, position.target?.longitude ?: 0.0, position.zoom)
}

@Composable
private fun UpdateCamera(
    map: MapLibreMap?,
    target: CameraSnapshot?,
    isMapActive: () -> Boolean,
    onMoveEnded: (CameraSnapshot, CameraSnapshot) -> Unit,
) {
    DisposableEffect(target, map) {
        var active = true

        fun complete() {
            if (active && map != null && target != null && isMapActive()) {
                onMoveEnded(target, map.cameraSnapshot())
            }
        }
        if (map != null && target != null) {
            map.animateCamera(
                CameraUpdateFactory.newLatLngZoom(MlLatLng(target.lat, target.lng), target.zoom),
                object : MapLibreMap.CancelableCallback {
                    override fun onCancel() = complete()

                    override fun onFinish() = complete()
                },
            )
        }
        onDispose { active = false }
    }
}

internal fun routeGeometryOptions(): GeoJsonOptions = GeoJsonOptions().withTolerance(0f)

// Unwrap only renderer coordinates; stored waypoints keep their exact longitude.
internal fun routeLinePoints(polyline: List<LatLng>): List<Point> {
    var previousLongitude = polyline.firstOrNull()?.lng ?: 0.0
    return polyline.map { point ->
        val delta = point.lng - previousLongitude
        val longitude = if (abs(delta) > 180.0) point.lng - 360.0 * round(delta / 360.0) else point.lng
        previousLongitude = longitude
        Point.fromLngLat(longitude, point.lat)
    }
}

@Composable
private fun UpdateRoute(
    style: Style?,
    polyline: List<LatLng>,
    lineSourceId: String,
    pointsSourceId: String,
) {
    LaunchedEffect(polyline, style, lineSourceId, pointsSourceId) {
        val lineSource = style?.getSourceAs<GeoJsonSource>(lineSourceId)
        val pointsSource = style?.getSourceAs<GeoJsonSource>(pointsSourceId)
        if (polyline.size < 2) {
            lineSource?.setGeoJson(EMPTY_FEATURES)
        } else {
            lineSource?.setGeoJson(
                LineString.fromLngLats(routeLinePoints(polyline)),
            )
        }
        if (polyline.isEmpty()) {
            pointsSource?.setGeoJson(EMPTY_FEATURES)
        } else {
            pointsSource?.setGeoJson(
                FeatureCollection.fromFeatures(
                    polyline.map { Feature.fromGeometry(Point.fromLngLat(it.lng, it.lat)) },
                ),
            )
        }
    }
}
