package dev.narumi.kestrel.feature.options

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.data.MockPlaybackSettings
import dev.narumi.kestrel.core.data.RandomRoutePreference
import dev.narumi.kestrel.core.data.StartupPreference
import dev.narumi.kestrel.core.library.LibraryItemWithContent
import dev.narumi.kestrel.core.library.description
import dev.narumi.kestrel.ui.components.KestrelActionRow
import dev.narumi.kestrel.ui.components.KestrelIcons

@Composable
internal fun StartupPreferenceCard(
    items: List<LibraryItemWithContent>,
    itemsLoading: Boolean,
    startup: StartupPreference,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    saving: Boolean,
    error: String?,
    onSave: (StartupPreference, onSuccess: () -> Unit) -> Unit,
) {
    var draftMode by rememberSaveable { mutableStateOf(startup.mode) }
    var draftItemId by rememberSaveable { mutableStateOf(startup.libraryItemId) }
    val selectedItem = items.firstOrNull { it.item.id == startup.libraryItemId }
    val savedMode = effectiveStartupMode(startup.mode, selectedItem != null, itemsLoading)

    OptionsDisclosureCard(
        title = stringResource(OptionsSection.Startup.title),
        icon = KestrelIcons.Explore,
        subtitle = stringResource(R.string.options_startup_help),
        summary =
            if (itemsLoading && startup.mode == StartupPreference.Mode.Favorite) {
                stringResource(R.string.options_loading_favorite)
            } else {
                startupSummary(savedMode, selectedItem?.name, selectedItem?.kind).text()
            },
        expanded = expanded,
        enabled = !saving && !itemsLoading,
        dismissible = !saving,
        onExpandedChange = { next ->
            if (next) {
                draftMode = savedMode
                draftItemId = selectedItem?.item?.id.takeIf { savedMode == StartupPreference.Mode.Favorite }
            }
            onExpandedChange(next)
        },
    ) {
        StartupPreferenceEditor(
            items = items,
            itemsLoading = itemsLoading,
            mode = draftMode,
            itemId = draftItemId,
            saving = saving,
            error = error,
            onModeChange = { mode ->
                draftMode = mode
                if (mode != StartupPreference.Mode.Favorite) draftItemId = null
            },
            onItemChange = { draftItemId = it },
            onCancel = { onExpandedChange(false) },
            onSave = {
                onSave(
                    StartupPreference(
                        mode = draftMode,
                        libraryItemId = draftItemId.takeIf { draftMode == StartupPreference.Mode.Favorite },
                    ),
                ) { onExpandedChange(false) }
            },
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun StartupPreferenceEditor(
    items: List<LibraryItemWithContent>,
    itemsLoading: Boolean,
    mode: StartupPreference.Mode,
    itemId: String?,
    saving: Boolean,
    error: String?,
    onModeChange: (StartupPreference.Mode) -> Unit,
    onItemChange: (String) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    StartupRadioRow(
        label = stringResource(R.string.options_last_map_view),
        supporting = stringResource(R.string.options_last_map_view_help),
        selected = mode == StartupPreference.Mode.Last,
        enabled = !saving,
        onSelect = { onModeChange(StartupPreference.Mode.Last) },
    )
    HorizontalDivider()
    StartupRadioRow(
        label = stringResource(R.string.options_current_location),
        supporting = stringResource(R.string.options_current_location_help),
        selected = mode == StartupPreference.Mode.Current,
        enabled = !saving,
        onSelect = { onModeChange(StartupPreference.Mode.Current) },
    )
    HorizontalDivider()
    StartupRadioRow(
        label = stringResource(R.string.options_a_favorite),
        supporting = if (items.isEmpty()) stringResource(R.string.options_create_favorite_first) else stringResource(R.string.options_choose_favorite_before_saving),
        selected = mode == StartupPreference.Mode.Favorite,
        enabled = !itemsLoading && items.isNotEmpty() && !saving,
        onSelect = { onModeChange(StartupPreference.Mode.Favorite) },
    )
    if (mode == StartupPreference.Mode.Favorite) {
        FavoriteStartupChoices(items, itemId, saving, onItemChange)
    }
    SettingsError(error)
    KestrelActionRow {
        OutlinedButton(onClick = onCancel, enabled = !saving) { Text(stringResource(R.string.options_cancel)) }
        Button(
            enabled = !saving && (mode != StartupPreference.Mode.Favorite || (!itemsLoading && items.any { it.item.id == itemId })),
            onClick = onSave,
        ) { Text(if (saving) stringResource(R.string.options_saving) else stringResource(R.string.options_save_changes)) }
    }
}

@Composable
private fun FavoriteStartupChoices(
    items: List<LibraryItemWithContent>,
    itemId: String?,
    saving: Boolean,
    onItemChange: (String) -> Unit,
) {
    items.forEachIndexed { index, item ->
        if (index > 0) HorizontalDivider()
        StartupRadioRow(
            label = item.name,
            supporting = "${item.description(LocalContext.current)}\n${stringResource(startupFavoriteEffect(item.kind))}",
            selected = itemId == item.item.id,
            enabled = !saving,
            onSelect = { onItemChange(item.item.id) },
        )
    }
}

@Composable
internal fun MockPlaybackSettingsCard(
    settings: MockPlaybackSettings,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    saving: Boolean,
    error: String?,
    onSave: (Int, onSuccess: () -> Unit) -> Unit,
) {
    val seconds = settings.progressWriteIntervalSeconds
    var draftSeconds by rememberSaveable { mutableStateOf(seconds) }
    OptionsDisclosureCard(
        title = stringResource(OptionsSection.Playback.title),
        icon = KestrelIcons.Restore,
        subtitle = stringResource(R.string.options_playback_help),
        summary = stringResource(R.string.settings_seconds, optionsNumber(seconds)),
        enabled = !saving,
        dismissible = !saving,
        expanded = expanded,
        onExpandedChange = { next ->
            if (!saving) {
                if (next) draftSeconds = seconds
                onExpandedChange(next)
            }
        },
    ) {
        RecoveryEditor(
            seconds = draftSeconds,
            saving = saving,
            error = error,
            onSecondsChange = { draftSeconds = it },
            onCancel = { onExpandedChange(false) },
            onSave = { onSave(draftSeconds) { onExpandedChange(false) } },
        )
    }
}

@Suppress("LongParameterList")
@Composable
internal fun RecoveryEditor(
    seconds: Int,
    saving: Boolean,
    error: String?,
    onSecondsChange: (Int) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    Text(text = playbackSummary(seconds).text(), style = MaterialTheme.typography.titleSmall)
    Text(
        text = stringResource(R.string.options_playback_notice),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    KestrelActionRow {
        listOf(1, 5, 15).forEach { value ->
            OutlinedButton(
                onClick = { onSecondsChange(value) },
                enabled = !saving,
                modifier = Modifier.semantics { selected = seconds == value },
            ) {
                val label = stringResource(R.string.settings_seconds, optionsNumber(value))
                Text(if (seconds == value) stringResource(R.string.options_selected_value, label) else label)
            }
        }
    }
    Text(
        pluralStringResource(R.plurals.options_custom_seconds, seconds, optionsNumber(seconds)),
        style = MaterialTheme.typography.labelLarge,
    )
    KestrelActionRow {
        OutlinedButton(
            onClick = { onSecondsChange(seconds - 1) },
            enabled = !saving && seconds > MockPlaybackSettings.MIN_PROGRESS_WRITE_INTERVAL_SECONDS,
        ) { Text(stringResource(R.string.options_decrease_second)) }
        OutlinedButton(
            onClick = { onSecondsChange(seconds + 1) },
            enabled = !saving && seconds < MockPlaybackSettings.MAX_PROGRESS_WRITE_INTERVAL_SECONDS,
        ) { Text(stringResource(R.string.options_increase_second)) }
    }
    SettingsError(error)
    KestrelActionRow {
        OutlinedButton(onClick = onCancel, enabled = !saving) { Text(stringResource(R.string.options_cancel)) }
        Button(onClick = onSave, enabled = !saving) { Text(if (saving) stringResource(R.string.options_saving) else stringResource(R.string.options_save_changes)) }
    }
}

@Suppress("LongParameterList")
@Composable
internal fun RandomRouteDefaultsCard(
    pointCount: String,
    spacingMeters: String,
    preference: RandomRoutePreference,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onPointCountChange: (String) -> Unit,
    onSpacingMetersChange: (String) -> Unit,
    saving: Boolean,
    error: String?,
    onSave: (resetToRecommended: Boolean, onSuccess: () -> Unit) -> Unit,
) {
    var resetRequested by rememberSaveable { mutableStateOf(false) }
    val resetToRecommended =
        resetRequested &&
            pointCount.toIntOrNull() == RandomRoutePreference.RECOMMENDED_POINT_COUNT &&
            spacingMeters.toDoubleOrNull() == RandomRoutePreference.RECOMMENDED_SPACING_METERS
    OptionsDisclosureCard(
        title = stringResource(OptionsSection.RandomRoute.title),
        icon = KestrelIcons.RouteOutlined,
        enabled = !saving,
        dismissible = !saving,
        subtitle = stringResource(R.string.options_random_route_help),
        summary = randomRouteSummary(preference.effectivePointCount, preference.effectiveSpacingMeters, preference.usesLastSettings).text(),
        expanded = expanded,
        onExpandedChange = { next ->
            if (!saving) {
                if (next) {
                    onPointCountChange(preference.defaultPointCount.toString())
                    onSpacingMetersChange(formatMeters(preference.defaultSpacingMeters))
                    resetRequested = false
                }
                onExpandedChange(next)
            }
        },
    ) {
        RandomRouteEditor(
            pointCount = pointCount,
            spacingMeters = spacingMeters,
            preference = preference,
            resetToRecommended = resetToRecommended,
            saving = saving,
            error = error,
            onPointCountChange = {
                resetRequested = false
                onPointCountChange(it)
            },
            onSpacingMetersChange = {
                resetRequested = false
                onSpacingMetersChange(it)
            },
            onUseRecommended = {
                resetRequested = true
                onPointCountChange(RandomRoutePreference.RECOMMENDED_POINT_COUNT.toString())
                onSpacingMetersChange(formatMeters(RandomRoutePreference.RECOMMENDED_SPACING_METERS))
            },
            onCancel = { onExpandedChange(false) },
            onSave = { onSave(resetToRecommended) { onExpandedChange(false) } },
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun RandomRouteEditor(
    pointCount: String,
    spacingMeters: String,
    preference: RandomRoutePreference,
    resetToRecommended: Boolean,
    saving: Boolean,
    error: String?,
    onPointCountChange: (String) -> Unit,
    onSpacingMetersChange: (String) -> Unit,
    onUseRecommended: () -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    val parsedPointCount = pointCount.toIntOrNull()
    val parsedSpacing = spacingMeters.toDoubleOrNull()
    Text(
        text =
            if (preference.usesLastSettings) {
                stringResource(R.string.options_random_last_used_help)
            } else {
                stringResource(R.string.options_random_defaults_help)
            },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    RandomRoutePresets(enabled = !saving) { preset ->
        onPointCountChange(preset.points.toString())
        onSpacingMetersChange(preset.spacingMeters.toString())
    }
    OutlinedTextField(
        value = pointCount,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        onValueChange = onPointCountChange,
        label = { Text(stringResource(R.string.options_point_count)) },
        isError = pointCount.isNotBlank() && !isValidPointCount(parsedPointCount),
        singleLine = true,
        enabled = !saving,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = spacingMeters,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        onValueChange = onSpacingMetersChange,
        label = { Text(stringResource(R.string.options_spacing_meters)) },
        supportingText = { Text(stringResource(R.string.options_decimal_input_help)) },
        isError = spacingMeters.isNotBlank() && !isValidSpacing(parsedSpacing),
        singleLine = true,
        enabled = !saving,
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        text = stringResource(R.string.options_estimated_distance, estimatedDistance(parsedPointCount, parsedSpacing)),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (resetToRecommended) {
        Text(stringResource(R.string.settings_reset_effect), color = MaterialTheme.colorScheme.primary)
    }
    SettingsError(error)
    KestrelActionRow {
        OutlinedButton(onClick = onUseRecommended, enabled = !saving) { Text(stringResource(R.string.options_use_recommended)) }
        OutlinedButton(onClick = onCancel, enabled = !saving) { Text(stringResource(R.string.options_cancel)) }
        Button(
            onClick = onSave,
            enabled = isValidRandomRoute(parsedPointCount, parsedSpacing) && !saving,
        ) { Text(if (saving) stringResource(R.string.options_saving) else stringResource(R.string.options_save_changes)) }
    }
}

@Composable
private fun RandomRoutePresets(
    enabled: Boolean,
    onSelect: (RandomRoutePreset) -> Unit,
) {
    KestrelActionRow {
        RandomRoutePreset.entries.forEach { preset ->
            OutlinedButton(onClick = { onSelect(preset) }, enabled = enabled) {
                Text(stringResource(preset.title, optionsNumber(preset.points), optionsNumber(preset.spacingMeters)))
            }
        }
    }
}

@Composable
private fun SettingsError(error: String?) {
    if (error != null) {
        Text(
            error,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
        )
    }
}

internal fun effectiveStartupMode(
    mode: StartupPreference.Mode,
    favoriteExists: Boolean,
    itemsLoading: Boolean,
): StartupPreference.Mode =
    if (mode == StartupPreference.Mode.Favorite && !itemsLoading && !favoriteExists) {
        StartupPreference.Mode.Last
    } else {
        mode
    }

@Composable
private fun estimatedDistance(
    pointCount: Int?,
    spacingMeters: Double?,
): String = estimatedDistanceMeters(pointCount, spacingMeters)?.let { formatDistance(it) } ?: "—"

internal fun estimatedDistanceMeters(
    pointCount: Int?,
    spacingMeters: Double?,
): Double? =
    if (pointCount != null && spacingMeters != null && isValidRandomRoute(pointCount, spacingMeters)) {
        (pointCount - 1) * spacingMeters
    } else {
        null
    }

internal suspend fun saveRandomRouteDefaults(
    pointCount: String,
    spacingMeters: String,
    resetToRecommended: Boolean,
    save: suspend (Int, Double) -> Unit,
    reset: suspend () -> Unit,
) {
    val points = pointCount.toInt()
    val spacing = spacingMeters.toDouble()
    require(isValidRandomRoute(points, spacing))
    if (resetToRecommended) {
        require(points == RandomRoutePreference.RECOMMENDED_POINT_COUNT && spacing == RandomRoutePreference.RECOMMENDED_SPACING_METERS)
        reset()
    } else {
        save(points, spacing)
    }
}

internal fun isValidPointCount(value: Int?): Boolean = value != null && value in RandomRoutePreference.MIN_POINT_COUNT..RandomRoutePreference.MAX_POINT_COUNT

internal fun isValidSpacing(value: Double?): Boolean =
    value != null &&
        value >= RandomRoutePreference.MIN_SPACING_METERS &&
        value <= RandomRoutePreference.MAX_SPACING_METERS

internal fun isValidRandomRoute(
    pointCount: Int?,
    spacingMeters: Double?,
): Boolean = isValidPointCount(pointCount) && isValidSpacing(spacingMeters)

internal fun formatMeters(value: Double): String = if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()

@Composable
private fun formatDistance(meters: Double): String =
    if (meters >= 1000.0) {
        stringResource(R.string.options_distance_kilometers, optionsNumber(kotlin.math.round(meters / 100.0) / 10.0))
    } else {
        stringResource(R.string.options_distance_meters, optionsNumber(meters))
    }

@Composable
private fun StartupRadioRow(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
    enabled: Boolean = true,
    supporting: String? = null,
) {
    ListItem(
        headlineContent = { Text(label) },
        supportingContent = supporting?.let { { Text(it) } },
        leadingContent = { RadioButton(selected = selected, onClick = null, enabled = enabled) },
        modifier = Modifier.fillMaxWidth().selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect),
    )
}

@Suppress("UnusedPrivateFunction")
@Preview(showBackground = true)
@Composable
private fun MockPlaybackSettingsCardPreview() {
    MaterialTheme {
        MockPlaybackSettingsCard(
            settings = MockPlaybackSettings(progressWriteIntervalSeconds = 10),
            expanded = true,
            onExpandedChange = {},
            saving = false,
            error = null,
            onSave = { _, _ -> },
        )
    }
}
