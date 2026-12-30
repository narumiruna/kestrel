package dev.narumi.kestrel.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.narumi.kestrel.R

// Remove the adaptive launcher's padding when drawing the tinted mark in a toolbar.
private const val MARK_SCALE = 108f / 66f

@Composable
internal fun KestrelMark(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onPrimary,
) {
    Icon(
        painter = painterResource(R.drawable.ic_launcher_monochrome),
        contentDescription = null,
        modifier = modifier.size(24.dp).graphicsLayer(scaleX = MARK_SCALE, scaleY = MARK_SCALE),
        tint = tint,
    )
}

@Composable
internal fun KestrelWordmark() {
    val brand = MaterialTheme.colorScheme.primary
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        KestrelMark(tint = brand)
        Text(
            text = stringResource(R.string.app_name),
            color = brand,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}
