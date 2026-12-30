package dev.narumi.kestrel.feature.favorites

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.data.FavoritesSortMode
import dev.narumi.kestrel.core.i18n.displayNumber
import dev.narumi.kestrel.core.library.label
import dev.narumi.kestrel.ui.components.KestrelIcon
import dev.narumi.kestrel.ui.components.KestrelIcons
import dev.narumi.kestrel.ui.components.KestrelWordmark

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
    val focus = remember { FocusRequester() }
    var wasExpanded by remember { mutableStateOf(searchExpanded) }
    LaunchedEffect(searchExpanded) {
        if (searchExpanded != wasExpanded) focus.requestFocus()
        wasExpanded = searchExpanded
    }
    Column(modifier = Modifier.padding(bottom = 11.dp)) {
        FavoritesHeading(resultCount, totalCount)
        if (searchExpanded) {
            FavoritesSearch(query, onQueryChange, onToggleSearch, focus)
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            FavoritesTypes(selectedFilter, onFilterChange, Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FavoritesSortMenu(sortMode, !busy, onSortModeChange, Modifier.weight(1f, fill = false))
                if (!searchExpanded) {
                    Box(
                        modifier =
                            Modifier
                                .size(48.dp)
                                .clip(favoritesShape)
                                .background(MaterialTheme.colorScheme.favoritesSoft)
                                .focusRequester(focus)
                                .clickable(role = Role.Button, onClick = onToggleSearch),
                        contentAlignment = Alignment.Center,
                    ) {
                        KestrelIcon(KestrelIcons.Search, stringResource(R.string.search_favorites), tint = MaterialTheme.colorScheme.favoritesInk)
                    }
                }
            }
        }
    }
}

@Composable
internal fun FavoritesHeading(
    resultCount: Int,
    totalCount: Int?,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = 9.dp, bottom = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.nav_favorites),
                modifier = Modifier.weight(1f, fill = false).semantics { heading() },
                color = MaterialTheme.colorScheme.favoritesInk,
                style = MaterialTheme.typography.headlineMedium,
                fontSize = 29.sp,
                fontWeight = FontWeight.Bold,
            )
            if (totalCount != null) FavoritesCount(resultCount, totalCount)
        }
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            KestrelWordmark()
        }
    }
}

@Composable
private fun FavoritesCount(
    resultCount: Int,
    totalCount: Int,
) {
    val context = LocalContext.current
    val count = context.displayNumber(resultCount, 0)
    val results = LocalResources.current.getQuantityString(R.plurals.favorite_result_count, totalCount, count, context.displayNumber(totalCount, 0))
    Box(
        modifier =
            Modifier
                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp))
                .sizeIn(minWidth = 25.dp, minHeight = 25.dp)
                .padding(horizontal = 6.dp)
                .clearAndSetSemantics {
                    contentDescription = results
                    liveRegion = LiveRegionMode.Polite
                },
        contentAlignment = Alignment.Center,
    ) {
        Text(count, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.favoritesAccent)
    }
}

@Composable
private fun FavoritesTypes(
    selectedFilter: FavoritesFilter,
    onFilterChange: (FavoritesFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier =
            modifier
                .sizeIn(minWidth = 150.dp, minHeight = 48.dp)
                .height(IntrinsicSize.Min)
                .background(colors.favoritesSoft, favoritesShape)
                .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        FavoritesFilter.entries.forEach { filter ->
            val selected = filter == selectedFilter
            val indicator =
                if (selected) {
                    Modifier.background(colors.primaryContainer).border(1.5.dp, colors.favoritesAccent, favoritesShape)
                } else {
                    Modifier
                }
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(favoritesShape)
                        .then(indicator)
                        .selectable(selected, role = Role.RadioButton, onClick = { onFilterChange(filter) })
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(filter.label()),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) colors.favoritesAccent else colors.favoritesMuted,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun FavoritesSearch(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    focus: FocusRequester,
) {
    val colors = MaterialTheme.colorScheme
    val keyboard = LocalSoftwareKeyboardController.current
    val search = stringResource(R.string.search_favorites)
    val close = stringResource(R.string.favorites_close_search)
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier =
                Modifier
                    .weight(1f)
                    .focusRequester(focus)
                    .onFocusChanged { focused = it.isFocused }
                    .semantics { contentDescription = search }
                    .background(colors.favoritesSoft, favoritesShape)
                    .then(if (focused) Modifier.border(2.dp, colors.favoritesAccent, favoritesShape) else Modifier),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.favoritesInk),
            cursorBrush = SolidColor(colors.favoritesAccent),
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
            decorationBox = { field ->
                Row(
                    modifier = Modifier.heightIn(min = 49.dp).padding(start = 15.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    KestrelIcon(KestrelIcons.Search, contentDescription = null, tint = colors.favoritesMuted, size = 20.dp)
                    Box(modifier = Modifier.weight(1f).padding(start = 10.dp), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(search, color = colors.favoritesMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        field()
                    }
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(48.dp)) {
                            KestrelIcon(KestrelIcons.Dismiss, stringResource(R.string.clear_search), tint = colors.favoritesMuted, size = 18.dp)
                        }
                    }
                }
            },
        )
        Box(
            modifier =
                Modifier
                    .sizeIn(minWidth = 48.dp, maxWidth = 112.dp, minHeight = 48.dp)
                    .clip(favoritesShape)
                    .clickable(role = Role.Button, onClick = onClose)
                    .semantics { contentDescription = close }
                    .padding(horizontal = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.favorites_search_done), style = MaterialTheme.typography.labelLarge, color = colors.favoritesInk)
        }
    }
}

@Composable
private fun FavoritesSortMenu(
    sortMode: FavoritesSortMode.Mode,
    enabled: Boolean,
    onSortModeChange: (FavoritesSortMode.Mode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val label = stringResource(R.string.sort_1_s, stringResource(sortMode.label()))
    val colors = MaterialTheme.colorScheme
    val ink = if (enabled) colors.favoritesInk else colors.onSurface.copy(alpha = 0.38f)
    var expanded by remember(enabled) { mutableStateOf(false) }
    Box(modifier = modifier) {
        Row(
            modifier =
                Modifier
                    .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(favoritesShape)
                    .clickable(enabled = enabled, role = Role.Button) { expanded = true }
                    .semantics { contentDescription = label }
                    .padding(horizontal = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(if (sortMode == FavoritesSortMode.Mode.Alphabetical) R.string.name else sortMode.label()),
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = ink,
            )
            KestrelIcon(Icons.Filled.ExpandMore, contentDescription = null, tint = ink, size = 16.dp)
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
