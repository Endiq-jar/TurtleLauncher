package dev.horizon.android

// Ported from ashmeet-op/Hyper_Launcher_v3 (same package, same JNI contract, near-verbatim) -
// loads libhorizon_android.so (jniLibs/arm64-v8a) and drives its install-time native methods.
// The engine itself and this contract are external to TurtleLauncher; this is the thin Kotlin
// side of it, not something TurtleLauncher implements.
@Suppress("KotlinJniMissingFunction")
object HorizonInstaller {
    init {
        System.loadLibrary("horizon_android")
    }

    const val STAGE_COUNT: Int = 6

    fun isReady(home: String?): Boolean {
        return nativeReady(home)
    }

    fun install(home: String?, cache: String?, listener: Listener?): String? {
        return nativeInstall(home, cache, listener)
    }

    private external fun nativeReady(home: String?): Boolean

    private external fun nativeInstall(home: String?, cache: String?, listener: Listener?): String?

    interface Listener {
        fun onProgress(stageIndex: Int, label: String?, done: Long, total: Long)
    }
}
