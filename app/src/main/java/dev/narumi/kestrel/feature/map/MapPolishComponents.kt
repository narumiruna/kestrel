package dev.narumi.kestrel.feature.map

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.narumi.kestrel.R
import dev.narumi.kestrel.ui.components.KestrelActionRow
import dev.narumi.kestrel.ui.components.KestrelCard
import dev.narumi.kestrel.ui.components.KestrelIcon
import dev.narumi.kestrel.ui.components.KestrelIcons
import dev.narumi.kestrel.ui.components.onKeyboardActivate

@Composable
internal fun MapTargetSearchBar(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 3.dp,
    ) {
        Row(
            modifier = Modifier.heightIn(min = 56.dp).padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KestrelIcon(
                imageVector = KestrelIcons.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(resources.getString(R.string.choose_target), style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
internal fun MapHintPill(modifier: Modifier = Modifier) {
    val resources = LocalResources.current
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shadowElevation = 1.dp,
    ) {
        Text(
            text = resources.getString(R.string.tap_to_preview_hold_for_actions),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

@Composable
internal fun ReplacementPreviewCard(
    currentSummary: String,
    previewSummary: String,
    applying: Boolean,
    onReplace: () -> Unit,
    onUndoLast: () -> Unit,
    onCancelPreview: () -> Unit,
    ready: Boolean = true,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(R.string.current_1_s, currentSummary),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.new_1_s, previewSummary),
            style = MaterialTheme.typography.titleSmall,
        )
        Button(
            onClick = onReplace,
            enabled = ready && !applying,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .then(if (ready && !applying) Modifier.onKeyboardActivate(onReplace).focusable() else Modifier),
        ) {
            Text(stringResource(if (applying) R.string.replacing else R.string.replace_current_mock))
        }
        KestrelActionRow {
            TextButton(onClick = onCancelPreview, enabled = !applying, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.cancel_preview))
            }
            TextButton(onClick = onUndoLast, enabled = !applying, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.undo_last_waypoint))
            }
        }
    }
}

@Composable
internal fun MapFeedbackCard(
    message: String,
    isError: Boolean,
) {
    val liveRegionMode = if (isError) LiveRegionMode.Assertive else LiveRegionMode.Polite
    KestrelCard(
        modifier = Modifier.semantics { liveRegion = liveRegionMode },
    ) {
        Text(
            text = message,
            modifier = Modifier.semantics { liveRegion = liveRegionMode },
            style = MaterialTheme.typography.bodyMedium,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
internal fun DraftPreviewActionsCard(
    waypointCount: Int,
    enabled: Boolean,
    onUndoLast: () -> Unit,
    onClear: () -> Unit,
    onSavePreview: () -> Unit,
    onGenerate: () -> Unit,
) {
    val resources = LocalResources.current
    var menuExpanded by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        KestrelActionRow(modifier = Modifier.weight(1f)) {
            OutlinedButton(
                onClick = onSavePreview,
                enabled = enabled && waypointCount > 0,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(if (waypointCount == 1) resources.getString(R.string.save_point) else resources.getString(R.string.save_route))
            }
            TextButton(onClick = onUndoLast, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.undo_last_waypoint))
            }
        }
        Box {
            IconButton(onClick = { menuExpanded = true }, enabled = enabled) {
                KestrelIcon(KestrelIcons.More, contentDescription = resources.getString(R.string.more_preview_actions))
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(
                    text = { Text(resources.getString(R.string.clear_preview)) },
                    enabled = enabled,
                    onClick = {
                        menuExpanded = false
                        onClear()
                    },
                )
                DropdownMenuItem(
                    text = { Text(resources.getString(R.string.replace_with_random_route)) },
                    enabled = enabled,
                    onClick = {
                        menuExpanded = false
                        onGenerate()
                    },
                )
            }
        }
    }
}
