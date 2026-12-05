package Akari.Twitter.share.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.TextWatcher
import android.view.View
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import Akari.Twitter.share.R
import Akari.Twitter.share.data.PrefManager
import Akari.Twitter.share.databinding.ActivityMainBinding
import Akari.Twitter.share.hook.TweetUrlModifier
import Akari.Twitter.share.util.DigitConverter
import Akari.Twitter.share.util.LocaleHelper
import Akari.Twitter.share.util.ModuleStatus
import Akari.Twitter.share.util.SuHelper
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    companion object {
        const val SAMPLE_TWEET_URL = "https://x.com/MIT_CSAIL/status/1363172815315214336?a=_rSRApe91QBkFlDlrOQ&s=19"
        const val GITHUB_REPO_URL = "https://github.com/Akiyama-25/Twi-From-67"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupEdgeToEdgeInsets()
        setupPredictiveBack()
        setupModuleStatus()
        setupParameterControls()
        setupSwitches()
        setupLiveTest()
        setupLanguageControls()
        setupAbout()
    }

    private fun setupEdgeToEdgeInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val statusBarInsets = insets.getInsets(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout())
            val navBarInsets = insets.getInsets(WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.ime())

            binding.appBarLayout.setPadding(0, statusBarInsets.top, 0, 0)
            binding.contentContainer.setPadding(
                binding.contentContainer.paddingStart,
                binding.contentContainer.paddingTop,
                binding.contentContainer.paddingEnd,
                navBarInsets.bottom + 24
            )
            insets
        }
    }

    private fun setupPredictiveBack() {
        onBackPressedDispatcher.addCallback(this) {
            finish()
        }
    }

    private fun setupModuleStatus() {
        val isActive = ModuleStatus.isModuleActive()
        if (isActive) {
            binding.imgStatusIcon.setImageResource(R.drawable.ic_status_check)
            binding.tvStatusText.setText(R.string.status_active)
        } else {
            binding.imgStatusIcon.setImageResource(R.drawable.ic_status_alert)
            binding.tvStatusText.setText(R.string.status_inactive)
        }
    }

    private fun setupParameterControls() {
        // Allow any non-whitespace character without breaking CJK IME composing spans
        val noWhitespaceFilter = InputFilter { source, start, end, _, _, _ ->
            var hasWhitespace = false
            for (i in start until end) {
                if (source[i].isWhitespace()) {
                    hasWhitespace = true
                    break
                }
            }
            if (!hasWhitespace) return@InputFilter null
            val sb = StringBuilder(end - start)
            for (i in start until end) {
                val ch = source[i]
                if (!ch.isWhitespace()) {
                    sb.append(ch)
                }
            }
            sb.toString()
        }

        binding.editCustomS.filters = arrayOf(noWhitespaceFilter)
        binding.editCustomA.filters = arrayOf(noWhitespaceFilter)

        val currentVal = PrefManager.getCustomS(this)
        binding.editCustomS.setText(currentVal)
        highlightMatchingChip(currentVal)

        val currentCustomA = PrefManager.getCustomA(this)
        val isCustomAEnabled = PrefManager.isCustomAEnabled(this)
        binding.editCustomA.setText(currentCustomA)
        binding.switchCustomA.isChecked = isCustomAEnabled
        binding.layoutCustomA.visibility = if (isCustomAEnabled) View.VISIBLE else View.GONE

        binding.editCustomS.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus && binding.editCustomS.text.isNullOrBlank()) {
                binding.editCustomS.setText(DigitConverter.DEFAULT_S)
                binding.editCustomS.setSelection(DigitConverter.DEFAULT_S.length)
            }
        }

        binding.editCustomS.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                highlightMatchingChip(s?.toString() ?: "")
                updateLiveTestPreview()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.editCustomA.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                updateLiveTestPreview()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.switchCustomA.setOnCheckedChangeListener { _, isChecked ->
            binding.layoutCustomA.visibility = if (isChecked) View.VISIBLE else View.GONE
            PrefManager.setCustomAEnabled(this, isChecked)
            broadcastConfigUpdate(
                PrefManager.getCustomS(this),
                binding.switchEnableHook.isChecked,
                binding.switchCleanTracking.isChecked,
                PrefManager.getCustomA(this),
                isChecked
            )
            updateLiveTestPreview()
        }

        // Setup preset chips
        binding.chipIphoneApp.setOnClickListener { selectPreset("46") }
        binding.chipAndroid.setOnClickListener { selectPreset("19") }
        binding.chipWebCopy.setOnClickListener { selectPreset("20") }
        binding.chipWebNew.setOnClickListener { selectPreset("21") }
        binding.chipIphoneSys.setOnClickListener { selectPreset("12") }
        binding.chipWebEmail.setOnClickListener { selectPreset("17") }

        // Save Button Handler
        binding.btnSave.setOnClickListener {
            saveConfiguration()
        }

        // Quick SU Restart X Handler
        binding.btnRestartX.setOnClickListener {
            restartXViaSu()
        }
    }

    private fun restartXViaSu() {
        saveConfiguration()
        binding.btnRestartX.isEnabled = false
        val currentVal = PrefManager.getCustomS(this)
        thread {
            val success = SuHelper.restartTwitter(this, currentVal)
            runOnUiThread {
                binding.btnRestartX.isEnabled = true
                if (success) {
                    Toast.makeText(this, getString(R.string.msg_restart_x_success), Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, getString(R.string.err_root_failed), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun selectPreset(value: String) {
        binding.editCustomS.setText(value)
        binding.editCustomS.setSelection(value.length)
        highlightMatchingChip(value)
        updateLiveTestPreview()
    }

    private fun highlightMatchingChip(value: String) {
        binding.chipIphoneApp.isChecked = (value == "46")
        binding.chipAndroid.isChecked = (value == "19")
        binding.chipWebCopy.isChecked = (value == "20")
        binding.chipWebNew.isChecked = (value == "21")
        binding.chipIphoneSys.isChecked = (value == "12")
        binding.chipWebEmail.isChecked = (value == "17")
    }

    private fun broadcastConfigUpdate(
        customS: String,
        isEnabled: Boolean,
        cleanTracking: Boolean,
        customA: String,
        customAEnabled: Boolean
    ) {
        try {
            for (pkg in listOf(SuHelper.TWITTER_PKG, SuHelper.TWITTER_LITE_PKG)) {
                val intent = Intent(SuHelper.ACTION_UPDATE_CONFIG).apply {
                    setPackage(pkg)
                    putExtra("custom_s", customS)
                    putExtra("custom_a", customA)
                    putExtra("custom_a_enabled", customAEnabled)
                    putExtra("is_enabled", isEnabled)
                    putExtra("clean_tracking", cleanTracking)
                }
                sendBroadcast(intent)
            }
        } catch (_: Throwable) {}
    }

    private fun saveConfiguration() {
        val rawSInput = binding.editCustomS.text?.toString() ?: ""
        val sanitizedS = DigitConverter.sanitizeParam(rawSInput)

        val finalS = if (sanitizedS.isEmpty()) {
            binding.editCustomS.setText(DigitConverter.DEFAULT_S)
            binding.editCustomS.setSelection(DigitConverter.DEFAULT_S.length)
            DigitConverter.DEFAULT_S
        } else {
            if (sanitizedS != rawSInput) {
                binding.editCustomS.setText(sanitizedS)
                binding.editCustomS.setSelection(sanitizedS.length)
            }
            sanitizedS
        }

        val rawAInput = binding.editCustomA.text?.toString() ?: ""
        val finalA = DigitConverter.sanitizeParam(rawAInput)
        if (finalA != rawAInput) {
            binding.editCustomA.setText(finalA)
            binding.editCustomA.setSelection(finalA.length)
        }

        val customAEnabled = binding.switchCustomA.isChecked

        binding.layoutCustomS.error = null
        binding.layoutCustomA.error = null

        PrefManager.setCustomS(this, finalS)
        PrefManager.setCustomA(this, finalA)
        PrefManager.setCustomAEnabled(this, customAEnabled)
        highlightMatchingChip(finalS)

        val isEnabled = PrefManager.isEnabled(this)
        val cleanTracking = PrefManager.isCleanTracking(this)

        // Send runtime Broadcast IPC directly into Twitter process
        broadcastConfigUpdate(finalS, isEnabled, cleanTracking, finalA, customAEnabled)

        // Secret Easter Egg Requirement:
        // When user enters a value containing consecutive "67" and saves, show Toast "67676767".
        if (DigitConverter.shouldTriggerEasterEgg(finalS)) {
            Toast.makeText(this, DigitConverter.EASTER_EGG_TOAST, Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, getString(R.string.msg_saved_success), Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupSwitches() {
        binding.switchEnableHook.isChecked = PrefManager.isEnabled(this)
        binding.switchCleanTracking.isChecked = PrefManager.isCleanTracking(this)

        binding.switchEnableHook.setOnCheckedChangeListener { _, isChecked ->
            PrefManager.setEnabled(this, isChecked)
            broadcastConfigUpdate(
                PrefManager.getCustomS(this),
                isChecked,
                binding.switchCleanTracking.isChecked,
                PrefManager.getCustomA(this),
                binding.switchCustomA.isChecked
            )
            updateLiveTestPreview()
        }

        binding.switchCleanTracking.setOnCheckedChangeListener { _, isChecked ->
            PrefManager.setCleanTracking(this, isChecked)
            broadcastConfigUpdate(
                PrefManager.getCustomS(this),
                binding.switchEnableHook.isChecked,
                isChecked,
                PrefManager.getCustomA(this),
                binding.switchCustomA.isChecked
            )
            updateLiveTestPreview()
        }
    }

    private fun setupLiveTest() {
        binding.editTestUrl.setText(SAMPLE_TWEET_URL)

        binding.btnSampleUrl.setOnClickListener {
            binding.editTestUrl.setText(SAMPLE_TWEET_URL)
            updateLiveTestPreview()
        }

        binding.editTestUrl.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                updateLiveTestPreview()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.btnCopyResult.setOnClickListener {
            val result = binding.tvTestResult.text.toString()
            if (result.isNotEmpty()) {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = ClipData.newPlainText("Rewritten URL", result)
                clipboard.setPrimaryClip(clip)
                Toast.makeText(this, getString(R.string.msg_copied), Toast.LENGTH_SHORT).show()
            }
        }

        updateLiveTestPreview()
    }

    private fun updateLiveTestPreview() {
        val inputUrl = binding.editTestUrl.text?.toString() ?: ""
        val targetS = DigitConverter.sanitizeParam(binding.editCustomS.text).ifEmpty { DigitConverter.DEFAULT_S }
        val cleanTracking = binding.switchCleanTracking.isChecked
        val customAEnabled = binding.switchCustomA.isChecked
        val targetA = DigitConverter.sanitizeParam(binding.editCustomA.text)

        val rewritten = TweetUrlModifier.modify(inputUrl, targetS, cleanTracking, targetA, customAEnabled)
        binding.tvTestResult.text = rewritten
    }

    private fun setupLanguageControls() {
        updateLanguageDisplay()

        binding.btnLanguage.setOnClickListener {
            showLanguageDialog()
        }

        binding.btnChangeLanguage.setOnClickListener {
            showLanguageDialog()
        }
    }

    private fun updateLanguageDisplay() {
        val currentLang = LocaleHelper.getCurrentLanguage(this)
        val displayName = when (currentLang) {
            LocaleHelper.LANG_ZH_HANS -> getString(R.string.lang_zh_hans)
            LocaleHelper.LANG_ZH_HANT -> getString(R.string.lang_zh_hant)
            LocaleHelper.LANG_YUE -> getString(R.string.lang_yue)
            LocaleHelper.LANG_EN -> getString(R.string.lang_en)
            LocaleHelper.LANG_JA -> getString(R.string.lang_ja)
            else -> getString(R.string.lang_system)
        }
        binding.tvCurrentLanguage.text = displayName
    }

    private fun showLanguageDialog() {
        val languageCodes = arrayOf(
            LocaleHelper.LANG_SYSTEM,
            LocaleHelper.LANG_ZH_HANS,
            LocaleHelper.LANG_ZH_HANT,
            LocaleHelper.LANG_YUE,
            LocaleHelper.LANG_EN,
            LocaleHelper.LANG_JA
        )

        val languageLabels = arrayOf(
            getString(R.string.lang_system),
            getString(R.string.lang_zh_hans),
            getString(R.string.lang_zh_hant),
            getString(R.string.lang_yue),
            getString(R.string.lang_en),
            getString(R.string.lang_ja)
        )

        val currentLang = LocaleHelper.getCurrentLanguage(this)
        val selectedIndex = languageCodes.indexOf(currentLang).coerceAtLeast(0)

        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.dialog_select_language))
            .setSingleChoiceItems(languageLabels, selectedIndex) { dialog, which ->
                val chosenCode = languageCodes[which]
                dialog.dismiss()
                if (chosenCode != currentLang) {
                    // Hot update language immediately via AppCompatDelegate
                    LocaleHelper.applyLanguage(this, chosenCode)
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun setupAbout() {
        binding.btnOpenGithub.setOnClickListener {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_REPO_URL))
            startActivity(intent)
        }
    }
}