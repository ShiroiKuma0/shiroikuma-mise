/*
 * 白い熊 店 (shiroikuma-mise) fork: the filter look on the search results.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.compose.ui.mise

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import com.aurora.store.R
import com.aurora.store.compose.composable.MiseFilterGroup
import com.aurora.store.compose.composable.MiseFilterItem
import com.aurora.store.compose.composable.miseFilterColor
import com.aurora.store.data.model.SearchFilter
import com.aurora.store.mise.ColorSlot

/*
 * Search (白い熊, 2026-12-20: “Yes to all.”): the results are Play's, so there is no 族 (they
 * never hold a sister app), no share bar (they fall into no fixed states) and no count (they load
 * page by page). What stays: the row with the tokens and the fold button, and the fold-under with
 * “Rating” and “Downloads” — each one choice, “All” first, in place of upstream's two drop-downs —
 * and “Show only”: Free, No ads, and No GMS while signed in. Upstream's [SearchFilter] holds it all.
 */

/** What the head shows of the search filters: the fold-under's groups and the row's tokens. */
class MiseSearchLook(val groups: List<MiseFilterGroup>, val tokens: List<MiseFilterItem>)

@Composable
fun miseSearchLook(filter: SearchFilter, onFilter: (SearchFilter) -> Unit, isAnonymous: Boolean): MiseSearchLook {
    val base = miseFilterColor(ColorSlot.FILTER_ON)
    val ratingColor = miseFilterColor(ColorSlot.FILTER_RATING)
    val popularityColor = miseFilterColor(ColorSlot.FILTER_POPULARITY)
    val showColor = miseFilterColor(ColorSlot.FILTER_SHOW_ONLY)

    val ratingLabels = stringArrayResource(R.array.filterRatingLabels).map { it.trim() }
    val ratingValues = stringArrayResource(R.array.filterRatingValues).map { it.toFloat() }
    val ratingNote = stringResource(R.string.mise_flt_rating_note)
    val ratingItems = ratingValues.mapIndexed { i, value ->
        val isAll = value <= 0f
        MiseFilterItem(
            if (isAll) "rating_all" else "rating_$value",
            ratingLabels[i],
            if (isAll) base else ratingColor,
            if (isAll) R.drawable.ic_mise_grid else R.drawable.ic_star,
            on = filter.minRating == value,
            fixed = isAll,
            note = if (isAll) stringResource(R.string.mise_flt_rating_all_note) else ratingNote
        ) { onFilter(filter.copy(minRating = if (filter.minRating == value) 0f else value)) }
    }

    val popularityLabels = stringArrayResource(R.array.filterDownloadsLabels).map { it.trim() }
    val popularityValues = stringArrayResource(R.array.filterDownloadsValues).map { it.toLong() }
    val popularityNote = stringResource(R.string.mise_flt_popularity_note)
    val popularityItems = popularityValues.mapIndexed { i, value ->
        val isAll = value <= 0L
        MiseFilterItem(
            if (isAll) "popularity_all" else "popularity_$value",
            popularityLabels[i],
            if (isAll) base else popularityColor,
            if (isAll) R.drawable.ic_mise_grid else R.drawable.ic_arrow_down,
            on = filter.minInstalls == value,
            fixed = isAll,
            note = if (isAll) stringResource(R.string.mise_flt_popularity_all_note) else popularityNote
        ) { onFilter(filter.copy(minInstalls = if (filter.minInstalls == value) 0L else value)) }
    }

    val showItems = listOfNotNull(
        MiseFilterItem(
            "free", stringResource(R.string.details_free), showColor, R.drawable.ic_paid, on = filter.isFree,
            note = stringResource(R.string.mise_flt_free_note)
        ) { onFilter(filter.copy(isFree = !filter.isFree)) },
        MiseFilterItem(
            "no_ads", stringResource(R.string.action_filter_no_ads), showColor, R.drawable.ic_mise_block,
            on = filter.noAds, note = stringResource(R.string.mise_flt_no_ads_note)
        ) { onFilter(filter.copy(noAds = !filter.noAds)) },
        if (isAnonymous) {
            null
        } else {
            MiseFilterItem(
                "no_gms", stringResource(R.string.action_filter_no_gms), showColor, R.drawable.ic_google,
                on = filter.noGMS, note = stringResource(R.string.mise_flt_no_gms_note)
            ) { onFilter(filter.copy(noGMS = !filter.noGMS)) }
        }
    )

    val groups = listOf(
        MiseFilterGroup("rating", stringResource(R.string.mise_flt_rating), ratingColor, R.drawable.ic_star, ratingItems),
        MiseFilterGroup(
            "popularity", stringResource(R.string.mise_flt_popularity), popularityColor, R.drawable.ic_arrow_down,
            popularityItems
        ),
        MiseFilterGroup("show", stringResource(R.string.mise_flt_show_only), showColor, R.drawable.ic_mise_filter, showItems)
    )
    // Only what is on: the rating, the downloads, the switches.
    val tokens = buildList {
        ratingItems.firstOrNull { it.on && !it.fixed }?.let { add(it.copy(onToggle = { onFilter(filter.copy(minRating = 0f)) })) }
        popularityItems.firstOrNull { it.on && !it.fixed }?.let { add(it.copy(onToggle = { onFilter(filter.copy(minInstalls = 0L)) })) }
        showItems.filter { it.on }.forEach { add(it) }
    }
    return MiseSearchLook(groups, tokens)
}
