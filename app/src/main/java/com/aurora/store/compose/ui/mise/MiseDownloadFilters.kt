/*
 * 白い熊 店 (shiroikuma-mise) fork: the filter look on the download manager.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.mise

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aurora.store.R
import com.aurora.store.compose.composable.MiseFilterGroup
import com.aurora.store.compose.composable.MiseFilterHeadState
import com.aurora.store.compose.composable.MiseFilterItem
import com.aurora.store.compose.composable.MiseFilterLayout
import com.aurora.store.compose.composable.MiseFilterRow
import com.aurora.store.compose.composable.MiseFilterSearchField
import com.aurora.store.compose.composable.MiseFilterShareBar
import com.aurora.store.compose.composable.MiseFilterState
import com.aurora.store.compose.composable.miseFilterColor
import com.aurora.store.compose.ui.commons.SortOrder
import com.aurora.store.compose.ui.downloads.DownloadSort
import com.aurora.store.compose.ui.downloads.labelRes
import com.aurora.store.data.model.DownloadSortBy
import com.aurora.store.data.model.DownloadStatus
import com.aurora.store.data.room.download.Download
import com.aurora.store.mise.ColorSlot
import java.util.Locale

/*
 * Downloads (白い熊, 2026-12-20: “Yes to all.”): every download is in exactly one of four states —
 * installed, downloaded (waiting to be installed), running, failed — on the share bar and as the
 * “State” group; “Sort by” is upstream's three orders, still stored by upstream's [DownloadSort];
 * the search text, 族 and the state live in [MiseDownloadQuery], while the app runs.
 */

/** The four exclusive states of a download, by what they mean. */
enum class MiseDownloadState(val key: String) {
    INSTALLED("installed"),
    DOWNLOADED("downloaded"),
    RUNNING("running"),
    FAILED("failed")
}

fun Download.miseState(): MiseDownloadState = when (status) {
    DownloadStatus.INSTALLED -> MiseDownloadState.INSTALLED
    DownloadStatus.COMPLETED, DownloadStatus.AWAITING_INSTALL -> MiseDownloadState.DOWNLOADED
    DownloadStatus.FAILED, DownloadStatus.CANCELLED, DownloadStatus.UNAVAILABLE -> MiseDownloadState.FAILED
    else -> MiseDownloadState.RUNNING
}

/** The fork's narrowing of the downloads: the text, 族 and the chosen state. */
data class MiseDownloadQuery(
    val text: String = "",
    val sister: Boolean = false,
    val state: MiseDownloadState? = null
)

/** [this] narrowed by [query] and put in [sort]'s order. */
fun List<Download>.applyMiseDownloads(query: MiseDownloadQuery, sort: DownloadSort): List<Download> {
    val text = query.text.trim()
    val shown = filter {
        (text.isEmpty() || it.displayName.contains(text, true) || it.packageName.contains(text, true)) &&
            (!query.sister || isSisterApp(it.packageName)) &&
            (query.state == null || it.miseState() == query.state)
    }
    val by: Comparator<Download> = when (sort.sortBy) {
        DownloadSortBy.DATE_DOWNLOADED -> compareBy { it.downloadedAt }
        DownloadSortBy.NAME -> compareBy { it.displayName.lowercase(Locale.getDefault()) }
        DownloadSortBy.SIZE -> compareBy { it.size }
    }
    val ordered = if (sort.sortOrder == SortOrder.ASC) by else by.reversed()
    return shown.sortedWith(ordered.thenBy { it.packageName })
}

/** A new order starts the natural way round: names A–Z, dates and sizes newest and largest first. */
private fun DownloadSortBy.naturalOrder(): SortOrder =
    if (this == DownloadSortBy.NAME) SortOrder.ASC else SortOrder.DESC

/** What the head shows of the downloads. */
class MiseDownloadLook(
    val states: List<MiseFilterState>,
    val groups: List<MiseFilterGroup>,
    val tokens: List<MiseFilterItem>
)

