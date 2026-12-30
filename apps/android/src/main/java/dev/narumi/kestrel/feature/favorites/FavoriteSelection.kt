package dev.narumi.kestrel.feature.favorites

import android.database.SQLException
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleStartEffect
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.library.LibraryItemWithContent
import dev.narumi.kestrel.core.library.LibraryReader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

internal class FavoriteSelection(
    private val scope: CoroutineScope,
    private val load: suspend (String) -> LibraryItemWithContent?,
    private val onResult: (LibraryItemWithContent?) -> Unit,
) {
    private var pending: Job? = null

    fun cancel() {
        pending?.cancel()
        pending = null
    }

    fun select(itemId: String) {
        cancel()
        pending =
            scope.launch {
                val current =
                    try {
                        load(itemId)
                    } catch (_: SQLException) {
                        null
                    }
                ensureActive()
                onResult(current)
            }
    }
}

@Composable
internal fun rememberFavoriteSelection(
    reader: LibraryReader,
    onApply: (LibraryItemWithContent) -> Unit,
): FavoriteSelection {
    val context = LocalContext.current
    val apply by rememberUpdatedState(onApply)
    val scope = rememberCoroutineScope()
    val selection =
        remember(scope, reader, context) {
            FavoriteSelection(scope, reader::getItem) { current ->
                if (current != null) {
                    apply(current)
                } else {
                    Toast.makeText(context, R.string.favorite_unavailable, Toast.LENGTH_SHORT).show()
                }
            }
        }
    LifecycleStartEffect(selection) {
        onStopOrDispose { selection.cancel() }
    }
    return selection
}
