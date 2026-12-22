package com.maditrade.app.data.keys

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.madiDataStore by preferencesDataStore(name = "maditrade_prefs")

data class AppPreferences(
    val colorblindPalette: Boolean = false,
    val demoMode: Boolean = false,
    val disclaimerAccepted: Boolean = false,
    val activeStrategies: Set<String> = setOf("SMC", "MOMENTUM"),
    val multiKeyEnabled: Boolean = false,
    val timezoneId: String = "Asia/Jakarta",
    val minRr: Double = 1.8,
    val maxSignalsPerDay: Int = 5,
    val showVolume: Boolean = true,
    val showStructure: Boolean = true,
    val showOb: Boolean = true,
    val showFvg: Boolean = true,
    val showLiquidity: Boolean = true,
    val showPd: Boolean = false,
    val showOte: Boolean = false,
    val showSessions: Boolean = false,
    val monitorServiceEnabled: Boolean = false,
    val customRssUrls: Set<String> = setOf(
        "https://www.federalreserve.gov/feeds/press_all.xml"
    )
)

class PreferencesStore(private val context: Context) {

    private object Keys {
        val COLORBLIND = booleanPreferencesKey("colorblind_palette")
        val DEMO_MODE = booleanPreferencesKey("demo_mode")
        val DISCLAIMER_ACCEPTED = booleanPreferencesKey("disclaimer_accepted")
        val ACTIVE_STRATEGIES = stringSetPreferencesKey("active_strategies")
        val MULTI_KEY_ENABLED = booleanPreferencesKey("multi_key_enabled")
        val TIMEZONE_ID = stringPreferencesKey("timezone_id")
        val MIN_RR = doublePreferencesKey("min_rr")
        val MAX_SIGNALS_PER_DAY = intPreferencesKey("max_signals_per_day")
        val SHOW_VOLUME = booleanPreferencesKey("show_volume")
        val SHOW_STRUCTURE = booleanPreferencesKey("show_structure")
        val SHOW_OB = booleanPreferencesKey("show_ob")
        val SHOW_FVG = booleanPreferencesKey("show_fvg")
        val SHOW_LIQUIDITY = booleanPreferencesKey("show_liquidity")
        val SHOW_PD = booleanPreferencesKey("show_pd")
        val SHOW_OTE = booleanPreferencesKey("show_ote")
        val SHOW_SESSIONS = booleanPreferencesKey("show_sessions")
        val MONITOR_ENABLED = booleanPreferencesKey("monitor_service_enabled")
        val CUSTOM_RSS = stringSetPreferencesKey("custom_rss_urls")
    }

    val preferences: Flow<AppPreferences> = context.madiDataStore.data.map { p ->
        AppPreferences(
            colorblindPalette = p[Keys.COLORBLIND] ?: false,
            demoMode = p[Keys.DEMO_MODE] ?: false,
            disclaimerAccepted = p[Keys.DISCLAIMER_ACCEPTED] ?: false,
            activeStrategies = p[Keys.ACTIVE_STRATEGIES] ?: setOf("SMC", "MOMENTUM"),
            multiKeyEnabled = p[Keys.MULTI_KEY_ENABLED] ?: false,
            timezoneId = p[Keys.TIMEZONE_ID] ?: "Asia/Jakarta",
            minRr = p[Keys.MIN_RR] ?: 1.8,
            maxSignalsPerDay = p[Keys.MAX_SIGNALS_PER_DAY] ?: 5,
            showVolume = p[Keys.SHOW_VOLUME] ?: true,
            showStructure = p[Keys.SHOW_STRUCTURE] ?: true,
            showOb = p[Keys.SHOW_OB] ?: true,
            showFvg = p[Keys.SHOW_FVG] ?: true,
            showLiquidity = p[Keys.SHOW_LIQUIDITY] ?: true,
            showPd = p[Keys.SHOW_PD] ?: false,
            showOte = p[Keys.SHOW_OTE] ?: false,
            showSessions = p[Keys.SHOW_SESSIONS] ?: false,
            monitorServiceEnabled = p[Keys.MONITOR_ENABLED] ?: false,
            customRssUrls = p[Keys.CUSTOM_RSS] ?: setOf(
                "https://www.federalreserve.gov/feeds/press_all.xml"
            )
        )
    }

    suspend fun setDisclaimerAccepted(accepted: Boolean) {
        context.madiDataStore.edit { it[Keys.DISCLAIMER_ACCEPTED] = accepted }
    }

    suspend fun setColorblindPalette(enabled: Boolean) {
        context.madiDataStore.edit { it[Keys.COLORBLIND] = enabled }
    }

    suspend fun setDemoMode(enabled: Boolean) {
        context.madiDataStore.edit { it[Keys.DEMO_MODE] = enabled }
    }

    suspend fun toggleStrategy(id: String) {
        context.madiDataStore.edit { prefs ->
            val current = prefs[Keys.ACTIVE_STRATEGIES] ?: setOf("SMC", "MOMENTUM")
            prefs[Keys.ACTIVE_STRATEGIES] = if (id in current) {
                if (current.size > 1) current - id else current
            } else {
                current + id
            }
        }
    }

    suspend fun setMultiKeyEnabled(enabled: Boolean) {
        context.madiDataStore.edit { it[Keys.MULTI_KEY_ENABLED] = enabled }
    }

    suspend fun setTimezone(tz: String) {
        context.madiDataStore.edit { it[Keys.TIMEZONE_ID] = tz }
    }

    suspend fun setMinRr(rr: Double) {
        context.madiDataStore.edit { it[Keys.MIN_RR] = rr.coerceIn(1.0, 5.0) }
    }

    suspend fun setMaxSignalsPerDay(max: Int) {
        context.madiDataStore.edit { it[Keys.MAX_SIGNALS_PER_DAY] = max.coerceIn(1, 20) }
    }

    suspend fun setOverlay(key: String, enabled: Boolean) {
        context.madiDataStore.edit {
            when (key) {
                "volume" -> it[Keys.SHOW_VOLUME] = enabled
                "structure" -> it[Keys.SHOW_STRUCTURE] = enabled
                "ob" -> it[Keys.SHOW_OB] = enabled
                "fvg" -> it[Keys.SHOW_FVG] = enabled
                "liquidity" -> it[Keys.SHOW_LIQUIDITY] = enabled
                "pd" -> it[Keys.SHOW_PD] = enabled
                "ote" -> it[Keys.SHOW_OTE] = enabled
                "sessions" -> it[Keys.SHOW_SESSIONS] = enabled
            }
        }
    }

    suspend fun setMonitorServiceEnabled(enabled: Boolean) {
        context.madiDataStore.edit { it[Keys.MONITOR_ENABLED] = enabled }
    }

    suspend fun addRssUrl(url: String) {
        val clean = url.trim()
        if (!clean.startsWith("https://")) return
        context.madiDataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_RSS] ?: setOf("https://www.federalreserve.gov/feeds/press_all.xml")
            prefs[Keys.CUSTOM_RSS] = current + clean
        }
    }

    suspend fun removeRssUrl(url: String) {
        context.madiDataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_RSS] ?: emptySet()
            prefs[Keys.CUSTOM_RSS] = current - url
        }
    }
}
