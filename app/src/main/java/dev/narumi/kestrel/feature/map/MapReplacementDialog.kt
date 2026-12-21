package dev.narumi.kestrel.feature.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.i18n.coordinates
import dev.narumi.kestrel.core.i18n.distance
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.core.location.RuntimeState
import dev.narumi.kestrel.core.location.haversineMeters
import dev.narumi.kestrel.ui.components.MapThumbnail
import dev.narumi.kestrel.ui.components.MapThumbnailCredit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ConfirmReplaceMockDialog(
    current: RuntimeState,
    draft: MapDraft,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    BasicAlertDialog(onDismissRequest = onDismiss) {
        ComparisonContent(current, draft, onConfirm, onDismiss)
    }
}

@Composable
internal fun ComparisonContent(
    current: RuntimeState,
    draft: MapDraft,
    onConfirm: () -> Unit = {},
    onDismiss: () -> Unit = {},
) {
    val context = LocalContext.current
    val currentPoints =
        when (current) {
            RuntimeState.Idle -> return
            is RuntimeState.Single -> listOf(current.point)
            is RuntimeState.Route -> current.waypoints
        }
    val paused = current is RuntimeState.Route && current.paused
    var reviewed by remember { mutableStateOf(current to draft) }
    val changed = reviewed != (current to draft)
    var submitted by remember(current, draft) { mutableStateOf(false) }
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column {
            MapThumbnailCredit(modifier = Modifier.padding(start = 20.dp, top = 16.dp, end = 20.dp))
            key(current, draft, changed) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        stringResource(R.string.replace_current_mock_2),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                    if (changed) {
                        Text(
                            stringResource(R.string.map_comparison_changed),
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
                        )
                    }
                    ComparisonTarget(
                        label = stringResource(R.string.map_current),
                        points = currentPoints,
                        summary = currentMockSummary(context, current),
                        paused = paused,
                    )
                    ComparisonTarget(
                        label = stringResource(R.string.map_after_replacement),
                        points = draft.waypoints,
                        summary = draft.summary(context),
                    )
                    Text(
                        stringResource(if (paused) R.string.map_cancel_keeps_paused else R.string.the_current_mock_keeps_running_unless_you_confirm),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        enabled = !submitted && draft.waypoints.isNotEmpty(),
                        onClick = {
                            if (changed) {
                                reviewed = current to draft
                            } else if (!submitted) {
                                submitted = true
                                onConfirm()
                            }
                        },
                    ) {
                        Text(stringResource(if (changed) R.string.map_review_changes else R.string.replace_current_mock))
                    }
                    TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            }
        }
    }
}

@Composable
private fun ComparisonTarget(
    label: String,
    points: List<LatLng>,
    summary: String,
    paused: Boolean = false,
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        MapThumbnail(points, modifier = Modifier.fillMaxWidth().height(112.dp))
        Text(summary, style = MaterialTheme.typography.bodyMedium)
        if (paused) Text(stringResource(R.string.route_paused), style = MaterialTheme.typography.labelLarge)
        if (points.size > 1) {
            val distance = remember(points) { points.zipWithNext(::haversineMeters).sum() }
            val start = coordinates(points.first().lat, points.first().lng)
            val end = coordinates(points.last().lat, points.last().lng)
            Text(
                stringResource(R.string.map_route_extent, context.distance(distance), start, end),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
