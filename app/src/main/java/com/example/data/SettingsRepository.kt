package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.model.AppSettings

class SettingsRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("vdj_mobile_settings", Context.MODE_PRIVATE)

    fun load(): AppSettings {
        return AppSettings(
            nightMode = prefs.getBoolean(KEY_NIGHT_MODE, false),
            highContrastMode = prefs.getBoolean(KEY_HIGH_CONTRAST, false),
            keepScreenAwake = prefs.getBoolean(KEY_KEEP_AWAKE, true),
            leftHandedLayout = prefs.getBoolean(KEY_LEFT_HANDED, false),
            autoReconnect = prefs.getBoolean(KEY_AUTO_RECONNECT, true),
            lastHostIp = prefs.getString(KEY_HOST_IP, "").orEmpty(),
            lastHostPort = prefs.getInt(KEY_HOST_PORT, 80),
            bearerToken = prefs.getString(KEY_BEARER_TOKEN, "").orEmpty(),
            activeMappingId = prefs.getString(KEY_ACTIVE_MAPPING, "pioneer_ddj_400") ?: "pioneer_ddj_400",
            pitchRangePercent = prefs.getFloat(KEY_PITCH_RANGE, 8f),
            installedExtensions = prefs.getStringSet(KEY_INSTALLED_EXTENSIONS, emptySet())?.toSet() ?: emptySet(),
            hasSeenTutorial = prefs.getBoolean(KEY_HAS_SEEN_TUTORIAL, false),
            legalAcknowledged = prefs.getBoolean(KEY_LEGAL_ACKNOWLEDGED, false),
            legalAcknowledgedAtMillis = prefs.getLong(KEY_LEGAL_ACK_AT, 0L)
        )
    }

    fun save(settings: AppSettings) {
        prefs.edit()
            .putBoolean(KEY_NIGHT_MODE, settings.nightMode)
            .putBoolean(KEY_HIGH_CONTRAST, settings.highContrastMode)
            .putBoolean(KEY_KEEP_AWAKE, settings.keepScreenAwake)
            .putBoolean(KEY_LEFT_HANDED, settings.leftHandedLayout)
            .putBoolean(KEY_AUTO_RECONNECT, settings.autoReconnect)
            .putString(KEY_HOST_IP, settings.lastHostIp)
            .putInt(KEY_HOST_PORT, settings.lastHostPort)
            .putString(KEY_BEARER_TOKEN, settings.bearerToken)
            .putString(KEY_ACTIVE_MAPPING, settings.activeMappingId)
            .putFloat(KEY_PITCH_RANGE, settings.pitchRangePercent)
            .putStringSet(KEY_INSTALLED_EXTENSIONS, settings.installedExtensions)
            .putBoolean(KEY_HAS_SEEN_TUTORIAL, settings.hasSeenTutorial)
            .putBoolean(KEY_LEGAL_ACKNOWLEDGED, settings.legalAcknowledged)
            .putLong(KEY_LEGAL_ACK_AT, settings.legalAcknowledgedAtMillis)
            .apply()
    }

    companion object {
        private const val KEY_NIGHT_MODE = "night_mode"
        private const val KEY_HIGH_CONTRAST = "high_contrast_mode"
        private const val KEY_KEEP_AWAKE = "keep_screen_awake"
        private const val KEY_LEFT_HANDED = "left_handed_layout"
        private const val KEY_AUTO_RECONNECT = "auto_reconnect"
        private const val KEY_HOST_IP = "last_host_ip"
        private const val KEY_HOST_PORT = "last_host_port"
        private const val KEY_BEARER_TOKEN = "bearer_token"
        private const val KEY_ACTIVE_MAPPING = "active_mapping_id"
        private const val KEY_PITCH_RANGE = "pitch_range_percent"
        private const val KEY_INSTALLED_EXTENSIONS = "installed_extensions"
        private const val KEY_HAS_SEEN_TUTORIAL = "has_seen_tutorial"
        private const val KEY_LEGAL_ACKNOWLEDGED = "legal_acknowledged"
        private const val KEY_LEGAL_ACK_AT = "legal_ack_at_millis"
    }
}
