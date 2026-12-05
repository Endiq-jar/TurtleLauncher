package dev.horizon.android

import android.app.NativeActivity
import android.os.Bundle
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Hosts the Horizon engine (github.com/ludovic111/horizon, Android port
 * github.com/Vasysik/horizon-android) via libhorizon_android.so, loaded automatically by the
 * framework through the android:name="android.app.lib_name" meta-data on this activity in
 * AndroidManifest.xml - standard NativeActivity/android_native_app_glue mechanism, so touch and
 * key events already reach the native engine without any Kotlin-side forwarding.
 *
 * The EXTRA_* keys are part of the Horizon host contract, not this launcher's own naming: the
 * native side only reads the environment variables the upstream host sets up from them
 * (HYPER_HORIZON_ACCOUNT_NAME/SKIN_PATH/..., HORIZON_HOME, ...), so the "dev.horizon.android.
 * extra." prefix is load-bearing. EXTRA_ENGINE_HOME in particular marks a session that has an
 * account hand-off; without it the engine starts on its built-in placeholder profile.
 *
 * Scope note: ashmeet-op/Hyper_Launcher_v3's own dev.horizon.android.HorizonActivity is ~1100
 * lines because it also layers its own on-screen touch-control overlay, HUD, gyro-look and
 * quick-settings panel (ControlLayout/HotbarView/GyroControl/etc, all Hyper_Launcher_v3-internal
 * classes) on top of this same NativeActivity base. None of that is ported here - this is a bare
 * host that runs the engine with default system input only. Wiring TurtleLauncher's own
 * CustomControlsActivity/ControlLayout overlay into this activity, the way Hyper_Launcher_v3
 * wired in its equivalent, is real follow-up work, not done in this pass.
 */
@Suppress("unused")
open class HorizonActivity : NativeActivity() {

    companion object {
        const val EXTRA_ENGINE_HOME = "dev.horizon.android.extra.ENGINE_HOME"
        const val EXTRA_GAME_DIR = "dev.horizon.android.extra.GAME_DIR"
        const val EXTRA_QUICK_PLAY_WORLD = "dev.horizon.android.extra.QUICK_PLAY_WORLD"
        const val EXTRA_QUICK_PLAY_SERVER = "dev.horizon.android.extra.QUICK_PLAY_SERVER"
        const val EXTRA_ACCOUNT_NAME = "dev.horizon.android.extra.ACCOUNT_NAME"
        const val EXTRA_ACCOUNT_UUID = "dev.horizon.android.extra.ACCOUNT_UUID"
        const val EXTRA_ACCOUNT_TOKEN = "dev.horizon.android.extra.ACCOUNT_TOKEN"
        const val EXTRA_ACCOUNT_TYPE = "dev.horizon.android.extra.ACCOUNT_TYPE"
        const val EXTRA_SKIN_PATH = "dev.horizon.android.extra.SKIN_PATH"
        const val EXTRA_CAPE_PATH = "dev.horizon.android.extra.CAPE_PATH"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).let { controller ->
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    /**
     * Leaving the session stops the engine. NativeActivity hosts the native loop in this process
     * and the loop only ends when the activity finishes, so without this a back press (or the
     * system killing the task UI) would leave a full game ticking away invisibly - the same
     * process-wide :game singleton the JVM engine shares. The launcher process is untouched.
     */
    @Suppress("DEPRECATION") // NativeActivity predates OnBackInvokedCallback; finish is the stop signal.
    override fun onBackPressed() {
        finishAndStopEngine()
    }

    private fun finishAndStopEngine() {
        try {
            finishAndRemoveTask()
        } catch (error: Throwable) {
            finish()
        }
    }
}
