package app.endiq.turtlelauncher.ui.fragment.settings
import app.endiq.turtlelauncher.utils.anim.TurtleTransitions

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.view.inputmethod.EditorInfo
import android.graphics.BitmapFactory
import android.graphics.drawable.GradientDrawable
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.endiq.anim.AnimPlayer
import com.endiq.anim.animations.Animations
import app.endiq.turtlelauncher.R
import app.endiq.turtlelauncher.context.LauncherThemeManager
import app.endiq.turtlelauncher.databinding.FragmentSettingsBinding
import app.endiq.turtlelauncher.feature.rewards.RedeemApi
import app.endiq.turtlelauncher.ui.dialog.MembershipCapeDialog
import app.endiq.turtlelauncher.ui.dialog.TipDialog
import app.endiq.turtlelauncher.setting.AllSettings
import app.endiq.turtlelauncher.setting.Settings
import app.endiq.turtlelauncher.ui.fragment.AboutFragment
import app.endiq.turtlelauncher.ui.fragment.AccountFragment
import app.endiq.turtlelauncher.ui.fragment.EmotesFragment
import app.endiq.turtlelauncher.ui.fragment.FragmentWithAnim
import app.endiq.turtlelauncher.utils.ZHTools
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future

class SettingsFragment : FragmentWithAnim(R.layout.fragment_settings) {
    companion object {
        const val TAG: String = "SettingsFragment"
    }

    private lateinit var binding: FragmentSettingsBinding
    private val mainHandler = Handler(Looper.getMainLooper())
    private var redeemExecutor: ExecutorService? = null
    private var redeemTask: Future<*>? = null

    /** Each hub card's row view, the section container it lives in, and the string resource
     *  its title is drawn from - used by the search filter below. Section headers aren't in
     *  this list; they're derived from their container's visibility instead. */
    private val searchableCards by lazy {
        listOf(
            Triple(binding.launcherSettingsRow, binding.generalSectionContainer, R.string.settings_row_launcher_title),
            Triple(binding.accountSettingsRow, binding.generalSectionContainer, R.string.settings_row_account_title),
            Triple(binding.shizukuSettingsRow, binding.generalSectionContainer, R.string.settings_row_shizuku_title),
            Triple(binding.discordSettingsRow, binding.generalSectionContainer, R.string.discord_settings_title),
            Triple(binding.videoSettingsRow, binding.performanceSectionContainer, R.string.settings_row_video_title),
            Triple(binding.gameSettingsRow, binding.performanceSectionContainer, R.string.settings_row_game_title),
            Triple(binding.javaSettingsRow, binding.performanceSectionContainer, R.string.settings_row_java_title),
            Triple(binding.hudSettingsRow, binding.performanceSectionContainer, R.string.settings_row_hud_title),
            Triple(binding.controlsSettingsRow, binding.performanceSectionContainer, R.string.settings_row_controls_title),
            Triple(binding.mouseKeyboardSettingsRow, binding.performanceSectionContainer, R.string.settings_row_mouse_keyboard_title),
            Triple(binding.optimizationSettingsRow, binding.performanceSectionContainer, R.string.settings_row_optimization_title),
            Triple(binding.phoneSettingsRow, binding.performanceSectionContainer, R.string.settings_row_phone_title),
            Triple(binding.accessibilitySettingsRow, binding.performanceSectionContainer, R.string.settings_row_accessibility_title),
            Triple(binding.recordingSettingsRow, binding.performanceSectionContainer, R.string.settings_row_recording_title),
            Triple(binding.emotesSettingsRow, binding.otherSectionContainer, R.string.settings_row_emotes_title),
            Triple(binding.experimentalSettingsRow, binding.otherSectionContainer, R.string.settings_row_advanced_title),
            Triple(binding.aboutSettingsRow, binding.otherSectionContainer, R.string.settings_row_about_title),
        )
    }

