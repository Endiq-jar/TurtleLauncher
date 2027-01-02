package app.endiq.turtlelauncher.ui.activity;

import android.content.ComponentCallbacks2;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import app.endiq.turtlelauncher.context.AccessibilityHelper;
import app.endiq.turtlelauncher.context.BrandFont;
import app.endiq.turtlelauncher.context.ContextExecutor;
import app.endiq.turtlelauncher.context.LocaleHelper;
import app.endiq.turtlelauncher.event.single.LauncherIgnoreNotchEvent;
import app.endiq.turtlelauncher.feature.accounts.AccountsManager;
import app.endiq.turtlelauncher.feature.customprofilepath.ProfilePathManager;
import app.endiq.turtlelauncher.feature.log.Logging;
import app.endiq.turtlelauncher.plugins.PluginLoader;
import app.endiq.turtlelauncher.renderer.Renderers;
import app.endiq.turtlelauncher.setting.AllSettings;
import app.endiq.turtlelauncher.task.TaskExecutors;
import app.endiq.turtlelauncher.utils.StoragePermissionsUtils;

import app.endiq.turtlelauncher.MissingStorageActivity;
import app.endiq.turtlelauncher.Tools;

import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;

public abstract class BaseActivity extends AppCompatActivity {

    private static final long PERMISSION_RECHECK_DEBOUNCE_MS = 1500L;
    private long lastPermissionCheckElapsedMs = -PERMISSION_RECHECK_DEBOUNCE_MS;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(AccessibilityHelper.wrapContext(LocaleHelper.Companion.setLocale(newBase)));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LocaleHelper.Companion.setLocale(this);
        AccessibilityHelper.applyHighContrastOverlay(this);
        AccessibilityHelper.applyFontFamilyOverride(this);
        Tools.setFullscreen(this);
        Tools.updateWindowSize(this);

        checkStoragePermissions(true);
        // Load the renderer.
        Renderers.INSTANCE.init(false);
        // Load the plugin.
        PluginLoader.loadAllPlugins(this, false);
        // Refresh the game path.
        ProfilePathManager.INSTANCE.refreshPath();
    }

    @Override
    public void setContentView(int layoutResID) {
        super.setContentView(layoutResID);
        applyBrandFontToContent();
    }

    @Override
    public void setContentView(View view) {
        super.setContentView(view);
        applyBrandFontToContent();
    }

    @Override
    public void setContentView(View view, android.view.ViewGroup.LayoutParams params) {
        super.setContentView(view, params);
        applyBrandFontToContent();
    }

    /** Stamp the brand font (04b_30, loaded from assets) onto every TextView in the content view. */
    private void applyBrandFontToContent() {
        View root = getWindow().getDecorView();
        if (root != null) {
            BrandFont.applyTo(this, root);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        ContextExecutor.setActivity(this);
        if (!Tools.checkStorageRoot(this)) {
            startActivity(new Intent(this, MissingStorageActivity.class));
            finish();
            return;
        }

        checkStoragePermissions(false);

        TaskExecutors.getDefault().execute(AccountsManager.INSTANCE::reload);
    }

    @Override
    protected void onPostResume() {
        super.onPostResume();
        Tools.setFullscreen(this);
        Tools.ignoreNotch(shouldIgnoreNotch(),this);
        // Install the shared list motion on activity-level lists (Splash, Launcher) and
        // on any fragment lists whose view was created after BaseFragment.onStart().
        app.endiq.turtlelauncher.utils.anim.TurtleTransitions.installMotion(getWindow().getDecorView());
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        Tools.getDisplayMetrics(this);
    }

    @Override
    protected void onStart() {
        super.onStart();
        EventBus.getDefault().register(this);
    }

    @Override
    protected void onStop() {
        super.onStop();
        EventBus.getDefault().unregister(this);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) Tools.setFullscreen(this);
    }

    @Override
    public void onMultiWindowModeChanged(boolean isInMultiWindowMode, @NonNull Configuration newConfig) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig);
        Tools.setFullscreen(this);
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            Logging.w("BaseActivity", getClass().getSimpleName() + " received onTrimMemory(" + level + ")");
        }
    }

    @Subscribe
    public void event(LauncherIgnoreNotchEvent event) {
        Tools.ignoreNotch(shouldIgnoreNotch(),this);
    }

    /** @return Whether or not the notch should be ignored */
    public boolean shouldIgnoreNotch() {
        return AllSettings.getIgnoreNotchLauncher().getValue();
    }

    private void checkStoragePermissions(boolean force) {
        if (force) {
            lastPermissionCheckElapsedMs = SystemClock.elapsedRealtime();
            StoragePermissionsUtils.checkPermissions(this);
            return;
        }

        long now = SystemClock.elapsedRealtime();
        if (now - lastPermissionCheckElapsedMs < PERMISSION_RECHECK_DEBOUNCE_MS) return;
        lastPermissionCheckElapsedMs = now;

        TaskExecutors.getDefault().execute(() -> StoragePermissionsUtils.checkPermissions(this));
    }
}
