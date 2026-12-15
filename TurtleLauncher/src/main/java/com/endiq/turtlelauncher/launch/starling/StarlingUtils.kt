package com.endiq.turtlelauncher.launch.starling

import android.content.Context
import android.content.Intent
import com.endiq.turtlelauncher.context.TurtleToast
import com.endiq.mcgui.ProgressLayout
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.feature.accounts.AccountsManager
import com.endiq.turtlelauncher.feature.log.Logging
import com.endiq.turtlelauncher.feature.version.RuntimeOption
import com.endiq.turtlelauncher.feature.version.Version
import com.endiq.turtlelauncher.feature.version.VersionConfig
import com.endiq.turtlelauncher.renderer.renderers.GL4ESRenderer
import com.endiq.turtlelauncher.renderer.renderers.KopperZinkRenderer
import com.endiq.turtlelauncher.renderer.renderers.MobileGluesRenderer
import com.endiq.turtlelauncher.renderer.renderers.NGGL4ESRenderer
import com.endiq.turtlelauncher.renderer.renderers.NWRenderer
import com.endiq.turtlelauncher.renderer.renderers.SFPEWRenderer
import com.endiq.turtlelauncher.setting.AllSettings
import com.endiq.turtlelauncher.utils.path.PathManager
import dev.horizon.android.HorizonActivity
import dev.horizon.android.HorizonInstaller
import net.endiq.launcher.progresskeeper.ProgressKeeper
import net.endiq.launcher.value.MinecraftAccount
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Wires the **Starling** launcher's bundled Rust engine into TurtleLauncher.
 *
 * Starling (github.com/starling-client/starling) is the successor/fork of Horizon Android:
 * an Android port of the Horizon Rust rewrite of Minecraft: Java Edition 26.3. Starling's
 * own Android app keeps the same native contract this host already integrates — the same
 * `dev.horizon.android.HorizonActivity` NativeActivity, the same `System.loadLibrary
 * ("horizon_android")` engine (`libhorizon_android.so`) and the same `HYPER_HORIZON_*` /
 * `HORIZON_*` hand-off environment variables. Only the launcher-facing branding changes:
 * this object presents the engine as **Starling** and uses a `starling` runtime sentinel,
 * while the native engine library and its JNI install contract are untouched.
 *
 * A version is "Starling" via a sentinel instead of a real runtime (see [STARLING_RUNTIME]);
 * launching skips the whole JVM/pojavexec path and starts [HorizonActivity] directly,
 * passing the current account over as Intent extras rather than a JVM launch-arg string —
 * exactly how Starling's own launcher drives the engine.
 *
 * Backward compatibility: saved configs that still carry the legacy `horizon` sentinel are
 * recognised and routed here too, so existing installs keep launching without re-selection.
 * [HorizonUtils] (the legacy name) now delegates to this object.
 */
object StarlingUtils {
    private const val TAG = "StarlingUtils"

    /** Sentinel stored in [VersionConfig]'s javaDir field in place of a real runtime folder name. */
    const val STARLING_RUNTIME = RuntimeOption.STARLING_RUNTIME

    /** Legacy sentinel from when the engine was branded Horizon; still recognised for saved configs. */
    const val LEGACY_HORIZON_RUNTIME = "horizon"

    /** True when this config's runtime is the Starling (or legacy Horizon) sentinel. */
    @JvmStatic
    fun isStarlingRuntime(config: VersionConfig?): Boolean {
        val saved = config?.getJavaDir()?.trim() ?: return false
        return saved.equals(STARLING_RUNTIME, ignoreCase = true) ||
            saved.equals(LEGACY_HORIZON_RUNTIME, ignoreCase = true)
    }

