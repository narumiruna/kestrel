package dev.narumi.kestrel.ui

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import dev.narumi.kestrel.R
import dev.narumi.kestrel.feature.map.MapHintPill
import dev.narumi.kestrel.feature.map.MapTargetSearchBar
import dev.narumi.kestrel.feature.options.OptionsDisclosureCard
import dev.narumi.kestrel.feature.options.OptionsSection
import dev.narumi.kestrel.feature.options.OptionsTaskGroup
import dev.narumi.kestrel.ui.components.KestrelIcons
import dev.narumi.kestrel.ui.theme.KestrelTheme

@PreviewTest
@Preview(name = "Settings light", widthDp = 360, heightDp = 760)
@Preview(name = "Settings dark", widthDp = 360, heightDp = 760, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Settings narrow large text", widthDp = 320, heightDp = 760, fontScale = 2f)
@Composable
fun SettingsVisualPolishScreenshot() {
    KestrelTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(stringResource(R.string.options_settings), style = MaterialTheme.typography.headlineMedium)
                OptionsTaskGroup(stringResource(R.string.settings_map_startup)) {
                    Setting(OptionsSection.Startup, "Start mocking: Riverside community garden", KestrelIcons.Explore)
                    HorizontalDivider()
                    Setting(OptionsSection.MapLinks, "geo: · Google Maps", KestrelIcons.Link)
                }
                OptionsTaskGroup(stringResource(R.string.settings_route_playback)) {
                    Setting(OptionsSection.RandomRoute, "20 points · 50 m", KestrelIcons.RouteOutlined)
                    HorizontalDivider()
                    Setting(OptionsSection.Playback, "5 s", KestrelIcons.Restore)
                }
                OptionsTaskGroup(stringResource(R.string.settings_preferences_connections)) {
                    Setting(OptionsSection.Language, "English", KestrelIcons.SettingsOutlined)
                    HorizontalDivider()
                    Setting(OptionsSection.Cloud, "Sync complete", KestrelIcons.Cloud)
                    HorizontalDivider()
                    Setting(OptionsSection.RemoteControl, "Off", KestrelIcons.Devices)
                }
            }
        }
    }
}

@Composable
private fun Setting(
    section: OptionsSection,
    value: String,
    icon: ImageVector,
) {
    OptionsDisclosureCard(
        title = stringResource(section.title),
        subtitle = "",
        summary = value,
        expanded = false,
        onExpandedChange = {},
        icon = icon,
    ) {}
}

@PreviewTest
@Preview(name = "Map chrome light", widthDp = 360)
@Preview(name = "Map chrome dark", widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Map chrome large text", widthDp = 320, fontScale = 2f)
@Composable
fun MapChromeVisualPolishScreenshot() {
    KestrelTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                MapTargetSearchBar(onClick = {})
                MapHintPill()
            }
        }
    }
}
