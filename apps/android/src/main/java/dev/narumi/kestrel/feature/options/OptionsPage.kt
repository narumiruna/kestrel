package dev.narumi.kestrel.feature.options

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.narumi.kestrel.R
import dev.narumi.kestrel.ui.components.KestrelWordmark

private val ColorScheme.lightSurface get() = surface.luminance() > 0.5f
internal val ColorScheme.optionsBlue get() = if (lightSurface) Color(0xFF174FBC) else primary
internal val optionsLineHeight = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

@Composable
internal fun OptionsPage(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(modifier.fillMaxSize().background(colors.surface)) {
        val pinTitle = maxHeight >= 280.dp * LocalDensity.current.fontScale
        val scroll = Modifier.verticalScroll(rememberScrollState())
        Column(Modifier.fillMaxWidth().then(if (pinTitle) Modifier else scroll)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 9.dp, bottom = 18.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.options_settings),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.onSurface,
                    fontSize = 29.sp,
                    fontWeight = FontWeight.Bold,
                )
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    KestrelWordmark()
                }
            }
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .then(if (pinTitle) scroll else Modifier)
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 13.dp),
                verticalArrangement = Arrangement.spacedBy(17.dp),
            ) {
                content()
            }
        }
    }
}

@Composable
internal fun OptionsTaskGroup(
    title: String,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 1.dp)) {
        Text(
            text = title,
            modifier = Modifier.padding(top = 1.dp, bottom = 7.dp).semantics { heading() },
            color = if (colors.lightSurface) Color(0xFF506683) else colors.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge.copy(lineHeightStyle = optionsLineHeight),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.28.sp,
            lineHeight = 21.sp,
        )
        content()
    }
}