    @JvmStatic
    fun isStarlingVersion(version: Version?): Boolean {
        if (version == null) return false
        // A version literally named "starling"/"horizon" is always the native engine; anything
        // else must carry one of the exact sentinels as its stored runtime - an exact match,
        // not a substring, so a real runtime folder that merely contains "starling" is ignored.
        return version.getVersionName().equals(STARLING_RUNTIME, ignoreCase = true) ||
            version.getVersionName().equals(LEGACY_HORIZON_RUNTIME, ignoreCase = true) ||
            isStarlingRuntime(version.getVersionConfig())
    }

    /** Writable engine home: registry/model data the engine needs on every launch. */
    private fun engineHome(context: Context): File = File(context.filesDir, "starling")

    /** Guards against two Play presses (or a prepare + a Play) unpacking into the same home. */
    private val installLock = Any()
    @Volatile
    private var installing = false

    /**
     * Unpacks the bundled engine data ahead of the first Play press, so selecting Starling does
     * not make the player wait on a ~9 MB asset copy. Safe to call on every launcher start: an
     * already ready engine is a no-op, and failures are logged, never surfaced.
     */
    @JvmStatic
    fun prepareInBackground(context: Context) {
        val appContext = context.applicationContext
        Thread {
            try {
                if (!engineLibraryAvailable() || HorizonInstaller.isReady(engineHome(appContext).absolutePath)) return@Thread
                synchronized(installLock) {
                    if (installing || HorizonInstaller.isReady(engineHome(appContext).absolutePath)) return@Thread
                    installing = true
                }
                try {
                    ensureEngineInstalled(appContext) { stage, percent ->
                        Logging.i(TAG, "Preparing Starling engine: $stage ($percent%)")
                    }
                } finally {
                    installing = false
                }
            } catch (e: Throwable) {
                Logging.w(TAG, "Could not prepare the Starling engine in the background", e)
            }
        }.apply { isDaemon = true }.start()
    }

    @JvmStatic
    @JvmOverloads
    fun launchStarling(context: Context, version: Version, configureIntent: ((Intent) -> Unit)? = null) {
        // Loading the native library is part of installation, not something to discover on a
        // background thread after the user already pressed Play: a build that ships no engine for
        // this ABI must say so instead of dying with UnsatisfiedLinkError inside a worker thread.
        if (!engineLibraryAvailable()) {
            Logging.e(TAG, "libhorizon_android.so is not available for this device's ABI")
            postToast(context, "The Starling engine is not available for this device")
            return
        }

        val homePath = engineHome(context).absolutePath
        if (HorizonInstaller.isReady(homePath)) {
            Logging.i(TAG, "Starling engine is ready; launching activity instantly...")
            startStarlingActivity(context, version, configureIntent)
            return
        }

        ProgressKeeper.submitProgress(ProgressLayout.INSTALL_STARLING_ENGINE, 0, -1, "Preparing Starling engine...")

        Thread {
            try {
                val installError = ensureEngineInstalled(context) { stage, percent ->
                    ProgressKeeper.submitProgress(
                        ProgressLayout.INSTALL_STARLING_ENGINE, percent, -1, "$stage ($percent%)"
                    )
                }

                ProgressLayout.clearProgress(ProgressLayout.INSTALL_STARLING_ENGINE)

                if (installError != null) {
                    Logging.e(TAG, "Starling engine installation failed: $installError")
                    postToast(context, "Starling installation failed: $installError")
                } else {
                    Logging.i(TAG, "Starling engine installed; launching...")
                    startStarlingActivity(context, version, configureIntent)
                }
            } catch (e: Throwable) {
                Logging.e(TAG, "Error installing/launching Starling", e)
                ProgressLayout.clearProgress(ProgressLayout.INSTALL_STARLING_ENGINE)
                postToast(context, "Failed to initialize Starling engine: ${e.message}")
            }
        }.apply { isDaemon = true }.start()
    }

