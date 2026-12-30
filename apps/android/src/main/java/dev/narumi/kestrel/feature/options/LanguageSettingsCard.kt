package dev.narumi.kestrel.feature.options

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.i18n.AppLanguage

@Composable
internal fun LanguageSettingsCard(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    LocalConfiguration.current
    LanguageSettingsCard(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        selected = AppLanguage.selected(context),
        onSelect = { AppLanguage.select(context, it) },
    )
}

@Composable
internal fun LanguageSettingsCard(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    selected: String,
    onSelect: (String) -> Unit,
) {
    OptionsDisclosureCard(
        title = stringResource(OptionsSection.Language.title),
        icon = OptionsIcons.Globe,
        subtitle = stringResource(R.string.options_language_help),
        summary = AppLanguage.choices.first { it.tag == selected }.nativeName,
        expanded = expanded,
        onExpandedChange = onExpandedChange,
    ) {
        AppLanguage.choices.forEachIndexed { index, choice ->
            if (index > 0) HorizontalDivider()
            ListItem(
                headlineContent = { Text(choice.label) },
                leadingContent = { RadioButton(selected = selected == choice.tag, onClick = null) },
                modifier =
                    Modifier.fillMaxWidth().selectable(
                        selected = selected == choice.tag,
                        role = Role.RadioButton,
                        onClick = {
                            onExpandedChange(false)
                            onSelect(choice.tag)
                        },
                    ),
            )
        }
    }
}
