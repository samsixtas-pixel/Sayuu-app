package tz.sayuu.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.appcompat.app.AppCompatDelegate

/**
 * Stores local workspace preferences and non-sensitive business/card settings.
 * Does NOT simulate server authentication or store plaintext passwords/OTPs.
 */
class SessionManager(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("sayuu_session", Context.MODE_PRIVATE)

    var isSetupCompleted: Boolean
        get() = prefs.getBoolean("setup_completed", false)
        set(value) = prefs.edit().putBoolean("setup_completed", value).apply()

    var userName: String
        get() = prefs.getString("user_name", "") ?: ""
        set(value) = prefs.edit().putString("user_name", value.trim()).apply()

    var userPhone: String
        get() = prefs.getString("user_phone", "") ?: ""
        set(value) = prefs.edit().putString("user_phone", value.trim()).apply()

    var userEmail: String
        get() = prefs.getString("user_email", "") ?: ""
        set(value) = prefs.edit().putString("user_email", value.trim()).apply()

    var businessName: String
        get() = prefs.getString("business_name", "Sayuu Dairy Cooperative") ?: "Sayuu Dairy Cooperative"
        set(value) = prefs.edit().putString("business_name", value.trim()).apply()

    var centreName: String
        get() = prefs.getString("centre_name", "Main Collection Centre") ?: "Main Collection Centre"
        set(value) = prefs.edit().putString("centre_name", value.trim()).apply()

    var businessAddress: String
        get() = prefs.getString("business_address", "") ?: ""
        set(value) = prefs.edit().putString("business_address", value.trim()).apply()

    var businessRegNo: String
        get() = prefs.getString("business_reg", "") ?: ""
        set(value) = prefs.edit().putString("business_reg", value.trim()).apply()

    var cardHeading: String
        get() = prefs.getString("card_heading", businessName) ?: businessName
        set(value) = prefs.edit().putString("card_heading", value.trim()).apply()

    var cardPhone: String
        get() = prefs.getString("card_phone", userPhone) ?: userPhone
        set(value) = prefs.edit().putString("card_phone", value.trim()).apply()

    var defaultPriceTsh: Long
        get() = prefs.getLong("monthly_price_tsh", 1000L)
        set(value) = prefs.edit().putLong("monthly_price_tsh", value).apply()

    var themeMode: Int
        get() = prefs.getInt("theme_mode", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        set(value) = prefs.edit().putInt("theme_mode", value).apply()

    var languageCode: String
        get() = prefs.getString("language_code", "en") ?: "en"
        set(value) = prefs.edit().putString("language_code", value).apply()

    var notificationsEnabled: Boolean
        get() = prefs.getBoolean("notifications_enabled", true)
        set(value) = prefs.edit().putBoolean("notifications_enabled", value).apply()

    var autoLockMinutes: Int
        get() = prefs.getInt("auto_lock_minutes", 5)
        set(value) = prefs.edit().putInt("auto_lock_minutes", value).apply()

    var lastBackupDisplay: String
        get() = prefs.getString("last_backup_display", "") ?: ""
        set(value) = prefs.edit().putString("last_backup_display", value).apply()

    fun clearLocalSetup() {
        prefs.edit().putBoolean("setup_completed", false).apply()
    }
}