    /**
     * Copies the bundled engine data (first run only) and runs the native installer.
     * Returns the native installer's error string, or null when the engine is ready.
     * [onProgress] receives (stage label, overall percent) and may be called from this thread.
     */
    private fun ensureEngineInstalled(context: Context, onProgress: (String, Int) -> Unit): String? {
        val home = engineHome(context)
        val homePath = home.absolutePath
        val cacheDir = context.cacheDir.absolutePath

        if (!home.isDirectory && !home.mkdirs()) {
            throw IOException("Cannot create $home")
        }
        if (!HorizonInstaller.isReady(homePath)) {
            Logging.i(TAG, "Copying engine data...")
            copyEngineData(context, home)
        }
        Logging.i(TAG, "Installing Starling engine resources...")
        val installError = HorizonInstaller.install(homePath, cacheDir, object : HorizonInstaller.Listener {
            override fun onProgress(stageIndex: Int, label: String?, done: Long, total: Long) {
                val stageName = label ?: "Stage ${stageIndex + 1}/${HorizonInstaller.STAGE_COUNT}"
                val stageRatio = if (total > 0) (done.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                val overallPercent = (((stageIndex.toFloat() + stageRatio) / HorizonInstaller.STAGE_COUNT.toFloat()) * 100f)
                    .coerceIn(0f, 100f).toInt()
                onProgress(stageName, overallPercent)
            }
        })
        if (installError == null && !HorizonInstaller.isReady(homePath)) {
            return "The Starling installer finished without producing a ready engine"
        }
        return installError
    }

    /** True when libhorizon_android.so can be loaded on this device; never throws. */
    private fun engineLibraryAvailable(): Boolean = try {
        HorizonInstaller.isAvailable()
    } catch (e: Throwable) {
        false
    }

    private fun postToast(context: Context, message: String) {
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            TurtleToast.make(context, message, android.widget.Toast.LENGTH_LONG).show()
        }
    }

