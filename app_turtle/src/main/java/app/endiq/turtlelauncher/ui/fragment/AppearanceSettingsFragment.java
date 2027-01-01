package app.endiq.turtlelauncher.ui.fragment;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.os.Bundle;
import android.os.Environment;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.SwitchCompat;
import androidx.fragment.app.Fragment;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import app.endiq.turtlelauncher.R;
import app.endiq.turtlelauncher.Tools;
import app.endiq.turtlelauncher.context.LauncherThemeManager;
import app.endiq.turtlelauncher.context.UiPreferences;
import app.endiq.turtlelauncher.extra.ExtraConstants;
import app.endiq.turtlelauncher.extra.ExtraCore;
import app.endiq.turtlelauncher.fragments.FileSelectorFragment;
import app.endiq.turtlelauncher.utils.anim.TurtleTransitions;

/**
 * Appearance settings: launcher theme preset, brand font family, master
 * animation switch, custom logo and custom background image. Every control
 * persists through {@link UiPreferences} and applies live (theme/font via
 * activity recreate, animations immediately, artwork via the host
 * background view).
 */
public class AppearanceSettingsFragment extends Fragment {

    public static final String TAG = "AppearanceSettingsFragment";

    private static final String[] FONT_KEYS = {"brand", "sans-serif", "sans-serif-condensed", "serif", "monospace"};
    private static final String[] FONT_LABELS = {"Brand (04b_30)", "Sans-serif", "Sans-serif condensed", "Serif", "Monospace"};

    private static boolean pendingLogoPick = false;
    private static boolean pendingBackgroundPick = false;

    private TextView themeSummary;
    private TextView fontSummary;
    private TextView logoSummary;
    private TextView backgroundSummary;

    public AppearanceSettingsFragment() {
        super(R.layout.fragment_settings_appearance);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        // FileSelectorFragment returns its pick through ExtraCore, consumed here
        // exactly like InstanceEditorFragment consumes its own picks.
        Object value = ExtraCore.consumeValue(ExtraConstants.FILE_SELECTOR);
        if (value != null) {
            String path = String.valueOf(value);
            if (pendingLogoPick) {
                pendingLogoPick = false;
                if (isLoadableImage(path)) {
                    UiPreferences.setCustomLogoPath(requireContext(), path);
                } else {
                    Toast.makeText(requireContext(), R.string.ui_image_pick_failed, Toast.LENGTH_LONG).show();
                }
            } else if (pendingBackgroundPick) {
                pendingBackgroundPick = false;
                if (isLoadableImage(path)) {
                    UiPreferences.setBackgroundPath(requireContext(), path);
                    applyCustomBackground(requireActivity());
                    // The host background is managed by the theme system; recreating
                    // reapplies the palette cleanly, then the custom image on top.
                    requireActivity().recreate();
                } else {
                    Toast.makeText(requireContext(), R.string.ui_image_pick_failed, Toast.LENGTH_LONG).show();
                }
            }
        }
        return super.onCreateView(inflater, container, savedInstanceState);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        LauncherThemeManager.applyToView(view, true);

        themeSummary = view.findViewById(R.id.appearance_theme_summary);
        fontSummary = view.findViewById(R.id.appearance_font_summary);
        logoSummary = view.findViewById(R.id.appearance_logo_summary);
        backgroundSummary = view.findViewById(R.id.appearance_background_summary);
        refreshSummaries();

        view.findViewById(R.id.appearance_back_button).setOnClickListener(v ->
                requireActivity().getSupportFragmentManager().popBackStack());

        view.findViewById(R.id.appearance_theme_row).setOnClickListener(v -> showThemePicker());
        view.findViewById(R.id.appearance_font_row).setOnClickListener(v -> showFontPicker());

        SwitchCompat animationsSwitch = view.findViewById(R.id.appearance_animations_switch);
        animationsSwitch.setChecked(UiPreferences.isAnimationsEnabled(requireContext()));
        animationsSwitch.setOnCheckedChangeListener((button, checked) -> {
            UiPreferences.setAnimationsEnabled(requireContext(), checked);
            TurtleTransitions.onResume();
        });
        view.findViewById(R.id.appearance_animations_row).setOnClickListener(v ->
                animationsSwitch.setChecked(!animationsSwitch.isChecked()));

        view.findViewById(R.id.appearance_logo_row).setOnClickListener(v ->
                showImagePicker(true, !UiPreferences.getCustomLogoPath(requireContext()).isEmpty(),
                        () -> {
                            UiPreferences.setCustomLogoPath(requireContext(), "");
                            refreshSummaries();
                            requireActivity().recreate();
                        }));

        view.findViewById(R.id.appearance_background_row).setOnClickListener(v ->
                showImagePicker(false, !UiPreferences.getBackgroundPath(requireContext()).isEmpty(),
                        () -> {
                            UiPreferences.setBackgroundPath(requireContext(), "");
                            refreshSummaries();
                            requireActivity().recreate();
                        }));

        TurtleTransitions.installMotion(view);
    }

