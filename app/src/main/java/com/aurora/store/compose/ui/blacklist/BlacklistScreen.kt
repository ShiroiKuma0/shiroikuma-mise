/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.blacklist

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aurora.Constants
import com.aurora.extensions.toast
import com.aurora.store.R
import com.aurora.store.compose.composable.BlackListItem
import com.aurora.store.compose.composable.ContainedLoadingIndicator
import com.aurora.store.compose.composable.ScrollHint
import com.aurora.store.compose.composable.TextDividerComposable
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.compose.ui.blacklist.menu.BlacklistMenu
import com.aurora.store.compose.ui.blacklist.menu.MenuItem
import com.aurora.store.compose.composable.MiseFilterDragLayer
import com.aurora.store.compose.composable.MiseFilterFoldUnder
import com.aurora.store.compose.composable.MiseFilterItem
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.composable.miseFilterColor
import com.aurora.store.compose.composable.rememberMiseFilterHead
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.ui.mise.MiseAppFilterHead
import com.aurora.store.compose.ui.mise.MiseAppQuery
import com.aurora.store.compose.ui.mise.cleared
import com.aurora.store.compose.ui.mise.isSisterApp
import com.aurora.store.compose.ui.mise.miseAppLook
import com.aurora.store.mise.ColorSlot
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.unit.dp
import com.aurora.store.compose.ui.commons.SortFilterState
import com.aurora.store.data.model.BlacklistAppItem
import com.aurora.store.viewmodel.blacklist.BlacklistViewModel
import java.util.Calendar
import kotlinx.coroutines.launch

@Composable
fun BlacklistScreen(
    onNavigateTo: (Destination) -> Unit = {},
    viewModel: BlacklistViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val packages by viewModel.filteredPackages.collectAsStateWithLifecycle()
    val allPackages by viewModel.allPackages.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val installers by viewModel.installers.collectAsStateWithLifecycle()

    ScreenContent(
        packages = packages,
        allPackages = allPackages,
        sortFilterState = state,
        installers = installers,
        isPackageBlacklisted = { pkgName -> pkgName in viewModel.blacklist },
        onBlacklistImport = { uri ->
            viewModel.importBlacklist(uri)
            context.toast(R.string.toast_black_import_success)
        },
        onBlacklistExport = { uri ->
            viewModel.exportBlacklist(uri)
            context.toast(R.string.toast_black_export_success)
        },
        onBlacklist = { packageName -> viewModel.blacklist(packageName) },
        onBlacklistAll = { viewModel.blacklistAll() },
        onWhitelist = { packageName -> viewModel.whitelist(packageName) },
        onWhitelistAll = { viewModel.whitelistAll() },
        onSearch = { query -> viewModel.search(query) },
        onSortFilterStateChange = viewModel::updateState,
        onNavigateTo = onNavigateTo
    )
}

