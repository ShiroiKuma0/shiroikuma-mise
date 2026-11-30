/*
 * 白い熊 店 (shiroikuma-mise) fork: the versions of an app known to have existed.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.data.room.version

import androidx.room.Entity

/**
 * Fork: one version of an app that is known to have existed — offered as an update, shown on
 * the app's page, installed here, or listed by Exodus. Play has no call that lists an app's
 * older versions, so this table is the only source for the version picker that grows with use.
 *
 * @property versionName Blank while only the code is known (a code typed by hand).
 * @property releaseDate Exodus' report date, blank for a version seen any other way.
 * @property seenAt When the version was first recorded here, in epoch milliseconds.
 * @property available What Play answered when this version was last asked for: `true` served,
 *   `false` refused, `null` never asked.
 * @property checkedAt When [available] was set, in epoch milliseconds.
 */
@Entity(tableName = "known_version", primaryKeys = ["packageName", "versionCode"])
data class KnownVersion(
    val packageName: String,
    val versionCode: Long,
    val versionName: String,
    val releaseDate: String,
    val seenAt: Long,
    val available: Boolean? = null,
    val checkedAt: Long? = null
)
