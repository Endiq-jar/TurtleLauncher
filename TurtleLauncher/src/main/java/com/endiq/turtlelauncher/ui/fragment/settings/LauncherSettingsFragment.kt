package com.endiq.turtlelauncher.ui.fragment.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.endiq.anim.AnimPlayer
import com.endiq.anim.animations.Animations
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.databinding.SettingsFragmentLauncherBinding
import com.endiq.turtlelauncher.event.single.PageOpacityChangeEvent
import com.endiq.turtlelauncher.feature.network.DualChannelNetwork
import com.endiq.turtlelauncher.context.LauncherThemeManager
import com.endiq.turtlelauncher.feature.update.UpdateUtils
import com.endiq.turtlelauncher.setting.AllSettings
import com.endiq.turtlelauncher.ui.fragment.CustomBackgroundFragment
import com.endiq.turtlelauncher.ui.fragment.FragmentWithAnim
import com.endiq.turtlelauncher.ui.fragment.settings.wrapper.BaseSettingsWrapper
import com.endiq.turtlelauncher.ui.fragment.settings.wrapper.ListSettingsWrapper
import com.endiq.turtlelauncher.ui.fragment.settings.wrapper.SeekBarSettingsWrapper
import com.endiq.turtlelauncher.ui.fragment.settings.wrapper.SwitchSettingsWrapper
import com.endiq.turtlelauncher.utils.CleanUpCache.Companion.start
import com.endiq.turtlelauncher.utils.ZHTools
import net.endiq.launcher.LauncherActivity
import org.greenrobot.eventbus.EventBus
import com.endiq.turtlelauncher.utils.anim.TurtleTransitions


class LauncherSettingsFragment() : AbstractSettingsFragment(R.layout.settings_fragment_launcher, SettingCategory.LAUNCHER) {
    companion object {
        const val TAG: String = "LauncherSettingsFragment"
    }

    private lateinit var binding: SettingsFragmentLauncherBinding
    private var parentFragment: FragmentWithAnim? = null

    constructor(parentFragment: FragmentWithAnim?) : this() {
        this.parentFragment = parentFragment
    }

