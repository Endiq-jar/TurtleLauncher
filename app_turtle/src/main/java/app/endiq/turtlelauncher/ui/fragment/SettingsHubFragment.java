package app.endiq.turtlelauncher.ui.fragment;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import java.util.LinkedHashMap;
import java.util.Map;

import app.endiq.turtlelauncher.LauncherActivity;
import app.endiq.turtlelauncher.R;
import app.endiq.turtlelauncher.Tools;
import app.endiq.turtlelauncher.context.LauncherThemeManager;
import app.endiq.turtlelauncher.fragments.SelectAuthFragment;
import app.endiq.turtlelauncher.prefs.screens.LauncherPreferenceControlFragment;
import app.endiq.turtlelauncher.prefs.screens.LauncherPreferenceDiscordFragment;
import app.endiq.turtlelauncher.prefs.screens.LauncherPreferenceExperimentalFragment;
import app.endiq.turtlelauncher.prefs.screens.LauncherPreferenceFragment;
import app.endiq.turtlelauncher.prefs.screens.LauncherPreferenceJavaFragment;
import app.endiq.turtlelauncher.prefs.screens.LauncherPreferenceMiscellaneousFragment;
import app.endiq.turtlelauncher.prefs.screens.LauncherPreferenceVideoFragment;
import app.endiq.turtlelauncher.ui.view.AnimEditText;
import app.endiq.turtlelauncher.utils.anim.TurtleTransitions;

/**
 * Settings hub (source SettingsFragment design): sectioned card grid with
 * search. Rows whose backend exists in this build open the corresponding
 * existing preference screen; rows with no target backend (Shizuku, emotes,
 * screen recording, redeem codes) are hidden rather than faked.
 * HUD / mouse-keyboard / phone / accessibility rows open the screens that own
 * those settings in this build (controls preferences, appearance).
 */
public class SettingsHubFragment extends Fragment {

    public static final String TAG = "SettingsHubFragment";

    private final Map<Integer, Integer> rowTitleIds = new LinkedHashMap<>();
    private View searchClearButton;
    private View emptyResult;
    private AnimEditText searchInput;

    public SettingsHubFragment() {
        super(R.layout.fragment_settings);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        LauncherThemeManager.applyToView(view, true);

        view.findViewById(R.id.back_button).setOnClickListener(v -> Tools.backToMainMenu(requireActivity()));

        // Rows with no backend in this build are hidden, not stubbed.
        hide(view, R.id.shizuku_settings_row);
        hide(view, R.id.emotes_settings_row);
        hide(view, R.id.recording_settings_row);
        hide(view, R.id.redeem_section);

        bindRow(view, R.id.appearance_settings_row, R.id.appearance_settings_row_title,
                () -> swap(AppearanceSettingsFragment.class, AppearanceSettingsFragment.TAG));
        bindRow(view, R.id.launcher_settings_row, R.id.launcher_settings_row_title,
                () -> swap(LauncherPreferenceFragment.class, LauncherActivity.SETTING_FRAGMENT_TAG));
        bindRow(view, R.id.account_settings_row, R.id.account_settings_row_title,
                () -> swap(SelectAuthFragment.class, SelectAuthFragment.TAG));
        bindRow(view, R.id.discord_settings_row, R.id.discord_settings_row_title,
                () -> swap(LauncherPreferenceDiscordFragment.class, "LauncherPreferenceDiscordFragment"));
        bindRow(view, R.id.video_settings_row, R.id.video_settings_row_title,
                () -> swap(LauncherPreferenceVideoFragment.class, "LauncherPreferenceVideoFragment"));
        bindRow(view, R.id.game_settings_row, R.id.game_settings_row_title,
                () -> swap(LauncherPreferenceMiscellaneousFragment.class, "LauncherPreferenceMiscellaneousFragment"));
        bindRow(view, R.id.java_settings_row, R.id.java_settings_row_title,
                () -> swap(LauncherPreferenceJavaFragment.class, "LauncherPreferenceJavaFragment"));
        bindRow(view, R.id.hud_settings_row, R.id.hud_settings_row_title,
                () -> swap(LauncherPreferenceControlFragment.class, "LauncherPreferenceControlFragment"));
        bindRow(view, R.id.controls_settings_row, R.id.controls_settings_row_title,
                () -> swap(LauncherPreferenceControlFragment.class, "LauncherPreferenceControlFragment"));
        bindRow(view, R.id.mouse_keyboard_settings_row, R.id.mouse_keyboard_settings_row_title,
                () -> swap(LauncherPreferenceControlFragment.class, "LauncherPreferenceControlFragment"));
        bindRow(view, R.id.phone_settings_row, R.id.phone_settings_row_title,
                () -> swap(LauncherPreferenceControlFragment.class, "LauncherPreferenceControlFragment"));
        bindRow(view, R.id.accessibility_settings_row, R.id.accessibility_settings_row_title,
                () -> swap(AppearanceSettingsFragment.class, AppearanceSettingsFragment.TAG));
        bindRow(view, R.id.optimization_settings_row, R.id.optimization_settings_row_title,
                () -> swap(LauncherPreferenceExperimentalFragment.class, "LauncherPreferenceExperimentalFragment"));
        bindRow(view, R.id.experimental_settings_row, R.id.experimental_settings_row_title,
                () -> swap(LauncherPreferenceExperimentalFragment.class, "LauncherPreferenceExperimentalFragment"));
        bindRow(view, R.id.about_settings_row, R.id.about_settings_row_title,
                () -> swap(AboutFragment.class, AboutFragment.TAG));

        searchInput = view.findViewById(R.id.search_input);
        searchClearButton = view.findViewById(R.id.search_clear_button);
        emptyResult = view.findViewById(R.id.settings_empty_result);
        if (searchInput != null) {
            searchInput.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    applyFilter(view, s.toString().trim().toLowerCase());
                }

                @Override
                public void afterTextChanged(Editable s) {
                }
            });
        }
        if (searchClearButton != null) {
            searchClearButton.setOnClickListener(v -> searchInput.setText(""));
        }

        TurtleTransitions.installMotion(view);
    }

    private void hide(View root, int id) {
        View row = root.findViewById(id);
        if (row != null) {
            row.setVisibility(View.GONE);
        }
    }

    private void bindRow(View root, int rowId, int titleId, Runnable action) {
        View row = root.findViewById(rowId);
        if (row == null) {
            return;
        }
        row.setOnClickListener(v -> action.run());
        rowTitleIds.put(rowId, titleId);
    }

    private void swap(Class<? extends Fragment> fragmentClass, String tag) {
        Tools.swapFragment(requireActivity(), fragmentClass, tag, null);
    }

    private void applyFilter(View root, String query) {
        boolean searching = !query.isEmpty();
        if (searchClearButton != null) {
            searchClearButton.setVisibility(searching ? View.VISIBLE : View.GONE);
        }
        boolean anyVisible = false;
        for (Map.Entry<Integer, Integer> entry : rowTitleIds.entrySet()) {
            View row = root.findViewById(entry.getKey());
            if (row == null) {
                continue;
            }
            boolean show = true;
            if (searching) {
                View title = root.findViewById(entry.getValue());
                String text = title instanceof TextView ? ((TextView) title).getText().toString().toLowerCase() : "";
                show = text.contains(query);
            }
            row.setVisibility(show ? View.VISIBLE : View.GONE);
            if (show) {
                anyVisible = true;
            }
        }
        if (emptyResult != null) {
            emptyResult.setVisibility(searching && !anyVisible ? View.VISIBLE : View.GONE);
        }
    }
}
