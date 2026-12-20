/*
 * 白い熊 店 (shiroikuma-mise) fork: the filter look on the lists of installed apps.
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
import com.aurora.store.compose.ui.commons.AppType
import com.aurora.store.compose.ui.commons.InstalledAppMeta
import com.aurora.store.compose.ui.commons.SortBy
import com.aurora.store.compose.ui.commons.SortFilterState
import com.aurora.store.compose.ui.commons.SortOrder
import com.aurora.store.compose.ui.commons.labelRes
import com.aurora.store.mise.ColorSlot

/*
 * Installed apps and the blacklist manager list the same apps and narrow them the same way
 * (白い熊, 2026-12-20: “Yes to all.”): the states user / system (upstream's app types, on the share
 * bar), “Installed from” (upstream's installer filter), “Sort by” (upstream's five orders), plus
 * the fork's search text and 族. Upstream's [SortFilterState] stays the store of what it already
 * held; the text and 族 live in [MiseAppQuery], while the app runs.
 */

/** The fork's narrowing that upstream's [SortFilterState] does not hold: the text and 族. */
data class MiseAppQuery(val text: String = "", val sister: Boolean = false) {
    val isOn: Boolean get() = text.isNotBlank() || sister
}

/** A sister app: one of 白い熊's own. */
fun isSisterApp(packageName: String): Boolean = packageName.startsWith("shiroikuma.")

fun <T : InstalledAppMeta> List<T>.applyMiseQuery(query: MiseAppQuery): List<T> {
    val text = query.text.trim()
    return filter {
        (text.isEmpty() || it.label.contains(text, true) || it.packageName.contains(text, true)) &&
            (!query.sister || isSisterApp(it.packageName))
    }
}

private val BOTH = setOf(AppType.USER, AppType.SYSTEM)

/** The state chosen on the share bar: “user”, “system”, or null for all. */
private fun SortFilterState.chosenState(): String? = when (appTypes) {
    setOf(AppType.USER) -> "user"
    setOf(AppType.SYSTEM) -> "system"
    else -> null
}

private fun typesOf(state: String?): Set<AppType> = when (state) {
    "user" -> setOf(AppType.USER)
    "system" -> setOf(AppType.SYSTEM)
    else -> BOTH
}

private val DEFAULT_SORT = SortFilterState().let { it.sortBy to it.sortOrder }

/** A new order starts the natural way round: names A–Z, dates and sizes newest and largest first. */
private fun SortBy.naturalOrder(): SortOrder = when (this) {
    SortBy.NAME, SortBy.PACKAGE_NAME -> SortOrder.ASC
    else -> SortOrder.DESC
}

/** Upstream's state with every filter off: all apps, every source, by name. */
fun SortFilterState.cleared(): SortFilterState =
    copy(appTypes = BOTH, installer = null, sortBy = DEFAULT_SORT.first, sortOrder = DEFAULT_SORT.second)

/** What the head shows of one list of apps. */
class MiseAppLook(
    val states: List<MiseFilterState>,
    val chosen: String?,
    val onChoose: (String?) -> Unit,
    val groups: List<MiseFilterGroup>,
    val tokens: List<MiseFilterItem>
)

/**
 * The filters of a list of installed apps. [all] is every app the list can show (for the counts);
 * [showOnly] are the screen's own switches, a group of their own before “Sort by”.
 */