@Composable
private fun ScreenContent(
    packages: List<BlacklistAppItem>? = null,
    allPackages: List<BlacklistAppItem>? = null,
    sortFilterState: SortFilterState = SortFilterState(),
    installers: Map<String, String> = emptyMap(),
    isPackageBlacklisted: (packageName: String) -> Boolean = { false },
    onBlacklistImport: (uri: Uri) -> Unit = {},
    onBlacklistExport: (uri: Uri) -> Unit = {},
    onBlacklist: (packageName: String) -> Unit = {},
    onBlacklistAll: () -> Unit = {},
    onWhitelist: (packageName: String) -> Unit = {},
    onWhitelistAll: () -> Unit = {},
    onSearch: (query: String) -> Unit = {},
    onSortFilterStateChange: (SortFilterState) -> Unit = {},
    onNavigateTo: (Destination) -> Unit = {}
) {
    val context = LocalContext.current

    val docImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = {
            if (it != null) {
                onBlacklistImport(it)
            } else {
                context.toast(R.string.toast_black_import_failed)
            }
        }
    )

    val docExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(Constants.JSON_MIME_TYPE),
        onResult = {
            if (it != null) {
                onBlacklistExport(it)
            } else {
                context.toast(R.string.toast_black_export_failed)
            }
        }
    )

    @Composable
    fun SetupMenu() {
        BlacklistMenu { menuItem ->
            when (menuItem) {
                MenuItem.SELECT_ALL -> onBlacklistAll()

                MenuItem.REMOVE_ALL -> onWhitelistAll()

                MenuItem.IMPORT -> {
                    docImportLauncher.launch(arrayOf(Constants.JSON_MIME_TYPE))
                }

                MenuItem.EXPORT -> {
                    docExportLauncher.launch(
                        "aurora_store_apps_${Calendar.getInstance().time.time}.json"
                    )
                }
            }
        }
    }

    // Fork: the filter look (black-yellow skill, “Filters”) instead of upstream's search bar and
    // sort sheet. The text and 族 last while the screen is open; “Blacklisted” is a switch of the
    // screen's own, in “Show only”.
    var query by remember { mutableStateOf(MiseAppQuery()) }
    var blacklistedOnly by remember { mutableStateOf(false) }
    LaunchedEffect(query.text) { onSearch(query.text.trim()) }

    val isChecked: (BlacklistAppItem) -> Boolean = { isPackageBlacklisted(it.packageName) || it.isFiltered }
    val all = allPackages.orEmpty()
    val blacklistedItem = MiseFilterItem(
        "blacklisted",
        stringResource(R.string.mise_flt_blacklisted),
        miseFilterColor(ColorSlot.FILTER_BLACKLISTED),
        R.drawable.ic_blacklist,
        count = all.count(isChecked),
        on = blacklistedOnly,
        note = stringResource(R.string.mise_flt_blacklisted_note)
    ) { blacklistedOnly = !blacklistedOnly }
    val head = rememberMiseFilterHead("blacklist", defaultPins = listOf("user", "system", "blacklisted"))
    val look = miseAppLook(all, sortFilterState, installers, onSortFilterStateChange, listOf(blacklistedItem))
    val clearAll = {
        onSortFilterStateChange(sortFilterState.cleared())
        query = MiseAppQuery()
        blacklistedOnly = false
    }
    val shown = packages?.filter { pkg ->
        (!query.sister || isSisterApp(pkg.packageName)) && (!blacklistedOnly || isChecked(pkg))
    }

    Scaffold(
        topBar = { TopAppBar(title = stringResource(R.string.title_blacklist_manager)) }
    ) { paddingValues ->
        val listState = rememberLazyListState()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            MiseAppFilterHead(
                head = head,
                look = look,
                query = query,
                onQueryChange = { query = it },
                found = shown?.size,
                total = allPackages?.size,
                onClearAll = clearAll,
                trailing = { SetupMenu() }
            )
            Box(modifier = Modifier.fillMaxSize()) {
                if (shown == null) {
                    ContainedLoadingIndicator()
                } else {
                    val (selectedPackages, otherPackages) = shown.partition(isChecked)

                    @Composable
                    fun BlacklistRow(pkg: BlacklistAppItem) {
                        val isBlacklisted = isPackageBlacklisted(pkg.packageName)
                        BlackListItem(
                            icon = pkg.icon,
                            displayName = pkg.displayName,
                            packageName = pkg.packageName,
                            versionName = pkg.versionName,
                            versionCode = pkg.versionCode,
                            isChecked = isBlacklisted || pkg.isFiltered,
                            isEnabled = !pkg.isFiltered,
                            onClick = {
                                if (isBlacklisted) {
                                    onWhitelist(pkg.packageName)
                                } else {
                                    onBlacklist(pkg.packageName)
                                }
                            }
                        )
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        state = listState
                    ) {
                        // The open fold-under scrolls away with the list.
                        if (head.open) {
                            item(key = "mise_fold_under") {
                                MiseFilterFoldUnder(
                                    head,
                                    look.groups,
                                    onClear = clearAll,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (selectedPackages.isNotEmpty()) {
                            stickyHeader(key = "header_selected") {
                                Surface(modifier = Modifier.fillMaxWidth()) {
                                    TextDividerComposable(
                                        title = stringResource(
                                            R.string.header_blacklist_selected
                                        )
                                    )
                                }
                            }
                            items(items = selectedPackages, key = { p ->
                                p.packageName.hashCode()
                            }) { pkg -> BlacklistRow(pkg) }
                        }

                        if (otherPackages.isNotEmpty()) {
                            stickyHeader(key = "header_others") {
                                Surface(modifier = Modifier.fillMaxWidth()) {
                                    TextDividerComposable(
                                        title = stringResource(
                                            R.string.header_blacklist_others
                                        )
                                    )
                                }
                            }
                            items(items = otherPackages, key = { p ->
                                p.packageName.hashCode()
                            }) { pkg -> BlacklistRow(pkg) }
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

    MiseFilterDragLayer(head, onOpenUiPage = { onNavigateTo(Destination.MiseUi) })
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun BlacklistScreenPreview() {
    ScreenContent()
}
