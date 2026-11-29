/*
 * 白い熊 店 (shiroikuma-mise) fork: the app's own language.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.aurora.store.mise

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.icu.util.ULocale
import android.os.Build
import android.os.LocaleList
import androidx.core.content.edit
import com.aurora.store.R
import java.util.Locale
import org.xmlpull.v1.XmlPullParser

/**
 * The language of this app alone, chosen on the UI page.
 *
 * The chosen BCP-47 tag is kept in the UI page's own preferences file (empty = the system's
 * language), so it travels in the export. It is applied by wrapping the base context of the
 * application and of every activity ([wrap]) — the phone this fork is built for has no per-app
 * language of its own, and where the system has one (Android 13) EMUI does not keep it across a
 * sideloaded update. From Android 13 the system is told as well, so its own per-app language
 * screen shows the same choice.
 *
 * `Locale.getDefault()` is deliberately left alone: the sign-in and the Play requests take their
 * language from it, and those follow the system or the spoof settings, not the look of this app.
 */
object MiseLanguage {

    private const val KEY = "app_language"

    /**
     * What the picker offers: the short list in `res/xml/locales_config.xml`, which the system's
     * own per-app language screen reads too, so the two cannot drift apart. The file's first two
     * entries, Japanese and English, are the pinned pair; the rest are sorted by name.
     */
    private fun offered(context: Context): List<String> {
        val tags = mutableListOf<String>()
        val parser = context.resources.getXml(R.xml.locales_config)
        try {
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.START_TAG && parser.name == "locale") {
                    parser.getAttributeValue(ANDROID_NS, "name")?.let(tags::add)
                }
            }
        } finally {
            parser.close()
        }
        return tags
    }

    private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"

    /**
     * A row of the picker: the [tag] that is stored and applied, the language in its own words,
     * the country beneath it, the tag as shown (with the country filled in) and the flag.
     */
    class Entry(
        val tag: String,
        val name: String,
        val country: String,
        val shownTag: String,
        val flag: Int
    )

    fun tag(context: Context): String =
        context.getSharedPreferences(MiseUiConfig.PREFS, Context.MODE_PRIVATE)
            .getString(KEY, "").orEmpty()

    /** Japanese, then English: the two pills above the box, which never scroll. */
    fun pinned(context: Context): List<Entry> = offered(context).take(2).map(::entry)

    /**
     * The rows of the box after "System default", by their own name. A language chosen earlier
     * and no longer listed stays in force and is shown here as a row of its own.
     */
    fun boxed(context: Context): List<Entry> {
        val tags = offered(context)
        val current = tag(context)
        val rest = tags.drop(2).toMutableList()
        if (current.isNotEmpty() && current !in tags) rest += current
        return rest.map(::entry).sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    /** The name of the language in force, in its own words; null for the system's language. */
    fun currentName(context: Context): String? = tag(context).takeIf { it.isNotEmpty() }?.let { entry(it).name }

    private fun entry(tag: String): Entry {
        val locale = Locale.forLanguageTag(tag)
        val name = locale.getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }
        val country = countryOf(locale)
        return Entry(
            tag = tag,
            name = name,
            country = if (country.isEmpty()) "" else Locale("", country).getDisplayCountry(locale),
            shownTag = when {
                locale.country.isNotEmpty() || country.isEmpty() -> tag
                else -> "${locale.language}-$country"
            },
            flag = FLAGS[country] ?: R.drawable.sk_flag_globe
        )
    }

    /**
     * The country whose flag a language carries: its own when the tag names one, else the
     * language's main country. Only what is shown follows it — the tag that is stored and
     * applied stays as declared. Empty for a language with no sensible country (Esperanto),
     * which gets the globe.
     */
    private fun countryOf(locale: Locale): String {
        if (locale.country.isNotEmpty()) return locale.country
        COUNTRY[locale.language]?.let { return it }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return ""
        val likely = ULocale.addLikelySubtags(ULocale.forLocale(locale)).country
        return likely.takeIf { it.length == 2 && it.all(Char::isLetter) }.orEmpty()
    }

    /**
     * The main country of each listed language, as ICU's likely subtags give it — written out so
     * that it also holds on Android 6. Portuguese is the one exception: 白い熊 decided it is
     * Portugal's, against the table, which says Brazil.
     */
    private val COUNTRY = mapOf(
        "ja" to "JP", "en" to "US", "ar" to "EG", "az" to "AZ", "ca" to "ES", "cs" to "CZ",
        "de" to "DE", "el" to "GR", "es" to "ES", "et" to "EE", "eu" to "ES", "fi" to "FI",
        "fil" to "PH", "fr" to "FR", "gl" to "ES", "hu" to "HU", "id" to "ID", "in" to "ID",
        "it" to "IT", "ko" to "KR", "lo" to "LA", "lv" to "LV", "ms" to "MY", "nl" to "NL",
        "pl" to "PL", "pt" to "PT", "ro" to "RO", "ru" to "RU", "sc" to "IT", "sk" to "SK",
        "sq" to "AL", "sv" to "SE", "ta" to "IN", "tr" to "TR", "uk" to "UA"
    )

    /** One bundled image per country of the list (`design/sk_flags.py`); the globe otherwise. */
    private val FLAGS = mapOf(
        "JP" to R.drawable.sk_flag_jp, "US" to R.drawable.sk_flag_us,
        "EG" to R.drawable.sk_flag_eg, "AZ" to R.drawable.sk_flag_az,
        "ES" to R.drawable.sk_flag_es, "CZ" to R.drawable.sk_flag_cz,
        "DE" to R.drawable.sk_flag_de, "GR" to R.drawable.sk_flag_gr,
        "EE" to R.drawable.sk_flag_ee, "FI" to R.drawable.sk_flag_fi,
        "PH" to R.drawable.sk_flag_ph, "FR" to R.drawable.sk_flag_fr,
        "HU" to R.drawable.sk_flag_hu, "ID" to R.drawable.sk_flag_id,
        "IT" to R.drawable.sk_flag_it, "KR" to R.drawable.sk_flag_kr,
        "LA" to R.drawable.sk_flag_la, "LV" to R.drawable.sk_flag_lv,
        "MY" to R.drawable.sk_flag_my, "NL" to R.drawable.sk_flag_nl,
        "PL" to R.drawable.sk_flag_pl, "PT" to R.drawable.sk_flag_pt,
        "RO" to R.drawable.sk_flag_ro, "RU" to R.drawable.sk_flag_ru,
        "SK" to R.drawable.sk_flag_sk, "AL" to R.drawable.sk_flag_al,
        "SE" to R.drawable.sk_flag_se, "IN" to R.drawable.sk_flag_in,
        "TR" to R.drawable.sk_flag_tr, "UA" to R.drawable.sk_flag_ua,
        "CN" to R.drawable.sk_flag_cn, "TW" to R.drawable.sk_flag_tw
    )

    /** [base] in the chosen language, or [base] itself when the system's language is wanted. */
    fun wrap(base: Context): Context {
        val tag = tag(base)
        if (tag.isEmpty()) return base
        val configuration = Configuration(base.resources.configuration)
        configuration.setLocale(Locale.forLanguageTag(tag))
        return base.createConfigurationContext(configuration)
    }

    /** Stores [tag] (empty = the system's language) and redraws [activity] in it. */
    fun set(activity: Activity, tag: String) {
        activity.getSharedPreferences(MiseUiConfig.PREFS, Context.MODE_PRIVATE)
            .edit(commit = true) { putString(KEY, tag) }
        tellSystem(activity, tag)
        activity.recreate()
    }

    /** At every start: the stored choice again, for a system that forgot it. */
    fun reassert(context: Context) {
        val tag = tag(context)
        if (tag.isNotEmpty()) tellSystem(context, tag)
    }

    private fun tellSystem(context: Context, tag: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val manager = context.getSystemService(LocaleManager::class.java) ?: return
        val wanted = if (tag.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        if (manager.applicationLocales != wanted) manager.applicationLocales = wanted
    }
}
