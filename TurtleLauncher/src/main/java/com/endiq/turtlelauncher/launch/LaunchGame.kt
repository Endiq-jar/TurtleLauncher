package com.endiq.turtlelauncher.launch

import com.endiq.turtlelauncher.context.TurtleToast
import android.app.Activity
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.endiq.mcgui.ProgressLayout
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.event.single.AccountUpdateEvent
import com.endiq.turtlelauncher.feature.accounts.AccountType
import com.endiq.turtlelauncher.feature.accounts.AccountUtils
import com.endiq.turtlelauncher.feature.accounts.AccountsManager
import com.endiq.turtlelauncher.feature.log.Logging
import com.endiq.turtlelauncher.feature.mod.NanoVGNativesFix
import com.endiq.turtlelauncher.feature.version.Version
import com.endiq.turtlelauncher.launch.starling.StarlingUtils
import com.endiq.turtlelauncher.renderer.Renderers
import com.endiq.turtlelauncher.setting.AllSettings
import com.endiq.turtlelauncher.setting.AllStaticSettings
import com.endiq.turtlelauncher.support.touch_controller.ControllerProxy
import com.endiq.turtlelauncher.task.TaskExecutors
import com.endiq.turtlelauncher.ui.dialog.LifecycleAwareTipDialog
import com.endiq.turtlelauncher.ui.dialog.TipDialog
import com.endiq.turtlelauncher.utils.ZHTools
import com.endiq.turtlelauncher.utils.http.NetworkUtils
import com.endiq.turtlelauncher.utils.stringutils.StringUtils
import net.endiq.launcher.Architecture
import net.endiq.launcher.JMinecraftVersionList
import net.endiq.launcher.Logger
import net.endiq.launcher.Tools
import net.endiq.launcher.authenticator.microsoft.PresentedException
import net.endiq.launcher.lifecycle.ContextAwareDoneListener
import java.io.File
import java.io.IOException
import net.endiq.launcher.multirt.MultiRTUtils
import net.endiq.launcher.plugins.FFmpegPlugin
import net.endiq.launcher.progresskeeper.ProgressKeeper
import net.endiq.launcher.services.GameService
import net.endiq.launcher.tasks.AsyncMinecraftDownloader
import net.endiq.launcher.tasks.MinecraftDownloader
import net.endiq.launcher.utils.JREUtils
import net.endiq.launcher.value.MinecraftAccount
import org.greenrobot.eventbus.EventBus

