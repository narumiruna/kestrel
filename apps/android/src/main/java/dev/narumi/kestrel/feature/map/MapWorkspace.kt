package dev.narumi.kestrel.feature.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.MultiplePermissionsState
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.data.CameraSnapshot
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.core.map.KestrelMap
import dev.narumi.kestrel.ui.components.KestrelIcon
import dev.narumi.kestrel.ui.components.KestrelIcons

@OptIn(ExperimentalPermissionsApi::class)
@Suppress("LongParameterList")
@Composable
internal fun MapCanvas(
    mockLocation: LatLng?,
    currentRoute: List<LatLng>,
    previewRoute: List<LatLng>,
    previewPoint: LatLng?,
    myLocation: LatLng?,
    initialCamera: CameraSnapshot?,
    cameraTarget: CameraSnapshot?,
    pendingRouteFrame: List<LatLng>?,
    onRouteFramed: (List<LatLng>, CameraSnapshot?) -> Unit,
    onCameraMoveEnded: (CameraSnapshot, CameraSnapshot) -> Unit,
    setupStep: MapSetupStep,
    permissionState: MultiplePermissionsState,
    onMapClick: (LatLng) -> Unit,
    onMapLongClick: (LatLng) -> Unit,
    onCameraIdle: (CameraSnapshot) -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    onRefreshMockCheck: () -> Unit,
    onChooseTarget: () -> Unit,
    onCenterOnMe: () -> Unit,
    tools: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        if (pendingRouteFrame != null && maxWidth > 0.dp && maxHeight > 0.dp) {
            LaunchedEffect(pendingRouteFrame, maxWidth, maxHeight) {
                val target = routePreviewCamera(pendingRouteFrame, maxWidth.value.toInt(), maxHeight.value.toInt(), currentRoute)
                onRouteFramed(pendingRouteFrame, target)
            }
        }
        KestrelMap(
            modifier = Modifier.fillMaxSize(),
            mockLocation = mockLocation,
            currentRoute = currentRoute,
            previewRoute = previewRoute,
            previewPoint = previewPoint,
            myLocation = myLocation,
            initialCamera = initialCamera,
            cameraTarget = cameraTarget,
            onCameraMoveEnded = onCameraMoveEnded,
            onMapClick = onMapClick,
            onMapLongClick = onMapLongClick,
            onCameraIdle = onCameraIdle,
        )
        // A full-height scroll container would intercept drags intended for MapLibre.
        Column(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    // Keep the scroll area clear of MapLibre's 48 dp compass and its 4 dp margin.
                    .padding(start = 17.dp, end = 64.dp, bottom = 96.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (setupStep != MapSetupStep.Ready) {
                StatusBanner(
                    modifier = Modifier,
                    setupStep = setupStep,
                    permissionState = permissionState,
                    onOpenDeveloperOptions = onOpenDeveloperOptions,
                    onRefreshMockCheck = onRefreshMockCheck,
                )
            }
            MapTargetSearchBar(onClick = onChooseTarget)
        }
        // Reserve a separate strip for the native logo and attribution.
        Row(
            modifier =
                Modifier
                    .align(Alignment.BottomEnd)
                    .fillMaxWidth()
                    .padding(horizontal = 17.dp)
                    .padding(bottom = 40.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(modifier = Modifier.weight(1f)) { tools() }
            MapToolButton(
                icon = KestrelIcons.MyLocation,
                label = stringResource(if (myLocation == null) R.string.current_location_unavailable else R.string.center_on_current_location),
                enabled = myLocation != null,
                onClick = onCenterOnMe,
            )
        }
    }
}

@Composable
internal fun MapTools(
    hasDraft: Boolean,
    enabled: Boolean,
    folded: Boolean,
    onUndoLast: (() -> Unit)?,
    onGenerate: (() -> Unit)?,
    onToggleMap: (() -> Unit)?,
) {
    Box(Modifier.fillMaxWidth()) {
        if (onUndoLast != null) {
            MapToolButton(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.undo_last_waypoint), enabled, onUndoLast)
        }
        Row(modifier = Modifier.align(Alignment.CenterEnd), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onGenerate != null) {
                MapToolButton(
                    icon = Icons.Outlined.Shuffle,
                    label = stringResource(if (hasDraft) R.string.replace_with_random_route else R.string.generate_random_route),
                    enabled = enabled,
                    onClick = onGenerate,
                )
            }
            if (onToggleMap != null) {
                MapToolButton(
                    icon = if (folded) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                    label = stringResource(if (folded) R.string.map_parity_details else R.string.map_parity_expand),
                    enabled = true,
                    onClick = onToggleMap,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MapToolButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
    ) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.size(48.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f),
            shadowElevation = 4.dp,
        ) {
            Box(contentAlignment = Alignment.Center) { KestrelIcon(icon, contentDescription = label, size = 23.dp) }
        }
    }
}