    private val sectionHeaders by lazy {
        listOf(
            binding.generalSectionContainer to binding.generalSectionHeader,
            binding.performanceSectionContainer to binding.performanceSectionHeader,
            binding.otherSectionContainer to binding.otherSectionHeader,
        )
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentSettingsBinding.inflate(layoutInflater)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.backButton.setOnClickListener { ZHTools.onBackPressed(requireActivity()) }
        redeemExecutor = Executors.newSingleThreadExecutor()
        setupRedeemSection()

        binding.launcherSettingsRow.setOnClickListener {
            ZHTools.swapFragmentWithAnim(this, LauncherSettingsFragment::class.java, LauncherSettingsFragment.TAG, null)
        }
        binding.accountSettingsRow.setOnClickListener {
            ZHTools.swapFragmentWithAnim(this, AccountFragment::class.java, AccountFragment.TAG, null)
        }
        binding.shizukuSettingsRow.setOnClickListener {
            ZHTools.swapFragmentWithAnim(this, ShizukuSettingsFragment::class.java, ShizukuSettingsFragment.TAG, null)
        }
        binding.discordSettingsRow.setOnClickListener {
            ZHTools.swapFragmentWithAnim(this, app.endiq.turtlelauncher.ui.fragment.settings.DiscordSettingsFragment::class.java, app.endiq.turtlelauncher.ui.fragment.settings.DiscordSettingsFragment.TAG, null)
        }
        binding.videoSettingsRow.setOnClickListener {
            ZHTools.swapFragmentWithAnim(this, VideoSettingsFragment::class.java, VideoSettingsFragment.TAG, null)
        }
        binding.gameSettingsRow.setOnClickListener {
            ZHTools.swapFragmentWithAnim(this, GameSettingsFragment::class.java, GameSettingsFragment.TAG, null)
        }
        binding.javaSettingsRow.setOnClickListener {
            ZHTools.swapFragmentWithAnim(this, JavaSettingsFragment::class.java, JavaSettingsFragment.TAG, null)
        }
        binding.hudSettingsRow.setOnClickListener {
            ZHTools.swapFragmentWithAnim(this, HudSettingsFragment::class.java, HudSettingsFragment.TAG, null)
        }
        binding.controlsSettingsRow.setOnClickListener {
            ZHTools.swapFragmentWithAnim(this, ControlSettingsFragment::class.java, ControlSettingsFragment.TAG, null)
        }
        binding.mouseKeyboardSettingsRow.setOnClickListener {
            ZHTools.swapFragmentWithAnim(this, MouseKeyboardSettingsFragment::class.java, MouseKeyboardSettingsFragment.TAG, null)
        }
        binding.optimizationSettingsRow.setOnClickListener {
            ZHTools.swapFragmentWithAnim(this, OptimizationSettingsFragment::class.java, OptimizationSettingsFragment.TAG, null)
        }
        binding.phoneSettingsRow.setOnClickListener {
            ZHTools.swapFragmentWithAnim(this, PhoneSettingsFragment::class.java, PhoneSettingsFragment.TAG, null)
        }
        binding.accessibilitySettingsRow.setOnClickListener {
            ZHTools.swapFragmentWithAnim(this, AccessibilitySettingsFragment::class.java, AccessibilitySettingsFragment.TAG, null)
        }
        binding.recordingSettingsRow.setOnClickListener {
            ZHTools.swapFragmentWithAnim(this, RecordingSettingsFragment::class.java, RecordingSettingsFragment.TAG, null)
        }
        binding.emotesSettingsRow.setOnClickListener {
            ZHTools.swapFragmentWithAnim(this, EmotesFragment::class.java, EmotesFragment.TAG, null)
        }
        binding.experimentalSettingsRow.setOnClickListener {
            ZHTools.swapFragmentWithAnim(this, ExperimentalSettingsFragment::class.java, ExperimentalSettingsFragment.TAG, null)
        }
        binding.aboutSettingsRow.setOnClickListener {
            ZHTools.swapFragmentWithAnim(this, AboutFragment::class.java, AboutFragment.TAG, null)
        }

        binding.searchClearButton.setOnClickListener { binding.searchInput.text?.clear() }
        binding.searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                binding.searchClearButton.visibility = if (s.isNullOrEmpty()) View.GONE else View.VISIBLE
                filterCards(s?.toString().orEmpty())
            }
        })
    }

    private fun setupRedeemSection() {
        binding.redeemCodeButton.setOnClickListener { redeemCode() }
        binding.redeemCodeInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_GO) {
                redeemCode()
                true
            } else false
        }
        loadRewardCollection()
    }

    private fun redeemCode() {
        val code = binding.redeemCodeInput.text?.toString()?.trim().orEmpty()
        if (code.isEmpty()) {
            showRedeemStatus(getString(R.string.redeem_code_hint), success = false)
            return
        }
        val executor = redeemExecutor ?: return
        val appContext = requireContext().applicationContext
        binding.redeemCodeButton.isEnabled = false
        showRedeemStatus(getString(R.string.redeem_working), success = true)
        redeemTask = executor.submit {
            val result = runCatching { RedeemApi.redeem(appContext, code) }
            mainHandler.post {
                if (!isAdded || view == null) return@post
                binding.redeemCodeButton.isEnabled = true
                result.fold(
                    onSuccess = { redeemed ->
                        binding.redeemCodeInput.text?.clear()
                        val reward = redeemed.reward
                        val status = if (reward.type.equals("theme", ignoreCase = true) && !reward.cosmeticId.isNullOrBlank()) {
                            getString(R.string.redeem_theme_unlocked, reward.name)
                        } else {
                            redeemed.message + "  ·  " + reward.rarity
                        }
                        showRedeemStatus(status, success = true)
                        loadRewardCollection()
                    },
                    onFailure = { error ->
                        showRedeemStatus(error.localizedMessage ?: "Could not redeem this code.", success = false)
                    },
                )
            }
        }
    }

    private fun loadRewardCollection() {
        val executor = redeemExecutor ?: return
        val appContext = requireContext().applicationContext
        redeemTask = executor.submit {
            val result = runCatching { RedeemApi.collection(appContext) }
            mainHandler.post {
                if (!isAdded || view == null) return@post
                result.fold(
                    onSuccess = { rewards ->
                        renderRewardCollection(rewards)
                        if (rewards.isEmpty()) {
                            binding.redeemCollectionTitle.visibility = View.GONE
                            binding.redeemCollectionGrid.removeAllViews()
                        }
                    },
                    onFailure = { error ->
                        binding.redeemCollectionTitle.visibility = View.GONE
                        binding.redeemCollectionGrid.removeAllViews()
                        showRedeemStatus(error.localizedMessage ?: "Could not load your reward collection.", success = false)
                    },
                )
            }
        }
    }

    private fun renderRewardCollection(rewards: List<RedeemApi.Reward>) {
        val grid = binding.redeemCollectionGrid
        grid.removeAllViews()
        binding.redeemCollectionTitle.visibility = if (rewards.isEmpty()) View.GONE else View.VISIBLE
        if (rewards.isEmpty()) return
        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density + .5f).toInt()
        val dateFormat = DateTimeFormatter.ofPattern("d MMM yyyy").withZone(ZoneId.systemDefault())
        val palette = LauncherThemeManager.current(requireContext())
        rewards.forEachIndexed { index, reward ->
            val tile = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                gravity = android.view.Gravity.CENTER
                setPadding(dp(5), dp(8), dp(5), dp(8))
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(palette.surface)
                    setStroke(dp(1), palette.border)
                }
                contentDescription = "${reward.name}, ${reward.rarity}"
            }
            val icon = ImageView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(dp(52), dp(52))
                scaleType = ImageView.ScaleType.FIT_CENTER
                contentDescription = reward.name
                runCatching {
                    app.endiq.turtlelauncher.feature.unpack.BundledCosmeticAssets.open(requireContext(), "badges/${reward.artId}.png").use { BitmapFactory.decodeStream(it) }
                }.getOrNull()?.let(::setImageBitmap)
            }
            tile.addView(icon)
            tile.addView(TextView(requireContext()).apply {
                text = reward.name
                textSize = 11f
                maxLines = 2
                gravity = android.view.Gravity.CENTER
                setTextColor(palette.textPrimary)
                setPadding(0, dp(4), 0, 0)
            })
            tile.addView(TextView(requireContext()).apply {
                text = reward.rarity
                textSize = 9f
                gravity = android.view.Gravity.CENTER
                setTextColor(palette.highlight)
            })
            val cosmeticId = reward.cosmeticId?.takeIf { it.isNotBlank() }
            if (reward.type == "cape" && cosmeticId != null) {
                tile.isClickable = true
                tile.isFocusable = true
                tile.contentDescription = "${reward.name}, redeemed cape. Tap to view and apply."
                tile.setOnClickListener {
                    MembershipCapeDialog(
                        requireActivity() as androidx.appcompat.app.AppCompatActivity,
                        setOf(cosmeticId),
                    ).show()
                }
                tile.addView(TextView(requireContext()).apply {
                    text = "Tap to apply"
                    textSize = 8f
                    gravity = android.view.Gravity.CENTER
                    setTextColor(palette.accent)
                })
            } else if (reward.type.equals("theme", ignoreCase = true) && cosmeticId != null) {
                // Unlike capes, a redeemed theme had no way to be selected or used from this
                // collection grid at all: the tile rendered as a plain static badge, and the
                // only path to it was the separate Launcher Settings theme picker. Wire the
                // same "tap to apply" behavior here, setting the theme directly and offering
                // the same reboot prompt the picker shows (theme changes are applied on relaunch).
                tile.isClickable = true
                tile.isFocusable = true
                tile.contentDescription = "${reward.name}, redeemed theme. Tap to select and use."
                tile.setOnClickListener {
                    Settings.Manager.put(AllSettings.launcherTheme.key, cosmeticId).save()
                    TipDialog.Builder(requireContext())
                        .setTitle(R.string.generic_tip)
                        .setMessage(R.string.setting_reboot_tip)
                        .setConfirmClickListener { ZHTools.killProcess() }
                        .showDialog()
                }
                tile.addView(TextView(requireContext()).apply {
                    text = "Tap to apply"
                    textSize = 8f
                    gravity = android.view.Gravity.CENTER
                    setTextColor(palette.accent)
                })
            }
            val acquired = runCatching { dateFormat.format(Instant.parse(reward.acquiredAt)) }.getOrDefault("")
            if (acquired.isNotBlank()) tile.addView(TextView(requireContext()).apply {
                text = acquired
                textSize = 8f
                gravity = android.view.Gravity.CENTER
                setTextColor(palette.textSecondary)
            })
            val params = GridLayout.LayoutParams(
                GridLayout.spec(index / 3),
                GridLayout.spec(index % 3, 1f),
            ).apply {
                width = 0
                height = GridLayout.LayoutParams.WRAP_CONTENT
                setMargins(dp(3), dp(3), dp(3), dp(3))
            }
            grid.addView(tile, params)
        }
    }

    private fun showRedeemStatus(message: String, success: Boolean) {
        binding.redeemStatus.text = message
        val palette = LauncherThemeManager.current(requireContext())
        binding.redeemStatus.setTextColor(if (success) palette.accent else palette.highlight)
        binding.redeemStatus.visibility = View.VISIBLE
    }

    private fun filterCards(query: String) {
        val needle = query.trim().lowercase()
        var anyVisible = false

        searchableCards.forEach { (row, _, titleRes) ->
            val matches = needle.isEmpty() || getString(titleRes).lowercase().contains(needle)
            row.visibility = if (matches) View.VISIBLE else View.GONE
            if (matches) anyVisible = true
        }

        sectionHeaders.forEach { (container, header) ->
            val sectionHasVisibleCard = searchableCards.any { (row, cardContainer, _) ->
                cardContainer === container && row.visibility == View.VISIBLE
            }
            container.visibility = if (sectionHasVisibleCard) View.VISIBLE else View.GONE
            header.visibility = container.visibility
        }

        binding.settingsEmptyResult.visibility = if (!anyVisible && needle.isNotEmpty()) View.VISIBLE else View.GONE
        if (!anyVisible && needle.isNotEmpty()) {
            binding.settingsEmptyResult.text = getString(R.string.settings_hub_empty_result, query.trim())
        }
    }

    override fun onResume() {
        super.onResume()
        Settings.refreshSettings()
        if (isAdded && view != null) loadRewardCollection()
    }

    override fun onDestroyView() {
        redeemTask?.cancel(true)
        redeemExecutor?.shutdownNow()
        redeemExecutor = null
        super.onDestroyView()
    }

    override fun slideIn(animPlayer: AnimPlayer) {
        animPlayer.apply(AnimPlayer.Entry(binding.settingsLayout, TurtleTransitions.sheetEnter()))
    }

    override fun slideOut(animPlayer: AnimPlayer) {
        animPlayer.apply(AnimPlayer.Entry(binding.settingsLayout, TurtleTransitions.sheetExit()))
    }
}
