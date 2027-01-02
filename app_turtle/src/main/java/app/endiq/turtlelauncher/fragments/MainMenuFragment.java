package app.endiq.turtlelauncher.fragments;

import static app.endiq.turtlelauncher.Tools.openPath;
import static app.endiq.turtlelauncher.Tools.shareLog;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.kdt.mcgui.ProgressLayout;
import com.kdt.mcgui.mcVersionSpinner;

import java.io.File;
import java.util.Arrays;

import app.endiq.turtlelauncher.CustomControlsActivity;
import app.endiq.turtlelauncher.R;
import app.endiq.turtlelauncher.Tools;
import app.endiq.turtlelauncher.authenticator.accounts.Account;
import app.endiq.turtlelauncher.authenticator.accounts.Accounts;
import app.endiq.turtlelauncher.context.LauncherThemeManager;
import app.endiq.turtlelauncher.contracts.OpenDocumentWithExtension;
import app.endiq.turtlelauncher.extra.ExtraConstants;
import app.endiq.turtlelauncher.extra.ExtraCore;
import app.endiq.turtlelauncher.instances.Instance;
import app.endiq.turtlelauncher.instances.Instances;
import app.endiq.turtlelauncher.ui.fragment.SettingsHubFragment;
import app.endiq.turtlelauncher.utils.FileUtils;
import app.endiq.turtlelauncher.utils.anim.TurtleTransitions;

public class MainMenuFragment extends Fragment {
    public static final String TAG = "MainMenuFragment";

    private mcVersionSpinner mVersionSpinner;

    private final ActivityResultLauncher<java.util.List<android.net.Uri>> mModInstallerLauncher =
            registerForActivityResult(new OpenDocumentWithExtension("jar"), (java.util.List<android.net.Uri> data) -> {
                if (data != null && !data.isEmpty()) Tools.launchModInstaller(requireContext(), data.get(0));
            });

    public MainMenuFragment() {
        super(R.layout.fragment_launcher);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        // Source home design: fragment roots stay transparent so the host
        // theme/custom wallpaper (background_view) shows through.
        LauncherThemeManager.applyToView(view, true);

        View mNewsButton = view.findViewById(R.id.news_button);
        View mDiscordButton = view.findViewById(R.id.social_media_button);
        View mCustomControlButton = view.findViewById(R.id.custom_control_button);
        View mInstallJarButton = view.findViewById(R.id.install_jar_button);
        View mShareLogsButton = view.findViewById(R.id.share_logs_button);
        View mOpenDirectoryButton = view.findViewById(R.id.open_files_button);

        View mEditProfileButton = view.findViewById(R.id.edit_profile_button);
        View mPlayButton = view.findViewById(R.id.play_button);
        mVersionSpinner = view.findViewById(R.id.mc_version_spinner);

        mNewsButton.setOnClickListener(v -> Tools.openURL(requireActivity(), Tools.URL_HOME));
        mDiscordButton.setOnClickListener(v -> Tools.openURL(requireActivity(), getString(R.string.social_media_invite)));
        mCustomControlButton.setOnClickListener(v -> startActivity(new Intent(requireContext(), CustomControlsActivity.class)));
        mInstallJarButton.setOnClickListener(v -> runInstallerWithConfirmation());
        mEditProfileButton.setOnClickListener(v -> mVersionSpinner.openProfileEditor(requireActivity()));

        mPlayButton.setOnClickListener(v -> ExtraCore.setValue(ExtraConstants.LAUNCH_GAME, true));

        mShareLogsButton.setOnClickListener((v) -> shareLog(requireContext()));

        mOpenDirectoryButton.setOnClickListener((v) -> openGameDirectory(v.getContext()));

        mNewsButton.setOnLongClickListener((v) -> {
            Tools.swapFragment(requireActivity(), GamepadMapperFragment.class, GamepadMapperFragment.TAG, null);
            return true;
        });

        // Top bar: account chip, storage, version downloads, settings hub.
        View accountChip = view.findViewById(R.id.top_bar_account_chip);
        if (accountChip != null) {
            accountChip.setOnClickListener(v ->
                    Tools.swapFragment(requireActivity(), SelectAuthFragment.class, SelectAuthFragment.TAG, null));
        }
        TextView accountName = view.findViewById(R.id.top_bar_minecraft_name);
        if (accountName != null) {
            Account account = Accounts.getCurrent();
            accountName.setText(account != null && account.username != null && !account.username.isEmpty()
                    ? account.username : "Player");
        }
        View storageButton = view.findViewById(R.id.top_bar_storage_button);
        if (storageButton != null) {
            storageButton.setOnClickListener(v -> openGameDirectory(v.getContext()));
        }
        View downloadButton = view.findViewById(R.id.top_bar_download_button);
        if (downloadButton != null && mVersionSpinner != null) {
            downloadButton.setOnClickListener(v -> mVersionSpinner.performClick());
        }
        View settingsButton = view.findViewById(R.id.top_bar_settings_button);
        if (settingsButton != null) {
            settingsButton.setOnClickListener(v ->
                    Tools.swapFragment(requireActivity(), SettingsHubFragment.class, SettingsHubFragment.TAG, null));
        }

        // Footer: brand version + community links.
        TextView versionText = view.findViewById(R.id.footer_version_text);
        if (versionText != null) {
            try {
                PackageInfo info = requireContext().getPackageManager()
                        .getPackageInfo(requireContext().getPackageName(), 0);
                versionText.setText("v" + info.versionName);
            } catch (Exception ignored) {
                versionText.setText("");
            }
        }
        View discordLink = view.findViewById(R.id.link_discord_button);
        if (discordLink != null) {
            discordLink.setOnClickListener(v ->
                    Tools.openURL(requireActivity(), getString(R.string.social_media_invite)));
        }
        View websiteLink = view.findViewById(R.id.link_website_button);
        if (websiteLink != null) {
            websiteLink.setOnClickListener(v -> Tools.openURL(requireActivity(), Tools.URL_HOME));
        }
        View githubLink = view.findViewById(R.id.footer_github_button);
        if (githubLink != null) {
            githubLink.setOnClickListener(v ->
                    Tools.openURL(requireActivity(), "https://github.com/Endiq-jar/TurtleLauncher"));
        }

        TurtleTransitions.installMotion(view);
        view.post(() -> TurtleTransitions.stagger(Arrays.asList(
                view.findViewById(R.id.home_top_bar),
                view.findViewById(R.id.launcher_menu),
                view.findViewById(R.id.launcher_footer),
                view.findViewById(R.id.play_layout)), 45L));
    }

    private void openGameDirectory(Context context) {
        Instance instance = Instances.loadSelectedInstance();
        if (instance == null) {
            Toast.makeText(context, R.string.no_instance, Toast.LENGTH_LONG).show();
            return;
        }
        File gameDirectory = instance.getGameDirectory();
        if (FileUtils.ensureDirectorySilently(gameDirectory)) {
            openPath(context, gameDirectory, false);
        } else {
            Toast.makeText(context, R.string.gamedir_open_failed, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        ExtraCore.setValue(ExtraConstants.REFRESH_ACCOUNT_SPINNER, true);
        View accountName = getView() != null ? getView().findViewById(R.id.top_bar_minecraft_name) : null;
        if (accountName instanceof TextView) {
            Account account = Accounts.getCurrent();
            ((TextView) accountName).setText(account != null && account.username != null && !account.username.isEmpty()
                    ? account.username : "Player");
        }
    }

    private void runInstallerWithConfirmation() {
        if (!ProgressLayout.ensureNoOngoingTasks(requireContext())) return;
        mModInstallerLauncher.launch(null);
    }
}
