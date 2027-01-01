package app.endiq.turtlelauncher.ui.fragment.download.resource

import app.endiq.turtlelauncher.context.TurtleToast
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.fragment.app.Fragment
import app.endiq.turtlelauncher.R
import app.endiq.turtlelauncher.feature.download.enums.Classify
import app.endiq.turtlelauncher.feature.download.enums.Platform
import app.endiq.turtlelauncher.feature.download.platform.AbstractPlatformHelper.Companion.getShaderPackPath
import app.endiq.turtlelauncher.feature.download.utils.CategoryUtils
import app.endiq.turtlelauncher.renderer.CurrentRenderer
import app.endiq.turtlelauncher.task.Task
import app.endiq.turtlelauncher.task.TaskExecutors
import app.endiq.turtlelauncher.utils.ZHTools
import app.endiq.turtlelauncher.utils.file.FileTools
import app.endiq.turtlelauncher.Tools
import app.endiq.turtlelauncher.contracts.OpenDocumentWithExtension

class ShaderPackDownloadFragment(parentFragment: Fragment? = null) : AbstractResourceDownloadFragment(
    parentFragment,
    Classify.SHADER_PACK,
    CategoryUtils.getShaderPackCategory(),
    false,
    Platform.MODRINTH
) {
    private var openDocumentLauncher: ActivityResultLauncher<Any>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openDocumentLauncher = registerForActivityResult(OpenDocumentWithExtension("zip", true)) { uris: List<Uri>? ->
            uris?.let { uriList ->
                val dialog = ZHTools.showTaskRunningDialog(requireContext())
                Task.runTask {
                    uriList.forEach { uri ->
                        FileTools.copyFileInBackground(requireActivity(), uri, getShaderPackPath().absolutePath)
                    }
                }.onThrowable { e ->
                    Tools.showErrorRemote(e)
                }.finallyTask(TaskExecutors.getAndroidUI()) {
                    dialog.dismiss()
                }.execute()
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // Downloading a shader pack is only half the job: it renders only under a
        // renderer that supports shaders (VirGL / Zink / MobileGlues). Without this
        // the pack downloads "successfully" and then does nothing in game, which
        // reads as a broken download. download_shader_pack_renderer_warning existed
        // but was never shown anywhere.
        if (!CurrentRenderer.supportsShaderPacks(requireContext())) {
            showWarningBanner(
                getString(
                    R.string.download_shader_pack_renderer_warning,
                    CurrentRenderer.name(requireContext())
                )
            )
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