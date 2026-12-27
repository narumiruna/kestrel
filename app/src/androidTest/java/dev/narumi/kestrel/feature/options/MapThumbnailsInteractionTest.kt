package dev.narumi.kestrel.feature.options

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.i18n.appString
import dev.narumi.kestrel.core.i18n.setAppContent
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.ui.components.LocalMapThumbnailsEnabled
import dev.narumi.kestrel.ui.components.MapThumbnail
import dev.narumi.kestrel.ui.components.MapThumbnailCredit
import dev.narumi.kestrel.ui.components.rememberThumbnailRenderer
import org.junit.Rule
import org.junit.Test

class MapThumbnailsInteractionTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun switchAddsAndRemovesBothThumbnailAndAttribution() {
        var enabled by mutableStateOf(false)
        rule.setAppContent {
            CompositionLocalProvider(LocalInspectionMode provides true, LocalMapThumbnailsEnabled provides enabled) {
                Column {
                    MapThumbnailsSwitch(checked = enabled, enabled = true) { enabled = it }
                    MapThumbnail(listOf(LatLng(25.0, 121.0)), rememberThumbnailRenderer(), Modifier.size(67.dp).testTag("thumbnail"))
                    MapThumbnailCredit()
                }
            }
        }

        val toggle = rule.onNodeWithText(appString(R.string.settings_map_thumbnails))
        val thumbnail = rule.onNodeWithTag("thumbnail")
        val credit = rule.onNodeWithText("© OpenStreetMap contributors")
        toggle.assertIsOff()
        thumbnail.assertDoesNotExist()
        credit.assertDoesNotExist()
        toggle.performClick().assertIsOn()
        thumbnail.assertIsDisplayed()
        credit.assertIsDisplayed()
        toggle.performClick().assertIsOff()
        thumbnail.assertDoesNotExist()
        credit.assertDoesNotExist()
    }
}
