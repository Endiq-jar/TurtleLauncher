package app.endiq.turtlelauncher.feature.unpack

import app.endiq.turtlelauncher.R

enum class Jre(val jreName: String, val jrePath: String, val summary: Int) {
    JAVA_8("Internal-8", "components/jre8", R.string.jre_8_summary)
}
