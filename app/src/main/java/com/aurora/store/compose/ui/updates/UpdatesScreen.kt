/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.updates

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import com.aurora.store.compose.composable.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aurora.store.R
import com.aurora.store.compose.composable.Placeholder
import com.aurora.store.compose.composable.SectionHeader
import com.aurora.store.compose.composable.ShimmerUpdateItem
import com.aurora.store.compose.composable.app.AppUpdateItem
import com.aurora.store.compose.composable.app.HeldState
import com.aurora.store.compose.navigation.Destination
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.room.download.Download
import com.aurora.store.data.room.update.Update
import com.aurora.store.util.PackageUtil
import com.aurora.store.viewmodel.all.UpdatesViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun UpdatesScreen(
    viewModel: UpdatesViewModel = hiltViewModel(),
    onNavigateTo: (Destination) -> Unit = {},
    onRequestUpdate: (Update) -> Unit = {},
    onRequestUpdateAll: (List<Update>) -> Unit = {},
    onCancelUpdate: (String) -> Unit = {},
    onCancelAll: () -> Unit = {},
    checkingPackages: Set<String> = emptySet()
) {
    val context = LocalContext.current
    val updates by viewModel.updates.collectAsStateWithLifecycle()
    val ignoredUpdates by viewModel.ignoredUpdates.collectAsStateWithLifecycle()
    val ignoreRules by viewModel.ignoreRules.collectAsStateWithLifecycle()
    val downloads by viewModel.downloadsList.collectAsStateWithLifecycle()
    val fetchingUpdates by viewModel.fetchingUpdates.collectAsStateWithLifecycle()
    val installing by viewModel.installing.collectAsStateWithLifecycle()

    // Resolved from the PackageManager rather than stored on the Update row, so freezing or
    // thawing an app shows up on the next recomposition instead of the next update check.
    val frozenPackages by produceState(initialValue = emptySet(), updates, ignoredUpdates) {
        value = withContext(Dispatchers.IO) {
            (updates.orEmpty() + ignoredUpdates)
                .map { it.packageName }
                .filter { PackageUtil.isFrozen(context, it) }
                .toSet()
        }
    }

    // Fork: held apps whose offered version still needs trying come first, the ones already
    // rejected after them. The installed version tells a rejected mark from a kept one: a
    // version that was tried and kept is the one installed, so it is never "last skipped".
    val heldStates by produceState(
        initialValue = emptyMap<String, HeldState>(),
        ignoredUpdates,
        ignoreRules
    ) {
        value = withContext(Dispatchers.IO) {
            ignoredUpdates.mapNotNull { update ->
                val rule = ignoreRules[update.packageName]?.takeIf { it.isHold }
                    ?: return@mapNotNull null
                val tested = rule.testedVersionCode
                val state = when {
                    rule.hasSkipped(update) -> HeldState.Skipped(rule.testedAt)

                    tested != null && tested >
                        PackageUtil.getInstalledVersionCode(context, update.packageName) ->
                        HeldState.Untested(rule.testedVersionName, rule.testedAt)

                    else -> HeldState.Untested()
                }
                update.packageName to state
            }.toMap()
        }
    }
    val sortedIgnored = remember(ignoredUpdates, heldStates) {
        ignoredUpdates.sortedBy { heldStates[it.packageName] is HeldState.Skipped }
    }

    val updateMap = remember(updates, downloads, installing) {
        updates?.associateWith { update ->
            downloads.find {
                it.packageName == update.packageName &&
                    it.versionCode == update.versionCode
            }?.let {
                if (it.isAwaitingInstall && it.packageName in installing) {
                    it.copy(status = DownloadStatus.INSTALLING)
                } else {
                    it
                }
            }
        }
    }

    val groupedUpdates = remember(updateMap) {
        val self = mutableListOf<Map.Entry<Update, Download?>>()
        val main = mutableListOf<Map.Entry<Update, Download?>>()
        val approval = mutableListOf<Map.Entry<Update, Download?>>()
        val incompatible = mutableListOf<Map.Entry<Update, Download?>>()
        updateMap?.entries?.forEach { entry ->
            when {
                entry.key.isSelfUpdate(context) -> self += entry
                entry.key.isIncompatible -> incompatible += entry
                entry.key.requiresOwnershipTransfer(context) -> approval += entry
                else -> main += entry
            }
        }
        listOf(self.toList(), main.toList(), approval.toList(), incompatible.toList())
    }
    val (selfEntries, mainEntries, approvalEntries, incompatibleEntries) = groupedUpdates

    val mainAnyActive = mainEntries.any { it.value.isActive() }
    val approvalAnyActive = approvalEntries.any { it.value.isActive() }

    PullToRefreshBox(
        modifier = Modifier.fillMaxSize(),
        isRefreshing = fetchingUpdates,
        onRefresh = { viewModel.fetchUpdates() }
    ) {
        when {
            updateMap == null -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(10) { ShimmerUpdateItem() }
                }
            }

            updateMap.isEmpty() && ignoredUpdates.isEmpty() -> {
                // PullToRefreshBox only sees a pull through a scrollable child
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    item {
                        Placeholder(
                            modifier = Modifier.fillParentMaxSize(),
                            painter = painterResource(R.drawable.ic_updates),
                            message = stringResource(R.string.details_no_updates),
                            actionLabel = stringResource(R.string.check_updates),
                            onAction = { viewModel.fetchUpdates() }
                        )
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (selfEntries.isNotEmpty()) {
                        item(key = "header_self") {
                            SectionHeader(
                                title = stringResource(R.string.updates_self_header),
                                subtitle = stringResource(R.string.updates_self_desc)
                            )
                        }
                        items(
                            items = selfEntries,
                            key = { "self-${it.key.packageName}" }
                        ) { (update, download) ->
                            AppUpdateItem(
                                update = update,
                                download = download,
                                isChecking = update.packageName in checkingPackages,
                                // Served from the Aurora OSS feed, not Play — there is
                                // no app details page to open.
                                onClick = {},
                                onUpdate = { onRequestUpdate(update) },
                                onCancel = { onCancelUpdate(update.packageName) }
                            )
                        }
                    }

                    if (mainEntries.isNotEmpty()) {
                        item(key = "header_main") {
                            val title = "${mainEntries.size} " + stringResource(
                                if (mainEntries.size == 1) {
                                    R.string.update_available
                                } else {
                                    R.string.updates_available
                                }
                            )
                            val actionLabel = stringResource(
                                if (mainAnyActive) {
                                    R.string.download_cancel_all
                                } else {
                                    R.string.action_update_all
                                }
                            )
                            SectionHeader(
                                title = title,
                                trailing = {
                                    TextButton(
                                        onClick = {
                                            if (mainAnyActive) {
                                                onCancelAll()
                                            } else {
                                                onRequestUpdateAll(mainEntries.map { it.key })
                                            }
                                        }
                                    ) { Text(actionLabel) }
                                }
                            )
                        }
                        updateItems(
                            entries = mainEntries,
                            keyPrefix = "main",
                            onNavigateTo = onNavigateTo,
                            onRequestUpdate = onRequestUpdate,
                            onCancelUpdate = onCancelUpdate,
                            checkingPackages = checkingPackages,
                            frozenPackages = frozenPackages
                        )
                    }

                    if (approvalEntries.isNotEmpty()) {
                        item(key = "header_approval") {
                            val actionLabel = stringResource(
                                if (approvalAnyActive) {
                                    R.string.download_cancel_all
                                } else {
                                    R.string.action_update_all
                                }
                            )
                            SectionHeader(
                                title = stringResource(R.string.updates_approval_header),
                                subtitle = stringResource(R.string.updates_approval_desc),
                                trailing = {
                                    TextButton(
                                        onClick = {
                                            if (approvalAnyActive) {
                                                onCancelAll()
                                            } else {
                                                onRequestUpdateAll(
                                                    approvalEntries.map { it.key }
                                                )
                                            }
                                        }
                                    ) { Text(actionLabel) }
                                }
                            )
                        }
                        updateItems(
                            entries = approvalEntries,
                            keyPrefix = "approval",
                            onNavigateTo = onNavigateTo,
                            onRequestUpdate = onRequestUpdate,
                            onCancelUpdate = onCancelUpdate,
                            checkingPackages = checkingPackages,
                            frozenPackages = frozenPackages
                        )
                    }

                    if (incompatibleEntries.isNotEmpty()) {
                        item(key = "header_incompatible") {
                            SectionHeader(
                                title = stringResource(R.string.updates_incompatible_header),
                                subtitle = stringResource(R.string.updates_incompatible_desc)
                            )
                        }
                        updateItems(
                            entries = incompatibleEntries,
                            keyPrefix = "incompatible",
                            onNavigateTo = onNavigateTo,
                            onRequestUpdate = onRequestUpdate,
                            onCancelUpdate = onCancelUpdate,
                            checkingPackages = checkingPackages,
                            frozenPackages = frozenPackages
                        )
                    }

                    if (ignoredUpdates.isNotEmpty()) {
                        item(key = "header_ignored") {
                            SectionHeader(
                                title = stringResource(R.string.updates_ignored_header),
                                subtitle = stringResource(R.string.updates_ignored_desc)
                            )
                        }
                        items(
                            items = sortedIgnored,
                            key = { "ignored-${it.packageName}" }
                        ) { update ->
                            AppUpdateItem(
                                update = update,
                                // "Test" downloads and installs like any update, so the row
                                // shows its progress and can be cancelled like any other.
                                download = downloads.find {
                                    it.packageName == update.packageName &&
                                        it.versionCode == update.versionCode
                                },
                                isChecking = update.packageName in checkingPackages,
                                isFrozen = update.packageName in frozenPackages,
                                onClick = {},
                                onUpdate = { onRequestUpdate(update) },
                                onCancel = { onCancelUpdate(update.packageName) },
                                onUnignore = { viewModel.unignore(update.packageName) },
                                heldState = heldStates[update.packageName],
                                onSkip = { viewModel.skipVersion(update) },
                                onTestAgain = { viewModel.testAgain(update.packageName) },
                                onDetails = {
                                    onNavigateTo(Destination.AppDetails(update.packageName))
                                },
                                onVersions = {
                                    onNavigateTo(
                                        Destination.AppDetails(
                                            update.packageName,
                                            showVersions = true
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun Download?.isActive(): Boolean {
    if (this == null) return false
    if (isAwaitingInstall) return false
    return !isFinished || status == DownloadStatus.COMPLETED
}

private fun LazyListScope.updateItems(
    entries: List<Map.Entry<Update, Download?>>,
    keyPrefix: String,
    onNavigateTo: (Destination) -> Unit,
    onRequestUpdate: (Update) -> Unit,
    onCancelUpdate: (String) -> Unit,
    checkingPackages: Set<String>,
    frozenPackages: Set<String>
) {
    items(
        items = entries,
        key = { "$keyPrefix-${it.key.packageName}" }
    ) { (update, download) ->
        AppUpdateItem(
            update = update,
            download = download,
            isChecking = update.packageName in checkingPackages,
            isFrozen = update.packageName in frozenPackages,
            onClick = {
                onNavigateTo(Destination.AppUpdate(update))
            },
            onUpdate = { onRequestUpdate(update) },
            onCancel = { onCancelUpdate(update.packageName) }
        )
    }
}
