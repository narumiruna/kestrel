package dev.narumi.kestrel.feature.options

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.narumi.kestrel.R
import dev.narumi.kestrel.ui.components.KestrelIcon

@Composable
internal fun OptionsSheetContent(
    title: String,
    subtitle: String,
    dismissible: Boolean,
    onDismiss: () -> Unit,
    content: @Composable OptionsSheetScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth().semantics { paneTitle = title }.imePadding()) {
        // On a short viewport the header and actions must not crowd out the focused field.
        val pinned = constraints.hasBoundedHeight && maxHeight >= 300.dp * LocalDensity.current.fontScale
        val scroll = Modifier.verticalScroll(rememberScrollState())
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(if (pinned || !constraints.hasBoundedHeight) Modifier else scroll)
                    .padding(horizontal = 20.dp)
                    .padding(top = 16.dp, bottom = 12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontSize = 22.sp,
                    lineHeight = 29.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                IconButton(onClick = onDismiss, enabled = dismissible) {
                    KestrelIcon(OptionsIcons.Close, contentDescription = stringResource(R.string.options_dismiss))
                }
            }
            val bodyModifier = if (pinned) Modifier.weight(1f, fill = false).then(scroll) else Modifier
            OptionsSheetScope(subtitle, bodyModifier).content()
        }
    }
}

internal class OptionsSheetScope(
    private val subtitle: String,
    private val bodyModifier: Modifier,
) {
    @Composable
    fun Body(
        footer: (@Composable () -> Unit)? = null,
        content: @Composable () -> Unit,
    ) {
        Column(
            modifier = bodyModifier.fillMaxWidth().padding(start = 3.dp, top = 14.dp, end = 3.dp, bottom = 3.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = subtitle,
                modifier = Modifier.padding(bottom = 2.dp),
                style = MaterialTheme.typography.bodyLarge.copy(lineHeightStyle = optionsLineHeight),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 15.sp,
                lineHeight = 23.sp,
            )
            content()
        }
        if (footer != null) {
            Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                footer()
            }
        }
    }
}

@Composable
internal fun SettingsActions(
    saving: Boolean,
    valid: Boolean,
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Button(
            modifier = Modifier.weight(0.68f).heightIn(min = 54.dp).fillMaxHeight(),
            enabled = !saving,
            onClick = onCancel,
            colors = ButtonDefaults.buttonColors(containerColor = colors.surfaceContainerLow, contentColor = colors.onSurface),
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        ) {
            ActionLabel(stringResource(R.string.options_cancel))
        }
        Button(
            modifier = Modifier.weight(1f).heightIn(min = 54.dp).fillMaxHeight(),
            enabled = !saving && valid,
            onClick = onSave,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        ) {
            ActionLabel(stringResource(if (saving) R.string.options_saving else R.string.options_save_changes))
        }
    }
}

@Composable
private fun ActionLabel(label: String) {
    Text(
        text = label,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )
}
