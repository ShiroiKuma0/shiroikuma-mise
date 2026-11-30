/*
 * SPDX-FileCopyrightText: 2026 Aurora OSS
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.viewmodel.preferences

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aurora.store.data.providers.SpoofProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.Normalizer
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class LanguageViewModel @Inject constructor(
    private val spoofProvider: SpoofProvider,
    @ApplicationContext private val context: Context
) : ViewModel() {

    // Fork: the entry as listed — spoofProvider.locale may carry a region filled in for the
    // request, which no entry of the list would ever equal.
    private val initialPrimary = spoofProvider.languages.first()

    /** Fork: the store region — picked by hand, and what it is while left automatic. */
    data class StoreRegion(val effective: String, val chosen: String, val automatic: String)

    private fun readRegion() = StoreRegion(
        effective = spoofProvider.storeRegion,
        chosen = spoofProvider.chosenRegion,
        automatic = spoofProvider.automaticRegion
    )

    private val _storeRegion = MutableStateFlow(readRegion())
    val storeRegion = _storeRegion.asStateFlow()

    fun setStoreRegion(region: String) {
        spoofProvider.chosenRegion = region
        _storeRegion.value = readRegion()
    }

    private val _languages = MutableStateFlow(spoofProvider.languages)
    val languages = _languages.asStateFlow()

    private val _query = MutableStateFlow("")
    val query = _query.asStateFlow()

    private val _primaryChanged = MutableStateFlow(false)
    val primaryChanged = _primaryChanged.asStateFlow()

    private val searchIndex: Map<Locale, String> by lazy {
        spoofProvider.availableLocales.associateWith { locale ->
            normalize(
                listOf(
                    locale.displayName,
                    locale.getDisplayName(locale),
                    locale.toLanguageTag(),
                    locale.language,
                    locale.country
                ).joinToString(" ")
            )
        }
    }

    val available = combine(_languages, _query) { selected, query ->
        val tokens = normalize(query).split(' ').filter { it.isNotBlank() }
        spoofProvider.availableLocales.filter { locale ->
            locale !in selected && tokens.all { it in searchIndex.getValue(locale) }
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun search(query: String) {
        _query.value = query
    }

    fun add(locale: Locale) = update { it + locale }

    fun remove(locale: Locale) = update { list -> if (list.size > 1) list - locale else list }

    fun move(from: Int, to: Int) = update { list ->
        if (from !in list.indices || to !in list.indices) return@update list
        list.toMutableList().apply { add(to, removeAt(from)) }
    }

    private fun update(transform: (List<Locale>) -> List<Locale>) {
        val updated = transform(_languages.value)
        if (updated == _languages.value) return
        _languages.value = updated
        spoofProvider.setLanguages(updated)
        // The automatic region follows the primary language
        _storeRegion.value = readRegion()
        _primaryChanged.value = updated.first() != initialPrimary
    }

    // Fork: the app's own language is MiseLanguage's alone ("App language" on the 白い熊 店 UI
    // page). Upstream set the system's per-app language to the first entry here; with two
    // writers the app would change language behind the picker's back, so this list now governs
    // only what Google Play is asked in and which extra language files are fetched.
    fun applyAppLanguage() = Unit

    override fun onCleared() {
        applyAppLanguage()
    }

    private fun normalize(text: String): String = Normalizer
        .normalize(text, Normalizer.Form.NFD)
        .replace(DIACRITICS, "")
        .lowercase(Locale.ROOT)
        .replace('ı', 'i')
        .replace(SEPARATORS, " ")
        .replace(WHITESPACE, " ")
        .trim()

    private companion object {
        val DIACRITICS = Regex("\\p{Mn}+")
        val SEPARATORS = Regex("[-_()]")
        val WHITESPACE = Regex("\\s+")
    }
}
