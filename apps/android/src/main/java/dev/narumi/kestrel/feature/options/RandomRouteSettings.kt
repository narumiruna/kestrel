package dev.narumi.kestrel.feature.options

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.data.RandomRoutePreference
import kotlin.math.round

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

    fun setExpanded(next: Boolean) {
        if (saving) return
        onPointCountChange(preference.defaultPointCount.toString())
        onSpacingMetersChange(formatMeters(preference.defaultSpacingMeters))
        resetRequested = false
        onExpandedChange(next)
    }

    OptionsPanel(
        title = stringResource(OptionsSection.RandomRoute.title),
        icon = OptionsIcons.Shuffle,
        enabled = !saving,
        dismissible = !saving,
        subtitle = stringResource(R.string.options_route_fallback),
        summary =
            stringResource(
                R.string.options_route_brief,
                optionsNumber(preference.effectivePointCount),
                optionsNumber(preference.effectiveSpacingMeters),
            ),
        expanded = expanded,
        onExpandedChange = ::setExpanded,
    ) {
        RandomRouteEditor(
            pointCount = pointCount,
            spacingMeters = spacingMeters,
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
            onCancel = { setExpanded(false) },
            onSave = { onSave(resetToRecommended) { onExpandedChange(false) } },
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun OptionsSheetScope.RandomRouteEditor(
    pointCount: String,
    spacingMeters: String,
    resetToRecommended: Boolean,
    saving: Boolean,
    error: String?,
    onPointCountChange: (String) -> Unit,
    onSpacingMetersChange: (String) -> Unit,
    onUseRecommended: () -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    val points = pointCount.toIntOrNull()
    val spacing = spacingMeters.toDoubleOrNull()
    val valid = isValidRandomRoute(points, spacing)
    val focus = LocalFocusManager.current
    val limits =
        stringResource(
            R.string.options_route_limits,
            optionsNumber(RandomRoutePreference.MIN_POINT_COUNT),
            optionsNumber(RandomRoutePreference.MAX_POINT_COUNT),
            optionsNumber(RandomRoutePreference.MIN_SPACING_METERS),
            optionsNumber(RandomRoutePreference.MAX_SPACING_METERS),
        )
    Body(footer = { SettingsActions(saving, valid, onCancel, onSave) }) {
        RandomRoutePresets(points, spacing, enabled = !saving) { preset ->
            focus.clearFocus()
            onPointCountChange(preset.points.toString())
            onSpacingMetersChange(preset.spacingMeters.toString())
        }
        RouteFieldRow { modifier ->
            SettingsNumberField(
                label = stringResource(R.string.options_route_points),
                value = pointCount,
                onValueChange = onPointCountChange,
                enabled = !saving,
                invalidMessage = limits.takeUnless { isValidPointCount(points) },
                imeAction = ImeAction.Next,
                modifier = modifier,
            )
            SettingsNumberField(
                label = stringResource(R.string.options_route_spacing),
                value = spacingMeters,
                onValueChange = onSpacingMetersChange,
                enabled = !saving,
                invalidMessage = limits.takeUnless { isValidSpacing(spacing) },
                keyboardType = KeyboardType.Decimal,
                modifier = modifier,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = limits,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeightStyle = optionsLineHeight),
                lineHeight = 22.sp,
                color = if (valid) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
            )
            RouteEstimate(points, spacing)
            RecommendedValues(enabled = !saving, resetToRecommended = resetToRecommended) {
                focus.clearFocus()
                onUseRecommended()
            }
        }
        SettingsError(error)
    }
}

@Composable
private fun RouteFieldRow(fields: @Composable (Modifier) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= 244.dp * LocalDensity.current.fontScale) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Bottom) {
                fields(Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                fields(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun RandomRoutePresets(
    points: Int?,
    spacing: Double?,
    enabled: Boolean,
    onSelect: (RandomRoutePreset) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .background(colors.surfaceContainerLow, shape)
                .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        RandomRoutePreset.entries.forEach { preset ->
            val selected = points == preset.points && spacing == preset.spacingMeters.toDouble()
            val highlight =
                if (selected) {
                    Modifier.background(colors.primaryContainer).border(1.5.dp, colors.optionsBlue, shape)
                } else {
                    Modifier
                }
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .fillMaxHeight()
                        .clip(shape)
                        .then(highlight)
                        .selectable(selected, enabled = enabled, role = Role.RadioButton) { onSelect(preset) }
                        .padding(6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(preset.title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    color = if (selected) colors.optionsBlue else colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun RouteEstimate(
    points: Int?,
    spacing: Double?,
) {
    val colors = MaterialTheme.colorScheme
    val meters = estimatedDistanceMeters(points, spacing)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(colors.surfaceContainerLow, RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 13.dp),
    ) {
        Text(
            text = stringResource(R.string.options_route_length),
            style = MaterialTheme.typography.bodyMedium.copy(lineHeightStyle = optionsLineHeight),
            lineHeight = 22.sp,
            color = colors.onSurfaceVariant,
        )
        Text(
            text = meters?.let { formatDistance(it) } ?: "—",
            style = MaterialTheme.typography.headlineMedium.copy(lineHeightStyle = optionsLineHeight),
            fontWeight = FontWeight.SemiBold,
            color = colors.optionsBlue,
            lineHeight = 43.sp,
        )
        if (meters != null && points != null && spacing != null) {
            val waypoints = pluralStringResource(R.plurals.waypoint_count, points, optionsNumber(points))
            Text(
                text = stringResource(R.string.options_route_breakdown, waypoints, optionsNumber(points - 1), optionsNumber(spacing)),
                style = MaterialTheme.typography.bodyMedium.copy(lineHeightStyle = optionsLineHeight),
                lineHeight = 22.sp,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun formatDistance(meters: Double): String =
    if (meters >= 1000.0) {
        stringResource(R.string.options_distance_kilometers, optionsNumber(meters / 1000.0))
    } else {
        stringResource(R.string.options_distance_meters, optionsNumber(round(meters * 100) / 100))
    }

@Composable
private fun RecommendedValues(
    enabled: Boolean,
    resetToRecommended: Boolean,
    onClick: () -> Unit,
) {
    if (resetToRecommended) {
        Text(
            text = stringResource(R.string.settings_reset_effect),
            color = MaterialTheme.colorScheme.optionsBlue,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = 5.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text =
                stringResource(
                    R.string.options_route_reset,
                    optionsNumber(RandomRoutePreference.RECOMMENDED_POINT_COUNT),
                    optionsNumber(RandomRoutePreference.RECOMMENDED_SPACING_METERS),
                ),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.optionsBlue,
        )
    }
}
