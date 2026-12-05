package com.yn.bilisearchunlock

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle

private const val GET_SETTINGS_METHOD = "get_settings"

internal object SettingsStore {
    private const val PREFS_NAME = "search_settings"
    private const val KEY_SEARCH_ENABLED = "search_enabled"
    private const val KEY_FALLBACK_ENABLED = "fallback_enabled"
    private const val KEY_PRESERVE_SEARCH_PAGE = "preserve_search_page"
    private const val KEY_EXPAND_SEARCH_HISTORY = "expand_search_history"

    fun searchEnabled(context: Context): Boolean {
        return preferences(context).getBoolean(KEY_SEARCH_ENABLED, true)
    }

    fun fallbackEnabled(context: Context): Boolean {
        return preferences(context).getBoolean(KEY_FALLBACK_ENABLED, false)
    }

    fun setSearchEnabled(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_SEARCH_ENABLED, enabled).apply()
    }

    fun setFallbackEnabled(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_FALLBACK_ENABLED, enabled).apply()
    }

    fun preserveSearchPage(context: Context): Boolean =
        preferences(context).getBoolean(KEY_PRESERVE_SEARCH_PAGE, true)

    fun expandSearchHistory(context: Context): Boolean =
        preferences(context).getBoolean(KEY_EXPAND_SEARCH_HISTORY, false)

    fun setPreserveSearchPage(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_PRESERVE_SEARCH_PAGE, enabled).apply()
    }

    fun setExpandSearchHistory(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_EXPAND_SEARCH_HISTORY, enabled).apply()
    }

    fun snapshot(context: Context): Bundle {
        return Bundle().apply {
            putBoolean(KEY_SEARCH_ENABLED, searchEnabled(context))
            putBoolean(KEY_FALLBACK_ENABLED, fallbackEnabled(context))
            putBoolean(KEY_PRESERVE_SEARCH_PAGE, preserveSearchPage(context))
            putBoolean(KEY_EXPAND_SEARCH_HISTORY, expandSearchHistory(context))
        }
    }

    fun readSearchEnabled(bundle: Bundle?, fallback: Boolean): Boolean {
        return bundle?.getBoolean(KEY_SEARCH_ENABLED, fallback) ?: fallback
    }

    fun readFallbackEnabled(bundle: Bundle?, fallback: Boolean): Boolean {
        return bundle?.getBoolean(KEY_FALLBACK_ENABLED, fallback) ?: fallback
    }

    fun readPreserveSearchPage(bundle: Bundle?): Boolean =
        bundle?.getBoolean(KEY_PRESERVE_SEARCH_PAGE, true) ?: true

    fun readExpandSearchHistory(bundle: Bundle?): Boolean =
        bundle?.getBoolean(KEY_EXPAND_SEARCH_HISTORY, false) ?: false

    private fun preferences(context: Context) = context.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )
}

/**
 * Read-only bridge from the module app to target processes.
 *
 * The host and module have different UIDs, so target hooks cannot read the
 * module SharedPreferences directly. Only boolean settings are exposed.
 */
class SearchSettingsProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (method != GET_SETTINGS_METHOD) return null
        val context = context ?: return null
        return SettingsStore.snapshot(context)
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

}

/**
 * Settings are polled lazily by target hooks. A short cache avoids a binder
 * call for every protobuf metadata read while keeping UI changes responsive.
 */
internal object RuntimeSettings {
    private const val AUTHORITY = "${BuildConfig.APPLICATION_ID}.settings"
    private const val CACHE_TTL_MS = 2_000L

    @Volatile
    private var cachedAt = 0L

    @Volatile
    private var cachedSearchEnabled = true

    @Volatile
    private var cachedFallbackEnabled = false

    @Volatile
    private var cachedPreserveSearchPage = true

    @Volatile
    private var cachedExpandSearchHistory = false

    fun searchEnabled(context: Context): Boolean {
        refresh(context)
        return cachedSearchEnabled
    }

    fun fallbackEnabled(context: Context): Boolean {
        refresh(context)
        return cachedFallbackEnabled
    }

    fun preserveSearchPage(context: Context): Boolean {
        refresh(context)
        return cachedPreserveSearchPage
    }

    fun expandSearchHistory(context: Context): Boolean {
        refresh(context)
        return cachedExpandSearchHistory
    }

    private fun refresh(context: Context) {
        val now = System.currentTimeMillis()
        if (now - cachedAt < CACHE_TTL_MS) return

        val bundle = runCatching {
            context.contentResolver.call(
                Uri.parse("content://$AUTHORITY"),
                GET_SETTINGS_METHOD,
                null,
                null,
            )
        }.getOrNull()

        cachedSearchEnabled = SettingsStore.readSearchEnabled(bundle, true)
        cachedFallbackEnabled = SettingsStore.readFallbackEnabled(bundle, false)
        cachedPreserveSearchPage = SettingsStore.readPreserveSearchPage(bundle)
        cachedExpandSearchHistory = SettingsStore.readExpandSearchHistory(bundle)
        cachedAt = now
    }
}
