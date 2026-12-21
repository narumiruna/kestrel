package dev.narumi.kestrel.feature

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.i18n.appString
import dev.narumi.kestrel.core.i18n.setAppContent
import dev.narumi.kestrel.core.library.LibraryItem
import dev.narumi.kestrel.core.library.LibraryItemKind
import dev.narumi.kestrel.core.library.LibraryItemWithContent
import dev.narumi.kestrel.core.library.Place
import dev.narumi.kestrel.core.location.LatLng
import dev.narumi.kestrel.feature.map.MapTargetContent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MapTargetInteractionTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun switchingSourcesKeepsTheFilterAndBothInputsButOnlyValidCoordinatesCanPreview() {
        val previews = mutableListOf<LatLng>()
        var viewAll = 0
        composeRule.setAppContent {
            MaterialTheme {
                MapTargetContent(
                    items = listOf(favorite("a", 1.0), favorite("b", 3.0)),
                    itemsLoading = false,
                    onApplyPoint = { previews += it },
                    onApplyItem = { error("Typing must not select a Favorite") },
                    onViewAllFavorites = { viewAll++ },
                )
            }
        }
        composeRule.onNodeWithText(appString(R.string.nav_favorites)).assertIsSelected()
        composeRule.onNodeWithText(appString(R.string.preview_on_map)).assertDoesNotExist()
        composeRule.onNode(hasSetTextAction()).performTextReplacement("Park")
        composeRule.onNodeWithText(appString(R.string.filter_routes)).performClick()
        composeRule.onNodeWithText(appString(R.string.no_matching_favorites)).assertExists()
        composeRule.onNodeWithText(appString(R.string.coordinates)).performClick()
        composeRule.onNode(hasSetTextAction()).performTextReplacement("91, 0")
        composeRule.onNodeWithText(appString(R.string.preview_on_map)).assertIsNotEnabled()
        composeRule.onNodeWithText(appString(R.string.nav_favorites)).performClick()
        composeRule.onNodeWithText("Park").assertExists()
        composeRule.onNodeWithText(appString(R.string.filter_routes)).assertIsSelected()
        composeRule.onNodeWithText(appString(R.string.view_all_favorites)).performScrollTo().performClick()
        composeRule.onNodeWithText(appString(R.string.coordinates)).performClick()
        composeRule.onNodeWithText("91, 0").assertExists()
        composeRule.onNode(hasSetTextAction()).performTextReplacement("https://maps.google.com/?q=10.25,20.5")
        composeRule.onNodeWithText(appString(R.string.preview_on_map)).performScrollTo().performClick()
        composeRule.runOnIdle {
            assertEquals(1, viewAll)
            assertEquals(listOf(LatLng(10.25, 20.5)), previews)
        }
    }

    @Test
    fun sameNameFavoritesPreviewOnlyTheTappedId() {
        val ids = mutableListOf<String>()
        composeRule.setAppContent {
            MaterialTheme {
                MapTargetContent(
                    items = listOf(favorite("a", 1.0), favorite("b", 3.0)),
                    itemsLoading = false,
                    onApplyPoint = { error("Unexpected coordinate preview") },
                    onApplyItem = { ids += it.item.id },
                    onViewAllFavorites = { error("Unexpected navigation") },
                )
            }
        }
        composeRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("3.00000, 2.00000"))
        composeRule.onNodeWithText("3.00000, 2.00000").performClick()
        composeRule.runOnIdle { assertEquals(listOf("b"), ids) }
    }

    private fun favorite(
        id: String,
        latitude: Double,
    ) = LibraryItemWithContent(
        item = LibraryItem(id = id, kind = LibraryItemKind.Place, sortOrder = 0, createdAt = 0, updatedAt = 0),
        name = "Park",
        kind = LibraryItemKind.Place,
        place = Place(id = id, name = "Park", lat = latitude, lng = 2.0, createdAt = 0, updatedAt = 0),
    )
}
