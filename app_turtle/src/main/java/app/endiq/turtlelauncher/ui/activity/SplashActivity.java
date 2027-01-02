package app.endiq.turtlelauncher.ui.activity;

import android.animation.ValueAnimator;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.Nullable;

import java.util.Arrays;

import app.endiq.turtlelauncher.BaseActivity;
import app.endiq.turtlelauncher.LauncherActivity;
import app.endiq.turtlelauncher.MissingStorageActivity;
import app.endiq.turtlelauncher.R;
import app.endiq.turtlelauncher.TestStorageActivity;
import app.endiq.turtlelauncher.Tools;
import app.endiq.turtlelauncher.context.LauncherThemeManager;
import app.endiq.turtlelauncher.context.UiPreferences;
import app.endiq.turtlelauncher.prefs.LauncherPreferences;
import app.endiq.turtlelauncher.tasks.AsyncAssetManager;
import app.endiq.turtlelauncher.ui.view.AnimButton;
import app.endiq.turtlelauncher.utils.anim.TurtleTransitions;

/**
 * First-run onboarding screen (source SplashActivity design).
 *
 * Runs the launcher's existing first-launch work exactly like the previous
 * entry activity did (load preferences, unpack components and single files),
 * presents the onboarding steps on first run, then hands over to the launcher.
 * Returning users skip straight to the launcher after the same checks.
 */
public class SplashActivity extends BaseActivity {

    private boolean isStarted = false;
    private View root;
    private AnimButton startButton;
    private ProgressBar setupProgress;
    private ProgressBar extractionProgress;
    private TextView extractionStatus;
    private TextView setupPercent;
    private TextView setupProgressCount;
    private ExtractionOrbitView extractionOrbit;

    @Override
    public boolean setFullscreen() {
        return false;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Legacy storage permission flow (API 23–28), same as the old entry
        // activity: TestStorageActivity owns the request/retry dialogs and
        // runs the first-launch work itself once permission is granted.
        if (Build.VERSION.SDK_INT >= 23 && Build.VERSION.SDK_INT < 29
                && !TestStorageActivity.isStorageAllowed(this)) {
            startActivity(new Intent(this, TestStorageActivity.class));
            finish();
            return;
        }

        if (!Tools.checkStorageRoot(this)) {
            startActivity(new Intent(this, MissingStorageActivity.class));
            finish();
            return;
        }

        // Same first-launch work the old entry activity ran on every start:
        // initialize constants/preferences, then unpack components + files.
        LauncherPreferences.loadPreferences(this);
        AsyncAssetManager.unpackComponents(this);
        AsyncAssetManager.unpackSingleFiles(this);

        if (UiPreferences.isOnboardingDone(this)) {
            startActivity(new Intent(this, LauncherActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_splash);
        root = findViewById(R.id.splash_root);
        startButton = findViewById(R.id.start_button);
        setupProgress = findViewById(R.id.setup_progress);
        extractionProgress = findViewById(R.id.extraction_progress);
        extractionStatus = findViewById(R.id.extraction_status);
        setupPercent = findViewById(R.id.setup_percent);
        setupProgressCount = findViewById(R.id.setup_progress_count);
        extractionOrbit = findViewById(R.id.extraction_orbit);

        extractionProgress.setMax(100);
        extractionProgress.setProgress(0);
        extractionOrbit.setProgress(0f);

        if (root != null) {
            LauncherThemeManager.applyToView(root);
            root.post(() -> TurtleTransitions.stagger(Arrays.<View>asList(
                    findViewById(R.id.splash_logo),
                    findViewById(R.id.title_text),
                    findViewById(R.id.splash_text),
                    findViewById(R.id.onboarding_art_card),
                    findViewById(R.id.onboarding_status_card),
                    startButton), 45L));
        }

        startButton.setOnClickListener(v -> {
            if (isStarted) {
                return;
            }
            isStarted = true;
            startButton.setEnabled(false);
            startButton.setAlpha(0.86f);
            startButton.setText(R.string.splash_onboarding_starting);
            setupProgress.setVisibility(View.VISIBLE);
            extractionStatus.setText(R.string.splash_onboarding_status_finishing);

            ValueAnimator animator = ValueAnimator.ofInt(0, 100);
            animator.setDuration(650L);
            animator.addUpdateListener(animation -> {
                int percent = (Integer) animation.getAnimatedValue();
                extractionProgress.setProgress(percent);
                setupPercent.setText(getString(R.string.splash_onboarding_progress_percent, percent));
                setupProgressCount.setText(getString(R.string.splash_onboarding_progress_count, 1, 1));
                extractionOrbit.setProgress(percent / 100f);
            });
            animator.start();
            root.postDelayed(this::toMain, 700L);
        });
    }

    private void toMain() {
        UiPreferences.setOnboardingDone(this, true);
        extractionStatus.setText(R.string.splash_onboarding_status_complete);
        setupProgress.setVisibility(View.GONE);
        extractionProgress.setProgress(100);
        setupPercent.setText(getString(R.string.splash_onboarding_progress_percent, 100));
        extractionOrbit.setProgress(1f);
        root.animate().alpha(0f).setDuration(260).withEndAction(() -> {
            startActivity(new Intent(this, LauncherActivity.class));
            finish();
        }).start();
    }
}
