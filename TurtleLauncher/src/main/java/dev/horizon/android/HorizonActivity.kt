package dev.horizon.android

import android.app.NativeActivity
import android.content.Intent
import android.os.Bundle
import android.system.Os
import android.util.Log
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.io.File
import java.util.UUID

/**
 * Hosts the bundled Horizon engine (github.com/ludovic111/horizon, Android port
 * github.com/Vasysik/horizon-android) via libhorizon_android.so.
 *
 * The framework loads the library through the android.app.lib_name meta-data when
 * [super.onCreate] runs. The native engine reads its launch hand-off from the process
 * environment, so [setupHorizonHandoffEnvironment] must run *before* super: the native
 * activity starts its game thread during that call and reading the variables afterwards
 * would be a race.
 *
 * TurtleLauncher deliberately leaves HYPER_HORIZON_HOST_CONTROLS at 0. Hyper_Launcher_v3
 * sets it to 1 because it supplies its own touch overlay; this host uses Horizon's native
 * touch controls instead.
 */
@Suppress("unused")
open class HorizonActivity : NativeActivity() {

    companion object {
        const val EXTRA_ENGINE_HOME = "dev.horizon.android.extra.ENGINE_HOME"
        const val EXTRA_GAME_DIR = "dev.horizon.android.extra.GAME_DIR"
        const val EXTRA_SESSION_FILE = "dev.horizon.android.extra.SESSION_FILE"
        const val EXTRA_HOST_CONTROLS = "dev.horizon.android.extra.HOST_CONTROLS"
        const val EXTRA_GRAPHICS_API = "dev.horizon.android.extra.GRAPHICS_API"
        const val EXTRA_ACCOUNT_NAME = "dev.horizon.android.extra.ACCOUNT_NAME"
        const val EXTRA_ACCOUNT_UUID = "dev.horizon.android.extra.ACCOUNT_UUID"
        const val EXTRA_ACCOUNT_TOKEN = "dev.horizon.android.extra.ACCOUNT_TOKEN"
        const val EXTRA_ACCOUNT_TYPE = "dev.horizon.android.extra.ACCOUNT_TYPE"
        const val EXTRA_SKIN_PATH = "dev.horizon.android.extra.SKIN_PATH"
        const val EXTRA_CAPE_PATH = "dev.horizon.android.extra.CAPE_PATH"

        private const val TAG = "HorizonActivity"
        private const val ZERO_UUID = "00000000-0000-0000-0000-000000000000"

        private const val ENV_HOME = "HYPER_HORIZON_HOME"
        private const val ENV_HOST_CONTROLS = "HYPER_HORIZON_HOST_CONTROLS"
        private const val ENV_LOCK_DIR = "HYPER_HORIZON_LOCK_DIR"
        private const val ENV_ACCOUNT_NAME = "HYPER_HORIZON_ACCOUNT_NAME"
        private const val ENV_ACCOUNT_UUID = "HYPER_HORIZON_ACCOUNT_UUID"
        private const val ENV_ACCOUNT_TOKEN = "HYPER_HORIZON_ACCOUNT_TOKEN"
        private const val ENV_ACCOUNT_TYPE = "HYPER_HORIZON_ACCOUNT_TYPE"
        private const val ENV_SKIN_PATH = "HYPER_HORIZON_SKIN_PATH"
        private const val ENV_CAPE_PATH = "HYPER_HORIZON_CAPE_PATH"

        /** Values which belong only to the current launch and must not survive a reused process. */
        private val OPTIONAL_ENV_KEYS = listOf(
            "HORIZON_SESSION_FILE",
            "HORIZON_GRAPHICS_API",
            ENV_SKIN_PATH,
            ENV_CAPE_PATH,
            "HORIZON_OFFLINE_SKIN",
            "HORIZON_OFFLINE_CAPE",
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // NativeActivity starts android_main from super.onCreate. Set the hand-off first.
        setupHorizonHandoffEnvironment()
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).let { controller ->
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun setupHorizonHandoffEnvironment() {
        val launchIntent = intent
        val fallbackHome = File(filesDir, "horizon")
        val engineHome = writableDirectory(
            File(extra(launchIntent, EXTRA_ENGINE_HOME) ?: fallbackHome.absolutePath),
            fallbackHome,
        )
        val gameHome = writableDirectory(
            File(extra(launchIntent, EXTRA_GAME_DIR) ?: engineHome.absolutePath),
            engineHome,
        )
        val cache = cacheDir ?: File(filesDir, "cache").also { it.mkdirs() }
        val lockDir = File(cache, "horizon-world-locks").also { it.mkdirs() }

        OPTIONAL_ENV_KEYS.forEach(::unsetEnv)

        // HYPER_HORIZON_HOME is the embedded host's engine/account home. HORIZON_HOME is the
        // shared client's game folder, so point it at the selected instance rather than at the
        // engine's private files. HOME remains the engine home for the native launcher.
        setEnv(ENV_HOME, engineHome.absolutePath)
        setEnv("HOME", engineHome.absolutePath)
        setEnv("HORIZON_HOME", gameHome.absolutePath)
        setEnv("XDG_RUNTIME_DIR", cache.absolutePath)
        setEnv(ENV_LOCK_DIR, lockDir.absolutePath)

        val sessionFile = extra(launchIntent, EXTRA_SESSION_FILE)
            ?.takeIf { File(it).isFile }
        setEnv("HORIZON_SESSION_FILE", sessionFile)

        // The bundled build reads the shared graphics override, not Hyper's renderer key.
        // Accept only values understood by horizon-client-render; anything else leaves the
        // engine's own Rendering mode setting in force.
        val graphicsApi = extra(launchIntent, EXTRA_GRAPHICS_API)
            ?.lowercase()
            ?.takeIf { it in setOf("auto", "vulkan", "dx12", "opengl") }
        setEnv("HORIZON_GRAPHICS_API", graphicsApi)

        // This bare NativeActivity has no Hyper_Launcher-style overlay. Horizon's default is
        // host-owned controls, so explicitly disable that mode and keep native touch input.
        val hostControls = launchIntent?.getBooleanExtra(EXTRA_HOST_CONTROLS, false) ?: false
        setEnv(ENV_HOST_CONTROLS, if (hostControls) "1" else "0")

        val accountName = (extra(launchIntent, EXTRA_ACCOUNT_NAME) ?: "Player")
            .trim()
            .take(16)
            .ifBlank { "Player" }
        val accountType = when (extra(launchIntent, EXTRA_ACCOUNT_TYPE)?.lowercase()) {
            "msa", "microsoft" -> "msa"
            "ely", "ely.by" -> "ely"
            else -> "local"
        }
        val suppliedUuid = extra(launchIntent, EXTRA_ACCOUNT_UUID)
        val accountUuid = when {
            !suppliedUuid.isNullOrBlank() && !suppliedUuid.equals(ZERO_UUID, ignoreCase = true) -> suppliedUuid
            accountType == "local" -> offlineUuid(accountName)
            else -> ZERO_UUID
        }
        val accountToken = if (accountType == "local") {
            "0"
        } else {
            extra(launchIntent, EXTRA_ACCOUNT_TOKEN)?.takeIf { it.isNotBlank() } ?: "0"
        }

        setEnv(ENV_ACCOUNT_NAME, accountName)
        setEnv("HORIZON_PLAYER_NAME", accountName)
        setEnv(ENV_ACCOUNT_UUID, accountUuid)
        setEnv(ENV_ACCOUNT_TOKEN, accountToken)
        setEnv(ENV_ACCOUNT_TYPE, accountType)

        val skinPath = extra(launchIntent, EXTRA_SKIN_PATH)?.takeIf { File(it).isFile }
        val capePath = extra(launchIntent, EXTRA_CAPE_PATH)?.takeIf { File(it).isFile }
        setEnv(ENV_SKIN_PATH, skinPath)
        setEnv("HORIZON_OFFLINE_SKIN", skinPath)
        setEnv(ENV_CAPE_PATH, capePath)
        setEnv("HORIZON_OFFLINE_CAPE", capePath)
    }

    private fun writableDirectory(path: File, fallback: File): File {
        if (path.isDirectory || path.mkdirs()) return path.absoluteFile
        Log.w(TAG, "Cannot create ${path.absolutePath}; using ${fallback.absolutePath}")
        fallback.mkdirs()
        return fallback.absoluteFile
    }

    private fun extra(intent: Intent?, key: String): String? =
        intent?.getStringExtra(key)?.trim()?.takeIf { it.isNotEmpty() }

    private fun offlineUuid(username: String): String =
        UUID.nameUUIDFromBytes("OfflinePlayer:$username".toByteArray(Charsets.UTF_8)).toString()

    private fun setEnv(key: String, value: String?) {
        try {
            if (value == null) Os.unsetenv(key) else Os.setenv(key, value, true)
        } catch (error: Throwable) {
            Log.w(TAG, "Could not set $key", error)
        }
    }

    private fun unsetEnv(key: String) = setEnv(key, null)

    /**
     * Leaving the session stops the engine. NativeActivity hosts the native loop in this process
     * and the loop only ends when the activity finishes, so without this a back press (or the
     * system killing the task UI) would leave a full game ticking away invisibly.
     */
    @Suppress("DEPRECATION")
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
