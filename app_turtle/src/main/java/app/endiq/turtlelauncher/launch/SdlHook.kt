package app.endiq.turtlelauncher.launch

import android.util.Log
import androidx.annotation.Keep

/**
 * Loads libsdlhook.so (see TurtleLauncher/src/main/jni/sdlhook/) and installs
 * its SDL hooks. Must run before the game first touches SDL — and before
 * System.loadLibrary("SDL3") — so SdlAndroidJniPrep.setup() calls [install]
 * as its first step on SDL launches.
 */
@Keep
object SdlHook {
    private const val TAG = "SdlHook"

    @JvmStatic
    @Volatile
    var installed: Boolean = false
        private set

    @JvmStatic
    @Volatile
    var installFailure: String? = null
        private set

    /**
     * Installs the SDL hooks. Idempotent; returns true when the hooks are
     * active afterwards.
     */
    @JvmStatic
    @Synchronized
    fun install(): Boolean {
        if (installed) return true
        installFailure = null
        // libsdlhook's native proxies call ByteHook's exported stack helpers. The
        // launcher bundles libbytehook.so as a separate JNI library, so load it into
        // the app class loader before the hook DSO is linked; dlopen from nativeInit
        // alone happens too late to satisfy libsdlhook's unresolved references on
        // Android's linker namespaces.
        try {
            System.loadLibrary("bytehook")
        } catch (e: UnsatisfiedLinkError) {
            installFailure = "Could not load libbytehook.so before libsdlhook: ${e.message}"
            Log.e(TAG, installFailure!!, e)
            return false
        }
        try {
            System.loadLibrary("sdlhook")
        } catch (e: UnsatisfiedLinkError) {
            installFailure = "Could not load libsdlhook.so: ${e.message}"
            Log.e(TAG, installFailure!!, e)
            return false
        }
        val status = try {
            nativeInit()
        } catch (e: UnsatisfiedLinkError) {
            installFailure = "libsdlhook.so has no nativeInit (stale prebuilt?): ${e.message}"
            Log.e(TAG, installFailure!!, e)
            return false
        }
        if (status != 0) {
            installFailure = "libsdlhook nativeInit failed with status $status after loading libbytehook.so"
            Log.e(TAG, installFailure!!)
            return false
        }
        installed = true
        Log.i(TAG, "SDL hooks installed")
        return true
    }

    @JvmStatic
    private external fun nativeInit(): Int
}
