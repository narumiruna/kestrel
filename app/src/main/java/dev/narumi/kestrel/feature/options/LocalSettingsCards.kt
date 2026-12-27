package dev.narumi.kestrel.feature.options

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.data.RandomRoutePreference
import dev.narumi.kestrel.core.data.StartupPreference
import dev.narumi.kestrel.core.library.LibraryItemLabel
import dev.narumi.kestrel.core.library.LibraryItemWithContent
import dev.narumi.kestrel.core.library.description
import dev.narumi.kestrel.ui.components.KestrelIcons

@Composable
internal fun MapThumbnailsSwitch(
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    OptionsRow(
        title = stringResource(R.string.settings_map_thumbnails),
        summary = stringResource(R.string.settings_map_thumbnails_summary),
        icon = KestrelIcons.MapOutlined,
        modifier =
            Modifier.fillMaxWidth().toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
    ) {
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
internal fun StartupPreferenceCard(
    items: List<LibraryItemWithContent>,
    itemsLoading: Boolean,
    selectedItem: LibraryItemLabel?,
    startup: StartupPreference,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    saving: Boolean,
    error: String?,
    onSave: (StartupPreference, onSuccess: () -> Unit) -> Unit,
) {
    var draftMode by rememberSaveable { mutableStateOf(startup.mode) }
    var draftItemId by rememberSaveable { mutableStateOf(startup.libraryItemId) }
    val savedMode = effectiveStartupMode(startup.mode, selectedItem != null, itemsLoading)

    OptionsPanel(
        title = stringResource(OptionsSection.Startup.title),
        icon = OptionsIcons.Home,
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
                draftItemId = selectedItem?.id.takeIf { savedMode == StartupPreference.Mode.Favorite }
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
private fun OptionsSheetScope.StartupPreferenceEditor(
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
    val valid = mode != StartupPreference.Mode.Favorite || (!itemsLoading && items.any { it.item.id == itemId })
    Body(footer = { SettingsActions(saving, valid, onCancel, onSave) }) {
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
internal fun SettingsError(error: String?) {
    if (error != null) {
        val message = remember { BringIntoViewRequester() }
        LaunchedEffect(error) { message.bringIntoView() }
        Text(
            error,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.bringIntoViewRequester(message).semantics { liveRegion = LiveRegionMode.Assertive },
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
