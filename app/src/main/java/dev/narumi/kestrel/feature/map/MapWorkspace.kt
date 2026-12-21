package dev.narumi.kestrel.feature.map

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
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
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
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
        // Keep the native compass, logo and attribution outside the overlay, even with large text.
        Column(
            modifier =
                Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 12.dp, top = 12.dp, end = 72.dp, bottom = 40.dp)
                    .verticalScroll(rememberScrollState()),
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
        val empty = mockLocation == null && currentRoute.isEmpty() && previewPoint == null && previewRoute.isEmpty()
        if (empty && setupStep == MapSetupStep.Ready && maxHeight >= 320.dp && maxWidth >= 320.dp) {
            MapHintPill(modifier = Modifier.align(Alignment.BottomStart).padding(start = 16.dp, end = 84.dp, bottom = 40.dp))
        }
        Surface(
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 40.dp),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 2.dp,
        ) {
            FilledIconButton(
                onClick = onCenterOnMe,
                enabled = myLocation != null,
                modifier = Modifier.size(48.dp),
                colors =
                    IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor =
                            if (myLocation == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                    ),
            ) {
                KestrelIcon(
                    KestrelIcons.MyLocation,
                    contentDescription =
                        if (myLocation == null) {
                            resources.getString(R.string.current_location_unavailable)
                        } else {
                            resources.getString(R.string.center_on_current_location)
                        },
                )
            }
        }
    }
}
