package app.endiq.turtlelauncher.ui.fragment.download.addon

import app.endiq.turtlelauncher.R
import app.endiq.turtlelauncher.feature.mod.modloader.FabricLikeUtils

class DownloadQuiltFragment : DownloadFabricLikeFragment(FabricLikeUtils.QUILT_UTILS, R.drawable.ic_quilt) {
    companion object {
        const val TAG: String = "DownloadQuiltFragment"
    }
}