class LaunchGame {
    companion object {
        /**
         * Changed to happen before the game launches.
         * - perform the login while refreshing the account info right away (obviously more
         *   sensible, right, TurtleLauncher?)
         * - copy the options.txt file into the game directory
         * @param version the selected version
         */
        @JvmStatic
        fun preLaunch(context: Context, version: Version) {
            if (StarlingUtils.isStarlingVersion(version)) {
                Logging.i("LaunchGame", "Launching ${version.getVersionName()} with the bundled Starling Rust engine")
                StarlingUtils.launchStarling(context, version)
                return
            }

            // Warm the unsealed-jar cache while the game files are still being prepared: the
            // rewrite copies the sealed LWJGL jars once, and doing it here keeps that off the
            // launch path (LaunchArgs would otherwise do the same work synchronously).
            runCatching {
                TaskExecutors.getDefault().execute {
                    runCatching {
                        val info = Tools.getVersionInfo(version)
                        JarSealing.unsealClasspath(
                            "${Tools.getLWJGL3ClassPath()}:" + Tools.generateLaunchClassPath(info, version)
                        )
                    }.onFailure { error ->
                        Logging.w("LaunchGame", "Could not prepare unsealed jars", error)
                    }
                }
            }.onFailure { error -> Logging.w("LaunchGame", "Could not schedule jar unsealing", error) }

            runCatching {
                val loader = version.getVersionInfo()?.loaderInfo?.firstNotNullOfOrNull {
                    com.endiq.turtlelauncher.feature.download.utils.ModLoaderUtils.getModLoader(it.name)
                }
                NanoVGNativesFix.ensureInstalled(context, loader, File(version.getGameDir(), "mods"))
            }.onFailure { e -> Logging.e("LaunchGame", "NanoVGNativesFix check failed", e) }

            runCatching {
                val rendererUniqueId = version.getRenderer()
                val rendererInstance = runCatching {
                    com.endiq.turtlelauncher.renderer.Renderers.getCompatibleRenderers(context).second
                        .firstOrNull { it.getUniqueIdentifier() == rendererUniqueId }
                }.getOrNull()
                val catalogEntry = com.endiq.turtlelauncher.renderer.RendererCatalog.get(
                    rendererInstance?.getRendererId() ?: rendererUniqueId
                )
                // Companion plugins may share a short renderer ID with a built-in
                // renderer while having entirely different support bounds (for example,
                // Sentrix also uses opengles3). Prefer plugin metadata exclusively when
                // this unique renderer selection belongs to a companion app.
                val plugin = com.endiq.turtlelauncher.plugins.renderer.RendererPluginManager.getRendererList()
                    .find { it.uniqueIdentifier == rendererUniqueId }
                val maxVersion = if (plugin != null) plugin.maxMinecraftVersion?.takeIf { it.isNotBlank() }
                    else catalogEntry?.maxMinecraftVersion
                val minVersion = if (plugin != null) plugin.minMinecraftVersion?.takeIf { it.isNotBlank() }
                    else catalogEntry?.minMinecraftVersion
                val mcVersion = version.getVersionName()
                val exceedsMax = maxVersion != null &&
                        org.jackhuang.hmcl.util.versioning.VersionNumber.compare(mcVersion, maxVersion) > 0
                val belowMin = !exceedsMax && minVersion != null &&
                        org.jackhuang.hmcl.util.versioning.VersionNumber.compare(mcVersion, minVersion) < 0
                if (exceedsMax || belowMin) {
                    val boundary = if (exceedsMax) maxVersion else minVersion
                    val warningRes = if (exceedsMax) R.string.renderer_compat_launch_warning_max else R.string.renderer_compat_launch_warning_min
                    val displayName = rendererInstance?.getRendererName() ?: rendererUniqueId
                    Logging.w("LaunchGame", "Renderer $displayName is outside its documented range " +
                            "(max=$maxVersion, min=$minVersion) for MC $mcVersion - warning shown, launch not blocked")
                    TurtleToast.make(context, context.getString(warningRes, displayName, boundary, mcVersion), Toast.LENGTH_LONG).show()
                }
            }.onFailure { e -> Logging.e("LaunchGame", "Renderer/MC-version compatibility check failed", e) }

            runCatching {
                val rendererUniqueId = version.getRenderer()
                val isLtw = rendererUniqueId == com.endiq.turtlelauncher.renderer.renderers.LTWRenderer.UNIQUE_ID
                val isPowerVr = File("/vendor/lib64/libsrv_um.so").exists() || File("/vendor/lib/libsrv_um.so").exists()
                if (isLtw && isPowerVr) {
                    TurtleToast.make(context, "LTW may fail on PowerVR GPUs. Try MobileGlues or KopperZink if no GL context is created.", Toast.LENGTH_LONG).show()
                }
            }.onFailure { e -> Logging.e("LaunchGame", "PowerVR/LTW check failed", e) }

            val networkAvailable = NetworkUtils.isNetworkAvailable(context)

            fun launch(setOfflineAccount: Boolean = false) {
                version.offlineAccountLogin = setOfflineAccount

                val versionName = version.getVersionName()
                val mcVersion = AsyncMinecraftDownloader.getListedVersion(versionName)
                val listener = ContextAwareDoneListener(context, version)
                // Without a network, skip the download tasks and launch directly.
                if (!networkAvailable) {
                    listener.onDownloadDone()
                } else {
                    MinecraftDownloader().start(mcVersion, versionName, listener)
                }
            }

            fun setGameProgress(pull: Boolean) {
                if (pull) {
                    ProgressKeeper.submitProgress(ProgressLayout.CHECKING_MODS, 0, R.string.mod_check_progress_message, 0, 0, 0)
                    ProgressKeeper.submitProgress(ProgressLayout.DOWNLOAD_MINECRAFT, 0, R.string.newdl_downloading_game_files, 0, 0, 0)
                } else {
                    ProgressLayout.clearProgress(ProgressLayout.DOWNLOAD_MINECRAFT)
                    ProgressLayout.clearProgress(ProgressLayout.CHECKING_MODS)
                }
            }

            if (!networkAvailable) {
                // No network: login is impossible, but the player can still launch the game
				// (a temporary offline account with the same name is created).
                TurtleToast.make(context, context.getString(R.string.account_login_no_network), Toast.LENGTH_SHORT).show()
                launch(true)
                return
            }

            val currentAccount = AccountsManager.currentAccount
            if (currentAccount == null || AccountUtils.isNoLoginRequired(currentAccount)) {
                launch()
                return
            }

            AccountsManager.performLogin(
                context, currentAccount,
                { _ ->
                    EventBus.getDefault().post(AccountUpdateEvent())
                    TaskExecutors.runInUIThread {
                        TurtleToast.make(context, context.getString(R.string.account_login_done), Toast.LENGTH_SHORT).show()
                    }
                    // Login done, launch the game for real!
                    launch()
                },
                { exception ->
                    val errorMessage = if (exception is PresentedException) exception.toString(context)
                    else exception.message

                    TaskExecutors.runInUIThread {
                        TipDialog.Builder(context)
                            .setTitle(R.string.generic_error)
                            .setMessage("${context.getString(R.string.account_login_skip)}\r\n$errorMessage")
                            .setWarning()
                            .setConfirmClickListener { launch(true) }
                            .setCenterMessage(false)
                            .showDialog()
                    }

                    setGameProgress(false)
                }
            )
            setGameProgress(true)
        }

        @Throws(Throwable::class)
        @JvmStatic
        fun runGame(activity: AppCompatActivity, minecraftVersion: Version, version: JMinecraftVersionList.Version) {
            // Auto Settings Optimizer: pick best renderer+driver+RAM+FPS Boost flags for this device
            if (AllSettings.autoSettingsOptimizer.getValue()) {
                AutoSettingsOptimizer.apply(activity, version.id ?: "")
            }

            // MainActivity resolved these before auto-tuning ran. Resolve them again from
            // the instance (which falls back to global settings), otherwise recommendations
            // only change the Settings UI and this launch still uses the previous backend.
            //
            // MC 26.3+'s SDL3/RenderPearl engine can fail to ever bind a current GL context
            // on PowerVR GPUs through any of this launcher's GLES-translation renderers
            // (MobileGlues, LTW, GL4ES, NGGL4ES, SFPEW - nativeRendererId "opengles") -
            // aborting the whole JVM with "[LWJGL] ... No context is current" regardless of
            // which graphics backend Minecraft itself ends up on (confirmed: forcing
            // --graphicsBackend opengl does not avoid this - the crash is identical whether
            // Minecraft gets there via the Vulkan auto-fallback or goes straight to OpenGL).
            // Kopper Zink sidesteps the broken EGL/GLES context path entirely by rendering
            // through Vulkan instead, so prefer it for this one combination rather than
            // launching into a guaranteed crash. This only changes which renderer is used
            // for THIS launch - it never touches the version's saved renderer choice, so
            // other Minecraft versions (and other devices) are unaffected.
            val effectiveRendererUniqueId = runCatching {
                val selectedUniqueId = minecraftVersion.getRenderer()
                val compatibleRenderers = Renderers.getCompatibleRenderers(activity).second
                val selectedRenderer = compatibleRenderers.firstOrNull { it.getUniqueIdentifier() == selectedUniqueId }
                val isPowerVr = File("/vendor/lib64/libsrv_um.so").exists() || File("/vendor/lib/libsrv_um.so").exists()
                val isGlesTranslation = selectedRenderer?.getNativeRendererId() == "opengles"
                val mcVersionId = minecraftVersion.getVersionName()
                if (isPowerVr && isGlesTranslation && LaunchArgs.isMinecraftVersionAtLeast(mcVersionId, 26, 3, 0)) {
                    val kopper = compatibleRenderers.firstOrNull {
                        it.getUniqueIdentifier() == com.endiq.turtlelauncher.renderer.renderers.KopperZinkRenderer.getUniqueIdentifier()
                    }
                    if (kopper != null) {
                        Logging.w("LaunchGame", "Switching this launch to Kopper Zink: " +
                                "${selectedRenderer?.getRendererName() ?: selectedUniqueId} is known to fail to create a GL " +
                                "context on PowerVR for MC $mcVersionId")
                        TurtleToast.make(activity,
                            "This PowerVR device can't create a GL context on MC 26.3+ with the current renderer - " +
                                    "using Kopper Zink (Vulkan) for this launch instead.", Toast.LENGTH_LONG).show()
                        kopper.getUniqueIdentifier()
                    } else selectedUniqueId
                } else selectedUniqueId
            }.getOrElse { e ->
                Logging.e("LaunchGame", "PowerVR GL-context renderer fallback check failed", e)
                minecraftVersion.getRenderer()
            }
            Renderers.setCurrentRenderer(activity, effectiveRendererUniqueId)
            com.endiq.turtlelauncher.plugins.driver.DriverPluginManager.setDriverByName(minecraftVersion.getDriver())

                var account = AccountsManager.currentAccount
                if (account == null) {
                    Logging.w("LaunchGame", "No account set, launching with a throwaway offline account")
                    account = MinecraftAccount().apply {
                        this.username = "Player"
                        this.accountType = AccountType.LOCAL.type
                        this.profileId = MinecraftAccount.generateOfflineUUID("Player").toString()
                    }
                }
                if (minecraftVersion.offlineAccountLogin) {
                val offlineUsername = account.username
                account = MinecraftAccount().apply {
                    this.username = offlineUsername
                    this.accountType = AccountType.LOCAL.type
                    this.profileId = MinecraftAccount.generateOfflineUUID(offlineUsername).toString()
                }
            }

            val baseArgs = minecraftVersion.getJavaArgs().takeIf { it.isNotBlank() } ?: ""

            // Resolve actual required Java version — Mojang's JSON still reports 21
            // for MC 26.x even though 26.1.2+ requires Java 25. Override here.
            val jsonJavaVersion = version.javaVersion?.majorVersion ?: 8
            val mcId = version.id ?: ""
            val requiredJava = LaunchArgs.resolveRequiredJava(mcId, jsonJavaVersion)
            val javaRuntime = getRuntime(activity, minecraftVersion, requiredJava)

            val actualJavaVersion = runCatching { MultiRTUtils.read(javaRuntime).javaVersion }
                .getOrDefault(requiredJava)
                .let { if (it <= 0) requiredJava else it }
            val customArgs = mergeJvmArgs(baseArgs, buildFpsBoostArgs(actualJavaVersion, baseArgs))

            printLauncherInfo(
                minecraftVersion,
                customArgs.takeIf { it.isNotBlank() } ?: "NONE",
                javaRuntime,
                account
            )

            minecraftVersion.modCheckResult?.let { modCheckResult ->
                if (modCheckResult.hasTouchController) {
                    Logger.appendToLog("Mod Perception: TouchController Mod found, attempting to automatically enable control proxy!")
                    ControllerProxy.startProxy(activity)
                    AllStaticSettings.useControllerProxy = true
                }

                if (modCheckResult.hasSodiumOrEmbeddium) {
                    Logger.appendToLog("Mod Perception: Sodium-family renderer mod found; renderer compatibility advice was checked before launch.")
                }
            }

            if (!AllSettings.fastBoot.getValue()) {
                JREUtils.redirectAndPrintJRELog()
            }

            launch(activity, account, minecraftVersion, javaRuntime, customArgs)

            //Note that we actually stall in the above function, even if the game crashes. But let's be safe.
            GameService.setActive(false)
        }

        private fun getRuntime(activity: Activity, version: Version, targetJavaVersion: Int): String {
            val versionRuntime = version.getJavaDir()
                .takeIf { it.isNotEmpty() && it.startsWith(Tools.LAUNCHERPROFILES_RTPREFIX) }
                ?.removePrefix(Tools.LAUNCHERPROFILES_RTPREFIX)
                ?: ""

            if (versionRuntime.isNotEmpty()) {
                val selectedJava = runCatching { MultiRTUtils.read(versionRuntime).javaVersion }.getOrDefault(0)
                if (LaunchArgs.isRuntimeCompatible(targetJavaVersion, selectedJava)) {
                    return versionRuntime
                }
                Logging.w(
                    "LaunchGame",
                    "Selected runtime '$versionRuntime' is Java $selectedJava, but Minecraft " +
                        "${version.getVersionName()} requires Java $targetJavaVersion or newer; selecting a compatible JVM instead"
                )
            }

            var autoInstalled = TurtleJREAutoInstaller.ensureJavaInstalled(activity, targetJavaVersion)
            if (autoInstalled != null) {
                val rt = MultiRTUtils.read(autoInstalled)
                if (LaunchArgs.isRuntimeCompatible(targetJavaVersion, rt.javaVersion)) {
                    Logging.i("LaunchGame", "Auto-installed Java runtime: $autoInstalled")
                    return autoInstalled
                }
                Logging.e("LaunchGame", "Auto-installed runtime '$autoInstalled' reports javaVersion=${rt.javaVersion} but $targetJavaVersion was required - retrying auto-install once")
                autoInstalled = TurtleJREAutoInstaller.ensureJavaInstalled(activity, targetJavaVersion)
                if (autoInstalled != null) {
                    val retryRt = MultiRTUtils.read(autoInstalled)
                    if (LaunchArgs.isRuntimeCompatible(targetJavaVersion, retryRt.javaVersion)) {
                        Logging.i("LaunchGame", "Auto-installed Java runtime on retry: $autoInstalled")
                        return autoInstalled
                    }
                }
            } else {
                Logging.e("LaunchGame", "TurtleJREAutoInstaller could not provide Java $targetJavaVersion (network unreachable, or download/verification failed) - falling back to whatever runtime is already installed")
            }

            // If the version has no Java runtime set, pick a suitable one automatically.
            if (targetJavaVersion == 8) {
                MultiRTUtils.getExactJreName(8)?.let { return it }
            }
            var runtime = AllSettings.defaultRuntime.getValue()
            val pickedRuntime = MultiRTUtils.read(runtime)
            val defaultSatisfies = LaunchArgs.isRuntimeCompatible(targetJavaVersion, pickedRuntime.javaVersion)
            if (pickedRuntime.javaVersion == 0 || !defaultSatisfies) {
                val nearest = MultiRTUtils.getNearestJreName(targetJavaVersion)
                val nearestJava = nearest?.let { runCatching { MultiRTUtils.read(it).javaVersion }.getOrDefault(0) } ?: 0
                if (nearest != null && LaunchArgs.isRuntimeCompatible(targetJavaVersion, nearestJava)) {
                    runtime = nearest
                } else {
                    val installed = listOfNotNull(
                        runtime.takeIf { pickedRuntime.javaVersion > 0 }?.let { "$it (Java ${pickedRuntime.javaVersion})" },
                        nearest?.let { "$it (Java $nearestJava)" },
                    ).distinct().joinToString()
                    val message = "Minecraft ${version.getVersionName()} requires Java $targetJavaVersion, " +
                        "but no compatible runtime is installed${if (installed.isBlank()) "" else ": $installed"}."
                    Logging.e("LaunchGame", message)
                    activity.runOnUiThread {
                        TurtleToast.make(
                            activity,
                            activity.getString(R.string.game_autopick_runtime_failed) + " (" + activity.getString(R.string.game_requires_java_version, targetJavaVersion) + ")",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    throw IllegalStateException(message)
                }
            }
            return runtime
        }

        private fun printLauncherInfo(
            minecraftVersion: Version,
            javaArguments: String,
            javaRuntime: String,
            account: MinecraftAccount
        ) {
            var mcInfo = minecraftVersion.getVersionName()
            minecraftVersion.getVersionInfo()?.let { info ->
                mcInfo = info.getInfoString()
            }

            if (AllSettings.fastBoot.getValue()) {
                // Fast Boot: trim to the essentials only, skip the verbose multi-line dump.
                Logger.appendToLog("Fast Boot: launching ${minecraftVersion.getVersionName()} ($mcInfo) | Account: ${account.username}")
                return
            }

            Logger.appendToLog("--------- Start launching the game")
            Logger.appendToLog("Info: Launcher version: ${ZHTools.getVersionName()} (${ZHTools.getVersionCode()})")
            Logger.appendToLog("Info: Architecture: ${Architecture.archAsString(Tools.DEVICE_ARCHITECTURE)}")
            Logger.appendToLog("Info: Device model: ${StringUtils.insertSpace(Build.MANUFACTURER, Build.MODEL)}")
            Logger.appendToLog("Info: API version: ${Build.VERSION.SDK_INT}")
            Logger.appendToLog("Info: Renderer: ${Renderers.getCurrentRenderer().getRendererName()}")
            Logger.appendToLog("Info: Selected Minecraft version: ${minecraftVersion.getVersionName()}")
            Logger.appendToLog("Info: Minecraft Info: $mcInfo")
            Logger.appendToLog("Info: Game Path: ${minecraftVersion.getGameDir().absolutePath} (Isolation: ${minecraftVersion.isIsolation()})")
            Logger.appendToLog("Info: Custom Java arguments: $javaArguments")
            Logger.appendToLog("Info: Java Runtime: $javaRuntime")
            Logger.appendToLog("Info: Account: ${account.username} (${account.accountType})")
            Logger.appendToLog("---------\r\n")
        }

        @Throws(Throwable::class)
        @JvmStatic
        private fun launch(
            activity: AppCompatActivity,
            account: MinecraftAccount,
            minecraftVersion: Version,
            javaRuntime: String,
            customArgs: String
        ) {
            androidx.tracing.Trace.beginSection("LaunchGame.launch")
            try {
                // Fast Boot: skip the pre-launch RAM check dialog (saves a blocking UI step)
                if (!AllSettings.fastBoot.getValue()) {
                    checkMemory(activity)
                }

                // Fast Boot: skip the forced cache-bust and use whatever's already cached
                // (the runtime's release file rarely changes between launches).
                androidx.tracing.Trace.beginSection("LaunchGame.resolveRuntime")
                val runtime = if (AllSettings.fastBoot.getValue())
                    MultiRTUtils.read(javaRuntime)
                else
                    MultiRTUtils.forceReread(javaRuntime)
                androidx.tracing.Trace.endSection()

                val versionInfo = Tools.getVersionInfo(minecraftVersion)
                val gameDirPath = minecraftVersion.getGameDir()

                // Pre-processing.
                Tools.disableSplash(gameDirPath)
                applyUncappedFpsOptions(gameDirPath)
                androidx.tracing.Trace.beginSection("LaunchGame.classpath")
                val launchClassPath = Tools.generateLaunchClassPath(versionInfo, minecraftVersion)
                androidx.tracing.Trace.endSection()

                val launchArgs = LaunchArgs(
                    account,
                    gameDirPath,
                    minecraftVersion,
                    versionInfo,
                    minecraftVersion.getVersionName(),
                    runtime,
                    launchClassPath
                ).getAllArgs()

                FFmpegPlugin.discover(activity)

                androidx.tracing.Trace.beginSection("LaunchGame.launchWithUtils")
                try {
                    JREUtils.launchWithUtils(activity, runtime, minecraftVersion, launchArgs, customArgs)
                } finally {
                    GameService.endDiscordPresence()
                    androidx.tracing.Trace.endSection()
                }
            } finally {
                androidx.tracing.Trace.endSection()
            }
        }

        /** Apply explicit uncapping reversibly; a hot/battery-saving phone must not be uncapped. */
        private fun applyUncappedFpsOptions(gameDir: File) {
            val context = com.endiq.turtlelauncher.context.ContextExecutor.getApplication()
            val uncapped = PerformancePolicy.allowUncapped(
                AllSettings.unlimitedFps.getValue(),
                com.endiq.turtlelauncher.utils.platform.ThermalManager.getCurrentThermalStatus(context),
                com.endiq.turtlelauncher.utils.platform.BatterySaverManager.isPowerSaveMode(context)
            )
            try {
                GameFpsOptions.apply(gameDir, uncapped)
            } catch (e: IOException) {
                Logging.w("LaunchGame", "Could not apply/restore FPS options; leaving the game configuration available", e)
            }
        }

        /**
         * Builds extra JVM args from TurtleLauncher's FPS Boost toggles.
         * Appended to the per-version custom args string before launch.
         */
        private fun buildFpsBoostArgs(javaMajorVersion: Int, userArgs: String): String {
            val usingG1 = JvmArguments.usesG1(userArgs)
            val args = mutableListOf<String>()

            if (usingG1) args += "-XX:+UseG1GC"
            args += "-XX:MaxGCPauseMillis=${PerformancePolicy.gcPauseTargetMs(AllSettings.adaptiveFrameTiming.getValue())}"

            if (AllSettings.unlimitedFps.getValue()) {
                // Prevents mod/library System.gc() calls from forcing full GC pauses.
                args += "-XX:+DisableExplicitGC"
            }

            if (AllSettings.lowLatencyRendering.getValue()) {
                if (usingG1) args += "-XX:+UseStringDeduplication"
                // Skips attaching the JVM's perfdata file to shared memory - removes a real
                // source of I/O-related micro-jitter, safe on every Java version this
                // launcher supports.
                args += "-XX:+PerfDisableSharedMem"
            }

            if (AllSettings.framePacing.getValue()) {
                if (isPreTouchSafe()) {
                    args += "-XX:+AlwaysPreTouch"
                } else {
                    Logging.w("LaunchGame", "Skipping -XX:+AlwaysPreTouch: heap is too large a share of device RAM " +
                        "and pre-touching it would commit all of it up front (swap thrash / ANR / low-memory kill)")
                }
            }

            if (AllSettings.autoMemoryCleanup.getValue()) {
                if (usingG1 && javaMajorVersion >= 12) {
                    args += "-XX:+UnlockExperimentalVMOptions"
                    args += "-XX:G1PeriodicGCInterval=300000"
                    // A zero threshold (the VM default) triggers periodic GC even while
                    // the game is busy. Keep the opt-in cleanup for low-load periods.
                    args += "-XX:G1PeriodicGCSystemLoadThreshold=1"
                } else {
                    Logging.w("LaunchGame", "autoMemoryCleanup wants G1PeriodicGCInterval, which needs G1 and Java 12+ " +
                        "(this instance is resolved to Java $javaMajorVersion) - skipping it rather than passing an " +
                        "invalid VM option that would prevent the JVM from starting")
                }
            }

            return args.joinToString(" ")
        }

        /** AlwaysPreTouch commits and zero-fills the entire heap at startup, so it is only
         *  worth it when the heap is a small share of physical RAM. */
        private fun isPreTouchSafe(): Boolean = runCatching {
            val heapMb = AllSettings.ramAllocation.value.getValue()
            val totalMb = Tools.getTotalDeviceMemory(com.endiq.turtlelauncher.context.ContextExecutor.getApplication())
            totalMb > 0 && heapMb * 100L <= totalMb * 35L
        }.getOrDefault(false)

        /** User GC/VM settings take precedence over performance defaults. */
        private fun mergeJvmArgs(base: String, boost: String): String = JvmArguments.merge(base, boost)

        private fun checkMemory(activity: AppCompatActivity) {
            var freeDeviceMemory = Tools.getFreeDeviceMemory(activity)
            val freeAddressSpace =
                if (Architecture.is32BitsDevice())
                    Tools.getMaxContinuousAddressSpaceSize()
                else -1
            Logging.i("MemStat",
                "Free RAM: $freeDeviceMemory Addressable: $freeAddressSpace")

            val stringId: Int = if (freeDeviceMemory > freeAddressSpace && freeAddressSpace != -1) {
                freeDeviceMemory = freeAddressSpace
                R.string.address_memory_warning_msg
            } else R.string.memory_warning_msg

            if (AllSettings.ramAllocation.value.getValue() > freeDeviceMemory) {
                val builder = TipDialog.Builder(activity)
                    .setTitle(R.string.generic_warning)
                    .setMessage(activity.getString(stringId, freeDeviceMemory, AllSettings.ramAllocation.value.getValue()))
                    .setWarning()
                    .setCenterMessage(false)
                    .setShowCancel(false)
                if (LifecycleAwareTipDialog.haltOnDialog(activity.lifecycle, builder)) return
                // If the dialog's lifecycle has ended, return without
                // actually launching the game, thus giving us the opportunity
                // to start after the activity is shown again
            }
        }
    }
}