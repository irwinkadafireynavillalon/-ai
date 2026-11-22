package com.example.data

import android.content.Context
import android.content.SharedPreferences

class SecurityPreferences(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("hyper_ao_prefs", Context.MODE_PRIVATE)

    var isDarkMode: Boolean
        get() = prefs.getBoolean("is_dark_mode", true)
        set(value) = prefs.edit().putBoolean("is_dark_mode", value).apply()

    var isBiometricLockEnabled: Boolean
        get() = prefs.getBoolean("biometric_lock_enabled", false)
        set(value) = prefs.edit().putBoolean("biometric_lock_enabled", value).apply()

    var masterSecretCode: String
        get() = prefs.getString("master_secret_code", "*#007#*") ?: "*#007#*"
        set(value) = prefs.edit().putString("master_secret_code", value).apply()

    var customGeminiApiKey: String
        get() = prefs.getString("custom_gemini_api_key", "") ?: ""
        set(value) = prefs.edit().putString("custom_gemini_api_key", value).apply()

    var isHighThinkingEnabled: Boolean
        get() = prefs.getBoolean("high_thinking_enabled", false)
        set(value) = prefs.edit().putBoolean("high_thinking_enabled", value).apply()

    var isFloatingButtonEnabled: Boolean
        get() = prefs.getBoolean("floating_button_enabled", false)
        set(value) = prefs.edit().putBoolean("floating_button_enabled", value).apply()

    var isPermissionsGrantedViewed: Boolean
        get() = prefs.getBoolean("permissions_viewed", false)
        set(value) = prefs.edit().putBoolean("permissions_viewed", value).apply()
}
