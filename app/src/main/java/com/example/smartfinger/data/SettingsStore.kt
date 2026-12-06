package com.example.smartfinger.data

import android.content.Context
import androidx.core.content.edit

class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("smartfinger_settings", Context.MODE_PRIVATE)

    var gloveIp: String
        get() = prefs.getString(KEY_IP, DEFAULT_IP) ?: DEFAULT_IP
        set(value) = prefs.edit { putString(KEY_IP, value) }

    var voiceEnabled: Boolean
        get() = prefs.getBoolean(KEY_VOICE, true)
        set(value) = prefs.edit { putBoolean(KEY_VOICE, value) }

    companion object {
        /** IP por defecto del ESP32 en modo punto de acceso (WiFi.softAP). */
        const val DEFAULT_IP = "192.168.4.1"
        private const val KEY_IP = "glove_ip"
        private const val KEY_VOICE = "voice_enabled"
    }
}
