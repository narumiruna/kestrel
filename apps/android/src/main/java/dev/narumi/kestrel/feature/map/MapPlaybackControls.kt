package dev.narumi.kestrel.feature.map

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.i18n.coordinates
import dev.narumi.kestrel.core.i18n.displayNumber
import dev.narumi.kestrel.core.i18n.waypointCount
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.core.location.LocationService
import dev.narumi.kestrel.core.location.haversineMeters
import dev.narumi.kestrel.ui.components.KestrelIcon
import dev.narumi.kestrel.ui.components.KestrelIcons
import dev.narumi.kestrel.ui.components.stopBackground
import dev.narumi.kestrel.ui.components.stopForeground
import java.text.NumberFormat
import kotlin.math.round

@Composable
internal fun MapPanelTitle(title: String) {
    Text(
        text = title,
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleLarge,
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 31.sp,
        letterSpacing = (-0.36).sp,
    )
}

@Composable
internal fun mapStatusLabel(
    state: RunState,
    route: Boolean,
): String =
    stringResource(
        when (state) {
            RunState.Idle -> if (route) R.string.map_parity_route_preview else R.string.map_parity_point_preview
            RunState.Single -> R.string.map_parity_mocking
            RunState.RoutePlaying -> R.string.map_parity_playing
            RunState.RoutePaused -> R.string.map_parity_paused
        },
    )

@Composable
internal fun MapTaskHeader(
    state: RunState,
    title: String,
    points: List<LatLng>,
    speedKmh: Double,
    playbackId: String?,
    inlinePreview: Boolean,
    enabled: Boolean,
    onSave: (() -> Unit)?,
    onClear: (() -> Unit)?,
) {
    val route = points.size > 1
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (inlinePreview) 0.dp else 6.dp)) {
        if (inlinePreview) {
            RoutePreviewHeading(title, routeStats(points, speedKmh, null), Modifier.weight(1f))
        } else {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatusPill(state, mapStatusLabel(state, route))
                    if (route) {
                        Text(
                            text = LocalContext.current.waypointCount(points.size),
                            modifier = Modifier.padding(vertical = 4.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                MapPanelTitle(title)
            }
        }
        if (onSave != null) {
            IconButton(onClick = onSave, enabled = enabled, modifier = Modifier.size(48.dp)) {
                KestrelIcon(Icons.Outlined.FavoriteBorder, stringResource(if (route) R.string.save_route else R.string.save_point), size = 23.dp)
            }
        }
        if (onClear != null) {
            IconButton(onClick = onClear, enabled = enabled, modifier = Modifier.size(48.dp)) {
                KestrelIcon(KestrelIcons.Dismiss, stringResource(R.string.clear_preview), size = 23.dp)
            }
        }
    }
    if (inlinePreview) return
    val point = points.singleOrNull()
    Text(
        text = if (point != null) coordinates(point.lat, point.lng) else routeStats(points, speedKmh, playbackId),
        modifier = Modifier.padding(top = if (route) 4.dp else 5.dp),
        style = MaterialTheme.typography.bodyMedium,
        fontSize = if (route) 15.sp else 14.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun RoutePreviewHeading(
    title: String,
    stats: String,
    modifier: Modifier,
) {
    BoxWithConstraints(modifier) {
        val narrow = maxWidth < 280.dp
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier.padding(end = if (narrow) 4.dp else 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (narrow) 4.dp else 9.dp),
            ) {
                Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        stringResource(R.string.preview),
                        modifier = Modifier.padding(horizontal = if (narrow) 4.dp else 7.dp, vertical = 4.dp),
                        color = MaterialTheme.colorScheme.mapPreviewAccent,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    title,
                    modifier = Modifier.semantics { heading() },
                    fontSize = if (narrow) 16.sp else 18.sp,
                    letterSpacing = (-0.2).sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                stats,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = if (narrow) 12.sp else 14.sp,
                letterSpacing = 0.sp,
                lineHeight = 20.sp,
            )
        }
    }
}

@Composable
private fun routeStats(
    points: List<LatLng>,
    speedKmh: Double,
    playbackId: String?,
): String {
    val context = LocalContext.current
    val meters = remember(points) { points.zipWithNext(::haversineMeters).sum() }
    val distance =
        if (meters >= 1000.0) {
            stringResource(R.string.display_kilometers, context.displayNumber(meters / 1000.0, 2))
        } else {
            stringResource(R.string.display_meters, context.displayNumber(meters, 0))
        }
    if (playbackId != null) {
        val progress = LocationService.routeProgress.collectAsStateWithLifecycle().value
        val fraction = progress?.takeIf { it.playbackId == playbackId }?.fraction ?: return distance
        val locale = LocalConfiguration.current.locales[0]
        val percent = remember(locale) { NumberFormat.getPercentInstance(locale) }
        return stringResource(R.string.map_route_progress, distance, percent.format(fraction))
    }
    val minutes = meters * 0.06 / speedKmh
    return if (minutes.isFinite() && minutes > 0) {
        stringResource(R.string.map_parity_duration, distance, context.displayNumber(round(minutes).coerceAtLeast(1.0), 0))
    } else {
        distance
    }
}

@Composable
private fun StatusPill(
    state: RunState,
    label: String,
) {
    val colors = MaterialTheme.colorScheme
    val light = colors.surface.luminance() > 0.5f
    val (container, ink) =
        when {
            state == RunState.Idle -> colors.primaryContainer to colors.mapPreviewAccent
            state == RunState.RoutePaused -> if (light) Color(0xFFFFF0C7) to Color(0xFF65410B) else Color(0xFF533D13) to Color(0xFFFFE7A6)
            light -> Color(0xFFC4F5DE) to Color(0xFF005B42)
            else -> colors.tertiaryContainer to colors.onTertiaryContainer
        }
    Row(
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.background(container, RoundedCornerShape(9.dp)).padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            if (state == RunState.Idle) {
                Modifier.size(8.dp).border(1.8.dp, ink, CircleShape)
            } else {
                Modifier.size(7.dp).background(ink, CircleShape)
            },
        )
        Text(label, style = MaterialTheme.typography.labelLarge, fontSize = 13.sp, lineHeight = 18.sp, color = ink)
    }
}

