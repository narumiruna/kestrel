package dev.narumi.kestrel.feature.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.i18n.coordinates
import dev.narumi.kestrel.core.i18n.labelResource
import dev.narumi.kestrel.core.i18n.speed
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.core.location.MovementEngine
import dev.narumi.kestrel.core.location.RuntimeState
import dev.narumi.kestrel.core.map.ThumbnailRenderer
import dev.narumi.kestrel.ui.components.MapThumbnail
import dev.narumi.kestrel.ui.components.MapThumbnailCredit
import dev.narumi.kestrel.ui.components.rememberThumbnailRenderer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ConfirmReplaceMockDialog(
    current: RuntimeState,
    draft: MapDraft,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    activeName: String? = null,
    draftName: String? = null,
) {
    MapPreviewSheet(
        sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
        onDismiss = onDismiss,
    ) {
        ComparisonContent(current, draft, onConfirm, onDismiss, activeName, draftName)
    }
}

@Composable
internal fun ComparisonContent(
    current: RuntimeState,
    draft: MapDraft,
    onConfirm: () -> Unit = {},
    onDismiss: () -> Unit = {},
    activeName: String? = null,
    draftName: String? = null,
) {
    val context = LocalContext.current
    val currentPoints =
        when (current) {
            RuntimeState.Idle -> return
            is RuntimeState.Single -> listOf(current.point)
            is RuntimeState.Route -> current.waypoints
        }
    val renderer = rememberThumbnailRenderer()
    val paused = current is RuntimeState.Route && current.paused
    val status =
        when {
            paused -> R.string.map_parity_paused
            current is RuntimeState.Route -> R.string.map_parity_playing
            else -> R.string.map_parity_mocking
        }
    var reviewed by remember { mutableStateOf(current to draft) }
    val changed = reviewed != (current to draft)
    var submitted by remember(current, draft) { mutableStateOf(false) }
    BoxWithConstraints(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
        val actionLimit = (maxHeight * 0.35f).coerceAtLeast(68.dp)
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            key(current, draft, changed) {
                Column(modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    MapPreviewHeader(stringResource(R.string.replace_current_mock_2), onDismiss)
                    Column(
                        modifier = Modifier.padding(start = 3.dp, end = 3.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ComparisonNotice(paused, changed)
                        ComparisonTarget(
                            label = "${stringResource(R.string.map_current)} · ${stringResource(status)}",
                            points = currentPoints,
                            renderer = renderer,
                            name = activeName,
                            summary = currentMockSummary(context, current),
                            namedRoute =
                                (current as? RuntimeState.Route)
                                    ?.takeIf { activeName != null && activeName != draftName }
                                    ?.let { namedRouteDetails(currentPoints, it.speedKmh, it.mode) },
                        )
                        ComparisonTarget(
                            label = stringResource(R.string.map_after_replacement),
                            points = draft.waypoints,
                            renderer = renderer,
                            name = draftName,
                            summary = draft.summary(context),
                            namedRoute =
                                if (draftName != null && draftName != activeName && draft.waypoints.size > 1) {
                                    namedRouteDetails(draft.waypoints, draft.speedKmh, draft.routeMode)
                                } else {
                                    null
                                },
                        )
                    }
                }
            }
            ComparisonActions(
                modifier = Modifier.heightIn(max = actionLimit),
                changed = changed,
                enabled = !submitted && draft.waypoints.isNotEmpty(),
                onDismiss = onDismiss,
                onConfirm = {
                    if (changed) {
                        reviewed = current to draft
                    } else if (!submitted) {
                        submitted = true
                        onConfirm()
                    }
                },
            )
            MapThumbnailCredit(modifier = Modifier.align(Alignment.CenterHorizontally).minimumInteractiveComponentSize())
        }
    }
}

@Composable
private fun ComparisonNotice(
    paused: Boolean,
    changed: Boolean,
) {
    Text(
        stringResource(if (paused) R.string.map_cancel_keeps_paused else R.string.the_current_mock_keeps_running_unless_you_confirm),
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 15.sp,
        lineHeight = 23.sp,
    )
    if (changed) {
        Text(
            stringResource(R.string.map_comparison_changed),
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
        )
    }
}

@Composable
private fun namedRouteDetails(
    points: List<LatLng>,
    speedKmh: Double,
    mode: MovementEngine.Mode,
): String = stringResource(R.string.route_details, mapPreviewDistance(points), LocalContext.current.speed(speedKmh), stringResource(mode.labelResource()))

@Composable
private fun ComparisonTarget(
    label: String,
    renderer: ThumbnailRenderer?,
    points: List<LatLng>,
    name: String?,
    summary: String,
    namedRoute: String?,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(colors.surfaceContainerLow, RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        MapThumbnail(points, renderer, modifier = Modifier.fillMaxWidth().height(103.dp).clip(RoundedCornerShape(14.dp)))
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.mapPreviewAccent,
            modifier = Modifier.semantics { heading() },
        )
        if (name.isNullOrBlank()) {
            Text(summary, style = MaterialTheme.typography.titleMedium, fontSize = 16.sp, lineHeight = 22.sp)
        } else {
            Text(name, style = MaterialTheme.typography.titleMedium, fontSize = 16.sp, lineHeight = 22.sp)
            Text(namedRoute ?: summary, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
        if (namedRoute == null && points.size > 1) {
            val start = coordinates(points.first().lat, points.first().lng)
            val end = coordinates(points.last().lat, points.last().lng)
            Text(
                stringResource(R.string.map_route_extent, mapPreviewDistance(points), start, end),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ComparisonActions(
    changed: Boolean,
    enabled: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val padding = PaddingValues(horizontal = 13.dp, vertical = 8.dp)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(top = 14.dp)
                .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Button(
            onClick = onDismiss,
            modifier = Modifier.weight(0.64f).fillMaxHeight().heightIn(min = 54.dp),
            shape = RoundedCornerShape(26.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.surfaceContainerLow, contentColor = colors.onSurface),
            contentPadding = padding,
        ) {
            Text(stringResource(R.string.map_replacement_back), style = MaterialTheme.typography.titleSmall, fontSize = 16.sp, textAlign = TextAlign.Center)
        }
        Button(
            onClick = onConfirm,
            enabled = enabled,
            modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 54.dp),
            shape = RoundedCornerShape(28.dp),
            contentPadding = padding,
        ) {
            Text(
                stringResource(if (changed) R.string.map_review_changes else R.string.replace_current_mock),
                style = MaterialTheme.typography.titleSmall,
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}
