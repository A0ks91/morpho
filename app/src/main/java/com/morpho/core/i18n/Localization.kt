package com.morpho.core.i18n

import android.content.Context
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

object MorphoLocalization {
    private val bundles = ConcurrentHashMap<String, MutableMap<String, String>>()
    private var currentLocale = Locale.getDefault()

    fun setLocale(locale: Locale) {
        currentLocale = locale
    }

    fun getLocale(): Locale = currentLocale

    fun loadBundle(locale: Locale, entries: Map<String, String>) {
        val key = locale.toLanguageTag()
        val bundle = bundles.getOrPut(key) { mutableMapOf() }
        bundle.putAll(entries)
    }

    fun loadBundle(localeTag: String, entries: Map<String, String>) {
        val bundle = bundles.getOrPut(localeTag) { mutableMapOf() }
        bundle.putAll(entries)
    }

    fun get(key: String, vararg args: Any?): String {
        val tag = currentLocale.toLanguageTag()
        val template = bundles[tag]?.get(key)
            ?: bundles["en"]?.get(key)
            ?: key
        return if (args.isEmpty()) template
        else template.format(currentLocale, *args)
    }

    fun get(key: String, locale: Locale, vararg args: Any?): String {
        val tag = locale.toLanguageTag()
        val template = bundles[tag]?.get(key) ?: key
        return if (args.isEmpty()) template
        else template.format(locale, *args)
    }

    fun hasKey(key: String): Boolean {
        val tag = currentLocale.toLanguageTag()
        return bundles[tag]?.containsKey(key) == true
    }

    fun clear() { bundles.clear() }

    fun availableLocales(): Set<String> = bundles.keys
}

fun String.localize(vararg args: Any?): String = MorphoLocalization.get(this, *args)
