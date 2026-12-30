package dev.narumi.kestrel.core.i18n

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import dev.narumi.kestrel.MainActivity
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.location.LocationService
import dev.narumi.kestrel.core.location.RuntimeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule

/**
 * Requires an approved disposable emulator and -e localeLayouts true; never use a personal device.
 * The operator must pin the exact adb serial. No app data is cleared. Language and camera
 * preferences can change. Authentication, playback, and global font settings are not changed.
 * Run separately at each operator-selected font scale.
 */
class LocaleLayoutTest {
    val rule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val guardedRule: TestRule = RuleChain.outerRule(disposableLocaleTarget("localeLayouts")).around(rule)

    @Test
    fun allLanguagesRetainLocaleAndRenderCoreTabs() {
        rule.waitForIdle()
        assertEquals("The approved target must start idle", RuntimeState.Idle, LocationService.runtimeState.value)
        assertEquals("Check every supported language", 18, AppLanguage.choices.size)
        val initialLanguage = AppLanguage.selected(rule.activity)
        val fontScale = rule.activity.resources.configuration.fontScale
        var failure: Throwable? = null
        try {
            AppLanguage.choices.forEach { choice ->
                select(choice.tag)
                assertEquals(choice.tag, AppLanguage.selected(rule.activity))
                assertEquals(
                    choice.tag,
                    rule.activity.resources.configuration.locales[0]
                        .toLanguageTag(),
                )
                assertCoreTabs(choice, fontScale)
            }
        } catch (error: Throwable) {
            failure = error
            throw error
        } finally {
            try {
                select(initialLanguage)
            } catch (error: Throwable) {
                if (failure == null) throw error else failure.addSuppressed(error)
            }
        }
    }

    private fun assertCoreTabs(
        choice: LanguageChoice,
        fontScale: Float,
    ) {
        // Start on Map: Settings and Favorites also use their navigation label as a screen header.
        navigate(R.string.nav_map, fontScale)
        rule.onNodeWithText(text(R.string.map_parity_search)).assertIsDisplayed()
        val chooseButton = rule.onNode(hasText(text(R.string.map_parity_choose)) and hasClickAction()).assertIsDisplayed()
        val navigationTop = rule.onNode(navigationLabel(R.string.nav_map)).getUnclippedBoundsInRoot().top
        assertTrue(
            "The complete primary action must stay above bottom navigation: ${choice.tag}",
            chooseButton.getUnclippedBoundsInRoot().bottom <= navigationTop + 0.5.dp,
        )
        rule
            .onNode(
                hasContentDescription(text(R.string.current_location_unavailable)) or
                    hasContentDescription(text(R.string.center_on_current_location)),
            ).assertIsDisplayed()

        navigate(R.string.nav_favorites, fontScale)
        rule
            .onNode(
                hasText(text(R.string.your_places_your_next_route)) or hasContentDescription(text(R.string.search_favorites)),
            ).assertIsDisplayed()

        navigate(R.string.nav_settings, fontScale)
        rule.onNodeWithText(text(R.string.settings_map_startup)).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.options_language)).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText(choice.nativeName).assertIsDisplayed()
        rule.onNodeWithText(text(R.string.settings_map_startup)).performScrollTo()
    }

    private fun navigate(
        resourceId: Int,
        fontScale: Float,
    ) {
        assertNavigationLabels()
        rule.onNode(navigationLabel(resourceId)).assertIsDisplayed().performClick()
        rule.waitForIdle()
        assertEquals("Honor the operator-selected font scale", fontScale, rule.activity.resources.configuration.fontScale, 0f)
        rule.onNode(navigationLabel(resourceId)).assertIsDisplayed().assertIsSelected()
        assertNavigationLabels()
        assertEquals("Safe navigation must not start a mock", RuntimeState.Idle, LocationService.runtimeState.value)
    }

    private fun assertNavigationLabels() {
        NAVIGATION_LABELS.forEach { resourceId ->
            assertTrue("Navigation accessibility text must not be empty", text(resourceId).isNotBlank())
            // The merged, clickable item exposes its localized visible text as its accessible name.
            rule.onNode(navigationLabel(resourceId)).assertIsDisplayed()
        }
    }

    private fun navigationLabel(resourceId: Int): SemanticsMatcher = hasText(text(resourceId)) and hasClickAction()

    // Use the actual Activity configuration, not English strings or a forced-locale test context.
    private fun text(resourceId: Int): String = rule.activity.getString(resourceId)

    private fun select(tag: String) {
        val previous = rule.activity
        val changed = AppLanguage.selected(previous) != tag
        rule.runOnUiThread { AppLanguage.select(rule.activity, tag) }
        awaitLanguage(tag, previous.takeIf { changed })
    }

    private fun awaitLanguage(
        tag: String,
        previous: MainActivity?,
    ) {
        rule.waitUntil(WAIT_MILLIS) {
            val activity = rule.activity
            activity !== previous && !activity.isDestroyed &&
                activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
                AppLanguage.selected(activity) == tag &&
                activity.resources.configuration.locales[0]
                    .toLanguageTag() == tag &&
                NAVIGATION_LABELS.all { resourceId ->
                    rule.onAllNodes(navigationLabel(resourceId)).fetchSemanticsNodes().size == 1
                }
        }
        rule.waitForIdle()
        assertNavigationLabels()
    }

    private companion object {
        const val WAIT_MILLIS = 15_000L
        val NAVIGATION_LABELS = listOf(R.string.nav_map, R.string.nav_favorites, R.string.nav_settings)
    }
}