@Composable
fun miseDownloadLook(
    all: List<Download>,
    query: MiseDownloadQuery,
    onQueryChange: (MiseDownloadQuery) -> Unit,
    sort: DownloadSort,
    onSortChange: (DownloadSort) -> Unit
): MiseDownloadLook {
    val base = miseFilterColor(ColorSlot.FILTER_ON)
    val counts = all.groupingBy { it.miseState() }.eachCount()
    data class Def(val state: MiseDownloadState, val label: String, val note: String, val color: androidx.compose.ui.graphics.Color, val icon: Int)
    val defs = listOf(
        Def(
            MiseDownloadState.INSTALLED, stringResource(R.string.mise_flt_dl_installed),
            stringResource(R.string.mise_flt_dl_installed_note), miseFilterColor(ColorSlot.FILTER_INSTALLED),
            R.drawable.ic_check
        ),
        Def(
            MiseDownloadState.DOWNLOADED, stringResource(R.string.mise_flt_dl_downloaded),
            stringResource(R.string.mise_flt_dl_downloaded_note), miseFilterColor(ColorSlot.FILTER_DOWNLOADED),
            R.drawable.ic_arrow_down
        ),
        Def(
            MiseDownloadState.RUNNING, stringResource(R.string.mise_flt_dl_running),
            stringResource(R.string.mise_flt_dl_running_note), miseFilterColor(ColorSlot.FILTER_RUNNING),
            R.drawable.ic_mise_sync
        ),
        Def(
            MiseDownloadState.FAILED, stringResource(R.string.mise_flt_dl_failed),
            stringResource(R.string.mise_flt_dl_failed_note), miseFilterColor(ColorSlot.FILTER_FAILED),
            R.drawable.ic_mise_error
        )
    )
    val choose: (MiseDownloadState?) -> Unit = { onQueryChange(query.copy(state = it)) }
    val states = defs.map { MiseFilterState(it.state.key, it.label, it.color, it.icon, counts[it.state] ?: 0) }
    val stateItems = listOf(
        MiseFilterItem(
            "all", stringResource(R.string.mise_flt_all), base, R.drawable.ic_mise_grid, all.size,
            on = query.state == null, fixed = true, note = stringResource(R.string.mise_flt_dl_all_note)
        ) { choose(null) }
    ) + defs.map { d ->
        MiseFilterItem(
            d.state.key, d.label, d.color, d.icon, counts[d.state] ?: 0, on = query.state == d.state, note = d.note
        ) { choose(if (query.state == d.state) null else d.state) }
    }

    val sortNote = stringResource(R.string.mise_flt_sort_note)
    val sortItems = DownloadSortBy.entries.map { by ->
        val isOn = sort.sortBy == by
        val arrow = if (!isOn) "" else if (sort.sortOrder == SortOrder.ASC) " ↑" else " ↓"
        MiseFilterItem(
            "sort_${by.name.lowercase()}", stringResource(by.labelRes()) + arrow, base, R.drawable.ic_mise_sort,
            on = isOn, note = sortNote
        ) {
            onSortChange(
                if (isOn) {
                    sort.copy(sortOrder = if (sort.sortOrder == SortOrder.ASC) SortOrder.DESC else SortOrder.ASC)
                } else {
                    DownloadSort(by, by.naturalOrder())
                }
            )
        }
    }
    val groups = listOf(
        MiseFilterGroup("state", stringResource(R.string.mise_flt_state), base, R.drawable.ic_mise_grid, stateItems),
        MiseFilterGroup(MiseFilterLayout.LAST_GROUP, stringResource(R.string.mise_flt_sort), base, R.drawable.ic_mise_sort, sortItems)
    )
    val tokens = buildList {
        stateItems.firstOrNull { it.on && !it.fixed }?.let { add(it.copy(onToggle = { choose(null) })) }
        if (sort != DownloadSort()) sortItems.firstOrNull { it.on }?.let { add(it.copy(onToggle = { onSortChange(DownloadSort()) })) }
    }
    return MiseDownloadLook(states, groups, tokens)
}

/** The search field, the share bar and the filter row, above the downloads. */
@Composable
fun MiseDownloadFilterHead(
    head: MiseFilterHeadState,
    look: MiseDownloadLook,
    query: MiseDownloadQuery,
    onQueryChange: (MiseDownloadQuery) -> Unit,
    found: Int?,
    total: Int,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        MiseFilterSearchField(
            query = query.text,
            onQueryChange = { onQueryChange(query.copy(text = it)) },
            hint = stringResource(R.string.mise_flt_search_downloads),
            found = found,
            total = total,
            anythingOn = look.tokens.isNotEmpty() || query.text.isNotBlank() || query.sister,
            onClearAll = onClearAll,
            trailing = trailing
        )
        MiseFilterShareBar(look.states, query.state?.key, onChoose = { key ->
            onQueryChange(query.copy(state = MiseDownloadState.entries.firstOrNull { it.key == key }))
        })
        MiseFilterRow(
            head,
            look.tokens,
            look.groups,
            sister = query.sister,
            onSister = { onQueryChange(query.copy(sister = !query.sister)) }
        )
    }
}