    override fun onStart() {
        super.onStart()
        if (::binding.isInitialized) {
            com.endiq.turtlelauncher.ui.subassembly.account.AccountSwitcherSettingsBinder.refresh(
                requireContext(), binding.accountSwitcherCurrentAccount
            )
            // Rebuild theme choices whenever this settings page becomes visible; rewards can
            // be redeemed in the parent Settings screen while this fragment is retained.
            setupLauncherThemePicker(requireContext())
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = SettingsFragmentLauncherBinding.inflate(layoutInflater)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val context = requireContext()
        com.endiq.turtlelauncher.ui.subassembly.account.AccountSwitcherSettingsBinder.bind(
            context,
            binding.accountSwitcherCurrentAccount,
            binding.accountSwitcherButton,
            binding.accountSwitcherManageButton,
            Runnable {
                ZHTools.swapFragmentWithAnim(
                    this,
                    com.endiq.turtlelauncher.ui.fragment.AccountFragment::class.java,
                    com.endiq.turtlelauncher.ui.fragment.AccountFragment.TAG,
                    null,
                )
            },
        )
        binding.subSettingsBackButton.setOnClickListener { com.endiq.turtlelauncher.utils.ZHTools.onBackPressed(requireActivity()) }

        SwitchSettingsWrapper(
            context,
            AllSettings.checkLibraries,
            binding.checkLibrariesLayout,
            binding.checkLibraries
        )

        SwitchSettingsWrapper(
            context,
            AllSettings.verifyManifest,
            binding.verifyManifestLayout,
            binding.verifyManifest
        )

        SwitchSettingsWrapper(
            context,
            AllSettings.resourceImageCache,
            binding.resourceImageCacheLayout,
            binding.resourceImageCache
        )

        SwitchSettingsWrapper(
            context,
            AllSettings.addFullResourceName,
            binding.addFullResourceNameLayout,
            binding.addFullResourceName
        )

        SwitchSettingsWrapper(
            context,
            AllSettings.aiAssistantEnabled,
            binding.aiAssistantEnabledLayout,
            binding.aiAssistantEnabled
        )

        SwitchSettingsWrapper(
            context,
            AllSettings.aiAssistantHistoryEnabled,
            binding.aiAssistantHistoryEnabledLayout,
            binding.aiAssistantHistoryEnabled
        )

        ListSettingsWrapper(
            context,
            AllSettings.downloadSource,
            binding.downloadSourceLayout,
            binding.downloadSourceTitle,
            binding.downloadSourceValue,
            R.array.download_source_names, R.array.download_source_values
        )

        ListSettingsWrapper(
            context,
            AllSettings.dnsServer,
            binding.dnsServerLayout,
            binding.dnsServerTitle,
            binding.dnsServerValue,
            R.array.dns_server_names, R.array.dns_server_values
        )

        // Dual channel: the switch drives DualChannelNetwork, and the row's value line shows which
        // links are live right now so the feature is not a mystery toggle.
        SwitchSettingsWrapper(
            context,
            AllSettings.dualChannelNetwork,
            binding.dualChannelNetworkLayout,
            binding.dualChannelNetwork
        ).setOnCheckedChangeListener { _, _, save ->
            save.onSave()
            runCatching { binding.dualChannelNetworkValue.text = DualChannelNetwork.describe(context) }
        }
        runCatching { binding.dualChannelNetworkValue.text = DualChannelNetwork.describe(context) }

        SeekBarSettingsWrapper(
            context,
            AllSettings.maxDownloadThreads,
            binding.maxDownloadThreadsLayout,
            binding.maxDownloadThreadsTitle,
            binding.maxDownloadThreadsSummary,
            binding.maxDownloadThreadsValue,
            binding.maxDownloadThreads,
            ""
        )

        // Only the languages the launcher actually has translations for
        // (values-* folders), plus "Follow System Language" first - see
        // res/values/launcher_languages.xml for why this is not the game's
        // ~130-language list anymore.
        ListSettingsWrapper(
            context,
            AllSettings.launcherLanguage,
            binding.launcherLanguageLayout,
            binding.launcherLanguageTitle,
            binding.launcherLanguageValue,
            R.array.launcher_language_names, R.array.launcher_language_values
        ).setOnItemChangedListener {
            // No reboot prompt: LocaleHelper is applied in attachBaseContext, so
            // recreating the activity re-reads the setting and rebuilds every
            // screen in the chosen language right away. Posted so the picker
            // dialog finishes dismissing against the old activity first.
            binding.root.post { activity?.recreate() }
        }

        setupLauncherThemePicker(context)

        ListSettingsWrapper(
            context,
            AllSettings.fontFamily,
            binding.fontFamilyLayout,
            binding.fontFamilyTitle,
            binding.fontFamilyValue,
            R.array.launcher_font_family_names,
            R.array.launcher_font_family_values
        ).setOnItemChangedListener {
            binding.root.post { activity?.recreate() }
        }

        BaseSettingsWrapper(
            context,
            binding.customBackgroundLayout
        ) {
            ZHTools.swapFragmentWithAnim(
                    this,
                    CustomBackgroundFragment::class.java,
                    CustomBackgroundFragment.TAG,
                    null
                )
        }

        SwitchSettingsWrapper(
            context,
            AllSettings.animation,
            binding.animationLayout,
            binding.animation
        )

        ListSettingsWrapper(
            context,
            AllSettings.animationEnter,
            binding.animationEnterLayout,
            binding.animationEnterTitle,
            binding.animationEnterValue,
            R.array.animation_enter_names, R.array.animation_enter_values
        )

        ListSettingsWrapper(
            context,
            AllSettings.animationExit,
            binding.animationExitLayout,
            binding.animationExitTitle,
            binding.animationExitValue,
            R.array.animation_exit_names, R.array.animation_exit_values
        )

        SeekBarSettingsWrapper(
            context,
            AllSettings.animationSpeed,
            binding.animationSpeedLayout,
            binding.animationSpeedTitle,
            binding.animationSpeedSummary,
            binding.animationSpeedValue,
            binding.animationSpeed,
            "ms"
        )

        SeekBarSettingsWrapper(
            context,
            AllSettings.pageOpacity,
            binding.pageOpacityLayout,
            binding.pageOpacityTitle,
            binding.pageOpacitySummary,
            binding.pageOpacityValue,
            binding.pageOpacity,
            "%"
        ).setOnSeekBarProgressChangeListener {
            EventBus.getDefault().post(PageOpacityChangeEvent(it))
        }

        SwitchSettingsWrapper(
            context,
            AllSettings.enableLogOutput,
            binding.enableLogOutputLayout,
            binding.enableLogOutput
        )

        SwitchSettingsWrapper(
            context,
            AllSettings.quitLauncher,
            binding.quitLauncherLayout,
            binding.quitLauncher
        )

        BaseSettingsWrapper(
            context,
            binding.cleanUpCacheLayout
        ) {
            start(context)
        }

        BaseSettingsWrapper(
            context,
            binding.checkUpdateLayout
        ) {
            UpdateUtils.checkDownloadedPackage(context, force = true, ignore = false)
        }

        SwitchSettingsWrapper(
            context,
            AllSettings.acceptPreReleaseUpdates,
            binding.acceptPreReleaseUpdatesLayout,
            binding.acceptPreReleaseUpdates
        )

        SwitchSettingsWrapper(
            context,
            AllSettings.autoModUpdateCheck,
            binding.autoModUpdateCheckLayout,
            binding.autoModUpdateCheck
        )
        SwitchSettingsWrapper(
            context,
            AllSettings.autoResourcePackUpdateCheck,
            binding.autoResourcePackUpdateCheckLayout,
            binding.autoResourcePackUpdateCheck
        )
        SwitchSettingsWrapper(
            context,
            AllSettings.autoShaderPackUpdateCheck,
            binding.autoShaderPackUpdateCheckLayout,
            binding.autoShaderPackUpdateCheck
        )

        val notificationPermissionRequest = SwitchSettingsWrapper(
            context,
            AllSettings.notificationPermissionRequest,
            binding.notificationPermissionRequestLayout,
            binding.notificationPermissionRequest
        )
        setupNotificationRequestPreference(notificationPermissionRequest)
    }

    private var lastThemePickerValues: List<String> = emptyList()
    private var lastSelectedThemeValue: String? = null

    private fun setupLauncherThemePicker(context: android.content.Context) {
        val availableThemeKeys = LauncherThemeManager.availableThemes(context).map { it.key }.toSet()
        val names = context.resources.getStringArray(R.array.launcher_theme_names)
        val values = context.resources.getStringArray(R.array.launcher_theme_values)
        val availableIndices = values.indices.filter { values[it] in availableThemeKeys }
        val pickerNames = availableIndices.map { names[it] }.toTypedArray()
        val pickerValues = availableIndices.map { values[it] }.toTypedArray()
        val selectedValue = AllSettings.launcherTheme.getValue()
        if (pickerValues.toList() == lastThemePickerValues && selectedValue == lastSelectedThemeValue) return

        lastThemePickerValues = pickerValues.toList()
        lastSelectedThemeValue = selectedValue
        ListSettingsWrapper(
            context,
            AllSettings.launcherTheme,
            binding.launcherThemeLayout,
            binding.launcherThemeTitle,
            binding.launcherThemeValue,
            pickerNames,
            pickerValues,
        ).setRequiresReboot()
    }

    override fun onResume() {
        super.onResume()
        if (::binding.isInitialized && view != null) setupLauncherThemePicker(requireContext())
    }

    override fun slideIn(animPlayer: AnimPlayer) {
        animPlayer.apply(AnimPlayer.Entry(binding.root, TurtleTransitions.enter()))
    }

    private fun setupNotificationRequestPreference(notificationPermissionRequest: SwitchSettingsWrapper) {
        val activity = requireActivity()
        if (activity is LauncherActivity) {
            if (ZHTools.checkForNotificationPermission()) notificationPermissionRequest.setGone()
            notificationPermissionRequest.switchView.setOnCheckedChangeListener { _, _ ->
                activity.askForNotificationPermission {
                    notificationPermissionRequest.mainView.visibility = View.GONE
                }
            }
        } else {
            notificationPermissionRequest.mainView.visibility = View.GONE
        }
    }
}