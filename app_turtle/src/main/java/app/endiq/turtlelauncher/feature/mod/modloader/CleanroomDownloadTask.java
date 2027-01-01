package app.endiq.turtlelauncher.feature.mod.modloader;

import androidx.annotation.NonNull;

import com.endiq.mcgui.ProgressLayout;
import app.endiq.turtlelauncher.R;
import app.endiq.turtlelauncher.feature.version.install.InstallTask;
import app.endiq.turtlelauncher.utils.path.PathManager;

import app.endiq.turtlelauncher.Tools;
import app.endiq.turtlelauncher.modloaders.CleanroomUtils;
import app.endiq.turtlelauncher.progresskeeper.ProgressKeeper;
import app.endiq.turtlelauncher.utils.DownloadUtils;

import java.io.File;

public class CleanroomDownloadTask implements InstallTask, Tools.DownloaderFeedback {
    private final String mVersion;
    private final String mDownloadUrl;

    public CleanroomDownloadTask(String cleanroomVersion) {
        this.mVersion = cleanroomVersion;
        this.mDownloadUrl = CleanroomUtils.getInstallerUrl(cleanroomVersion);
    }

    @Override
    public File run(@NonNull String customName) throws Exception {
        ProgressKeeper.submitProgress(ProgressLayout.INSTALL_RESOURCE, 0, R.string.mod_download_progress, mVersion);
        File destinationFile = new File(PathManager.DIR_CACHE, "cleanroom-installer.jar");
        byte[] buffer = new byte[8192];
        DownloadUtils.downloadFileMonitored(mDownloadUrl, destinationFile, buffer, this);
        ProgressLayout.clearProgress(ProgressLayout.INSTALL_RESOURCE);
        return destinationFile;
    }

    @Override
    public void updateProgress(long curr, long max) {
        int progress100 = (int) (((float) curr / (float) max) * 100f);
        ProgressKeeper.submitProgress(ProgressLayout.INSTALL_RESOURCE, progress100, R.string.mod_download_progress, mVersion);
    }
}
