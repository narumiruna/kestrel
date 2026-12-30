package dev.narumi.kestrel.feature.options

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.data.MockPlaybackSettings
import dev.narumi.kestrel.ui.components.KestrelIcon
import dev.narumi.kestrel.ui.components.KestrelIcons

private enum class RecoveryPreset(
    @param:StringRes val title: Int,
    val seconds: Int,
) {
    Accurate(R.string.options_recovery_precise, MockPlaybackSettings.MIN_PROGRESS_WRITE_INTERVAL_SECONDS),
    Balanced(R.string.options_recovery_balance, MockPlaybackSettings.DEFAULT_PROGRESS_WRITE_INTERVAL_SECONDS),
    FewerWrites(R.string.options_recovery_less, 15),
}

internal fun recoveryIntervalSeconds(input: String): Int? =
    input
        .takeIf { text -> text.all(Char::isDigit) }
        ?.toIntOrNull()
        ?.takeIf { it in MockPlaybackSettings.MIN_PROGRESS_WRITE_INTERVAL_SECONDS..MockPlaybackSettings.MAX_PROGRESS_WRITE_INTERVAL_SECONDS }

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
    var draft by rememberSaveable { mutableStateOf<String?>(null) }

    fun setExpanded(next: Boolean) {
        if (saving) return
        draft = if (next) seconds.toString() else null
        onExpandedChange(next)
    }

    OptionsPanel(
        title = stringResource(OptionsSection.Playback.title),
        icon = OptionsIcons.Timer,
        subtitle = stringResource(R.string.options_recovery_intro),
        summary = stringResource(R.string.settings_seconds, optionsNumber(seconds)),
        enabled = !saving,
        dismissible = !saving,
        expanded = expanded,
        onExpandedChange = ::setExpanded,
    ) {
        RecoveryEditor(
            seconds = seconds,
            draft = draft,
            saving = saving,
            error = error,
            onSecondsChange = { draft = it },
            onCancel = { setExpanded(false) },
            onSave = { interval -> onSave(interval) { onExpandedChange(false) } },
        )
    }
}

@Composable
internal fun OptionsSheetScope.RecoveryEditor(
    seconds: Int,
    saving: Boolean,
    error: String?,
    onSecondsChange: (String) -> Unit,
    onCancel: () -> Unit,
    onSave: (Int) -> Unit,
    draft: String? = null,
) {
    val input = draft ?: seconds.toString()
    val interval = recoveryIntervalSeconds(input)
    val focus = LocalFocusManager.current
    val label =
        stringResource(
            R.string.options_recovery_interval,
            optionsNumber(MockPlaybackSettings.MIN_PROGRESS_WRITE_INTERVAL_SECONDS),
            optionsNumber(MockPlaybackSettings.MAX_PROGRESS_WRITE_INTERVAL_SECONDS),
        )
    Body(
        footer = {
            SettingsActions(saving, valid = interval != null, onCancel = onCancel) {
                interval?.let(onSave)
            }
        },
    ) {
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            RecoveryPreset.entries.forEach { preset ->
                RecoveryChoice(preset, selected = interval == preset.seconds, enabled = !saving) {
                    focus.clearFocus()
                    onSecondsChange(preset.seconds.toString())
                }
            }
        }
        SettingsNumberField(
            label = label,
            value = input,
            enabled = !saving,
            onValueChange = onSecondsChange,
            invalidMessage = label.takeIf { interval == null },
            modifier = Modifier.fillMaxWidth(),
        )
        if (interval != null) {
            val duration = stringResource(R.string.settings_seconds, optionsNumber(interval))
            Text(
                text = stringResource(R.string.options_recovery_saved, duration),
                style = MaterialTheme.typography.bodyMedium.copy(lineHeightStyle = optionsLineHeight),
                fontSize = 15.sp,
                lineHeight = 23.sp,
                color = MaterialTheme.colorScheme.onSurface,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 13.dp),
            )
        }
        SettingsError(error)
    }
}

@Composable
private fun RecoveryChoice(
    preset: RecoveryPreset,
    selected: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(15.dp)
    val duration = stringResource(R.string.settings_seconds, optionsNumber(preset.seconds))
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 67.dp)
                .clip(shape)
                .background(if (selected) colors.primaryContainer else colors.surface)
                .border(1.dp, if (selected) colors.optionsBlue else colors.outlineVariant, shape)
                .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect)
                .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(preset.title),
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                fontSize = 16.sp,
                lineHeight = 22.sp,
            )
            Text(
                text = stringResource(R.string.options_recovery_replay, duration),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                fontWeight = FontWeight.Medium,
            )
        }
        Box(
            modifier =
                Modifier
                    .size(21.dp)
                    .then(
                        if (selected) {
                            Modifier.background(colors.primary, CircleShape)
                        } else {
                            Modifier.border(1.5.dp, colors.onSurfaceVariant, CircleShape)
                        },
                    ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                KestrelIcon(KestrelIcons.Confirm, contentDescription = null, tint = colors.onPrimary, size = 15.dp)
            }
        }
    }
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
