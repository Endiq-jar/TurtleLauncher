package app.endiq.turtlelauncher.lifecycle;

import static app.endiq.turtlelauncher.MainActivity.INTENT_VERSION;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;

import androidx.annotation.NonNull;

import com.endiq.mcgui.ProgressLayout;
import app.endiq.turtlelauncher.R;
import app.endiq.turtlelauncher.context.ContextExecutor;
import app.endiq.turtlelauncher.feature.mod.parser.ModChecker;
import app.endiq.turtlelauncher.feature.mod.parser.ModInfo;
import app.endiq.turtlelauncher.feature.mod.parser.ModParser;
import app.endiq.turtlelauncher.feature.mod.parser.ModParserListener;
import app.endiq.turtlelauncher.feature.version.Version;
import app.endiq.turtlelauncher.setting.AllSettings;

import app.endiq.turtlelauncher.MainActivity;
import app.endiq.turtlelauncher.Tools;
import app.endiq.turtlelauncher.progresskeeper.ProgressKeeper;
import app.endiq.turtlelauncher.tasks.AsyncMinecraftDownloader;
import app.endiq.turtlelauncher.utils.NotificationUtils;

import java.io.File;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public class ContextAwareDoneListener implements AsyncMinecraftDownloader.DoneListener, ContextExecutorTask {
    private final String mErrorString;
    private final Version mVersion;

    public ContextAwareDoneListener(Context baseContext, Version version) {
        this.mErrorString = baseContext.getString(R.string.mc_download_failed);
        this.mVersion = version;
    }

    private Intent createGameStartIntent(Context context) {
        Intent mainIntent = new Intent(context, MainActivity.class);
        mainIntent.putExtra(INTENT_VERSION, mVersion);
        mainIntent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return mainIntent;
    }

    private void executeTask() {
        ProgressKeeper.waitUntilDone(() -> ContextExecutor.executeTask(this));
    }

    @Override
    public void onDownloadDone() {
        AtomicInteger progressCount = new AtomicInteger(0);
        ModParser.checkAllMods(mVersion, new ModParserListener() {
            @Override
            public void onProgress(@NonNull ModInfo recentlyParsedModInfo, int totalFileCount) {
                int i = progressCount.incrementAndGet();
                int percent = totalFileCount > 0 ? i * 100 / totalFileCount : 100;
                ProgressLayout.setProgress(ProgressLayout.CHECKING_MODS, percent,
                        R.string.mod_check_progress_message, i, totalFileCount);
            }

            @Override
            public void onParseEnded(@NonNull List<? extends ModInfo> modInfoList) {
                ProgressLayout.clearProgress(ProgressLayout.CHECKING_MODS);
                File modsFolder = new File(mVersion.getGameDir(), "mods");
                File[] modFiles = modsFolder.listFiles();
                boolean hasModJars = modFiles != null &&
                        java.util.Arrays.stream(modFiles)
                                .anyMatch(file -> file.isFile() && file.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".jar"));
                if (modInfoList.isEmpty() && !hasModJars) executeTask();
                else {
                    ContextExecutor.executeTaskWithAllContext(context ->
                        app.endiq.turtlelauncher.feature.mod.ModAutoMaintenance.runForVersion(
                            context, mVersion, modInfoList, () ->
                                new ModChecker().check(context, modInfoList, mVersion, modCheckResult -> {
                                    mVersion.setModCheckResult(modCheckResult);
                                    executeTask();
                                    return null;
                                })
                        )
                    );
                }
            }
        });
    }

    @Override
    public void onDownloadFailed(Throwable throwable) {
        Tools.showErrorRemote(mErrorString, throwable);
    }

    @Override
    public void executeWithActivity(Activity activity) {
        try {
            Intent gameStartIntent = createGameStartIntent(activity);
            app.endiq.turtlelauncher.task.TaskExecutors.setGameSessionActive(true);
            app.endiq.turtlelauncher.feature.turtle.BackgroundServiceManager.onGameSessionStart(activity);
            app.endiq.turtlelauncher.feature.shizuku.ShizukuActions.applyBeforeLaunchIfEnabled();
            activity.startActivity(gameStartIntent);
            if (AllSettings.getQuitLauncher().getValue()) {
                activity.finish();
                android.os.Process.killProcess(android.os.Process.myPid()); //You should kill yourself, NOW!
            }
        } catch (Throwable e) {
            Tools.showError(activity.getBaseContext(), e);
        }
    }

    @Override
    public void executeWithApplication(Context context) {
        Intent gameStartIntent = createGameStartIntent(context);
        // Since the game is a separate process anyway, it does not matter if it gets invoked
        // from somewhere other than the launcher activity.
        // The only problem may arise if the launcher starts doing something when the user starts the notification.
        // So, the notification is automatically removed once there are tasks ongoing in the ProgressKeeper
        NotificationUtils.sendBasicNotification(context,
                R.string.notif_download_finished,
                R.string.notif_download_finished_desc,
                gameStartIntent,
                NotificationUtils.PENDINGINTENT_CODE_GAME_START,
                NotificationUtils.NOTIFICATION_ID_GAME_START
        );
        // You should keep yourself safe, NOW!
        // otherwise android does weird things...
    }
}