    private void refreshSummaries() {
        if (themeSummary != null) {
            themeSummary.setText(LauncherThemeManager.current(requireContext()).title);
        }
        if (fontSummary != null) {
            fontSummary.setText(fontLabel(UiPreferences.getFontFamily(requireContext())));
        }
        if (logoSummary != null) {
            logoSummary.setText(UiPreferences.getCustomLogoPath(requireContext()).isEmpty()
                    ? getString(R.string.ui_logo_builtin)
                    : new File(UiPreferences.getCustomLogoPath(requireContext())).getName());
        }
        if (backgroundSummary != null) {
            backgroundSummary.setText(UiPreferences.getBackgroundPath(requireContext()).isEmpty()
                    ? builtinBackgroundLabel()
                    : new File(UiPreferences.getBackgroundPath(requireContext())).getName());
        }
    }

    private String builtinBackgroundLabel() {
        return getString(R.string.ui_background_builtin);
    }

    private String fontLabel(String key) {
        for (int i = 0; i < FONT_KEYS.length; i++) {
            if (FONT_KEYS[i].equals(key)) {
                return FONT_LABELS[i];
            }
        }
        return FONT_LABELS[0];
    }

    private void showThemePicker() {
        List<LauncherThemeManager.Preset> presets = LauncherThemeManager.availableThemes(requireContext());
        String[] titles = new String[presets.size()];
        int checked = 0;
        String currentKey = LauncherThemeManager.current(requireContext()).key;
        String requestedKey = UiPreferences.getLauncherThemeKey(requireContext());
        for (int i = 0; i < presets.size(); i++) {
            titles[i] = presets.get(i).title;
            if (presets.get(i).key.equals(requestedKey)) {
                checked = i;
            }
        }
        if (currentKey != null && requestedKey == null) {
            checked = 0;
        }
        final int checkedIndex = checked;
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.ui_theme_title)
                .setSingleChoiceItems(titles, checkedIndex, (dialog, which) -> {
                    UiPreferences.setLauncherThemeKey(requireContext(), presets.get(which).key);
                    dialog.dismiss();
                    requireActivity().recreate();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void showFontPicker() {
        String current = UiPreferences.getFontFamily(requireContext());
        int checked = 0;
        for (int i = 0; i < FONT_KEYS.length; i++) {
            if (FONT_KEYS[i].equals(current)) {
                checked = i;
            }
        }
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.ui_font_family_title)
                .setSingleChoiceItems(FONT_LABELS, checked, (dialog, which) -> {
                    UiPreferences.setFontFamily(requireContext(), FONT_KEYS[which]);
                    dialog.dismiss();
                    requireActivity().recreate();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void showImagePicker(boolean isLogo, boolean hasCustom, Runnable onReset) {
        List<CharSequence> items = new ArrayList<>();
        items.add(getString(R.string.ui_pick_image_title));
        if (hasCustom) {
            items.add(getString(R.string.ui_reset_title));
        }
        items.add(getString(android.R.string.cancel));
        new AlertDialog.Builder(requireContext())
                .setTitle(isLogo ? R.string.ui_custom_logo_title : R.string.ui_background_title)
                .setItems(items.toArray(new CharSequence[0]), (dialog, which) -> {
                    if (which == 0) {
                        pendingLogoPick = isLogo;
                        pendingBackgroundPick = !isLogo;
                        Bundle bundle = new Bundle(3);
                        bundle.putBoolean(FileSelectorFragment.BUNDLE_SELECT_FOLDER, false);
                        bundle.putBoolean(FileSelectorFragment.BUNDLE_SELECT_FILE, true);
                        bundle.putString(FileSelectorFragment.BUNDLE_ROOT_PATH,
                                Environment.getExternalStorageDirectory().getAbsolutePath());
                        Tools.swapFragment(requireActivity(), FileSelectorFragment.class, FileSelectorFragment.TAG, bundle);
                    } else if (hasCustom && which == 1) {
                        onReset.run();
                    }
                })
                .show();
    }

    private static boolean isLoadableImage(String path) {
        if (path == null || path.isEmpty()) {
            return false;
        }
        File file = new File(path);
        if (!file.exists()) {
            return false;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, options);
        return options.outWidth > 0 && options.outHeight > 0;
    }

    /**
     * Applies the user's custom background image to the host activity's
     * background_view (if present). Called on activity start and after picking.
     */
    public static void applyCustomBackground(Activity activity) {
        String path = UiPreferences.getBackgroundPath(activity);
        if (path == null || path.isEmpty()) {
            return;
        }
        View backgroundView = activity.findViewById(R.id.background_view);
        if (!(backgroundView instanceof ImageView)) {
            return;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, options);
        int sample = 1;
        int maxDim = 2048;
        while (options.outWidth / sample > maxDim || options.outHeight / sample > maxDim) {
            sample *= 2;
        }
        options.inJustDecodeBounds = false;
        options.inSampleSize = sample;
        Bitmap bitmap = BitmapFactory.decodeFile(path, options);
        if (bitmap == null) {
            return;
        }
        // Detach from the theme-managed drawable tag so theme application
        // leaves the user's imported wallpaper untouched.
        backgroundView.setTag(R.id.launcher_theme_wallpaper_drawable, null);
        ((ImageView) backgroundView).setImageDrawable(new BitmapDrawable(activity.getResources(), bitmap));
    }
}
