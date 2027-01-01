package app.endiq.turtlelauncher.feature.download

import androidx.lifecycle.ViewModel
import app.endiq.turtlelauncher.feature.download.item.InfoItem
import app.endiq.turtlelauncher.feature.download.platform.AbstractPlatformHelper


class InfoViewModel : ViewModel() {
    var platformHelper: AbstractPlatformHelper? = null
    var infoItem: InfoItem? = null
}