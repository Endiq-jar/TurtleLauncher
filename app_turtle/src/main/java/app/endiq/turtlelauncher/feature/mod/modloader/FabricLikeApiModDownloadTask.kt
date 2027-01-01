package app.endiq.turtlelauncher.feature.mod.modloader

import com.endiq.mcgui.ProgressLayout
import app.endiq.turtlelauncher.R
import app.endiq.turtlelauncher.feature.download.item.VersionItem
import app.endiq.turtlelauncher.feature.version.install.InstallTask
import app.endiq.turtlelauncher.utils.path.PathManager
import app.endiq.turtlelauncher.Tools
import app.endiq.turtlelauncher.progresskeeper.ProgressKeeper
import app.endiq.turtlelauncher.utils.DownloadUtils
import java.io.File

class FabricLikeApiModDownloadTask(private val fileName: String, private val versionItem: VersionItem) : InstallTask, Tools.DownloaderFeedback {
    @Throws(Exception::class)
    override fun run(customName: String): File {
        ProgressKeeper.submitProgress(ProgressLayout.INSTALL_RESOURCE, 0, R.string.mod_download_progress, versionItem.fileName)
        val destinationFile = File(PathManager.DIR_CACHE, "$fileName.jar")
        DownloadUtils.downloadFileMonitored(versionItem.fileUrl, destinationFile, ByteArray(8192), this)
        ProgressLayout.clearProgress(ProgressLayout.INSTALL_RESOURCE)
        return destinationFile
    }

    override fun updateProgress(curr: Long, max: Long) {
        val progress100 = ((curr.toFloat() / max.toFloat()) * 100f).toInt()
        ProgressKeeper.submitProgress(ProgressLayout.INSTALL_RESOURCE, progress100, R.string.mod_download_progress, versionItem.fileName)
    }
}