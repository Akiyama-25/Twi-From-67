package Akari.Twitter.share.util

import android.content.Context
import android.util.Base64
import android.util.Log
import Akari.Twitter.share.data.PrefManager
import org.json.JSONObject
import java.io.DataOutputStream

object SuHelper {

    private const val TAG = "TwiFrom67_SU"
    const val TWITTER_PKG = "com.twitter.android"
    const val TWITTER_LITE_PKG = "com.twitter.android.lite"
    const val MODULE_PKG = "Akari.Twitter.share"
    const val ACTION_UPDATE_CONFIG = "Akari.Twitter.share.ACTION_UPDATE_CONFIG"

    /**
     * Executes shell commands as root (su) using UTF-8 encoding.
     */
    fun execRoot(vararg commands: String): Boolean {
        var process: Process? = null
        var os: DataOutputStream? = null
        return try {
            process = Runtime.getRuntime().exec("su")
            os = DataOutputStream(process.outputStream)
            for (cmd in commands) {
                os.write("$cmd\n".toByteArray(Charsets.UTF_8))
            }
            os.write("exit\n".toByteArray(Charsets.UTF_8))
            os.flush()
            val exitCode = process.waitFor()
            exitCode == 0
        } catch (t: Throwable) {
            Log.e(TAG, "execRoot failed: ${t.message}")
            false
        } finally {
            try {
                os?.close()
            } catch (_: Throwable) {}
            try {
                process?.destroy()
            } catch (_: Throwable) {}
        }
    }

    /**
     * Checks if SU binary is accessible and root is granted.
     */
    fun isRootAvailable(): Boolean {
        return execRoot("id")
    }

    /**
     * Synchronizes configuration files directly into Twitter's data directories
     * with matching permissions, ownership and SELinux contexts (chcon/restorecon)
     * so Twitter's untrusted_app domain can access it without restriction.
     * Uses JSONObject + Base64 encoding so arbitrary Unicode and shell metacharacters
     * are written safely without shell injection or encoding corruption.
     */
    fun syncConfig(
        context: Context,
        customS: String,
        isEnabled: Boolean,
        cleanTracking: Boolean,
        customA: String = "",
        customAEnabled: Boolean = false
    ): Boolean {
        val jsonPayload = JSONObject().apply {
            put(PrefManager.KEY_CUSTOM_S, customS)
            put(PrefManager.KEY_CUSTOM_A, customA)
            put(PrefManager.KEY_CUSTOM_A_ENABLED, customAEnabled)
            put(PrefManager.KEY_IS_ENABLED, isEnabled)
            put(PrefManager.KEY_CLEAN_TRACKING, cleanTracking)
        }.toString()

        val customSB64 = Base64.encodeToString(customS.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val jsonB64 = Base64.encodeToString(jsonPayload.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val moduleDataDir = context.applicationInfo.dataDir

        val cmds = mutableListOf<String>()

        // 1. Relax module permissions and restore SELinux labels
        cmds.add("chmod 777 $moduleDataDir 2>/dev/null || true")
        cmds.add("chmod 777 $moduleDataDir/shared_prefs 2>/dev/null || true")
        cmds.add("chmod 666 $moduleDataDir/shared_prefs/* 2>/dev/null || true")
        cmds.add("restorecon -R $moduleDataDir 2>/dev/null || true")

        // 2. Direct write into Twitter package's files directory (both JSON and plain text value)
        for (baseDir in listOf("/data/data/$TWITTER_PKG", "/data/user/0/$TWITTER_PKG")) {
            cmds.add("mkdir -p $baseDir/files 2>/dev/null || true")
            cmds.add("printf '%s' '$customSB64' | base64 -d > $baseDir/files/custom_s.txt 2>/dev/null || true")
            cmds.add("chmod 666 $baseDir/files/custom_s.txt 2>/dev/null || true")
            cmds.add("chown --reference=$baseDir/files $baseDir/files/custom_s.txt 2>/dev/null || true")
            cmds.add("chcon --reference=$baseDir/files $baseDir/files/custom_s.txt 2>/dev/null || true")
            cmds.add("restorecon $baseDir/files/custom_s.txt 2>/dev/null || true")

            cmds.add("printf '%s' '$jsonB64' | base64 -d > $baseDir/files/twi_from_67.json 2>/dev/null || true")
            cmds.add("chmod 666 $baseDir/files/twi_from_67.json 2>/dev/null || true")
            cmds.add("chown --reference=$baseDir/files $baseDir/files/twi_from_67.json 2>/dev/null || true")
            cmds.add("chcon --reference=$baseDir/files $baseDir/files/twi_from_67.json 2>/dev/null || true")
            cmds.add("restorecon $baseDir/files/twi_from_67.json 2>/dev/null || true")
        }

        // 3. Twitter Lite if present
        for (baseDir in listOf("/data/data/$TWITTER_LITE_PKG", "/data/user/0/$TWITTER_LITE_PKG")) {
            cmds.add("if [ -d $baseDir ]; then " +
                    "mkdir -p $baseDir/files && " +
                    "printf '%s' '$customSB64' | base64 -d > $baseDir/files/custom_s.txt && " +
                    "chmod 666 $baseDir/files/custom_s.txt && " +
                    "printf '%s' '$jsonB64' | base64 -d > $baseDir/files/twi_from_67.json && " +
                    "chmod 666 $baseDir/files/twi_from_67.json && " +
                    "chown --reference=$baseDir/files $baseDir/files/custom_s.txt 2>/dev/null && " +
                    "chown --reference=$baseDir/files $baseDir/files/twi_from_67.json 2>/dev/null && " +
                    "restorecon $baseDir/files/custom_s.txt 2>/dev/null && " +
                    "restorecon $baseDir/files/twi_from_67.json 2>/dev/null; fi")
        }

        return execRoot(*cmds.toTypedArray())
    }

    /**
     * Force-stops X (Twitter) process via SU, updates configuration, and relaunches it.
     */
    fun restartTwitter(context: Context, newCustomS: String? = null): Boolean {
        val customS = newCustomS ?: PrefManager.getCustomS(context)
        val isEnabled = PrefManager.isEnabled(context)
        val cleanTracking = PrefManager.isCleanTracking(context)
        val customA = PrefManager.getCustomA(context)
        val customAEnabled = PrefManager.isCustomAEnabled(context)
        syncConfig(context, customS, isEnabled, cleanTracking, customA, customAEnabled)

        val cmds = listOf(
            // Force-stop Twitter and Twitter Lite
            "am force-stop $TWITTER_PKG",
            "am force-stop $TWITTER_LITE_PKG",
            "sleep 0.3",
            // Relaunch Twitter
            "monkey -p $TWITTER_PKG -c android.intent.category.LAUNCHER 1 2>/dev/null || " +
                    "monkey -p $TWITTER_LITE_PKG -c android.intent.category.LAUNCHER 1 2>/dev/null"
        )

        return execRoot(*cmds.toTypedArray())
    }
}