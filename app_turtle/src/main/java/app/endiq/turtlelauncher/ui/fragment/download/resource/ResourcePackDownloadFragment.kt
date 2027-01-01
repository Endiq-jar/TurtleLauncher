package app.endiq.turtlelauncher.ui.fragment.download.resource

import app.endiq.turtlelauncher.context.TurtleToast
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.fragment.app.Fragment
import app.endiq.turtlelauncher.R
import app.endiq.turtlelauncher.feature.download.enums.Classify
import app.endiq.turtlelauncher.feature.download.platform.AbstractPlatformHelper.Companion.getResourcePackPath
import app.endiq.turtlelauncher.feature.download.utils.CategoryUtils
import app.endiq.turtlelauncher.task.Task
import app.endiq.turtlelauncher.task.TaskExecutors
import app.endiq.turtlelauncher.utils.ZHTools
import app.endiq.turtlelauncher.utils.file.FileTools
import app.endiq.turtlelauncher.Tools
import app.endiq.turtlelauncher.contracts.OpenDocumentWithExtension

class ResourcePackDownloadFragment(parentFragment: Fragment? = null) : AbstractResourceDownloadFragment(
    parentFragment,
    Classify.RESOURCE_PACK,
    CategoryUtils.getResourcePackCategory(),
    false
) {
    private var openDocumentLauncher: ActivityResultLauncher<Any>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openDocumentLauncher = registerForActivityResult(OpenDocumentWithExtension("zip", true)) { uris: List<Uri>? ->
            uris?.let { uriList ->
                val dialog = ZHTools.showTaskRunningDialog(requireContext())
                Task.runTask {
                    uriList.forEach { uri ->
                        FileTools.copyFileInBackground(requireActivity(), uri, getResourcePackPath().absolutePath)
                    }
                }.onThrowable { e ->
                    Tools.showErrorRemote(e)
                }.finallyTask(TaskExecutors.getAndroidUI()) {
                    dialog.dismiss()
                }.execute()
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