package dev.narumi.kestrel.feature.options

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun SettingsNumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    invalidMessage: String?,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Number,
    imeAction: ImeAction = ImeAction.Done,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    var focused by remember { mutableStateOf(false) }
    val intoView = remember { BringIntoViewRequester() }
    val keyboardHeight = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(focused, keyboardHeight) {
        if (focused && keyboardHeight > 0) intoView.bringIntoView()
    }
    val outline =
        when {
            invalidMessage != null -> Modifier.border(2.dp, colors.error, shape)
            focused -> Modifier.border(2.dp, colors.optionsBlue, shape)
            else -> Modifier
        }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface, fontWeight = FontWeight.Medium),
        cursorBrush = SolidColor(colors.primary),
        modifier =
            modifier
                .bringIntoViewRequester(intoView)
                .onFocusChanged { focused = it.isFocused }
                .semantics { if (invalidMessage != null) error(invalidMessage) },
        decorationBox = { input ->
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(lineHeightStyle = optionsLineHeight),
                    lineHeight = 19.sp,
                    color = if (invalidMessage == null) colors.onSurface else colors.error,
                )
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 51.dp)
                            .background(colors.surfaceContainerLow, shape)
                            .then(outline)
                            .padding(horizontal = 13.dp, vertical = 10.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    input()
                }
            }
        },
    )
}
