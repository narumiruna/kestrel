package dev.narumi.kestrel.feature.map

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Loop
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.i18n.displayNumber
import dev.narumi.kestrel.core.i18n.speed
import dev.narumi.kestrel.core.i18n.waypointCount
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.core.location.MovementEngine
import dev.narumi.kestrel.ui.components.KestrelIcon
import dev.narumi.kestrel.ui.components.KestrelIcons

internal fun routeSpeedChoices(currentSpeedKmh: Double): List<Double> = (listOf(5.0, 10.0, 15.0, 20.0) + currentSpeedKmh).distinct().sorted()

@Composable
internal fun LiveRouteSettingsCard(
    speedKmh: Double,
    routeMode: MovementEngine.Mode,
    enabled: Boolean,
    onSpeedChange: (Double) -> Unit,
    onModeChange: (MovementEngine.Mode) -> Unit,
    error: String? = null,
) {
    RouteSettingsSummary(speedKmh, routeMode, true, enabled, onSpeedChange, onModeChange, error = error)
}

@Composable
internal fun RoutePreviewControls(
    draft: MapDraft,
    enabled: Boolean,
    onSpeedChange: (Double) -> Unit,
    onModeChange: (MovementEngine.Mode) -> Unit,
    onPlay: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        RouteSettingsSummary(
            speedKmh = draft.speedKmh,
            routeMode = draft.routeMode,
            live = false,
            enabled = enabled,
            onSpeedChange = onSpeedChange,
            onModeChange = onModeChange,
            modifier = Modifier.weight(1f),
            previewPoints = draft.waypoints,
        )
        FilledIconButton(onClick = onPlay, enabled = enabled, modifier = Modifier.size(48.dp), shape = CircleShape) {
            KestrelIcon(KestrelIcons.Play, stringResource(if (enabled) R.string.play_route else R.string.applying), size = 26.dp)
        }
    }
}

@Composable
internal fun RouteSettingsSummary(
    speedKmh: Double,
    routeMode: MovementEngine.Mode,
    live: Boolean,
    enabled: Boolean,
    onSpeedChange: (Double) -> Unit,
    onModeChange: (MovementEngine.Mode) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    previewPoints: List<LatLng>? = null,
) {
    val speed = LocalContext.current.speed(speedKmh)
    val title = stringResource(if (live) R.string.playback_settings else R.string.map_parity_preview_settings)
    val summary = stringResource(R.string.speed_and_mode, speed, routeMode.label())
    var open by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    var restoreFocus by remember { mutableStateOf(false) }
    LaunchedEffect(open, enabled) {
        if (!open && enabled && restoreFocus) {
            restoreFocus = false
            focus.requestFocus()
        }
    }
    Surface(
        onClick = { open = true },
        enabled = enabled,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(top = if (previewPoints == null) 13.dp else 0.dp)
                .heightIn(min = 48.dp)
                .focusRequester(focus)
                .semantics {
                    contentDescription = title
                    stateDescription = summary
                },
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(18.dp),
    ) {
        SettingsValues(speed, routeMode, enabled, inline = previewPoints != null)
    }
    if (open) {
        SettingsSheet(
            title = title,
            live = live,
            enabled = enabled,
            error = error,
            close = {
                open = false
                restoreFocus = true
            },
        ) {
            if (previewPoints != null) {
                Text(
                    "${LocalContext.current.waypointCount(previewPoints.size)} · ${mapPreviewDistance(previewPoints)}",
                    color = MaterialTheme.colorScheme.mapPreviewAccent,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            RouteSettingsChoices(speedKmh, routeMode, enabled, onSpeedChange, onModeChange)
        }
    }
}

@Composable
private fun SettingsValues(
    speed: String,
    routeMode: MovementEngine.Mode,
    enabled: Boolean,
    inline: Boolean,
) {
    val gap = if (inline) 10.dp else 16.dp
    val modeIcon =
        when (routeMode) {
            MovementEngine.Mode.Once -> Icons.AutoMirrored.Outlined.ArrowForward
            MovementEngine.Mode.Loop -> Icons.Outlined.Loop
            MovementEngine.Mode.PingPong -> Icons.Outlined.Sync
        }
    Row(
        modifier = Modifier.clearAndSetSemantics {}.alpha(if (enabled) 1f else 0.6f).padding(horizontal = if (inline) 10.dp else 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SettingsValue(Icons.Outlined.Timer, speed)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(gap)) {
                Box(Modifier.size(1.dp, 19.dp).background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)))
                SettingsValue(modeIcon, routeMode.label())
            }
        }
        KestrelIcon(Icons.Outlined.Tune, contentDescription = null, size = 19.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingsValue(
    icon: ImageVector,
    value: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        KestrelIcon(icon, contentDescription = null, size = 19.dp)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(
    title: String,
    live: Boolean,
    enabled: Boolean,
    error: String?,
    close: () -> Unit,
    choices: @Composable () -> Unit,
) {
    MapPreviewSheet(
        onDismiss = close,
        sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
            ),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 12.dp)) {
            MapPreviewHeader(title, close)
            Column(
                modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 3.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    stringResource(if (live) R.string.changes_apply_now_without_restarting_the_route else R.string.map_parity_preview_note),
                    modifier = Modifier.padding(top = 8.dp, bottom = 3.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 15.sp,
                    lineHeight = 23.sp,
                )
                if (!enabled) Text(stringResource(R.string.applying_playback_change))
                error?.let { MapFeedbackCard(it, isError = true) }
                choices()
            }
            Button(
                onClick = close,
                modifier = Modifier.fillMaxWidth().padding(top = 30.dp).heightIn(min = 54.dp),
                shape = RoundedCornerShape(26.dp),
            ) {
                Text(stringResource(R.string.map_parity_done), fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            }
        }
    }
}

@Composable
internal fun RouteSettingsChoices(
    speedKmh: Double,
    routeMode: MovementEngine.Mode,
    enabled: Boolean,
    onSpeedChange: (Double) -> Unit,
    onModeChange: (MovementEngine.Mode) -> Unit,
) {
    val context = LocalContext.current
    RouteSegments(
        label = stringResource(R.string.speed_km_h),
        options = routeSpeedChoices(speedKmh),
        selected = speedKmh,
        enabled = enabled,
        text = { context.displayNumber(it) },
        onSelect = onSpeedChange,
    )
    RouteSegments(
        label = stringResource(R.string.mode),
        options = MovementEngine.Mode.entries,
        selected = routeMode,
        enabled = enabled,
        text = { it.label() },
        onSelect = onModeChange,
    )
}

@Composable
private fun <T> RouteSegments(
    label: String,
    options: List<T>,
    selected: T,
    enabled: Boolean,
    text: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val accent = colors.mapPreviewAccent
    val shape = RoundedCornerShape(18.dp)
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall, fontSize = 16.sp)
        FlowRow(
            modifier = Modifier.fillMaxWidth().selectableGroup().background(colors.surfaceContainerLow, shape),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            options.forEach { value ->
                val checked = value == selected
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .widthIn(min = 48.dp)
                            .heightIn(min = 48.dp)
                            .clip(shape)
                            .then(if (checked) Modifier.background(colors.primaryContainer).border(1.5.dp, accent, shape) else Modifier)
                            .selectable(checked, enabled, Role.RadioButton) { onSelect(value) }
                            .padding(horizontal = 3.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text(value),
                        color = if (checked) accent else colors.onSurfaceVariant,
                        fontSize = 15.sp,
                        fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
