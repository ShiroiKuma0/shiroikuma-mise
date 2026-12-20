/*
 * SPDX-FileCopyrightText: 2025 The Calyx Institute
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.downloads

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import com.aurora.extensions.TAG
import com.aurora.store.compose.ui.mise.MiseDownloadQuery
import com.aurora.store.compose.ui.mise.applyMiseDownloads
import com.aurora.store.compose.ui.downloads.DownloadSort
import com.aurora.store.compose.ui.downloads.loadDownloadSort
import com.aurora.store.compose.ui.downloads.save
import com.aurora.store.data.helper.DownloadHelper
import com.aurora.store.data.installer.AppInstaller
import com.aurora.store.data.room.download.Download
import com.aurora.store.data.work.ExportWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    private val downloadHelper: DownloadHelper,
    private val appInstaller: AppInstaller,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _downloads = MutableStateFlow<PagingData<Download>>(PagingData.empty())
    val downloads = _downloads.asStateFlow()

    private val _sort = MutableStateFlow(loadDownloadSort(context))
    val sort = _sort.asStateFlow()

    // Fork: the filter head — every download (for the counts), what narrows them, how many pass.
    val all = downloadHelper.downloadsList.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _query = MutableStateFlow(MiseDownloadQuery())
    val query = _query.asStateFlow()

    private val _found = MutableStateFlow<Int?>(null)
    val found = _found.asStateFlow()

    fun updateQuery(query: MiseDownloadQuery) {
        _query.value = query
    }

    init {
        getPagedDownloads()
    }

    fun updateSort(sort: DownloadSort) {
        if (sort == _sort.value) return
        _sort.value = sort
        sort.save(context)
    }

    fun cancel(packageName: String) {
        viewModelScope.launch(NonCancellable) {
            downloadHelper.cancelDownload(packageName)
        }
    }

    fun cancelAll() {
        viewModelScope.launch(NonCancellable) {
            downloadHelper.cancelAll()
        }
    }

    fun clear(packageName: String, versionCode: Long) {
        viewModelScope.launch(NonCancellable) {
            downloadHelper.clearDownload(packageName, versionCode)
        }
    }

    fun clearFinished() {
        viewModelScope.launch(NonCancellable) {
            downloadHelper.clearFinishedDownloads()
        }
    }

    fun clearAll() {
        viewModelScope.launch(NonCancellable) {
            downloadHelper.clearAllDownloads()
        }
    }

    fun install(download: Download) {
        try {
            appInstaller.getPreferredInstaller(notifyOnFallback = true).install(download)
        } catch (exception: Exception) {
            Log.e(TAG, "Failed to install ${download.packageName}", exception)
        }
    }

    fun export(download: Download, uri: Uri) {
        ExportWorker.exportDownloadedApp(context, download, uri)
    }

    /**
     * Fork: the downloads are few, so they are narrowed and ordered in memory — the filter head
     * needs every state's count anyway — and handed to the list as one page.
     */
    private fun getPagedDownloads() {
        combine(downloadHelper.downloadsList, _sort, _query) { list, sort, query ->
            list.applyMiseDownloads(query, sort)
        }
            .onEach { _found.value = it.size }
            .map { PagingData.from(it) }
            .onEach { _downloads.value = it }
            .launchIn(viewModelScope)
    }
}
