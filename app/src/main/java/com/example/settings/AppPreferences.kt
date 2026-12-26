package com.example.settings

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.LightingPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class KhAppPreferences(
    val autoCheckUpdates: Boolean = true,
    val showOfflineBanner: Boolean = true,
    val defaultBdiPercent: Double = 15.0,
    val defaultProposalValidityDays: Int = 15,
    val defaultSnapToGrid: Boolean = true,
    val defaultLightingPresetName: String = LightingPreset.STUDIO.name,
) {
    val defaultLightingPreset: LightingPreset
        get() = LightingPreset.entries.firstOrNull { it.name == defaultLightingPresetName }
            ?: LightingPreset.STUDIO
}

object AppPreferences {
    private const val PREFS_NAME = "kh_admin_prefs"
    private const val KEY_AUTO_CHECK_UPDATES = "auto_check_updates"
    private const val KEY_SHOW_OFFLINE_BANNER = "show_offline_banner"
    private const val KEY_DEFAULT_BDI = "default_bdi_percent"
    private const val KEY_DEFAULT_VALIDITY_DAYS = "default_proposal_validity_days"
    private const val KEY_DEFAULT_SNAP = "default_snap_to_grid"
    private const val KEY_DEFAULT_LIGHTING = "default_lighting_preset"

    @Volatile
    private var prefsInstance: SharedPreferences? = null
    private val _state = MutableStateFlow(KhAppPreferences())
    val state: StateFlow<KhAppPreferences> = _state.asStateFlow()

    private fun prefs(context: Context): SharedPreferences {
        return prefsInstance ?: synchronized(this) {
            prefsInstance ?: context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .also {
                    prefsInstance = it
                    _state.value = readFrom(it)
                }
        }
    }

    fun get(context: Context): KhAppPreferences {
        val sp = prefs(context)
        val loaded = readFrom(sp)
        if (_state.value != loaded) _state.value = loaded
        return loaded
    }

    private fun readFrom(sp: SharedPreferences): KhAppPreferences {
        val lighting = sp.getString(KEY_DEFAULT_LIGHTING, LightingPreset.STUDIO.name).orEmpty()
            .takeIf { name -> LightingPreset.entries.any { it.name == name } }
            ?: LightingPreset.STUDIO.name
        return KhAppPreferences(
            autoCheckUpdates = sp.getBoolean(KEY_AUTO_CHECK_UPDATES, true),
            showOfflineBanner = sp.getBoolean(KEY_SHOW_OFFLINE_BANNER, true),
            defaultBdiPercent = storedBdi(sp.all[KEY_DEFAULT_BDI]),
            defaultProposalValidityDays = sp.getInt(KEY_DEFAULT_VALIDITY_DAYS, 15).coerceIn(1, 365),
            defaultSnapToGrid = sp.getBoolean(KEY_DEFAULT_SNAP, true),
            defaultLightingPresetName = lighting,
        )
    }

    private fun update(context: Context, transform: (KhAppPreferences) -> KhAppPreferences) {
        val sp = prefs(context)
        val next = transform(readFrom(sp))
        sp.edit()
            .putBoolean(KEY_AUTO_CHECK_UPDATES, next.autoCheckUpdates)
            .putBoolean(KEY_SHOW_OFFLINE_BANNER, next.showOfflineBanner)
            .putString(KEY_DEFAULT_BDI, next.defaultBdiPercent.toString())
            .putInt(KEY_DEFAULT_VALIDITY_DAYS, next.defaultProposalValidityDays.coerceIn(1, 365))
            .putBoolean(KEY_DEFAULT_SNAP, next.defaultSnapToGrid)
            .putString(KEY_DEFAULT_LIGHTING, next.defaultLightingPresetName)
            .apply()
        _state.value = next
    }

    fun setAutoCheckUpdates(context: Context, enabled: Boolean) {
        update(context) { it.copy(autoCheckUpdates = enabled) }
    }

    fun setShowOfflineBanner(context: Context, enabled: Boolean) {
        update(context) { it.copy(showOfflineBanner = enabled) }
    }

    fun setEngineeringDefaults(
        context: Context,
        bdiPercent: Double,
        validityDays: Int,
    ) {
        require(bdiPercent in 0.0..200.0 && validityDays in 1..365)
        update(context) {
            it.copy(defaultBdiPercent = bdiPercent, defaultProposalValidityDays = validityDays)
        }
    }

    fun setDefaultSnapToGrid(context: Context, enabled: Boolean) {
        update(context) { it.copy(defaultSnapToGrid = enabled) }
    }

    fun setDefaultLightingPreset(context: Context, preset: LightingPreset) {
        update(context) { it.copy(defaultLightingPresetName = preset.name) }
    }

    fun resetDefaults(context: Context) {
        val defaults = KhAppPreferences()
        prefs(context).edit().clear().apply()
        _state.value = defaults
    }
}
