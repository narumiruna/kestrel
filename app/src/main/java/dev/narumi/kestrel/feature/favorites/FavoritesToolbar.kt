package dev.narumi.kestrel.feature.favorites

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.data.FavoritesSortMode
import dev.narumi.kestrel.core.i18n.displayNumber
import dev.narumi.kestrel.core.library.label
import dev.narumi.kestrel.ui.components.KestrelIcon
import dev.narumi.kestrel.ui.components.KestrelIcons

@Composable
internal fun FavoritesToolbar(
    query: String,
    searchExpanded: Boolean,
    onToggleSearch: () -> Unit,
    selectedFilter: FavoritesFilter,
    sortMode: FavoritesSortMode.Mode,
    resultCount: Int,
    totalCount: Int,
    busy: Boolean,
    onQueryChange: (String) -> Unit,
    onFilterChange: (FavoritesFilter) -> Unit,
    onSortModeChange: (FavoritesSortMode.Mode) -> Unit,
) {
    val resources = LocalResources.current
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FavoritesSearchHeader(query, searchExpanded, onToggleSearch, onQueryChange)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FavoritesFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = filter == selectedFilter,
                        onClick = { onFilterChange(filter) },
                        label = { Text(stringResource(filter.label())) },
                        leadingIcon = {
                            if (filter == selectedFilter) {
                                KestrelIcon(KestrelIcons.Confirm, contentDescription = null)
                            }
                        },
                        shape = MaterialTheme.shapes.medium,
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = resources.getQuantityString(R.plurals.favorite_result_count, totalCount, context.displayNumber(resultCount, 0), context.displayNumber(totalCount, 0)),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FavoritesSortMenu(sortMode = sortMode, enabled = !busy, onSortModeChange = onSortModeChange)
            }
        }
    }
}

@Composable
private fun FavoritesSearchHeader(
    query: String,
    expanded: Boolean,
    onToggleSearch: () -> Unit,
    onQueryChange: (String) -> Unit,
) {
    val focus = remember { FocusRequester() }
    var wasExpanded by remember { mutableStateOf(expanded) }
    LaunchedEffect(expanded) {
        if (expanded != wasExpanded) focus.requestFocus()
        wasExpanded = expanded
    }
    val search = stringResource(R.string.search_favorites)
    if (expanded) {
        val keyboard = LocalSoftwareKeyboardController.current
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = search },
            placeholder = { Text(search) },
            shape = MaterialTheme.shapes.large,
            leadingIcon = {
                IconButton(onClick = onToggleSearch) {
                    KestrelIcon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.favorites_close_search))
                }
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        KestrelIcon(KestrelIcons.Dismiss, contentDescription = stringResource(R.string.clear_search))
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
        )
    } else {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.nav_favorites),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            IconButton(onClick = onToggleSearch, modifier = Modifier.size(48.dp).focusRequester(focus)) {
                KestrelIcon(KestrelIcons.Search, contentDescription = search)
            }
        }
    }
}

@Composable
private fun FavoritesSortMenu(
    sortMode: FavoritesSortMode.Mode,
    enabled: Boolean,
    onSortModeChange: (FavoritesSortMode.Mode) -> Unit,
) {
    val resources = LocalResources.current
    var expanded by remember(enabled) { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }, enabled = enabled) {
            Text(resources.getString(R.string.sort_1_s, resources.getString(sortMode.label())))
            KestrelIcon(KestrelIcons.Sort, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            FavoritesSortMode.Mode.entries.forEach { mode ->
                DropdownMenuItem(
                    text = { Text(resources.getString(mode.label())) },
                    enabled = enabled,
                    modifier =
                        Modifier.semantics {
                            stateDescription = if (mode == sortMode) resources.getString(R.string.selected) else resources.getString(R.string.not_selected)
                        },
                    trailingIcon = {
                        if (mode == sortMode) {
                            KestrelIcon(KestrelIcons.Confirm, contentDescription = null)
                        }
                    },
                    onClick = {
                        expanded = false
                        if (mode != sortMode) onSortModeChange(mode)
                    },
                )
            }
        }
    }
}
