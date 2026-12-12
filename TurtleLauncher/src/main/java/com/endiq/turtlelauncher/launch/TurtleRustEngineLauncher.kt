package com.endiq.turtlelauncher.launch

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import com.endiq.turtlelauncher.feature.log.Logging
import com.endiq.turtlelauncher.feature.version.Version
import java.io.File

/** Routes Minecraft 26.3 to the build-time Horizon Android Rust engine when this device can run it. */
object TurtleRustEngineLauncher {
    private const val NATIVE_VERSION = "26.3"
    private const val NATIVE_ACTIVITY = "com.lukagejak.horizon.HorizonActivity"
    private const val MIN_VULKAN_VERSION = 0x00401000
    private const val MIN_ANDROID_API = 29

    /**
     * Starts the native 26.3 client and returns true when ownership of the launch was handed off.
     * Unsupported devices keep using TurtleLauncher's normal JVM path.
     */
    @JvmStatic
    fun launchIfSupported(context: Context, version: Version): Boolean {
        val versionName = version.getVersionName()
        if (versionName != NATIVE_VERSION && !versionName.startsWith("$NATIVE_VERSION-")) return false
        if (!supportsThisDevice(context)) return false

        val intent = Intent().setClassName(context.packageName, NATIVE_ACTIVITY)
            .putExtra("turtle.minecraft.version", NATIVE_VERSION)
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        return try {
            context.startActivity(intent)
            true
        } catch (error: Exception) {
            Logging.e("TurtleRustEngine", "Could not start the native $NATIVE_VERSION client; using JVM launch", error)
            false
        }
    }

    private fun supportsThisDevice(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < MIN_ANDROID_API || !Process.is64Bit()) return false
        if (Build.SUPPORTED_ABIS.firstOrNull() != "arm64-v8a") return false
        val hasVulkan11 = context.packageManager.hasSystemFeature(
            PackageManager.FEATURE_VULKAN_HARDWARE_VERSION,
            MIN_VULKAN_VERSION,
        )
        if (!hasVulkan11) return false
        return File(context.applicationInfo.nativeLibraryDir, "libhorizon.so").isFile
    }
}
