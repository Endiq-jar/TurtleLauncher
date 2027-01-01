package app.endiq.turtlelauncher.ui.fragment.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.endiq.anim.AnimPlayer
import com.endiq.anim.animations.Animations
import app.endiq.turtlelauncher.R
import app.endiq.turtlelauncher.databinding.SettingsFragmentLauncherBinding
import app.endiq.turtlelauncher.context.LauncherThemeManager
import app.endiq.turtlelauncher.feature.network.DualChannelNetwork
import app.endiq.turtlelauncher.feature.update.UpdateUtils
import app.endiq.turtlelauncher.setting.AllSettings
import app.endiq.turtlelauncher.ui.fragment.CustomBackgroundFragment
import app.endiq.turtlelauncher.ui.fragment.FragmentWithAnim
import app.endiq.turtlelauncher.ui.fragment.settings.wrapper.BaseSettingsWrapper
import app.endiq.turtlelauncher.ui.fragment.settings.wrapper.ListSettingsWrapper
import app.endiq.turtlelauncher.ui.fragment.settings.wrapper.SwitchSettingsWrapper
import app.endiq.turtlelauncher.utils.CleanUpCache.Companion.start
import app.endiq.turtlelauncher.utils.ZHTools
import app.endiq.turtlelauncher.LauncherActivity
import app.endiq.turtlelauncher.utils.anim.TurtleTransitions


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
            app.endiq.turtlelauncher.ui.subassembly.account.AccountSwitcherSettingsBinder.refresh(
                requireContext(), binding.accountSwitcherCurrentAccount
            )
            // Rebuild theme choices whenever this settings page becomes visible; rewards can
            // be redeemed in the parent Settings screen while this fragment is retained.
            setupLauncherThemePicker(requireContext())
            updateDualChannelNetworkSummary()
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
        app.endiq.turtlelauncher.ui.subassembly.account.AccountSwitcherSettingsBinder.bind(
            context,
            binding.accountSwitcherCurrentAccount,
            binding.accountSwitcherButton,
            binding.accountSwitcherManageButton,
            Runnable {
                ZHTools.swapFragmentWithAnim(
                    this,
                    app.endiq.turtlelauncher.ui.fragment.AccountFragment::class.java,
                    app.endiq.turtlelauncher.ui.fragment.AccountFragment.TAG,
                    null,
                )
            },
        )
        binding.subSettingsBackButton.setOnClickListener { app.endiq.turtlelauncher.utils.ZHTools.onBackPressed(requireActivity()) }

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

        SwitchSettingsWrapper(
            context,
            AllSettings.dualChannelNetwork,
            binding.dualChannelNetworkLayout,
            binding.dualChannelNetwork
        ).setOnCheckedChangeListener { _, _, save ->
            save.onSave()
            updateDualChannelNetworkSummary()
        }
        updateDualChannelNetworkSummary()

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

    private fun updateDualChannelNetworkSummary() {
        if (::binding.isInitialized) {
            binding.dualChannelNetworkValue.text = DualChannelNetwork.describe(requireContext())
        }
    }

    override fun onResume() {
        super.onResume()
        if (::binding.isInitialized && view != null) {
            setupLauncherThemePicker(requireContext())
            updateDualChannelNetworkSummary()
        }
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