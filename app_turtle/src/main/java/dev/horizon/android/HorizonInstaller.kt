package dev.horizon.android

// Ported from ashmeet-op/Hyper_Launcher_v3 (same package, same JNI contract, near-verbatim) -
// loads libhorizon_android.so (jniLibs/arm64-v8a) and drives its install-time native methods.
// The engine itself and this contract are external to TurtleLauncher; this is the thin Kotlin
// side of it, not something TurtleLauncher implements.
//
// The library is loaded in an init block rather than a companion lazy so that a build without
// this ABI's engine fails once, here, and is queryable through isAvailable() - see
// launch/horizon/HorizonUtils.launchHorizon, which refuses to start a session it cannot host.
@Suppress("KotlinJniMissingFunction")
object HorizonInstaller {
    /** False when libhorizon_android.so is missing or could not be loaded on this device. */
    private val loaded: Boolean = try {
        System.loadLibrary("horizon_android")
        true
    } catch (error: Throwable) {
        android.util.Log.e("HorizonInstaller", "libhorizon_android.so is unavailable", error)
        false
    }

    const val STAGE_COUNT: Int = 6

    /** Whether the engine library loaded; never throws, safe to call before anything else. */
    @JvmStatic
    fun isAvailable(): Boolean = loaded

    fun isReady(home: String?): Boolean {
        return loaded && nativeReady(home)
    }

    fun install(home: String?, cache: String?, listener: Listener?): String? {
        if (!loaded) return "The Horizon engine is not available for this device"
        return nativeInstall(home, cache, listener)
    }

    private external fun nativeReady(home: String?): Boolean

    private external fun nativeInstall(home: String?, cache: String?, listener: Listener?): String?

    interface Listener {
        fun onProgress(stageIndex: Int, label: String?, done: Long, total: Long)
    }
}
