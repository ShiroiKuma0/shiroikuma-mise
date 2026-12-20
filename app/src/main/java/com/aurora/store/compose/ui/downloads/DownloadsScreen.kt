/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.downloads

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.aurora.extensions.emptyPagingItems
import com.aurora.extensions.toast
import com.aurora.gplayapi.model.App
import com.aurora.store.R
import com.aurora.store.compose.composable.ContainedLoadingIndicator
import com.aurora.store.compose.composable.DownloadListItem
import com.aurora.store.compose.composable.Placeholder
import com.aurora.store.compose.composable.ScrollHint
import com.aurora.store.compose.composable.TopAppBar
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.compose.preview.AppPreviewProvider
import com.aurora.store.compose.preview.ThemePreviewProvider
import com.aurora.store.compose.ui.downloads.menu.DownloadsMenu
import com.aurora.store.compose.ui.downloads.menu.MenuItem
import com.aurora.store.compose.ui.sheets.DownloadActionsSheet
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.room.download.Download
import com.aurora.store.compose.composable.MiseFilterDragLayer
import com.aurora.store.compose.composable.MiseFilterFoldUnder
import com.aurora.store.compose.composable.rememberMiseFilterHead
import com.aurora.store.compose.ui.mise.MiseDownloadFilterHead
import com.aurora.store.compose.ui.mise.MiseDownloadQuery
import com.aurora.store.compose.ui.mise.miseDownloadLook
import androidx.compose.ui.unit.dp
import com.aurora.store.viewmodel.downloads.DownloadsViewModel
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow

@Composable
fun DownloadsScreen(
    onNavigateTo: (Destination) -> Unit,
    viewModel: DownloadsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val downloads = viewModel.downloads.collectAsLazyPagingItems()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val all by viewModel.all.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val found by viewModel.found.collectAsStateWithLifecycle()

    val exportMimeType = "application/zip"
    var requestedExport by rememberSaveable { mutableStateOf<Download?>(null) }
    val documentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(exportMimeType),
        onResult = {
            if (it != null) {
                requestedExport?.let { download -> viewModel.export(download, it) }
            } else {
                context.toast(R.string.failed_apk_export)
            }
            requestedExport = null
        }
    )

    ScreenContent(
        downloads = downloads,
        sort = sort,
        onSortChange = { viewModel.updateSort(it) },
        all = all,
        query = query,
        found = found,
        onQueryChange = viewModel::updateQuery,
        onNavigateTo = onNavigateTo,
        onCancelAll = { viewModel.cancelAll() },
        onForceClearAll = { viewModel.clearAll() },
        onClearFinished = { viewModel.clearFinished() },
        onCancel = { packageName -> viewModel.cancel(packageName) },
        onInstall = { download -> viewModel.install(download) },
        onClear = { download ->
            viewModel.clear(download.packageName, download.versionCode)
        },
        onExport = { download ->
            requestedExport = download
            documentLauncher.launch("${download.packageName}.zip")
        }
    )
}

@Composable
private fun ScreenContent(
    downloads: LazyPagingItems<Download> = emptyPagingItems(),
    sort: DownloadSort = DownloadSort(),
    onSortChange: (DownloadSort) -> Unit = {},
    all: List<Download> = emptyList(),
    query: MiseDownloadQuery = MiseDownloadQuery(),
    found: Int? = 0,
    onQueryChange: (MiseDownloadQuery) -> Unit = {},
    onNavigateTo: (Destination) -> Unit = {},
    onCancel: (packageName: String) -> Unit = {},
    onClear: (download: Download) -> Unit = {},
    onExport: (download: Download) -> Unit = {},
    onInstall: (download: Download) -> Unit = {},
    onCancelAll: () -> Unit = {},
    onForceClearAll: () -> Unit = {},
    onClearFinished: () -> Unit = {}
) {
    /*
     * For some reason paging3 frequently out-of-nowhere invalidates the list which causes
     * the loading animation to play again even if the keys are same causing a glitching effect.
     *
     * Save the initial loading state to make sure we don't replay the loading animation again.
     */
    var initialLoad by rememberSaveable { mutableStateOf(true) }
    var actionsTarget by rememberSaveable { mutableStateOf<Download?>(null) }

    // Fork: the filter look (black-yellow skill, “Filters”) instead of upstream's sort sheet.
    val head = rememberMiseFilterHead("downloads", defaultPins = listOf("installed", "failed"))
    val look = miseDownloadLook(all, query, onQueryChange, sort, onSortChange)
    val clearAll = {
        onSortChange(DownloadSort())
        onQueryChange(MiseDownloadQuery())
    }

    actionsTarget?.let { target ->
        DownloadActionsSheet(
            download = target,
            onDismiss = { actionsTarget = null },
            onShowDetails = { onNavigateTo(Destination.AppDetails(target.packageName)) },
            onCancel = { onCancel(target.packageName) },
            onInstall = { onInstall(target) },
            onExport = { onExport(target) },
            onClear = { onClear(target) }
        )
    }

    @Composable
    fun SetupMenu() {
        DownloadsMenu { menuItem ->
            when (menuItem) {
                MenuItem.CANCEL_ALL -> onCancelAll()
                MenuItem.FORCE_CLEAR_ALL -> onForceClearAll()
                MenuItem.CLEAR_FINISHED -> onClearFinished()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = stringResource(R.string.title_download_manager))
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .padding(bottom = dimensionResource(R.dimen.spacing_medium))
        ) {
            if (all.isNotEmpty()) {
                MiseDownloadFilterHead(
                    head = head,
                    look = look,
                    query = query,
                    onQueryChange = onQueryChange,
                    found = found,
                    total = all.size,
                    onClearAll = clearAll,
                    trailing = { SetupMenu() }
                )
            }
            when {
                found == null && initialLoad -> {
                    ContainedLoadingIndicator()
                }

                else -> {
                    initialLoad = false

                    if (downloads.itemCount == 0) {
                        if (all.isNotEmpty() && head.open) {
                            MiseFilterFoldUnder(
                                head,
                                look.groups,
                                onClear = clearAll,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                        }
                        Placeholder(
                            modifier = Modifier.padding(paddingValues),
                            painter = painterResource(R.drawable.ic_download_manager),
                            message = stringResource(R.string.download_none)
                        )
                    } else {
                        val listState = rememberLazyListState()
                        Box(modifier = Modifier.fillMaxSize()) {
                            LazyColumn(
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
                                items(
                                    count = downloads.itemCount,
                                    key = downloads.itemKey { it.packageName }
                                ) { index ->
                                    downloads[index]?.let { download ->
                                        DownloadListItem(
                                            modifier = Modifier.animateItem(),
                                            download = download,
                                            onClick = { actionsTarget = download }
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

    MiseFilterDragLayer(head, onOpenUiPage = { onNavigateTo(Destination.MiseUi) })
}

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun DownloadsScreenPreview(@PreviewParameter(AppPreviewProvider::class) app: App) {
    val downloads = List(10) {
        Download.fromApp(app).copy(
            packageName = Random.nextInt().toString(),
            status = DownloadStatus.entries.random()
        )
    }
    val pagedDownloads = MutableStateFlow(PagingData.from(downloads)).collectAsLazyPagingItems()
    ScreenContent(downloads = pagedDownloads)
}
