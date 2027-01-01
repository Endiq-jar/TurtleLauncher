package app.endiq.turtlelauncher.ui.fragment.download.resource

import app.endiq.turtlelauncher.context.TurtleToast
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.fragment.app.Fragment
import app.endiq.turtlelauncher.R
import app.endiq.turtlelauncher.context.ContextExecutor
import app.endiq.turtlelauncher.feature.download.enums.Classify
import app.endiq.turtlelauncher.feature.download.install.UnpackWorldZipHelper
import app.endiq.turtlelauncher.feature.download.platform.AbstractPlatformHelper.Companion.getWorldPath
import app.endiq.turtlelauncher.feature.download.utils.CategoryUtils
import app.endiq.turtlelauncher.task.Task
import app.endiq.turtlelauncher.task.TaskExecutors
import app.endiq.turtlelauncher.utils.ZHTools
import app.endiq.turtlelauncher.utils.file.FileTools
import app.endiq.turtlelauncher.Tools
import app.endiq.turtlelauncher.contracts.OpenDocumentWithExtension

class WorldDownloadFragment(parentFragment: Fragment? = null) : AbstractResourceDownloadFragment(
    parentFragment,
    Classify.WORLD,
    CategoryUtils.getWorldCategory(),
    false
) {
    private var openDocumentLauncher: ActivityResultLauncher<Any>? = null

    /**
     * Modrinth has no world/archive project type, but CurseForge does (classId 17). So the
     * tab is only "search unavailable" while Modrinth is the selected platform - picking
     * CurseForge in the platform spinner runs a real search instead. The
     * "install from local .zip" button stays available either way.
     */
    override fun remoteSearchUnavailableMessage(): Int = R.string.download_world_remote_unavailable

    override fun isRemoteSearchSupported(platform: app.endiq.turtlelauncher.feature.download.enums.Platform): Boolean =
        platform == app.endiq.turtlelauncher.feature.download.enums.Platform.CURSEFORGE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openDocumentLauncher = registerForActivityResult(OpenDocumentWithExtension("zip")) { uris: List<Uri>? ->
            uris?.let { uriList ->
                uriList[0].let { result ->
                    val dialog = ZHTools.showTaskRunningDialog(requireContext())
                    Task.runTask {
                        val worldFile = FileTools.copyFileInBackground(requireContext(), result, getWorldPath().absolutePath)
                        runCatching {
                            UnpackWorldZipHelper.unpackFile(worldFile, getWorldPath())
                        }.getOrElse {
                            ContextExecutor.showToast(R.string.download_install_unpack_world_error, Toast.LENGTH_SHORT)
                        }
                    }.onThrowable { e ->
                        Tools.showErrorRemote(e)
                    }.finallyTask(TaskExecutors.getAndroidUI()) {
                        dialog.dismiss()
                    }.execute()
                }
            }
        }
    }

    override fun initInstallButton(installButton: Button) {
        installButton.setOnClickListener {
            val suffix = ".zip"
            TurtleToast.make(
                requireActivity(),
                String.format(getString(R.string.file_add_file_tip), suffix),
                Toast.LENGTH_SHORT
            ).show()
            openDocumentLauncher?.launch(suffix)
        }
    }
}