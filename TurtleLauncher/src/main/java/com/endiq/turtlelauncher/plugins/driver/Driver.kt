package com.endiq.turtlelauncher.plugins.driver

data class Driver(val driver: String, val path: String) {
    /** Only registered plugins need a nonblank name and native-library directory. */
    internal fun isValidPlugin(): Boolean = driver.isNotBlank() && path.isNotBlank()
}
