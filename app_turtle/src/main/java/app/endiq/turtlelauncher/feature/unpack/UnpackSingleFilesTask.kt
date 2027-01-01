package app.endiq.turtlelauncher.feature.unpack

import android.content.Context
import app.endiq.turtlelauncher.feature.log.Logging.e
import app.endiq.turtlelauncher.utils.CopyDefaultFromAssets.Companion.copyFromAssets
import app.endiq.turtlelauncher.utils.path.PathManager
import app.endiq.turtlelauncher.Tools

class UnpackSingleFilesTask(val context: Context) : AbstractUnpackTask() {
    override fun isNeedUnpack(): Boolean = true

    override fun run() {
        runCatching {
            copyFromAssets(context)
            BundledCosmeticAssets.unpackIfNeeded(context)
            Tools.copyAssetFile(context, "resolv.conf", PathManager.DIR_DATA, false)
        }.getOrElse { e("AsyncAssetManager", "Failed to unpack critical components !") }
    }
}