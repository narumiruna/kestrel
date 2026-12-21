package dev.narumi.kestrel.feature.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.i18n.speed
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
    RouteSettingsSummary(
        speedKmh = speedKmh,
        routeMode = routeMode,
        live = true,
        enabled = enabled,
        onSpeedChange = onSpeedChange,
        onModeChange = onModeChange,
        error = error,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RouteSettingsSummary(
    speedKmh: Double,
    routeMode: MovementEngine.Mode,
    live: Boolean,
    enabled: Boolean,
    onSpeedChange: (Double) -> Unit,
    onModeChange: (MovementEngine.Mode) -> Unit,
    error: String? = null,
) {
    val context = LocalContext.current
    val title = stringResource(if (live) R.string.playback_settings else R.string.preview_route_settings)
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
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).focusRequester(focus),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                SectionLabel(title)
                Text(stringResource(R.string.speed_and_mode, context.speed(speedKmh), routeMode.label()), style = MaterialTheme.typography.bodyMedium)
            }
            KestrelIcon(KestrelIcons.SettingsOutlined, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
    if (open) {
        val close = {
            open = false
            restoreFocus = true
        }
        ModalBottomSheet(
            onDismissRequest = close,
            sheetState =
                rememberBottomSheetState(
                    initialValue = SheetValue.Hidden,
                    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
                ),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(
                        if (live) R.string.changes_apply_now_without_restarting_the_route else R.string.speed_and_playback_mode_apply_when_the_route_starts,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!enabled) Text(stringResource(R.string.applying_playback_change))
                error?.let { MapFeedbackCard(it, isError = true) }
                RouteSettingsChoices(speedKmh, routeMode, enabled, onSpeedChange, onModeChange)
                TextButton(onClick = close, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.map_close))
                }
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
    SectionLabel(stringResource(R.string.speed))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        routeSpeedChoices(speedKmh).forEach { speed ->
            ChipChoice(
                label = context.speed(speed),
                selected = speed == speedKmh,
                enabled = enabled,
                onClick = { onSpeedChange(speed) },
            )
        }
    }
    SectionLabel(stringResource(R.string.mode))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MovementEngine.Mode.entries.forEach { mode ->
            ChipChoice(
                label = mode.label(),
                selected = mode == routeMode,
                enabled = enabled,
                onClick = { onModeChange(mode) },
            )
        }
    }
}
