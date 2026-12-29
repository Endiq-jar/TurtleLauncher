package com.endiq.turtlelauncher.probe;

import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.endiq.turtlelauncher.event.sticky.MinecraftVersionValueEvent;
import com.endiq.turtlelauncher.feature.customprofilepath.ProfilePathHome;
import com.endiq.turtlelauncher.feature.version.Version;
import com.endiq.turtlelauncher.feature.version.VersionConfig;
import com.endiq.turtlelauncher.launch.LaunchGame;

import net.endiq.launcher.JMinecraftVersionList;
import net.endiq.launcher.Tools;
import net.endiq.launcher.tasks.AsyncMinecraftDownloader;
import net.endiq.launcher.tasks.MinecraftDownloader;

import org.greenrobot.eventbus.EventBus;

import java.io.File;
import java.util.concurrent.TimeUnit;

/** Debug-only end-to-end install and launch of the current Mojang latest release. */
public final class MinecraftLatestProbeActivity extends AppCompatActivity {
    private static final String TAG = "MinecraftLatestProbe";
    private volatile boolean started;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        TextView status = new TextView(this);
        status.setText("Preparing the latest Minecraft release probe…");
        status.setTextSize(20f);
        status.setPadding(32, 32, 32, 32);
        setContentView(status);

        new Thread(() -> runProbe(status), "MinecraftLatestProbe").start();
    }

    private void runProbe(TextView status) {
        try {
            JMinecraftVersionList list = waitForVersionList();
            String latestId = list.latest == null ? null : list.latest.get("release");
            if (latestId == null || latestId.trim().isEmpty()) {
                throw new IllegalStateException("Mojang's version list has no latest release ID");
            }
            JMinecraftVersionList.Version metadata = AsyncMinecraftDownloader.getListedVersion(latestId);
            if (metadata == null) {
                throw new IllegalStateException("Latest release " + latestId + " has no version metadata");
            }
            if (Tools.resolveLwjglMode(metadata) != Tools.LwjglMode.NEW_SDL) {
                throw new IllegalStateException(
                        "Latest release " + latestId + " is not SDL-based; this probe specifically guards Minecraft 26.3+"
                );
            }
            Log.i(TAG, "PROBE_LATEST_VERSION=" + latestId);
            update(status, "Downloading Minecraft " + latestId + "…");

            new MinecraftDownloader().start(metadata, latestId, new AsyncMinecraftDownloader.DoneListener() {
                @Override
                public void onDownloadDone() {
                    try {
                        File versionDir = new File(ProfilePathHome.getVersionsHome(), latestId);
                        File versionJson = new File(versionDir, latestId + ".json");
                        if (!versionJson.isFile() || versionJson.length() == 0L) {
                            throw new IllegalStateException("Minecraft download finished without " + versionJson);
                        }
                        VersionConfig config = VersionConfig.parseConfig(versionDir);
                        // Use the standard bundled GLES renderer on the disposable AVD, rather
                        // than a renderer selected on the developer's personal device.
                        config.setRenderer("acaf8100-bbaf-4d68-b30d-38bf42fcd640");
                        config.saveWithThrowable();
                        Version version = new Version(
                                ProfilePathHome.getVersionsHome(),
                                versionDir.getAbsolutePath(),
                                config,
                                true
                        );
                        version.setOfflineAccountLogin(true);
                        Log.i(TAG, "PROBE_LATEST_INSTALL_COMPLETE=" + latestId);
                        update(status, "Launching Minecraft " + latestId + "…");
                        Log.i(TAG, "PROBE_LATEST_LAUNCH_REQUESTED=" + latestId);
                        // The normal launcher enters preLaunch from its UI thread. Downloader
                        // callbacks run on a worker, so preserve that contract in this probe.
                        runOnUiThread(() -> {
                            try {
                                LaunchGame.preLaunch(MinecraftLatestProbeActivity.this, version);
                            } catch (Throwable launchError) {
                                fail(launchError);
                            }
                        });
                    } catch (Throwable error) {
                        fail(error);
                    }
                }

                @Override
                public void onDownloadFailed(Throwable error) {
                    fail(error);
                }
            });
        } catch (Throwable error) {
            fail(error);
        }
    }

    private JMinecraftVersionList waitForVersionList() throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.MINUTES.toNanos(3);
        while (System.nanoTime() < deadline) {
            MinecraftVersionValueEvent event = EventBus.getDefault()
                    .getStickyEvent(MinecraftVersionValueEvent.class);
            if (event != null && event.getList() != null && event.getList().latest != null) {
                return event.getList();
            }
            Thread.sleep(500L);
        }
        throw new IllegalStateException("Launcher did not load Mojang's version manifest within 3 minutes");
    }

    private void update(TextView status, String message) {
        runOnUiThread(() -> status.setText(message));
    }

    private void fail(Throwable error) {
        if (started) return;
        started = true;
        Log.e(TAG, "PROBE_LATEST_FAILED", error);
        runOnUiThread(() -> {
            TextView failure = new TextView(this);
            failure.setText("Minecraft latest-version probe failed: " + error);
            failure.setPadding(32, 32, 32, 32);
            setContentView(failure);
        });
    }
}
