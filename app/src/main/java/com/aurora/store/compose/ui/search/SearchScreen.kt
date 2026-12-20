/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.search

import androidx.compose.foundation.layout.Row
import androidx.compose.ui.unit.dp
import com.aurora.store.compose.composable.MiseSplit
import com.aurora.store.compose.composable.rememberMiseSplitState
import com.aurora.store.compose.ui.mise.MiseRegionDialog
import com.aurora.store.compose.ui.mise.MiseRegionPill
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import com.aurora.store.compose.composable.AuroraListItem
import com.aurora.store.compose.composable.OutlinedButton
import com.aurora.store.compose.composable.TextButton
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.AppBarWithSearch
import androidx.compose.material3.ExpandedDockedSearchBar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.PaneAdaptedValue
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.navigation.NavigableListDetailPaneScaffold
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import com.aurora.extensions.emptyPagingItems
import com.aurora.gplayapi.api.SearchSuggestion
import com.aurora.gplayapi.model.App
import com.aurora.store.R
import com.aurora.store.compose.composable.ContainedLoadingIndicator
import com.aurora.store.compose.composable.Placeholder
import com.aurora.store.compose.composable.ScrollHint
import com.aurora.store.compose.composable.SearchSuggestionListItem
import com.aurora.store.compose.composable.app.LargeAppListItem
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.preview.AppPreviewProvider
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.compose.ui.details.AppDetailsScreen
import com.aurora.store.data.model.SearchFilter
import com.aurora.store.compose.composable.MiseFilterDragLayer
import com.aurora.store.compose.composable.MiseFilterFoldUnder
import com.aurora.store.compose.composable.MiseFilterRow
import com.aurora.store.compose.composable.rememberMiseFilterHead
import com.aurora.store.compose.ui.mise.miseSearchLook
import com.aurora.store.viewmodel.search.SearchViewModel
import kotlin.random.Random
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@Composable
fun SearchScreen(
    viewModel: SearchViewModel = hiltViewModel(),
    onNavigateTo: (Destination) -> Unit = {}
) {
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val results = viewModel.apps.collectAsLazyPagingItems()
    val storeRegion by viewModel.storeRegion.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()

    val onSearchCallback = remember<(String) -> Unit> { { query -> viewModel.search(query) } }
    val onFetchSuggestionsCallback =
        remember<(String) -> Unit> { { query -> viewModel.fetchSuggestions(query) } }

    ScreenContent(
        suggestions = suggestions,
        results = results,
        storeRegion = storeRegion,
        onStoreRegion = viewModel::setStoreRegion,
        history = history,
        onRemoveFromHistory = viewModel::removeFromHistory,
        onClearHistory = viewModel::clearHistory,
        onSearch = onSearchCallback,
        onFetchSuggestions = onFetchSuggestionsCallback,
        onFilter = { filter -> viewModel.filterResults(filter) },
        isAnonymous = viewModel.authProvider.isAnonymous,
        onNavigateTo = onNavigateTo
    )
}

