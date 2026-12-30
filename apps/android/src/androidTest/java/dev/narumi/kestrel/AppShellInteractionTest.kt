package dev.narumi.kestrel

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.espresso.Espresso
import dev.narumi.kestrel.core.i18n.appString
import dev.narumi.kestrel.core.i18n.setAppContent
import dev.narumi.kestrel.core.library.LibraryItem
import dev.narumi.kestrel.core.library.LibraryItemKind
import dev.narumi.kestrel.core.library.LibraryItemWithContent
import dev.narumi.kestrel.core.library.Place
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.core.location.MovementEngine
import dev.narumi.kestrel.core.location.RuntimeState
import dev.narumi.kestrel.feature.favorites.FavoriteRow
import dev.narumi.kestrel.feature.map.ConfirmReplaceMockDialog
import dev.narumi.kestrel.feature.map.MapDraft
import dev.narumi.kestrel.ui.components.PlaybackStatusBar
import dev.narumi.kestrel.ui.theme.KestrelTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AppShellInteractionTest {
    @get:Rule val composeRule = createComposeRule()

    private val playing = RuntimeState.Route(listOf(LatLng(1.0, 2.0), LatLng(1.1, 2.1)), 12.0, MovementEngine.Mode.Loop, false, "route")
    private val place = Place("p", name = "Saved park", lat = 2.0, lng = 3.0, createdAt = 0, updatedAt = 0)
    private val favorite =
        LibraryItemWithContent(
            LibraryItem("item", kind = LibraryItemKind.Place, placeId = place.id, sortOrder = 0, createdAt = 0, updatedAt = 0),
            place.name,
            LibraryItemKind.Place,
            place = place,
        )

    @Test
    fun navigationKeepsDraftAndConfirmedPlaybackBelowThePage() {
        composeRule.setAppContent {
            KestrelTheme {
                var page by remember { mutableStateOf(AppDestinations.HOME) }
                var runtime by remember { mutableStateOf<RuntimeState>(playing) }
                AppShell(page, { page = it }, player = {
                    PlaybackStatusBar(
                        runtime,
                        false,
                        null,
                        onViewMap = { page = AppDestinations.HOME },
                        onPause = { runtime = playing.copy(paused = true) },
                        onResume = { runtime = playing },
                        onStop = { runtime = RuntimeState.Idle },
                    )
                }) { modifier ->
                    Column(modifier) {
                        var draft by rememberSaveable { mutableStateOf(false) }
                        Button(onClick = { draft = true }) { Text(if (draft) "Kept" else "Draft") }
                    }
                }
            }
        }

        composeRule.onNodeWithText("Draft").performClick()
        composeRule.onNodeWithContentDescription(appString(R.string.stop)).assertDoesNotExist()
        composeRule.onNodeWithText(appString(R.string.nav_favorites)).performClick()
        val control = composeRule.onNodeWithContentDescription(appString(R.string.pause))
        val page = composeRule.onNodeWithText("Draft").assertIsDisplayed()
        assertTrue(page.fetchSemanticsNode().boundsInRoot.bottom <= control.fetchSemanticsNode().boundsInRoot.top)
        control.performClick()
        composeRule.onNodeWithText(appString(R.string.nav_settings)).performClick()
        composeRule.onNodeWithContentDescription(appString(R.string.resume)).assertIsDisplayed()
        Espresso.pressBack()
        composeRule.onNodeWithText("Kept").assertIsDisplayed()
        composeRule.onNodeWithText(appString(R.string.nav_settings)).performClick()
        composeRule.onNodeWithContentDescription(appString(R.string.stop)).performClick()
        composeRule.onNodeWithText(appString(R.string.view_map)).assertDoesNotExist()
    }

    @Test
    fun rowPreviewAndBackLeavePlaybackAloneUntilComparisonConfirmed() {
        var commands = 0
        composeRule.setAppContent {
            KestrelTheme {
                CompositionLocalProvider(LocalInspectionMode provides true) {
                    PreviewFlow { commands++ }
                }
            }
        }
        composeRule.onNodeWithText(place.name).performClick()
        composeRule.onNodeWithText("Review").performClick()
        Espresso.pressBack()
        composeRule.onNodeWithText("Review").assertIsDisplayed().performClick()
        composeRule.runOnIdle { assertEquals(0, commands) }
        composeRule.onNodeWithText(appString(R.string.replace_current_mock)).performScrollTo().performClick()
        composeRule.runOnIdle { assertEquals(1, commands) }
    }

    @Composable
    private fun PreviewFlow(onReplace: () -> Unit) {
        var page by remember { mutableStateOf(AppDestinations.FAVORITES) }
        var comparing by remember { mutableStateOf(false) }
        val draft = MapDraft(listOf(LatLng(place.lat, place.lng)), 12.0, MovementEngine.Mode.Once)
        AppShell(page, { page = it }, player = {
            PlaybackStatusBar(playing, false, null, {}, {}, {}, {})
        }) { modifier ->
            Column(modifier) {
                if (page == AppDestinations.FAVORITES) {
                    FavoriteRow(
                        item = favorite,
                        canReorder = false,
                        canMoveUp = false,
                        canMoveDown = false,
                        onApply = { page = AppDestinations.HOME },
                        onRename = {},
                        onEdit = {},
                        onMoveUp = {},
                        onMoveDown = {},
                        onDelete = {},
                    )
                } else if (comparing) {
                    ConfirmReplaceMockDialog(playing, draft, onConfirm = onReplace, onDismiss = { comparing = false })
                } else {
                    Button(onClick = { comparing = true }) { Text("Review") }
                }
            }
        }
    }
}
