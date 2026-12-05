package com.endiq.turtlelauncher.launch.horizon

import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.endiq.mcgui.ProgressLayout
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.feature.accounts.AccountsManager
import com.endiq.turtlelauncher.feature.log.Logging
import com.endiq.turtlelauncher.feature.version.RuntimeOption
import com.endiq.turtlelauncher.feature.version.Version
import com.endiq.turtlelauncher.feature.version.VersionConfig
import com.endiq.turtlelauncher.renderer.renderers.HolyGL4ESRenderer
import com.endiq.turtlelauncher.renderer.renderers.LTWRenderer
import com.endiq.turtlelauncher.renderer.renderers.MobileGluesRenderer
import com.endiq.turtlelauncher.renderer.renderers.NWRenderer
import com.endiq.turtlelauncher.renderer.renderers.SFPEWRenderer
import com.endiq.turtlelauncher.renderer.renderers.VGPURenderer
import com.endiq.turtlelauncher.renderer.renderers.ZinkRenderer
import com.endiq.turtlelauncher.utils.path.PathManager
import dev.horizon.android.HorizonActivity
import dev.horizon.android.HorizonInstaller
import net.endiq.launcher.progresskeeper.ProgressKeeper
import net.endiq.launcher.value.MinecraftAccount
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Wires Horizon (github.com/ludovic111/horizon, Android port
 * github.com/Vasysik/horizon-android) into TurtleLauncher the same way
 * ashmeet-op/Hyper_Launcher_v3's own com.ashmeet.hyperlauncher.utils.horizon.HorizonUtils does:
 * a [Version] is "Horizon" via a sentinel instead of a real runtime (see [HORIZON_RUNTIME]),
 * launching skips the whole JVM/pojavexec path and starts [HorizonActivity] directly, passing
 * the current account over as Intent extras rather than a JVM launch-arg string.
 *
 * One real adaptation: Hyper_Launcher_v3 shows install progress via a raw Compose ComposeView
 * dialog (it's a Jetpack Compose app). TurtleLauncher dropped Compose app-wide back in Oct 2026
 * for performance, so this uses the launcher's own existing [ProgressLayout]/[ProgressKeeper]
 * download-progress bar (ProgressLayout.INSTALL_HORIZON_ENGINE) instead - same install/progress
 * contract against [HorizonInstaller], different UI plumbing.
 */
object HorizonUtils {
    private const val TAG = "HorizonUtils"

    /** Sentinel stored in [com.endiq.turtlelauncher.feature.version.VersionConfig]'s javaDir
     *  field in place of a real runtime folder name - see VersionConfigFragment's Runtime
     *  dropdown. Deliberately lowercase/unprefixed so it can never collide with a real
     *  Tools.LAUNCHERPROFILES_RTPREFIX-prefixed runtime value. */
    const val HORIZON_RUNTIME = RuntimeOption.HORIZON_RUNTIME

    /** True when this config's runtime is the Horizon sentinel (never a real JVM runtime path). */
    @JvmStatic
    fun isHorizonRuntime(config: VersionConfig?): Boolean =
        config?.getJavaDir()?.trim().equals(HORIZON_RUNTIME, ignoreCase = true)

    @JvmStatic
    fun isHorizonVersion(version: Version?): Boolean {
        if (version == null) return false
        // A version literally named "horizon" is always the native engine; anything else must
        // carry the exact sentinel as its stored runtime - an exact match, not a substring, so a
        // real runtime folder that merely contains "horizon" is not mistaken for the engine.
        return version.getVersionName().equals(HORIZON_RUNTIME, ignoreCase = true) ||
            isHorizonRuntime(version.getVersionConfig())
    }

    /** Writable engine home: registry/model data the engine needs on every launch. */
    private fun engineHome(context: Context): File = File(context.filesDir, "horizon")

    /** Guards against two Play presses (or a prepare + a Play) unpacking into the same home. */
    private val installLock = Any()
    @Volatile
    private var installing = false

    /**
     * Unpacks the bundled engine data ahead of the first Play press, so selecting Horizon does not
     * make the player wait on a ~9 MB asset copy. Safe to call on every launcher start: an already
     * ready engine is a no-op, and failures are logged, never surfaced.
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
                        Logging.i(TAG, "Preparing Horizon engine: $stage ($percent%)")
                    }
                } finally {
                    installing = false
                }
            } catch (e: Throwable) {
                Logging.w(TAG, "Could not prepare the Horizon engine in the background", e)
            }
        }.apply { isDaemon = true }.start()
    }

    @JvmStatic
    @JvmOverloads
    fun launchHorizon(context: Context, version: Version, configureIntent: ((Intent) -> Unit)? = null) {
        // Loading the native library is part of installation, not something to discover on a
        // background thread after the user already pressed Play: a build that ships no engine for
        // this ABI must say so instead of dying with UnsatisfiedLinkError inside a worker thread.
        if (!engineLibraryAvailable()) {
            Logging.e(TAG, "libhorizon_android.so is not available for this device's ABI")
            postToast(context, "The Horizon engine is not available for this device")
            return
        }

        val homePath = engineHome(context).absolutePath
        if (HorizonInstaller.isReady(homePath)) {
            Logging.i(TAG, "Horizon engine is ready; launching activity instantly...")
            startHorizonActivity(context, version, configureIntent)
            return
        }

        ProgressKeeper.submitProgress(ProgressLayout.INSTALL_HORIZON_ENGINE, 0, -1, "Preparing Horizon engine...")

        Thread {
            try {
                val installError = ensureEngineInstalled(context) { stage, percent ->
                    ProgressKeeper.submitProgress(
                        ProgressLayout.INSTALL_HORIZON_ENGINE, percent, -1, "$stage ($percent%)"
                    )
                }

                ProgressLayout.clearProgress(ProgressLayout.INSTALL_HORIZON_ENGINE)

                if (installError != null) {
                    Logging.e(TAG, "Horizon engine installation failed: $installError")
                    postToast(context, "Horizon installation failed: $installError")
                } else {
                    Logging.i(TAG, "Horizon engine installed; launching...")
                    startHorizonActivity(context, version, configureIntent)
                }
            } catch (e: Throwable) {
                Logging.e(TAG, "Error installing/launching Horizon", e)
                ProgressLayout.clearProgress(ProgressLayout.INSTALL_HORIZON_ENGINE)
                postToast(context, "Failed to initialize Horizon engine: ${e.message}")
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
        Logging.i(TAG, "Installing Horizon engine resources...")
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
            return "The Horizon installer finished without producing a ready engine"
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
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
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
     * bundled Rust engine. Unknown/plugin renderers deliberately leave Horizon's own setting
     * alone instead of guessing at an API they may not implement.
     */
    private fun graphicsApiFor(version: Version): String? = when (version.getRenderer()) {
        ZinkRenderer().getUniqueIdentifier() -> "vulkan"
        MobileGluesRenderer().getUniqueIdentifier(),
        HolyGL4ESRenderer().getUniqueIdentifier(),
        LTWRenderer().getUniqueIdentifier(),
        NWRenderer().getUniqueIdentifier(),
        SFPEWRenderer().getUniqueIdentifier(),
        VGPURenderer().getUniqueIdentifier() -> "opengl"
        else -> null
    }

    private fun startHorizonActivity(context: Context, version: Version, configureIntent: ((Intent) -> Unit)?) {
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
                // TurtleLauncher has no Hyper_Launcher-style control overlay. Keep Horizon's
                // native touch controls enabled unless a caller explicitly supplies its own host.
                putExtra(HorizonActivity.EXTRA_HOST_CONTROLS, false)

                val account = try {
                    AccountsManager.currentAccount
                } catch (e: Throwable) {
                    Logging.w(TAG, "Failed to load current account for Horizon", e)
                    null
                }
                val accountName = account?.username?.takeIf { it.isNotBlank() } ?: "Player"
                val provider = HorizonAccountPolicy.provider(
                    account?.accountType,
                    account?.otherBaseUrl,
                    version.offlineAccountLogin,
                )
                putExtra(HorizonActivity.EXTRA_ACCOUNT_NAME, accountName)
                putExtra(HorizonActivity.EXTRA_ACCOUNT_TYPE, provider)

                if (provider == HorizonAccountPolicy.LOCAL) {
                    putExtra(
                        HorizonActivity.EXTRA_ACCOUNT_UUID,
                        MinecraftAccount.generateOfflineUUID(accountName).toString(),
                    )
                    putExtra(HorizonActivity.EXTRA_ACCOUNT_TOKEN, "0")
                    if (account != null && HorizonAccountPolicy.isOtherLogin(account.otherBaseUrl) &&
                        !version.offlineAccountLogin
                    ) {
                        postToast(context, context.getString(R.string.horizon_other_login_offline))
                    }
                } else {
                    val authenticatedAccount = account
                        ?: throw IllegalStateException("An authenticated Horizon account is missing")
                    if (!authenticatedAccount.profileId.isNullOrBlank()) {
                        putExtra(HorizonActivity.EXTRA_ACCOUNT_UUID, authenticatedAccount.profileId)
                    }
                    if (!authenticatedAccount.accessToken.isNullOrBlank()) {
                        putExtra(HorizonActivity.EXTRA_ACCOUNT_TOKEN, authenticatedAccount.accessToken)
                    }
                    // The HYPER_HORIZON_ACCOUNT_* fields configure the native host, but online
                    // authentication is consumed through AuthSession::load's one-shot JSON file.
                    // Write it immediately before starting the activity.
                    generatedSession = HorizonSessionFile.write(
                        File(engineHome(context), "host-sessions"),
                        accountName,
                        authenticatedAccount.profileId.orEmpty(),
                        authenticatedAccount.accessToken.orEmpty(),
                        provider,
                        if (provider == HorizonAccountPolicy.MICROSOFT) authenticatedAccount.xuid else null,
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
            Logging.e(TAG, "Failed to start HorizonActivity", e)
            postToast(context, "Failed to start Horizon: ${e.message}")
        }
    }
}
