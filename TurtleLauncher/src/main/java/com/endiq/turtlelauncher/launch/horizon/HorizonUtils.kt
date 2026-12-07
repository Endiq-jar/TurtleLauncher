package com.endiq.turtlelauncher.launch.horizon

import android.content.Context
import android.content.Intent
import com.endiq.turtlelauncher.launch.starling.StarlingUtils

/**
 * Legacy entry point for the bundled native (Rust) engine, now branded **Starling**.
 *
 * Starling (github.com/starling-client/starling) is the successor/fork of Horizon Android — an
 * Android port of the Horizon Rust rewrite of Minecraft: Java Edition 26.3. Starling's own
 * Android app keeps the identical native contract this host integrates (`dev.horizon.android
 * .HorizonActivity`, `libhorizon_android.so`, the same `HYPER_HORIZON_*` / `HORIZON_*` hand-off
 * environment). The engine itself and its JNI install contract are unchanged; only the
 * launcher-facing branding moved from Horizon to Starling.
 *
 * This object is retained as a thin, source-compatible shim so existing callers (LaunchGame,
 * LauncherActivity, VersionConfigFragment) keep compiling. All real work — and the canonical
 * implementation — now lives in [StarlingUtils], which recognises both the new `starling`
 * sentinel and the legacy `horizon` sentinel so saved configs continue to launch.
 */
object HorizonUtils {
    private const val TAG = "HorizonUtils"

    /** Sentinel stored in [com.endiq.turtlelauncher.feature.version.VersionConfig]'s javaDir field. */
    const val HORIZON_RUNTIME = StarlingUtils.STARLING_RUNTIME

    /** True when this config's runtime is the Starling/Horizon engine sentinel (never a JVM path). */
    @JvmStatic
    fun isHorizonRuntime(config: com.endiq.turtlelauncher.feature.version.VersionConfig?): Boolean =
        StarlingUtils.isStarlingRuntime(config)

    @JvmStatic
    fun isHorizonVersion(version: com.endiq.turtlelauncher.feature.version.Version?): Boolean =
        StarlingUtils.isStarlingVersion(version)

    /**
     * Unpacks the bundled engine data ahead of the first Play press. Delegates to
     * [StarlingUtils.prepareInBackground].
     */
    @JvmStatic
    fun prepareInBackground(context: Context) =
        StarlingUtils.prepareInBackground(context)

    /** Installs (if needed) and launches the Starling engine. Delegates to [StarlingUtils.launchStarling]. */
    @JvmStatic
    @JvmOverloads
    fun launchHorizon(
        context: Context,
        version: com.endiq.turtlelauncher.feature.version.Version,
        configureIntent: ((Intent) -> Unit)? = null,
    ) = StarlingUtils.launchStarling(context, version, configureIntent)
}
