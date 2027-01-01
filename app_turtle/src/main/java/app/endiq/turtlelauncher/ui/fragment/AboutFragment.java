package app.endiq.turtlelauncher.ui.fragment;

import android.content.pm.PackageInfo;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import app.endiq.turtlelauncher.R;
import app.endiq.turtlelauncher.Tools;
import app.endiq.turtlelauncher.context.LauncherThemeManager;
import app.endiq.turtlelauncher.utils.anim.TurtleTransitions;

/** About screen: brand, version, community links and license notice. */
public class AboutFragment extends Fragment {

    public static final String TAG = "AboutFragment";

    public AboutFragment() {
        super(R.layout.fragment_about);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        LauncherThemeManager.applyToView(view, true);

        TextView versionText = view.findViewById(R.id.about_version_text);
        try {
            PackageInfo info = requireContext().getPackageManager().getPackageInfo(requireContext().getPackageName(), 0);
            versionText.setText(info.versionName);
        } catch (Exception ignored) {
            versionText.setText("");
        }

        view.findViewById(R.id.about_back_button).setOnClickListener(v ->
                requireActivity().getSupportFragmentManager().popBackStack());

        view.findViewById(R.id.about_github_row).setOnClickListener(v ->
                Tools.openURL(requireActivity(), "https://github.com/Endiq-jar/TurtleLauncher"));
        view.findViewById(R.id.about_discord_row).setOnClickListener(v ->
                Tools.openURL(requireActivity(), getString(R.string.social_media_invite)));
        view.findViewById(R.id.about_website_row).setOnClickListener(v ->
                Tools.openURL(requireActivity(), Tools.URL_HOME));
        view.findViewById(R.id.about_licenses_row).setOnClickListener(v ->
                new AlertDialog.Builder(requireContext())
                        .setTitle(R.string.ui_licenses_title)
                        .setMessage(R.string.ui_about_licenses_text)
                        .setPositiveButton(android.R.string.ok, null)
                        .show());

        TurtleTransitions.installMotion(view);
    }
}
