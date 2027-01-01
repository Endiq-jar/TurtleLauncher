package app.endiq.turtlelauncher.prefs.screens;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.method.Linkify;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.preference.Preference;
import androidx.preference.SwitchPreferenceCompat;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import app.endiq.turtlelauncher.R;
import app.endiq.turtlelauncher.feature.discord.DiscordPresenceLifecycle;
import app.endiq.turtlelauncher.feature.discord.DiscordPresencePayload;
import app.endiq.turtlelauncher.feature.discord.DiscordRpcKeepAliveService;
import app.endiq.turtlelauncher.feature.discord.DiscordRpcManager;
import app.endiq.turtlelauncher.feature.discord.DiscordRpcSettings;

/**
 * Discord Rich Presence settings. Token-free: the presence is shown on the Discord
 * account already signed in on this device, customized through the dialog menu below.
 */
public class LauncherPreferenceDiscordFragment extends LauncherPreferenceFragment {

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        mVisibilityUpdater = this::updateVisibility;
        addPreferencesFromResource(R.xml.pref_discord);

        SwitchPreferenceCompat enabledSwitch = requirePreference(DiscordRpcSettings.KEY_ENABLED, SwitchPreferenceCompat.class);
        enabledSwitch.setOnPreferenceChangeListener((preference, newValue) -> {
            boolean enabled = Boolean.TRUE.equals(newValue);
            Context context = getContext();
            if (context != null) {
                // Write first: the keep-alive helper re-checks the stored setting.
                DiscordRpcSettings.setEnabled(context, enabled);
                if (enabled) {
                    DiscordRpcKeepAliveService.startIfEnabled(context);
                    DiscordPresenceLifecycle.refresh();
                } else {
                    DiscordRpcManager.stop(null, null);
                    DiscordRpcKeepAliveService.stop(context);
                }
            }
            return true;
        });

