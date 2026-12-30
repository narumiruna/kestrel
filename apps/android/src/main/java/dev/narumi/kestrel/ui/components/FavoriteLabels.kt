package dev.narumi.kestrel.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.narumi.kestrel.core.library.LibraryItemLabel
import dev.narumi.kestrel.core.library.LibraryReader

/** Null while loading. A changed selection must not display the previous item's name. */
@Composable
internal fun LibraryReader.rememberFavoriteLabels(
    itemId: String?,
    otherId: String? = null,
): List<LibraryItemLabel>? {
    if (itemId == null && otherId == null) return emptyList()
    return key(this, itemId, otherId) {
        val labels = remember { observeLabels(listOfNotNull(itemId, otherId).distinct()) }
        labels.collectAsStateWithLifecycle(initialValue = null).value
    }
}
