package dev.narumi.kestrel.feature.options

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.narumi.kestrel.ui.components.KestrelIcon
import dev.narumi.kestrel.ui.components.KestrelIcons

@Composable
internal fun OptionsDisclosureCard(
    title: String,
    subtitle: String,
    summary: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    icon: ImageVector = KestrelIcons.SettingsOutlined,
    enabled: Boolean = true,
    dismissible: Boolean = true,
    warning: Boolean = false,
    content: @Composable () -> Unit,
) {
    OptionsPanel(title, subtitle, summary, expanded, onExpandedChange, icon, enabled, dismissible, warning) {
        Body(content = content)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OptionsPanel(
    title: String,
    subtitle: String,
    summary: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    icon: ImageVector,
    enabled: Boolean,
    dismissible: Boolean,
    warning: Boolean = false,
    editor: @Composable OptionsSheetScope.() -> Unit,
) {
    val rowFocus = remember { FocusRequester() }
    var wasExpanded by remember { mutableStateOf(expanded) }
    LaunchedEffect(expanded) {
        if (wasExpanded && !expanded) rowFocus.requestFocus()
        wasExpanded = expanded
    }
    val disclosureDescription = stringResource(optionsDisclosureStateDescription(expanded))
    OptionsRow(
        title = title,
        summary = summary,
        icon = icon,
        warning = warning,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 76.dp)
                .focusRequester(rowFocus)
                .semantics { stateDescription = disclosureDescription }
                .clickable(enabled = enabled, role = Role.Button) { onExpandedChange(true) },
    )
    if (expanded) {
        val canDismiss by rememberUpdatedState(dismissible)
        ModalBottomSheet(
            onDismissRequest = { if (canDismiss) onExpandedChange(false) },
            sheetState =
                rememberBottomSheetState(
                    initialValue = SheetValue.Hidden,
                    enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
                    confirmValueChange = { it != SheetValue.Hidden || canDismiss },
                ),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = null,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            scrimColor = Color(0x5909162F),
        ) {
            OptionsSheetContent(title, subtitle, dismissible, onDismiss = { onExpandedChange(false) }, content = editor)
        }
    }
}

@Composable
internal fun OptionsRow(
    title: String,
    summary: String,
    icon: ImageVector,
    warning: Boolean = false,
    modifier: Modifier = Modifier,
    trailingContent: @Composable () -> Unit = {
        KestrelIcon(OptionsIcons.Chevron, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 18.dp)
    },
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(42.dp).background(colors.surfaceContainerLow, RoundedCornerShape(15.dp)),
            contentAlignment = Alignment.Center,
        ) {
            KestrelIcon(icon, contentDescription = null, tint = colors.optionsBlue, size = 22.dp)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontSize = 17.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
            )
            Text(
                summary,
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 15.sp,
                fontWeight = FontWeight.Normal,
                color = if (warning) colors.error else colors.onSurfaceVariant,
            )
        }
        trailingContent()
    }
}
