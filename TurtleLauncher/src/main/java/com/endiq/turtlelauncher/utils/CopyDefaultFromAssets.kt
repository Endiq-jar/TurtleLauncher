package com.endiq.turtlelauncher.utils

import android.content.Context
import com.endiq.turtlelauncher.utils.path.PathManager
import net.endiq.launcher.Tools
import java.io.IOException


class CopyDefaultFromAssets {
    companion object {
        @JvmStatic
        @Throws(IOException::class)
        fun copyFromAssets(context: Context?) {
            // Seed each built-in layout independently. Existing profiles can already contain
            // custom layouts while still missing the launcher default; testing whether the
            // whole directory is empty would leave those installs without a usable default.
            Tools.copyAssetFile(context, "default.json", PathManager.DIR_CTRLMAP_PATH, false)
            Tools.copyAssetFile(
                context,
                "turtle_control_presets/survival.json",
                PathManager.DIR_CTRLMAP_PATH,
                "Survival.json",
                false,
            )
        }
    }
}
