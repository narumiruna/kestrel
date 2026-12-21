package dev.narumi.kestrel.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.i18n.coordinates
import dev.narumi.kestrel.core.i18n.routeDetails
import dev.narumi.kestrel.core.location.RuntimeState

internal data class PlaybackBarPresentation(
    val title: Int,
    val runtime: RuntimeState,
    val primaryAction: PlaybackBarAction?,
)

internal enum class PlaybackBarAction { Pause, Resume }

internal fun playbackBarPresentation(runtime: RuntimeState): PlaybackBarPresentation? =
    when (runtime) {
        RuntimeState.Idle -> {
            null
        }

        is RuntimeState.Single -> {
            PlaybackBarPresentation(
                title = R.string.mocking_point,
                runtime = runtime,
                primaryAction = null,
            )
        }

        is RuntimeState.Route -> {
            PlaybackBarPresentation(
                title = if (runtime.paused) R.string.route_paused else R.string.route_playing,
                runtime = runtime,
                primaryAction = if (runtime.paused) PlaybackBarAction.Resume else PlaybackBarAction.Pause,
            )
        }
    }

@Composable
fun PlaybackStatusBar(
    runtime: RuntimeState,
    busy: Boolean,
    error: String?,
    onViewMap: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
    favoriteName: String? = null,
) {
    val resources = LocalResources.current
    val presentation = playbackBarPresentation(runtime) ?: return
    val context = LocalContext.current
    val details =
        when (runtime) {
            is RuntimeState.Single -> coordinates(runtime.point.lat, runtime.point.lng)
            is RuntimeState.Route -> context.routeDetails(runtime.waypoints.size, runtime.speedKmh, runtime.mode)
            RuntimeState.Idle -> return
        }
    val compact = LocalConfiguration.current.screenHeightDp < 480
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 8.dp else 20.dp, vertical = if (compact) 0.dp else 8.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = if (compact) 0.dp else 6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .clickable(role = Role.Button, onClickLabel = resources.getString(R.string.view_map), onClick = onViewMap)
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 8.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    PlaybackLabel(presentation)
                    Text(
                        text =
                            when {
                                busy -> stringResource(R.string.applying_playback_change)
                                favoriteName != null -> favoriteName
                                else -> details
                            },
                        style = MaterialTheme.typography.titleSmall,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                PlaybackActions(presentation.primaryAction, busy, onPause, onResume, onStop)
            }
            error?.let {
                Text(
                    text = it,
                    modifier = Modifier.padding(8.dp).semantics { liveRegion = LiveRegionMode.Assertive },
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun PlaybackLabel(presentation: PlaybackBarPresentation) {
    val accent = if (presentation.primaryAction == PlaybackBarAction.Resume) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Spacer(Modifier.size(8.dp).background(accent, CircleShape))
        Text(
            stringResource(
                when (presentation.primaryAction) {
                    PlaybackBarAction.Pause -> R.string.map_parity_playing
                    PlaybackBarAction.Resume -> R.string.map_parity_paused
                    null -> presentation.title
                },
            ),
            color = accent,
            style = MaterialTheme.typography.labelMedium,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

internal val ColorScheme.stopBackground: Color
    get() = if (surface.luminance() > 0.5f) Color(0xFFFFEDEC) else errorContainer

internal val ColorScheme.stopForeground: Color
    get() = if (surface.luminance() > 0.5f) Color(0xFFAC2B31) else onErrorContainer

@Composable
private fun PlaybackActions(
    primaryAction: PlaybackBarAction?,
    busy: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
) {
    val resources = LocalResources.current
    if (primaryAction != null) {
        val paused = primaryAction == PlaybackBarAction.Resume
        FilledTonalIconButton(
            onClick = if (paused) onResume else onPause,
            enabled = !busy,
            modifier = Modifier.size(48.dp),
            colors =
                IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary,
                ),
        ) {
            KestrelIcon(
                imageVector = if (paused) KestrelIcons.Play else KestrelIcons.Pause,
                contentDescription = if (paused) resources.getString(R.string.resume) else resources.getString(R.string.pause),
            )
        }
    }
    FilledTonalIconButton(
        onClick = onStop,
        enabled = !busy,
        modifier = Modifier.size(48.dp),
        colors =
            IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.stopBackground,
                contentColor = MaterialTheme.colorScheme.stopForeground,
            ),
    ) {
        KestrelIcon(KestrelIcons.Stop, contentDescription = resources.getString(R.string.stop))
    }
}
