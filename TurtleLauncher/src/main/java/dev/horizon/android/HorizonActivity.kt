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
        const val EXTRA_ACCOUNT_NAME = "account_name"
        const val EXTRA_ACCOUNT_UUID = "account_uuid"
        const val EXTRA_ACCOUNT_TOKEN = "account_token"
        const val EXTRA_ACCOUNT_TYPE = "account_type"
        const val EXTRA_SKIN_PATH = "skin_path"
        const val EXTRA_CAPE_PATH = "cape_path"
        const val EXTRA_QUICK_PLAY_WORLD = "quick_play_world"
        const val EXTRA_QUICK_PLAY_SERVER = "quick_play_server"
        const val EXTRA_GAME_DIR = "game_dir"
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
}
