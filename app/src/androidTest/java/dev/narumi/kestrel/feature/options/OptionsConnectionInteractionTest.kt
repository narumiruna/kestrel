package dev.narumi.kestrel.feature.options

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.cloud.CloudPlaceConflict
import dev.narumi.kestrel.core.cloud.CloudSession
import dev.narumi.kestrel.core.cloud.CloudSyncState
import dev.narumi.kestrel.core.cloud.RemoteControlRuntimeStatus
import dev.narumi.kestrel.core.cloud.toCloudMessage
import dev.narumi.kestrel.core.data.RemoteControlSettings
import dev.narumi.kestrel.core.i18n.AppLanguage
import dev.narumi.kestrel.core.i18n.appString
import dev.narumi.kestrel.core.i18n.setAppContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class OptionsConnectionInteractionTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun remoteRequiresSignInAndConfirmationAndNeverShowsOffAfterDisableFailure() {
        val changes = mutableListOf<Boolean>()
        var signedIn by mutableStateOf(false)
        rule.setAppContent {
            var settings by remember { mutableStateOf(RemoteControlSettings(deviceName = "Test device")) }
            var expanded by remember { mutableStateOf(false) }
            var error by remember { mutableStateOf<OptionsMessage?>(null) }
            RemoteControlSettingsCard(
                settings = settings,
                status = RemoteControlRuntimeStatus(),
                signedIn = signedIn,
                loading = false,
                accountBusy = false,
                error = error,
                expanded = expanded,
                onExpandedChange = { expanded = it },
                onEnabledChange = { enabled ->
                    changes += enabled
                    if (enabled) {
                        settings = settings.copy(enabled = true)
                    } else {
                        error = optionsMessage(R.string.options_remote_not_changed)
                    }
                },
            )
        }
        rule.onNodeWithText(appString(R.string.options_remote_unavailable)).performClick()
        val toggle = rule.onNodeWithText(appString(R.string.options_allow_web_remote_control))
        toggle.assertIsNotEnabled().assertIsOff()
        rule.runOnIdle { signedIn = true }
        toggle.performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        rule.onNodeWithText(appString(R.string.options_remote_confirmation, "Test device")).assertExists()
        rule.onNodeWithText(appString(R.string.options_cancel)).performClick()
        rule.runOnIdle { assertTrue(changes.isEmpty()) }
        toggle.assertIsOff().performClick()
        rule.onNodeWithText(appString(R.string.options_allow_remote_control)).performClick()
        toggle.assertIsOn().performClick()
        rule.onNodeWithText(appString(R.string.options_remote_not_changed)).assertExists()
        toggle.assertIsOn()
        rule.onNodeWithContentDescription(appString(R.string.options_dismiss)).performClick()
        rule.onNodeWithText(appString(R.string.options_remote_on, "Test device"), substring = true).assertExists()
        rule.runOnIdle { assertEquals(listOf(true, false), changes) }
    }

    @Test
    fun syncRetryAndConflictChoiceRemainSeparateActions() {
        val events = mutableListOf<String>()
        val conflict =
            CloudPlaceConflict(
                id = "conflict",
                libraryItemId = "item",
                baseVersion = 1,
                remoteVersion = 2,
                localName = "Home",
                localDescription = null,
                localLatitude = 1.0,
                localLongitude = 2.0,
                cloudName = "Home",
                cloudDescription = null,
                cloudLatitude = 3.0,
                cloudLongitude = 4.0,
            )
        rule.setAppContent {
            var state by remember { mutableStateOf(CloudSyncState()) }
            Column(Modifier.verticalScroll(rememberScrollState())) {
                CloudSignedInCardContent(
                    session = CloudSession("", 0L, "", "session", "user", "tester"),
                    syncState = state,
                    loading = false,
                    onRefreshSession = { events += "refresh" },
                    onLogout = { events += "logout" },
                    onSyncNow = {
                        events += "sync"
                        state =
                            if (events.size == 1) {
                                CloudSyncState(lastError = IOException().toCloudMessage())
                            } else {
                                CloudSyncState(lastSyncedAt = 1L)
                            }
                    },
                )
                CloudConflictCard(
                    conflicts = listOf(conflict),
                    loading = false,
                    onUseCloud = { events += "cloud" },
                    onUseLocal = { events += "local" },
                    onKeepBoth = { events += it.id },
                )
            }
        }
        val sync = rule.onNodeWithText(appString(R.string.options_sync_now))
        sync.performScrollTo().performClick()
        rule.onNodeWithText(appString(R.string.options_reconnect)).assertExists()
        sync.performScrollTo().performClick()
        rule.onNodeWithText(appString(R.string.options_reconnect)).assertDoesNotExist()
        rule.onNodeWithText(appString(R.string.options_keep_both)).performScrollTo().performClick()
        rule.runOnIdle { assertEquals(listOf("sync", "sync", "conflict"), events) }
    }

    @Test
    fun returningFromAndroidRefreshesTheSummaryWithoutTestingALink() {
        val events = mutableListOf<String>()
        val owner =
            object : LifecycleOwner {
                override val lifecycle = LifecycleRegistry(this)
            }
        var hosts = emptyList<String>()
        rule.runOnUiThread { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        rule.setAppContent {
            var expanded by remember { mutableStateOf(false) }
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                MapLinksOptionsCard(
                    expanded = expanded,
                    onExpandedChange = { expanded = it },
                    readWebHosts = { hosts },
                    onOpenSettings = { events += "settings" },
                    onTestLink = { events += "geo" },
                )
            }
        }
        rule.onNodeWithText(appString(R.string.options_system_settings)).performClick()
        rule.onNodeWithText(appString(R.string.settings_links_android)).assertExists()
        rule.onNodeWithText(appString(R.string.options_map_links_settings)).performScrollTo().performClick()
        rule.runOnIdle {
            owner.lifecycle.currentState = Lifecycle.State.STARTED
            hosts = listOf("google.com")
            owner.lifecycle.currentState = Lifecycle.State.RESUMED
            assertEquals(listOf("settings"), events)
        }
        rule.onNodeWithText(appString(R.string.settings_test_link_effect)).assertExists()
        rule.onNodeWithText(appString(R.string.options_map_links_test)).performScrollTo().performClick()
        rule.onNodeWithContentDescription(appString(R.string.options_dismiss)).performClick()
        rule.onNodeWithText(appString(R.string.settings_links_hosts, "google.com")).assertExists()
        rule.runOnIdle { assertEquals(listOf("settings", "geo"), events) }
    }

    @Test
    fun selectingLanguageClosesTheSheetBeforeRecreationAndDoesNotReplaySelection() {
        val selections = mutableListOf<String>()
        val japanese = AppLanguage.choices.first { it.tag == "ja" }
        var language by mutableStateOf("en")
        rule.setAppContent {
            var expanded by remember { mutableStateOf(false) }
            key(language) {
                LanguageSettingsCard(
                    expanded = expanded,
                    onExpandedChange = { expanded = it },
                    selected = language,
                    onSelect = {
                        check(!expanded)
                        selections += it
                        language = it
                    },
                )
            }
        }
        rule.onNodeWithText(appString(R.string.options_language)).performClick()
        rule.onNodeWithText(japanese.label).performScrollTo().performClick()
        rule.onNodeWithText(appString(R.string.options_language_help)).assertDoesNotExist()
        rule.onNodeWithText(japanese.nativeName).assertExists()
        rule.onNodeWithText(japanese.label).assertDoesNotExist()
        rule.runOnIdle { assertEquals(listOf("ja"), selections) }
    }
}