@Composable
fun miseAppLook(
    all: Collection<InstalledAppMeta>,
    state: SortFilterState,
    installers: Map<String, String>,
    onStateChange: (SortFilterState) -> Unit,
    showOnly: List<MiseFilterItem> = emptyList()
): MiseAppLook {
    val base = miseFilterColor(ColorSlot.FILTER_ON)
    val userColor = miseFilterColor(ColorSlot.FILTER_USER)
    val systemColor = miseFilterColor(ColorSlot.FILTER_SYSTEM)
    val sourceColor = miseFilterColor(ColorSlot.FILTER_SOURCE)
    val showColor = miseFilterColor(ColorSlot.FILTER_SHOW_ONLY)

    val userCount = all.count { !it.isSystem }
    val systemCount = all.count { it.isSystem }
    val userLabel = stringResource(R.string.mise_flt_user)
    val systemLabel = stringResource(R.string.mise_flt_system)
    val chosen = state.chosenState()
    val choose: (String?) -> Unit = { onStateChange(state.copy(appTypes = typesOf(it))) }

    val states = listOf(
        MiseFilterState("user", userLabel, userColor, R.drawable.ic_mise_person, userCount),
        MiseFilterState("system", systemLabel, systemColor, R.drawable.ic_android, systemCount)
    )
    val stateItems = listOf(
        MiseFilterItem(
            "all", stringResource(R.string.mise_flt_all), base, R.drawable.ic_mise_grid, all.size,
            on = chosen == null, fixed = true, note = stringResource(R.string.mise_flt_apps_all_note)
        ) { choose(null) },
        MiseFilterItem(
            "user", userLabel, userColor, R.drawable.ic_mise_person, userCount, on = chosen == "user",
            note = stringResource(R.string.mise_flt_user_note)
        ) { choose(if (chosen == "user") null else "user") },
        MiseFilterItem(
            "system", systemLabel, systemColor, R.drawable.ic_android, systemCount, on = chosen == "system",
            note = stringResource(R.string.mise_flt_system_note)
        ) { choose(if (chosen == "system") null else "system") }
    )

    val sourceNote = stringResource(R.string.mise_flt_source_note)
    val counts = all.groupingBy { it.installer }.eachCount()
    val sourceItems = listOf(
        MiseFilterItem(
            "source_all", stringResource(R.string.mise_flt_all), base, R.drawable.ic_mise_grid,
            on = state.installer == null, fixed = true, note = stringResource(R.string.mise_flt_source_all_note)
        ) { onStateChange(state.copy(installer = null)) }
    ) + installers.entries.sortedBy { it.value.lowercase() }.map { (pkg, label) ->
        MiseFilterItem(
            "source_$pkg", label, sourceColor, R.drawable.ic_installation, counts[pkg],
            on = state.installer == pkg, note = sourceNote
        ) { onStateChange(state.copy(installer = if (state.installer == pkg) null else pkg)) }
    }

    val sortNote = stringResource(R.string.mise_flt_sort_note)
    val sortItems = SortBy.entries.map { by ->
        val isOn = state.sortBy == by
        val arrow = if (!isOn) "" else if (state.sortOrder == SortOrder.ASC) " ↑" else " ↓"
        MiseFilterItem(
            "sort_${by.name.lowercase()}", stringResource(by.labelRes()) + arrow, base, R.drawable.ic_mise_sort,
            on = isOn, note = sortNote
        ) {
            onStateChange(
                if (isOn) {
                    state.copy(sortOrder = if (state.sortOrder == SortOrder.ASC) SortOrder.DESC else SortOrder.ASC)
                } else {
                    state.copy(sortBy = by, sortOrder = by.naturalOrder())
                }
            )
        }
    }

    val groups = buildList {
        add(MiseFilterGroup("state", stringResource(R.string.mise_flt_state), base, R.drawable.ic_mise_grid, stateItems))
        if (installers.isNotEmpty()) {
            add(
                MiseFilterGroup(
                    "source", stringResource(R.string.mise_flt_source), sourceColor, R.drawable.ic_installation,
                    sourceItems
                )
            )
        }
        if (showOnly.isNotEmpty()) {
            add(MiseFilterGroup("show", stringResource(R.string.mise_flt_show_only), showColor, R.drawable.ic_mise_filter, showOnly))
        }
        add(MiseFilterGroup(MiseFilterLayout.LAST_GROUP, stringResource(R.string.mise_flt_sort), base, R.drawable.ic_mise_sort, sortItems))
    }

    // Only what is on: the chosen state, the source, the switches, an order that is not the default.
    val tokens = buildList {
        stateItems.firstOrNull { it.on && !it.fixed }?.let { add(it.copy(onToggle = { choose(null) })) }
        sourceItems.firstOrNull { it.on && !it.fixed }?.let { add(it) }
        showOnly.filter { it.on }.forEach { add(it) }
        if ((state.sortBy to state.sortOrder) != DEFAULT_SORT) {
            sortItems.firstOrNull { it.on }?.let {
                add(it.copy(onToggle = { onStateChange(state.copy(sortBy = DEFAULT_SORT.first, sortOrder = DEFAULT_SORT.second)) }))
            }
        }
    }
    return MiseAppLook(states, chosen, choose, groups, tokens)
}

/** The search field, the share bar and the filter row, above a list of installed apps. */
@Composable
fun MiseAppFilterHead(
    head: MiseFilterHeadState,
    look: MiseAppLook,
    query: MiseAppQuery,
    onQueryChange: (MiseAppQuery) -> Unit,
    found: Int?,
    total: Int?,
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
            hint = stringResource(R.string.mise_flt_search_apps),
            found = found,
            total = total,
            anythingOn = look.tokens.isNotEmpty() || query.isOn,
            onClearAll = onClearAll,
            trailing = trailing
        )
        MiseFilterShareBar(look.states, look.chosen, onChoose = look.onChoose)
        MiseFilterRow(
            head,
            look.tokens,
            look.groups,
            sister = query.sister,
            onSister = { onQueryChange(query.copy(sister = !query.sister)) }
        )
    }
}