    private fun copyEngineData(context: Context, home: File) {
        val engineDataName = "engine-data.zip"
        val target = File(home, engineDataName)
        val partial = File(home, "$engineDataName.host-partial")
        context.assets.open(engineDataName).use { input ->
            FileOutputStream(partial).use { output ->
                val buffer = ByteArray(64 * 1024)
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    output.write(buffer, 0, read)
                }
            }
        }
        if (target.exists() && !target.delete()) {
            throw IOException("Cannot replace $target")
        }
        if (!partial.renameTo(target)) {
            throw IOException("Cannot write $target")
        }
    }

    /**
     * Translate the launcher's renderer choice to the graphics API override understood by the
     * bundled Rust engine. Unknown/plugin renderers deliberately leave Starling's own setting
     * alone instead of guessing at an API they may not implement.
     */
    private fun graphicsApiFor(version: Version): String? = when (version.getRenderer()) {
        KopperZinkRenderer.getUniqueIdentifier() -> "vulkan"
        MobileGluesRenderer().getUniqueIdentifier(),
        GL4ESRenderer.getUniqueIdentifier(),
        NGGL4ESRenderer.getUniqueIdentifier(),
        NWRenderer().getUniqueIdentifier(),
        SFPEWRenderer().getUniqueIdentifier() -> "opengl"
        else -> null
    }

    private fun startStarlingActivity(context: Context, version: Version, configureIntent: ((Intent) -> Unit)?) {
        var generatedSession: File? = null
        try {
            val gameDir = version.getGameDir().apply { mkdirs() }
            val intent = Intent(context, HorizonActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                // Marks a host session that carries a real account hand-off: without it the engine
                // starts on its built-in placeholder profile regardless of the extras below.
                putExtra(HorizonActivity.EXTRA_ENGINE_HOME, engineHome(context).absolutePath)
                putExtra(HorizonActivity.EXTRA_GAME_DIR, gameDir.absolutePath)
                graphicsApiFor(version)?.let { putExtra(HorizonActivity.EXTRA_GRAPHICS_API, it) }
                // Use the native host-control input mode: Horizon routes its native touch UI
                // through JNI, so disable that UI and put TurtleLauncher's own ControlLayout above
                // the native surface instead.
                putExtra(HorizonActivity.EXTRA_HOST_CONTROLS, true)
                // RustEngine follows TurtleLauncher's global default controls rather than a
                // per-version control-layout override.
                val defaultControlPath = AllSettings.defaultCtrl.getValue()
                if (defaultControlPath.isNotBlank()) {
                    putExtra(HorizonActivity.EXTRA_CONTROL_LAYOUT_PATH, File(defaultControlPath).absolutePath)
                }

                val account = try {
                    AccountsManager.currentAccount
                } catch (e: Throwable) {
                    Logging.w(TAG, "Failed to load current account for Starling", e)
                    null
                }
                val accountName = account?.username?.takeIf { it.isNotBlank() } ?: "Player"
                val provider = StarlingAccountPolicy.provider(
                    account?.accountType,
                    account?.otherBaseUrl,
                    version.offlineAccountLogin,
                )
                putExtra(HorizonActivity.EXTRA_ACCOUNT_NAME, accountName)
                putExtra(HorizonActivity.EXTRA_ACCOUNT_TYPE, provider)

                if (provider == StarlingAccountPolicy.LOCAL) {
                    putExtra(
                        HorizonActivity.EXTRA_ACCOUNT_UUID,
                        MinecraftAccount.generateOfflineUUID(accountName).toString(),
                    )
                    putExtra(HorizonActivity.EXTRA_ACCOUNT_TOKEN, "0")
                    if (account != null && StarlingAccountPolicy.isOtherLogin(account.otherBaseUrl) &&
                        !version.offlineAccountLogin
                    ) {
                        postToast(context, context.getString(R.string.starling_other_login_offline))
                    }
                } else {
                    val authenticatedAccount = account
                        ?: throw IllegalStateException("An authenticated Starling account is missing")
                    if (!authenticatedAccount.profileId.isNullOrBlank()) {
                        putExtra(HorizonActivity.EXTRA_ACCOUNT_UUID, authenticatedAccount.profileId)
                    }
                    if (!authenticatedAccount.accessToken.isNullOrBlank()) {
                        putExtra(HorizonActivity.EXTRA_ACCOUNT_TOKEN, authenticatedAccount.accessToken)
                    }
                    // The HYPER_HORIZON_ACCOUNT_* fields configure the native host, but online
                    // authentication is consumed through AuthSession::load's one-shot JSON file.
                    // Write it immediately before starting the activity.
                    generatedSession = StarlingSessionFile.write(
                        File(engineHome(context), "host-sessions"),
                        accountName,
                        authenticatedAccount.profileId.orEmpty(),
                        authenticatedAccount.accessToken.orEmpty(),
                        provider,
                        if (provider == StarlingAccountPolicy.MICROSOFT) authenticatedAccount.xuid else null,
                    )
                    putExtra(HorizonActivity.EXTRA_SESSION_FILE, generatedSession.absolutePath)
                }

                // The skin/cape files are the ones the launcher's own skin server serves,
                // named by the account's unique UUID (see MinecraftAccount.updateSkin).
                if (account != null) {
                    val skinFile = File(PathManager.DIR_USER_SKIN, account.uniqueUUID + ".png")
                    if (skinFile.isFile) {
                        putExtra(HorizonActivity.EXTRA_SKIN_PATH, skinFile.absolutePath)
                    }
                    val capeFile = File(PathManager.DIR_USER_SKIN, account.uniqueUUID + "_cape.png")
                    if (capeFile.isFile) {
                        putExtra(HorizonActivity.EXTRA_CAPE_PATH, capeFile.absolutePath)
                    }
                }

                configureIntent?.invoke(this)
            }
            // Installation finishes on a worker thread. Starting an Activity from the main
            // thread avoids background-activity-start restrictions on newer Android versions.
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                context.startActivity(intent)
            }
        } catch (e: Exception) {
            generatedSession?.delete()
            Logging.e(TAG, "Failed to start StarlingActivity", e)
            postToast(context, "Failed to start Starling: ${e.message}")
        }
    }
}
