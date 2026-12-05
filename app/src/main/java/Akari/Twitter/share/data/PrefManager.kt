package Akari.Twitter.share.data

import android.content.Context
import android.content.SharedPreferences
import Akari.Twitter.share.util.DigitConverter
import Akari.Twitter.share.util.SuHelper
import java.io.File
import kotlin.concurrent.thread

object PrefManager {

    const val PREFS_NAME = "settings"
    const val KEY_CUSTOM_S = "custom_s"
    const val KEY_CUSTOM_A = "custom_a"
    const val KEY_CUSTOM_A_ENABLED = "custom_a_enabled"
    const val KEY_IS_ENABLED = "is_enabled"
    const val KEY_CLEAN_TRACKING = "clean_tracking"
    const val KEY_LANGUAGE = "language"

    /**
     * Retrieve shared preferences.
     * Attempts Context.MODE_WORLD_READABLE first so LSPosed's xposedsharedprefs hook
     * can redirect and expose the preference file across app boundaries.
     */
    @Suppress("DEPRECATION")
    fun getPrefs(context: Context): SharedPreferences {
        return try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_WORLD_READABLE)
        } catch (_: Throwable) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }
    }

    fun getCustomS(context: Context): String {
        val s = getPrefs(context).getString(KEY_CUSTOM_S, DigitConverter.DEFAULT_S)
        return if (DigitConverter.isValidParam(s)) s!! else DigitConverter.DEFAULT_S
    }

    fun setCustomS(context: Context, value: String) {
        val sanitized = DigitConverter.sanitizeParam(value)
        val finalVal = if (sanitized.isNotEmpty()) sanitized else DigitConverter.DEFAULT_S

        writeString(context, KEY_CUSTOM_S, finalVal)
        makeWorldReadable(context)
        asyncRootSync(context)
    }

    fun getCustomA(context: Context): String {
        val a = getPrefs(context).getString(KEY_CUSTOM_A, DigitConverter.DEFAULT_A) ?: DigitConverter.DEFAULT_A
        return DigitConverter.sanitizeParam(a)
    }

    fun setCustomA(context: Context, value: String) {
        val sanitized = DigitConverter.sanitizeParam(value)

        writeString(context, KEY_CUSTOM_A, sanitized)
        makeWorldReadable(context)
        asyncRootSync(context)
    }

    fun isCustomAEnabled(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_CUSTOM_A_ENABLED, false)
    }

    fun setCustomAEnabled(context: Context, enabled: Boolean) {
        writeBoolean(context, KEY_CUSTOM_A_ENABLED, enabled)
        makeWorldReadable(context)
        asyncRootSync(context)
    }

    fun isEnabled(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_IS_ENABLED, true)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        writeBoolean(context, KEY_IS_ENABLED, enabled)
        makeWorldReadable(context)
        asyncRootSync(context)
    }

    fun isCleanTracking(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_CLEAN_TRACKING, false)
    }

    fun setCleanTracking(context: Context, clean: Boolean) {
        writeBoolean(context, KEY_CLEAN_TRACKING, clean)
        makeWorldReadable(context)
        asyncRootSync(context)
    }

    fun getLanguage(context: Context): String {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE, "system") ?: "system"
    }

    fun setLanguage(context: Context, langCode: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_LANGUAGE, langCode).apply()
    }

    private fun writeString(context: Context, key: String, value: String) {
        try {
            @Suppress("DEPRECATION")
            context.getSharedPreferences(PREFS_NAME, Context.MODE_WORLD_READABLE)
                .edit().putString(key, value).commit()
        } catch (_: Throwable) {}

        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString(key, value).commit()
        } catch (_: Throwable) {}
    }

    private fun writeBoolean(context: Context, key: String, value: Boolean) {
        try {
            @Suppress("DEPRECATION")
            context.getSharedPreferences(PREFS_NAME, Context.MODE_WORLD_READABLE)
                .edit().putBoolean(key, value).commit()
        } catch (_: Throwable) {}

        try {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putBoolean(key, value).commit()
        } catch (_: Throwable) {}
    }

    private fun asyncRootSync(context: Context) {
        thread(isDaemon = true) {
            try {
                SuHelper.syncConfig(
                    context,
                    getCustomS(context),
                    isEnabled(context),
                    isCleanTracking(context),
                    getCustomA(context),
                    isCustomAEnabled(context)
                )
            } catch (_: Throwable) {}
        }
    }

    private fun makeWorldReadable(context: Context) {
        try {
            val dataDir = context.applicationInfo.dataDir
            val prefsDir = File(dataDir, "shared_prefs")
            val prefsFile = File(prefsDir, "$PREFS_NAME.xml")
            if (prefsFile.exists()) {
                prefsFile.setReadable(true, false)
                prefsFile.setWritable(true, false)
            }
            if (prefsDir.exists()) {
                prefsDir.setReadable(true, false)
                prefsDir.setExecutable(true, false)
            }
            File(dataDir).setReadable(true, false)
            File(dataDir).setExecutable(true, false)
        } catch (_: Throwable) {
            // Ignore security exceptions on locked environments
        }
    }
}