@Composable
private fun ScreenContent(
    suggestions: List<SearchSuggestion> = emptyList(),
    results: LazyPagingItems<App> = emptyPagingItems(),
    storeRegion: SearchViewModel.StoreRegion = SearchViewModel.StoreRegion("", "", ""),
    onStoreRegion: (region: String) -> Unit = {},
    history: List<String> = emptyList(),
    onRemoveFromHistory: (query: String) -> Unit = {},
    onClearHistory: () -> Unit = {},
    onFetchSuggestions: (String) -> Unit = {},
    onSearch: (String) -> Unit = {},
    onFilter: (filter: SearchFilter) -> Unit = {},
    isAnonymous: Boolean = true,
    onNavigateTo: (Destination) -> Unit = {}
) {
    val activity = LocalActivity.current as? ComponentActivity
    val textFieldState = rememberTextFieldState()
    val searchBarState = rememberSearchBarState(initialValue = SearchBarValue.Expanded)
    var isSearching by rememberSaveable { mutableStateOf(false) }

    // Fork: the filter look (black-yellow skill, “Filters”) in place of upstream's chip row.
    var activeFilter by rememberSaveable { mutableStateOf(SearchFilter()) }
    val setFilter: (SearchFilter) -> Unit = {
        activeFilter = it
        onFilter(it)
    }
    val filterHead = rememberMiseFilterHead("search", defaultPins = listOf("free", "no_ads"))
    val filterLook = miseSearchLook(activeFilter, setFilter, isAnonymous)

    // Fork: the panes meet at the split bar (MiseSplit) instead of a 24 dp gap.
    val scaffoldNavigator = rememberListDetailPaneScaffoldNavigator<String>(
        scaffoldDirective = calculatePaneScaffoldDirective(currentWindowAdaptiveInfoV2())
            .copy(horizontalPartitionSpacerSize = 0.dp)
    )
    val splitState = rememberMiseSplitState("search")
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(key1 = textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .collectLatest { query -> onFetchSuggestions(query) }
    }

    fun showDetailPane(packageName: String) {
        coroutineScope.launch {
            scaffoldNavigator.navigateTo(ListDetailPaneScaffoldRole.Detail, packageName)
        }
    }

    fun onRequestSearch(query: String) {
        val trimmed = query.trim()
        if (textFieldState.text.toString() != trimmed) {
            textFieldState.setTextAndPlaceCursorAtEnd(trimmed)
        }
        onSearch(trimmed)
        isSearching = true
        coroutineScope.launch { searchBarState.animateToCollapsed() }
    }

    // Fork: the store region is set right here, before or after a search; a search already
    // shown is run again, since its results belong to the region left behind.
    var showRegionPicker by rememberSaveable { mutableStateOf(false) }
    if (showRegionPicker) {
        MiseRegionDialog(
            chosen = storeRegion.chosen,
            automatic = storeRegion.automatic,
            onPick = { region ->
                showRegionPicker = false
                if (region != storeRegion.chosen) {
                    onStoreRegion(region)
                    val query = textFieldState.text.toString().trim()
                    if (isSearching && query.isNotEmpty()) onSearch(query)
                }
            },
            onDismiss = { showRegionPicker = false }
        )
    }

    var showClearHistory by rememberSaveable { mutableStateOf(false) }
    if (showClearHistory) {
        MiseClearHistoryDialog(
            count = history.size,
            onConfirm = {
                showClearHistory = false
                onClearHistory()
            },
            onDismiss = { showClearHistory = false }
        )
    }

    @Composable
    fun SearchBar() {
        val inputField = @Composable {
            SearchBarDefaults.InputField(
                // Only allow focus while expanded. Otherwise the collapsed field
                // grabs focus whenever it is restored (returning from details,
                // dismissing the popup on Android 8, ...) and the search bar
                // reopens on its own. Tapping still expands via click detection.
                modifier = Modifier.focusProperties {
                    canFocus = searchBarState.targetValue == SearchBarValue.Expanded
                },
                searchBarState = searchBarState,
                textFieldState = textFieldState,
                onSearch = { query -> onRequestSearch(query) },
                placeholder = {
                    Text(
                        text = stringResource(R.string.search_hint),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    IconButton(onClick = { activity?.onBackPressedDispatcher?.onBackPressed() }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (textFieldState.text.isNotBlank()) {
                            IconButton(onClick = { textFieldState.clearText() }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_cancel),
                                    contentDescription = stringResource(R.string.action_clear)
                                )
                            }
                        }
                        MiseRegionPill(
                            region = storeRegion.effective,
                            onClick = { showRegionPicker = true },
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }
                }
            )
        }

        AppBarWithSearch(
            state = searchBarState,
            inputField = inputField,
            colors = SearchBarDefaults.appBarWithSearchColors(
                appBarContainerColor = Color.Transparent
            )
        )
        ExpandedDockedSearchBar(state = searchBarState, inputField = inputField) {
            // Fork: the search history — all of it while the field is empty, the matching
            // searches above Play's suggestions while typing.
            val typed = textFieldState.text.toString().trim()
            val shownHistory = if (typed.isEmpty()) {
                history
            } else {
                history.filter { it.contains(typed, ignoreCase = true) && it != typed }.take(3)
            }
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                shownHistory.forEach { query ->
                    MiseSearchHistoryItem(
                        query = query,
                        onClick = { onRequestSearch(query) },
                        onRemove = { onRemoveFromHistory(query) }
                    )
                }
                suggestions.forEach { suggestion ->
                    SearchSuggestionListItem(
                        searchSuggestion = suggestion,
                        onClick = { query -> onRequestSearch(query) },
                        onAction = { query -> textFieldState.setTextAndPlaceCursorAtEnd(query.trim()) }
                    )
                }
                if (typed.isEmpty() && history.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { showClearHistory = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_delete),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(text = stringResource(R.string.mise_search_history_clear))
                    }
                }
            }
        }
    }

    @Composable
    fun ListPane() {
        Scaffold(
            topBar = { SearchBar() }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .padding(paddingValues)
                    .fillMaxSize()
                    .padding(vertical = dimensionResource(R.dimen.spacing_medium))
            ) {
                MiseFilterRow(
                    filterHead,
                    filterLook.tokens,
                    filterLook.groups,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                val foldUnder = @Composable {
                    MiseFilterFoldUnder(
                        filterHead,
                        filterLook.groups,
                        onClear = { setFilter(SearchFilter()) },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
                val listShown = results.loadState.refresh is LoadState.NotLoading &&
                    !(isSearching && results.itemCount == 0)
                if (filterHead.open && !listShown) foldUnder()

                when (results.loadState.refresh) {
                    is LoadState.Loading -> ContainedLoadingIndicator()

                    is LoadState.Error -> {
                        Placeholder(
                            modifier = Modifier.padding(paddingValues),
                            painter = painterResource(R.drawable.ic_refresh),
                            message = stringResource(R.string.error),
                            actionLabel = stringResource(R.string.action_retry),
                            onAction = { results.retry() }
                        )
                    }

                    else -> {
                        if (isSearching && results.itemCount == 0) {
                            Placeholder(
                                modifier = Modifier.padding(paddingValues),
                                painter = painterResource(R.drawable.ic_disclaimer),
                                message = stringResource(R.string.no_apps_available)
                            )
                        } else {
                            val listState = rememberLazyListState()
                            Box(modifier = Modifier.fillMaxSize()) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    // The open fold-under scrolls away with the list.
                                    if (filterHead.open) item(key = "mise_fold_under") { foldUnder() }
                                    items(
                                        count = results.itemCount,
                                        key = { Uuid.random().toString() }
                                    ) { index ->
                                        results[index]?.let { app ->
                                            LargeAppListItem(
                                                app = app,
                                                onClick = { showDetailPane(app.packageName) }
                                            )
                                        }
                                    }
                                }
                                ScrollHint(
                                    listState = listState,
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun DetailPane() {
        with(scaffoldNavigator.currentDestination?.contentKey) {
            when {
                this != null -> {
                    AppDetailsScreen(
                        packageName = this,
                        onNavigateTo = { destination ->
                            if (destination is Destination.AppDetails) {
                                showDetailPane(destination.packageName)
                            } else {
                                onNavigateTo(destination)
                            }
                        },
                        forceSinglePane = true
                    )
                }

                else -> {
                    if (isSearching && results.itemCount > 0) {
                        Placeholder(
                            painter = painterResource(R.drawable.ic_round_search),
                            message = stringResource(R.string.select_app_for_details)
                        )
                    }
                }
            }
        }
    }

    // Fork: the split bar of 白い熊 GNU Jami — drag it anywhere, tap its handle to fold the list
    // away and back.
    val scaffoldValue = scaffoldNavigator.scaffoldValue
    MiseSplit(
        state = splitState,
        twoPanes = scaffoldValue[ListDetailPaneScaffoldRole.List] == PaneAdaptedValue.Expanded &&
            scaffoldValue[ListDetailPaneScaffoldRole.Detail] == PaneAdaptedValue.Expanded,
        // The search field lives in the list pane: while it is open, or while there is no app
        // to look at, the list stays out whatever the fold says.
        forceOpen = searchBarState.targetValue == SearchBarValue.Expanded ||
            scaffoldNavigator.currentDestination?.contentKey == null
    ) {
        NavigableListDetailPaneScaffold(
            navigator = scaffoldNavigator,
            listPane = { AnimatedPane { ListPane() } },
            detailPane = { AnimatedPane { DetailPane() } },
            paneExpansionState = splitState.expansion
        )
    }
    MiseFilterDragLayer(filterHead, onOpenUiPage = { onNavigateTo(Destination.MiseUi) })
}

@PreviewWrapper(ThemePreviewProvider::class)
@PreviewScreenSizes
@Composable
private fun SearchScreenPreview(@PreviewParameter(AppPreviewProvider::class) app: App) {
    val apps = List(10) { app.copy(id = Random.nextInt()) }
    val results = MutableStateFlow(PagingData.from(apps)).collectAsLazyPagingItems()
    ScreenContent(results = results)
}

/** Fork: one search of the history — tap to run it again, ✕ to forget it. */
@Composable
private fun MiseSearchHistoryItem(query: String, onClick: () -> Unit, onRemove: () -> Unit) {
    AuroraListItem(
        headline = query,
        onClick = onClick,
        leading = {
            Icon(
                painter = painterResource(R.drawable.ic_mise_history),
                contentDescription = null,
                modifier = Modifier.requiredSize(dimensionResource(R.dimen.icon_size_default))
            )
        },
        trailing = {
            IconButton(onClick = onRemove) {
                Icon(
                    painter = painterResource(R.drawable.ic_cancel),
                    contentDescription = stringResource(R.string.mise_search_history_remove)
                )
            }
        }
    )
}

/** Fork: asks before the whole search history is forgotten. */
@Composable
private fun MiseClearHistoryDialog(count: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.mise_search_history_clear_title)) },
        text = { Text(text = stringResource(R.string.mise_search_history_clear_text, count)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = stringResource(R.string.action_clear),
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = stringResource(R.string.action_cancel)) }
        }
    )
}
