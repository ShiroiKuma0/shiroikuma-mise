/*
 * 白い熊 店 (shiroikuma-mise) fork: the search history.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.mise

import android.content.Context
import com.aurora.store.util.Preferences
import org.json.JSONArray

/**
 * The searches run from the search screen, newest first, at most [MAX] of them, each once
 * (a search run again moves to the top). Kept in the default prefs, so the `settings` backup
 * category carries it.
 */
object MiseSearchHistory {

    private const val KEY = "mise_search_history"
    const val MAX = 50

    fun load(context: Context): List<String> {
        val raw = Preferences.getString(context, KEY, "")
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            List(array.length()) { array.getString(it) }
        }.getOrDefault(emptyList())
    }

    private fun save(context: Context, list: List<String>) {
        if (list.isEmpty()) {
            Preferences.remove(context, KEY)
        } else {
            Preferences.putString(context, KEY, JSONArray(list).toString())
        }
    }

    fun add(context: Context, query: String): List<String> {
        val q = query.trim()
        if (q.isEmpty()) return load(context)
        val list = (listOf(q) + load(context).filterNot { it.equals(q, ignoreCase = true) })
            .take(MAX)
        save(context, list)
        return list
    }

    fun remove(context: Context, query: String): List<String> {
        val list = load(context).filterNot { it == query }
        save(context, list)
        return list
    }

    fun clear(context: Context): List<String> {
        save(context, emptyList())
        return emptyList()
    }
}
