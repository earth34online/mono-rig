package com.monorig.app.data.local

import android.content.Context
import com.monorig.app.domain.model.AppPreferences
import com.monorig.app.domain.model.ShopFilterConfig
import com.monorig.app.domain.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

class PreferencesStore(context: Context) {

    private val prefs = context.getSharedPreferences("monorig_prefs", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val _preferences = MutableStateFlow(load())
    val preferences: StateFlow<AppPreferences> = _preferences.asStateFlow()

    fun getActiveBuildId(): Long = prefs.getLong(KEY_ACTIVE_BUILD_ID, -1L)

    fun setActiveBuildId(id: Long) {
        prefs.edit().putLong(KEY_ACTIVE_BUILD_ID, id).apply()
    }

    fun updatePreferences(transform: (AppPreferences) -> AppPreferences) {
        val updated = transform(_preferences.value)
        _preferences.value = updated
        prefs.edit()
            .putString(KEY_THEME_MODE, updated.themeMode.name)
            .putBoolean(KEY_STRICT_MONO, updated.strictMonochrome)
            .putString(KEY_FILTER_CONFIG, json.encodeToString(ShopFilterConfig.serializer(), updated.shopFilter))
            .apply()
    }

    private fun load(): AppPreferences {
        val theme = runCatching {
            ThemeMode.valueOf(prefs.getString(KEY_THEME_MODE, ThemeMode.LIGHT.name) ?: ThemeMode.LIGHT.name)
        }.getOrDefault(ThemeMode.LIGHT)
        val strictMono = prefs.getBoolean(KEY_STRICT_MONO, false)
        val filterRaw = prefs.getString(KEY_FILTER_CONFIG, null)
        val filter = if (filterRaw != null) {
            runCatching { json.decodeFromString(ShopFilterConfig.serializer(), filterRaw) }
                .getOrDefault(ShopFilterConfig())
        } else {
            ShopFilterConfig()
        }
        return AppPreferences(theme, strictMono, filter)
    }

    companion object {
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_STRICT_MONO = "strict_monochrome"
        private const val KEY_FILTER_CONFIG = "shop_filter_config"
        private const val KEY_ACTIVE_BUILD_ID = "active_build_id"
    }
}