        requirePreference("discord_open_app").setOnPreferenceClickListener(preference -> {
            openDiscordApp();
            return true;
        });
        requirePreference("discord_rpc_customize").setOnPreferenceClickListener(preference -> {
            showCustomizationMenu();
            return true;
        });
        requirePreference("discord_sdk_notices").setOnPreferenceClickListener(preference -> {
            showSdkNotices();
            return true;
        });
        updateVisibility();
    }

    private void updateVisibility() {
        Context context = getContext();
        if (context == null) return;
        Preference status = findPreference("discord_activity_status");
        if (status != null) {
            status.setSummary(DiscordRpcManager.isConfigured()
                    ? getString(R.string.discord_rpc_automatic)
                    : getString(R.string.discord_rpc_auth_unavailable));
        }
        Preference customize = findPreference("discord_rpc_customize");
        if (customize != null) {
            String timer = getString(DiscordRpcSettings.isShowElapsed(context)
                    ? R.string.discord_rpc_on : R.string.discord_rpc_off);
            customize.setSummary(getString(R.string.discord_rpc_customization_summary, timer));
        }
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
        super.onSharedPreferenceChanged(sharedPreferences, key);
        Context context = getContext();
        if (context == null || key == null || !key.startsWith("discordRpc")) return;
        updateVisibility();
        DiscordRpcManager.updatePresence(context);
        if (DiscordRpcSettings.KEY_ENABLED.equals(key)) {
            if (DiscordRpcSettings.isEnabled(context)) {
                DiscordRpcKeepAliveService.startIfEnabled(context);
                DiscordPresenceLifecycle.refresh();
            } else {
                DiscordRpcManager.stop(null, null);
                DiscordRpcKeepAliveService.stop(context);
            }
        }
    }

    private void openDiscordApp() {
        Context context = requireContext();
        Intent intent = context.getPackageManager().getLaunchIntentForPackage("com.discord");
        if (intent == null) {
            intent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://discord.com/download"));
        }
        try {
            startActivity(intent);
        } catch (Throwable e) {
            Toast.makeText(context, R.string.discord_open_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private void showSdkNotices() {
        Context context = requireContext();
        String notices = "";
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                context.getAssets().open("notices/discord/License-Notices.txt"), StandardCharsets.UTF_8))) {
            StringBuilder builder = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line).append('\n');
            }
            notices = builder.toString();
        } catch (Throwable ignored) {
        }
        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(R.string.discord_sdk_notices)
                .setMessage(getString(R.string.discord_sdk_notice_description) + "\n\n" + notices)
                .setPositiveButton(android.R.string.ok, null)
                .show();
        TextView message = dialog.findViewById(android.R.id.message);
        if (message != null) {
            message.setTextIsSelectable(true);
            Linkify.addLinks(message, Linkify.WEB_URLS);
        }
    }

    private void showCustomizationMenu() {
        Context context = requireContext();
        String enabledLabel = getString(DiscordRpcSettings.isEnabled(context)
                ? R.string.discord_rpc_on : R.string.discord_rpc_off);
        String elapsedLabel = getString(DiscordRpcSettings.isShowElapsed(context)
                ? R.string.discord_rpc_on : R.string.discord_rpc_off);
        String[] items = new String[]{
                getString(R.string.discord_rpc_presence_enabled) + ": " + enabledLabel,
                getString(R.string.discord_rpc_details),
                getString(R.string.discord_rpc_state),
                getString(R.string.discord_rpc_elapsed) + ": " + elapsedLabel,
                getString(R.string.discord_rpc_type) + ": " + typeLabel(DiscordRpcSettings.getType(context)),
                getString(R.string.discord_rpc_application_id),
                getString(R.string.discord_rpc_large_image),
                getString(R.string.discord_rpc_large_text),
                getString(R.string.discord_rpc_small_image),
                getString(R.string.discord_rpc_small_text),
                getString(R.string.discord_rpc_button1),
                getString(R.string.discord_rpc_button1_url),
                getString(R.string.discord_rpc_button2),
                getString(R.string.discord_rpc_button2_url),
                getString(R.string.discord_rpc_preview),
                getString(R.string.discord_rpc_reset_customization)
        };
        new AlertDialog.Builder(context)
                .setTitle(R.string.discord_rpc_customization_title)
                .setItems(items, (dialog, which) -> {
                    switch (which) {
                        case 0: {
                            boolean enabled = !DiscordRpcSettings.isEnabled(context);
                            DiscordRpcSettings.setEnabled(context, enabled);
                            SwitchPreferenceCompat switchPreference = findPreference(DiscordRpcSettings.KEY_ENABLED);
                            if (switchPreference != null) switchPreference.setChecked(enabled);
                            if (enabled) {
                                DiscordRpcKeepAliveService.startIfEnabled(context);
                                DiscordPresenceLifecycle.refresh();
                            } else {
                                DiscordRpcManager.stop(null, null);
                                DiscordRpcKeepAliveService.stop(context);
                            }
                            updateVisibility();
                            break;
                        }
                        case 1:
                            showTextEditor(R.string.discord_rpc_details, R.string.discord_rpc_details_hint,
                                    DiscordRpcSettings.getDetails(context), InputType.TYPE_CLASS_TEXT, true, false,
                                    value -> DiscordRpcSettings.putString(context, DiscordRpcSettings.KEY_DETAILS, value));
                            break;
                        case 2:
                            showTextEditor(R.string.discord_rpc_state, R.string.discord_rpc_state_hint,
                                    DiscordRpcSettings.getState(context), InputType.TYPE_CLASS_TEXT, true, false,
                                    value -> DiscordRpcSettings.putString(context, DiscordRpcSettings.KEY_STATE, value));
                            break;
                        case 3: {
                            SharedPreferences.Editor editor = DiscordRpcSettings.prefs(context).edit();
                            editor.putBoolean(DiscordRpcSettings.KEY_SHOW_ELAPSED,
                                    !DiscordRpcSettings.isShowElapsed(context));
                            editor.apply();
                            updateVisibility();
                            DiscordRpcManager.updatePresence(context);
                            break;
                        }
                        case 4:
                            showTypePicker();
                            break;
                        case 5:
                            showTextEditor(R.string.discord_rpc_application_id, R.string.discord_rpc_application_id_hint,
                                    DiscordRpcSettings.getApplicationIdText(context), InputType.TYPE_CLASS_NUMBER, false, false,
                                    value -> DiscordRpcSettings.putString(context, DiscordRpcSettings.KEY_APPLICATION_ID, value));
                            break;
                        case 6:
                            showTextEditor(R.string.discord_rpc_large_image, R.string.discord_rpc_large_image_hint,
                                    DiscordRpcSettings.getLargeImage(context), InputType.TYPE_CLASS_TEXT, false, false,
                                    value -> DiscordRpcSettings.putString(context, DiscordRpcSettings.KEY_LARGE_IMAGE, value));
                            break;
                        case 7:
                            showTextEditor(R.string.discord_rpc_large_text, R.string.discord_rpc_large_text_hint,
                                    DiscordRpcSettings.getLargeText(context), InputType.TYPE_CLASS_TEXT, true, false,
                                    value -> DiscordRpcSettings.putString(context, DiscordRpcSettings.KEY_LARGE_TEXT, value));
                            break;
                        case 8:
                            showTextEditor(R.string.discord_rpc_small_image, R.string.discord_rpc_small_image_hint,
                                    DiscordRpcSettings.getSmallImage(context), InputType.TYPE_CLASS_TEXT, false, false,
                                    value -> DiscordRpcSettings.putString(context, DiscordRpcSettings.KEY_SMALL_IMAGE, value));
                            break;
                        case 9:
                            showTextEditor(R.string.discord_rpc_small_text, R.string.discord_rpc_small_text_hint,
                                    DiscordRpcSettings.getSmallText(context), InputType.TYPE_CLASS_TEXT, true, false,
                                    value -> DiscordRpcSettings.putString(context, DiscordRpcSettings.KEY_SMALL_TEXT, value));
                            break;
                        case 10:
                            showTextEditor(R.string.discord_rpc_button1, R.string.discord_rpc_button1_hint,
                                    DiscordRpcSettings.getButton1(context), InputType.TYPE_CLASS_TEXT, false, false,
                                    value -> {
                                        DiscordRpcSettings.putString(context, DiscordRpcSettings.KEY_BUTTON1, value);
                                        warnIfButtonIncomplete(1);
                                    });
                            break;
                        case 11:
                            showTextEditor(R.string.discord_rpc_button1_url, R.string.discord_rpc_button1_url_hint,
                                    DiscordRpcSettings.getButton1Url(context),
                                    InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI, false, true,
                                    value -> {
                                        DiscordRpcSettings.putString(context, DiscordRpcSettings.KEY_BUTTON1_URL, value);
                                        warnIfButtonIncomplete(1);
                                    });
                            break;
                        case 12:
                            showTextEditor(R.string.discord_rpc_button2, R.string.discord_rpc_button2_hint,
                                    DiscordRpcSettings.getButton2(context), InputType.TYPE_CLASS_TEXT, false, false,
                                    value -> {
                                        DiscordRpcSettings.putString(context, DiscordRpcSettings.KEY_BUTTON2, value);
                                        warnIfButtonIncomplete(2);
                                    });
                            break;
                        case 13:
                            showTextEditor(R.string.discord_rpc_button2_url, R.string.discord_rpc_button2_url_hint,
                                    DiscordRpcSettings.getButton2Url(context),
                                    InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI, false, true,
                                    value -> {
                                        DiscordRpcSettings.putString(context, DiscordRpcSettings.KEY_BUTTON2_URL, value);
                                        warnIfButtonIncomplete(2);
                                    });
                            break;
                        case 14:
                            showPreview();
                            break;
                        case 15:
                            resetCustomization();
                            break;
                    }
                })
                .show();
    }

    private void showTextEditor(int titleRes, int hintRes, @NonNull String current, int inputType,
                                boolean showTemplateHelp, boolean urlField,
                                @NonNull Consumer<String> onSave) {
        Context context = requireContext();
        EditText editText = new EditText(context);
        editText.setHint(hintRes);
        editText.setText(current);
        editText.setInputType(inputType);
        editText.setSelection(editText.getText().length());
        AlertDialog.Builder builder = new AlertDialog.Builder(context)
                .setTitle(titleRes)
                .setView(editText)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, null);
        if (showTemplateHelp) builder.setMessage(R.string.discord_rpc_template_help);
        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String value = editText.getText().toString().trim();
            if (urlField && !value.isEmpty()) {
                // Normalize (assume https:// when no scheme was typed - the #1 cause of a
                // "saved but the button never shows up" report) and reject anything that
                // still isn't a usable http(s) link instead of silently storing it.
                String normalized = DiscordPresencePayload.buttonUrl(value);
                if (normalized == null) {
                    editText.setError(getString(R.string.discord_rpc_invalid_url));
                    return;
                }
                onSave.accept(normalized);
            } else {
                onSave.accept(value);
            }
            dialog.dismiss();
            Context ctx = getContext();
            if (ctx != null) {
                DiscordPresenceLifecycle.refresh();
                DiscordRpcManager.updatePresence(ctx);
            }
            updateVisibility();
        }));
        dialog.show();
    }

    /** Discord only shows a button when it has both a label and a link - tell the user
     * when they've only filled in one half, instead of leaving them to wonder why nothing
     * shows up in their Discord profile. */
    private void warnIfButtonIncomplete(int button) {
        Context context = getContext();
        if (context == null) return;
        String label = button == 1 ? DiscordRpcSettings.getButton1(context) : DiscordRpcSettings.getButton2(context);
        String url = button == 1 ? DiscordRpcSettings.getButton1Url(context) : DiscordRpcSettings.getButton2Url(context);
        if (label.trim().isEmpty() != url.trim().isEmpty()) {
            Toast.makeText(context, getString(R.string.discord_rpc_button_incomplete, button), Toast.LENGTH_LONG).show();
        }
    }

    private void showPreview() {
        Context context = requireContext();
        String version = "1.21.1";
        List<String> lines = new ArrayList<>();
        lines.add(render(DiscordRpcSettings.getDetails(context), "", version));
        lines.add(render(DiscordRpcSettings.getState(context), "", version));
        if (DiscordRpcSettings.isShowElapsed(context)) {
            lines.add(getString(R.string.discord_rpc_preview_elapsed));
        }
        String[] labels = {DiscordRpcSettings.getButton1(context), DiscordRpcSettings.getButton2(context)};
        String[] urls = {DiscordRpcSettings.getButton1Url(context), DiscordRpcSettings.getButton2Url(context)};
        for (int index = 0; index < labels.length; index++) {
            boolean shown = !labels[index].trim().isEmpty()
                    && DiscordPresencePayload.buttonUrl(urls[index]) != null;
            lines.add("[" + getString(index == 0 ? R.string.discord_rpc_button1 : R.string.discord_rpc_button2)
                    + (shown ? ": " + labels[index] + " -> " + urls[index]
                    : ": " + getString(R.string.discord_rpc_preview_button_hidden)) + "]");
        }
        List<String> visible = new ArrayList<>();
        for (String line : lines) {
            if (!line.trim().isEmpty()) visible.add(line);
        }
        new AlertDialog.Builder(context)
                .setTitle(R.string.discord_rpc_preview_title)
                .setMessage(String.join("\n", visible))
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private static String render(String template, String fallback, String version) {
        String text = template == null || template.trim().isEmpty() ? fallback : template;
        return text.replace("{version}", version).replace("{activity}", "Playing Minecraft");
    }

    private void showTypePicker() {
        Context context = requireContext();
        String[] values = {"0", "1", "2", "3", "5"};
        String[] labels = {
                getString(R.string.discord_rpc_type_playing),
                getString(R.string.discord_rpc_type_streaming),
                getString(R.string.discord_rpc_type_listening),
                getString(R.string.discord_rpc_type_watching),
                getString(R.string.discord_rpc_type_competing)
        };
        int selected = 0;
        String current = DiscordRpcSettings.getType(context);
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(current.trim())) selected = i;
        }
        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(R.string.discord_rpc_type)
                .setSingleChoiceItems(labels, selected, (d, which) -> {
                    DiscordRpcSettings.putString(context, DiscordRpcSettings.KEY_TYPE, values[which]);
                    d.dismiss();
                    DiscordPresenceLifecycle.refresh();
                    DiscordRpcManager.updatePresence(context);
                    updateVisibility();
                })
                .create();
        dialog.show();
    }

    private String typeLabel(@NonNull String value) {
        switch (value.trim()) {
            case "1":
                return getString(R.string.discord_rpc_type_streaming);
            case "2":
                return getString(R.string.discord_rpc_type_listening);
            case "3":
                return getString(R.string.discord_rpc_type_watching);
            case "5":
                return getString(R.string.discord_rpc_type_competing);
            default:
                return getString(R.string.discord_rpc_type_playing);
        }
    }

    private void resetCustomization() {
        Context context = requireContext();
        DiscordRpcSettings.resetAll(context);
        SwitchPreferenceCompat switchPreference = findPreference(DiscordRpcSettings.KEY_ENABLED);
        if (switchPreference != null) switchPreference.setChecked(true);
        DiscordPresenceLifecycle.refresh();
        DiscordRpcManager.updatePresence(context);
        updateVisibility();
        Toast.makeText(context, R.string.discord_rpc_reset_done, Toast.LENGTH_SHORT).show();
    }
}
