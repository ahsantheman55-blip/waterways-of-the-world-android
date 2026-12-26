package com.ahsan.waterways.data

import android.content.Context
import com.ahsan.waterways.model.ExplorationMode
import com.ahsan.waterways.model.ExplorerSettings

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("waterways_prefs", Context.MODE_PRIVATE)

    fun loadSettings(): ExplorerSettings = ExplorerSettings(
        hapticIntensity = prefs.getFloat(KEY_HAPTIC, 0.80f),
        waterFlowVolume = prefs.getFloat(KEY_WATER_VOL, 0.75f),
        vesselSoundVolume = prefs.getFloat(KEY_VESSEL_VOL, 0.60f),
        approachingRiverBlend = prefs.getFloat(KEY_APPROACH_BLEND, 0.70f),
        narrativeVolume = prefs.getFloat(KEY_NARRATIVE_VOL, 0.85f),
        riverbedTextureIntensity = prefs.getFloat(KEY_RIVERBED_INTENSITY, 0.55f),
        routeDifficulty = prefs.getFloat(KEY_ROUTE_DIFFICULTY, 0.50f),
        driftSpeed = prefs.getFloat(KEY_DRIFT_SPEED, 1.00f)
    )

    fun saveSettings(s: ExplorerSettings) {
        prefs.edit()
            .putFloat(KEY_HAPTIC, s.hapticIntensity)
            .putFloat(KEY_WATER_VOL, s.waterFlowVolume)
            .putFloat(KEY_VESSEL_VOL, s.vesselSoundVolume)
            .putFloat(KEY_APPROACH_BLEND, s.approachingRiverBlend)
            .putFloat(KEY_NARRATIVE_VOL, s.narrativeVolume)
            .putFloat(KEY_RIVERBED_INTENSITY, s.riverbedTextureIntensity)
            .putFloat(KEY_ROUTE_DIFFICULTY, s.routeDifficulty)
            .putFloat(KEY_DRIFT_SPEED, s.driftSpeed)
            .apply()
    }

    fun loadNetworkId(): String = prefs.getString(KEY_NETWORK, WaterwayNetworks.BLACK_SEA_ID) ?: WaterwayNetworks.BLACK_SEA_ID

    fun saveNetworkId(id: String) {
        prefs.edit().putString(KEY_NETWORK, id).apply()
    }

    fun loadMode(): ExplorationMode {
        val raw = prefs.getString(KEY_MODE, ExplorationMode.DAYTIME_EXPLORER.name)
        return runCatching { ExplorationMode.valueOf(raw ?: "") }.getOrDefault(ExplorationMode.DAYTIME_EXPLORER)
    }

    fun saveMode(mode: ExplorationMode) {
        prefs.edit().putString(KEY_MODE, mode.name).apply()
    }

    companion object {
        private const val KEY_HAPTIC = "haptic_intensity"
        private const val KEY_WATER_VOL = "water_flow_volume"
        private const val KEY_VESSEL_VOL = "vessel_sound_volume"
        private const val KEY_APPROACH_BLEND = "approaching_river_blend"
        private const val KEY_NARRATIVE_VOL = "narrative_volume"
        private const val KEY_RIVERBED_INTENSITY = "riverbed_texture_intensity"
        private const val KEY_ROUTE_DIFFICULTY = "route_difficulty"
        private const val KEY_DRIFT_SPEED = "drift_speed"
        private const val KEY_NETWORK = "network_id"
        private const val KEY_MODE = "exploration_mode"
    }
}
