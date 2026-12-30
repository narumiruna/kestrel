package dev.narumi.kestrel.feature.map

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.narumi.kestrel.R
import dev.narumi.kestrel.ui.components.KestrelActionRow
import dev.narumi.kestrel.ui.components.KestrelCard
import dev.narumi.kestrel.ui.components.KestrelIcon
import dev.narumi.kestrel.ui.components.KestrelIcons
import dev.narumi.kestrel.ui.components.KestrelMark
import dev.narumi.kestrel.ui.components.onKeyboardActivate
import dev.narumi.kestrel.ui.theme.KestrelBlue40

@Composable
internal fun MapTargetSearchBar(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(34.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shadowElevation = 5.dp,
    ) {
        Row(
            modifier = Modifier.heightIn(min = 57.dp).padding(start = 19.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KestrelIcon(KestrelIcons.Search, contentDescription = null, size = 22.dp)
            Text(
                text = stringResource(R.string.map_parity_search),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
            )
            Box(
                modifier = Modifier.size(35.dp).background(KestrelBlue40, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                KestrelMark(modifier = Modifier.size(26.dp), tint = Color.White)
            }
        }
    }
}

@Composable
internal fun MapHintPill(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.map_parity_pick_hint),
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        fontSize = 15.sp,
        lineHeight = 22.5.sp,
        letterSpacing = 0.075.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun ReplacementPreviewCard(
    currentSummary: String,
    previewSummary: String? = null,
    applying: Boolean,
    onReplace: () -> Unit,
    onUndoLast: (() -> Unit)?,
    onCancelPreview: () -> Unit,
    ready: Boolean = true,
    currentStatus: String = stringResource(R.string.map_current),
    replaceLabel: String = stringResource(R.string.replace_current_mock),
    currentActions: @Composable () -> Unit = {},
    currentSettings: @Composable () -> Unit = {},
    previewContent: @Composable () -> Unit = {},
) {
    Column {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = 3.dp, bottom = 10.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(18.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(currentStatus, style = MaterialTheme.typography.labelMedium, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                    Text(currentSummary, style = MaterialTheme.typography.titleSmall, fontSize = 16.sp)
                }
                currentActions()
            }
            currentSettings()
        }
        previewSummary?.let { Text(stringResource(R.string.new_1_s, it), style = MaterialTheme.typography.titleMedium) }
        previewContent()
        if (onUndoLast != null) {
            TextButton(onClick = onUndoLast, enabled = !applying, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.undo_last_waypoint))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MapActionButton(
                text = stringResource(R.string.cancel_preview),
                onClick = onCancelPreview,
                enabled = !applying,
                modifier = Modifier.weight(0.64f),
                secondary = true,
            )
            MapActionButton(
                text = if (applying) stringResource(R.string.replacing) else replaceLabel,
                onClick = onReplace,
                enabled = ready && !applying,
                modifier =
                    Modifier
                        .weight(1f)
                        .then(if (ready && !applying) Modifier.onKeyboardActivate(onReplace).focusable() else Modifier),
            )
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