private fun primaryLabel(
    state: RunState,
    count: Int,
    ready: Boolean,
    pending: Boolean,
): Int =
    when {
        pending -> R.string.applying
        state == RunState.RoutePaused -> R.string.resume
        state == RunState.RoutePlaying -> R.string.pause
        !ready -> R.string.finish_setup_above
        count == 0 -> R.string.map_parity_choose
        count == 1 -> R.string.mock_this_point
        else -> R.string.play_route
    }

@Composable
internal fun MapPlaybackControls(
    runState: RunState,
    waypointCount: Int,
    ready: Boolean,
    operationPending: Boolean,
    onPrimary: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
    folded: Boolean = false,
) {
    val idle = runState == RunState.Idle
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (runState != RunState.Single) {
            val label = primaryLabel(runState, waypointCount, ready, operationPending)
            val icon =
                when {
                    operationPending || (idle && (!ready || waypointCount == 0)) -> null
                    runState == RunState.RoutePlaying -> KestrelIcons.Pause
                    idle && waypointCount == 1 -> KestrelIcons.Place
                    else -> KestrelIcons.Play
                }
            MapActionButton(
                text = stringResource(label),
                onClick = onPrimary,
                enabled = !operationPending && (!idle || ready),
                modifier = Modifier.weight(1f),
                icon = icon,
                compact = folded,
            )
        }
        if (!idle) {
            MapActionButton(
                text = stringResource(if (runState == RunState.Single && operationPending) R.string.stopping else R.string.stop),
                onClick = onStop,
                enabled = !operationPending,
                modifier = Modifier.weight(0.56f),
                icon = KestrelIcons.Stop,
                negative = true,
                compact = folded,
            )
        }
    }
}

@Composable
internal fun MapActionButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    secondary: Boolean = false,
    negative: Boolean = false,
    compact: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val (background, foreground) =
        when {
            negative -> colors.stopBackground to colors.stopForeground
            secondary -> colors.surfaceContainerLow to colors.onSurface
            else -> colors.primary to colors.onPrimary
        }
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(26.dp),
        modifier = modifier.heightIn(min = if (compact) 48.dp else 54.dp),
        colors = ButtonDefaults.buttonColors(containerColor = background, contentColor = foreground),
        contentPadding = PaddingValues(horizontal = if (compact) 8.dp else 13.dp, vertical = 8.dp),
    ) {
        if (icon != null && !compact) {
            KestrelIcon(icon, contentDescription = null, modifier = Modifier.padding(end = 7.dp), size = 22.dp)
        }
        Text(
            text = text,
            fontSize = if (compact) 15.sp else 17.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 21.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun ActiveMockActions(
    runState: RunState,
    enabled: Boolean,
    onPrimary: () -> Unit,
    onStop: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    if (shouldShowLiveRouteSettings(runState)) {
        val paused = runState == RunState.RoutePaused
        IconButton(
            onClick = onPrimary,
            enabled = enabled,
            modifier = Modifier.size(48.dp),
            colors = IconButtonDefaults.iconButtonColors(containerColor = colors.surface, contentColor = colors.primary),
        ) {
            KestrelIcon(if (paused) KestrelIcons.Play else KestrelIcons.Pause, stringResource(if (paused) R.string.resume else R.string.pause))
        }
    }
    IconButton(
        onClick = onStop,
        enabled = enabled,
        modifier = Modifier.size(48.dp),
        colors = IconButtonDefaults.iconButtonColors(containerColor = colors.stopBackground, contentColor = colors.stopForeground),
    ) {
        KestrelIcon(KestrelIcons.Stop, stringResource(R.string.stop))
    }
}
