package dev.narumi.kestrel.ui

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.core.location.MovementEngine
import dev.narumi.kestrel.core.location.RuntimeState
import dev.narumi.kestrel.feature.map.ComparisonContent
import dev.narumi.kestrel.feature.map.MapDraft
import dev.narumi.kestrel.feature.map.MapTargetContent

@PreviewTest
@Preview(name = "Point replacing paused route", widthDp = 360, heightDp = 760)
@Preview(name = "Compare large text", widthDp = 320, heightDp = 640, fontScale = 2f)
@Preview(name = "Compare landscape", widthDp = 412, heightDp = 320, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun ComparisonScreenshot() {
    ScreenshotTheme(mapThumbnailsEnabled = true) {
        ComparisonContent(
            current =
                RuntimeState.Route(
                    listOf(LatLng(25.030, 121.550), LatLng(25.032, 121.553), LatLng(25.034, 121.551)),
                    12.0,
                    MovementEngine.Mode.PingPong,
                    true,
                    "paused",
                ),
            draft = MapDraft(listOf(LatLng(25.035, 121.555)), 5.0, MovementEngine.Mode.Once),
        )
    }
}

@PreviewTest
@Preview(name = "Choose a target", widthDp = 360, heightDp = 640)
@Composable
fun ChooseTargetScreenshot() {
    ScreenshotTheme(mapThumbnailsEnabled = true) {
        MapTargetContent(layoutPreviewItems, false, {}, {}, {})
    }
}
