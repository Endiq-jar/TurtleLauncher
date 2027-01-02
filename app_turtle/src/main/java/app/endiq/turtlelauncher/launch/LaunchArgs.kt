package app.endiq.turtlelauncher.launch

import androidx.collection.ArrayMap
import app.endiq.turtlelauncher.InfoDistributor
import app.endiq.turtlelauncher.feature.accounts.AccountType
import app.endiq.turtlelauncher.feature.accounts.AccountUtils
import app.endiq.turtlelauncher.feature.customprofilepath.ProfilePathHome
import app.endiq.turtlelauncher.feature.customprofilepath.ProfilePathHome.Companion.getLibrariesHome
import app.endiq.turtlelauncher.feature.log.Logging
import app.endiq.turtlelauncher.feature.version.Version
import app.endiq.turtlelauncher.utils.ZHTools
import app.endiq.turtlelauncher.utils.path.LibPath
import app.endiq.turtlelauncher.utils.path.PathManager
import app.endiq.turtlelauncher.AWTCanvasView
import app.endiq.turtlelauncher.JMinecraftVersionList
import app.endiq.turtlelauncher.Tools
import app.endiq.turtlelauncher.multirt.Runtime
import app.endiq.turtlelauncher.utils.JSONUtils
import app.endiq.turtlelauncher.value.MinecraftAccount
import org.jackhuang.hmcl.util.versioning.VersionNumber
import java.io.File

class LaunchArgs(
    private val account: MinecraftAccount,
    private val gameDirPath: File,
    private val minecraftVersion: Version,
    private val versionInfo: JMinecraftVersionList.Version,
    private val versionFileName: String,
    private val runtime: Runtime,
    private val launchClassPath: String
) {
    fun getAllArgs(): List<String> {
        val argsList: MutableList<String> = ArrayList()

        argsList.addAll(getJavaArgs())
        argsList.addAll(getMinecraftJVMArgs())
        argsList.addAll(getCdsArgs())

        argsList.removeAll {
            it.startsWith("-Djava.library.path=") ||
                it.startsWith("-Djna.boot.library.path=") ||
                it.startsWith("-Dos.arch=") ||
                it.startsWith("-Dorg.lwjgl.librarypath=") ||
                it.startsWith("-Dorg.lwjgl.system.SharedLibraryExtractPath=")
        }
        val nativeLibraryPath = resolveNativeLibraryPath()
        val guestArchitecture = app.endiq.turtlelauncher.Architecture.archAsString(
            app.endiq.turtlelauncher.Architecture.getProcessArchitecture()
        )
        argsList.add("-Dos.arch=$guestArchitecture")
        argsList.add("-Djava.library.path=$nativeLibraryPath")
        argsList.add("-Djna.boot.library.path=$nativeLibraryPath")
        // Mojang's NativeLibrariesBootstrap (MC 26.3+) inspects org.lwjgl.librarypath as a
        // single directory when diagnosing native loads, and LWJGL checks it first before
        // falling back to java.library.path. Pointing it directly at DIR_NATIVE_LIB ensures
        // bundled liblwjgl.so / libSDL3.so / libopenal.so are found immediately.
        argsList.add("-Dorg.lwjgl.librarypath=${PathManager.DIR_NATIVE_LIB}")

        val useOfficialLwjgl = Tools.resolveLwjglMode(versionInfo) == Tools.LwjglMode.NEW_SDL
        if (useOfficialLwjgl) {
            // LWJGL 3.4.x's auto allocator selects JEmalloc when lwjgl-jemalloc is on
            // the classpath. The desktop natives-linux classifier is deliberately not
            // used on Android and the app's ARM64 AAR does not ship jemalloc. Explicitly
            // choose LWJGL's supported stdlib allocator, which uses malloc/free from the
            // already-loaded Android-built liblwjgl.so and avoids loading libjemalloc.so.
            argsList.removeAll { it.startsWith("-Dorg.lwjgl.system.allocator=") }
            argsList.add("-Dorg.lwjgl.system.allocator=system")
        }

        // Keep extracted LWJGL resources isolated by Minecraft version, LWJGL version,
        // and Android ABI. Do not reuse a path from inherited/third-party metadata: it
        // can point at stale libraries from another runtime or architecture.
        val lwjglModuleVersion = versionInfo.libraries.orEmpty()
            .asSequence()
            .mapNotNull { it?.name?.toString() }
            .firstOrNull { name ->
                name.startsWith("org.lwjgl:lwjgl:") && name.split(':').size == 3
            }
            ?.split(':')
            ?.getOrNull(2)
            ?.replace(Regex("[^A-Za-z0-9._-]"), "_")
            ?: "bundled"
        val androidAbi = app.endiq.turtlelauncher.Architecture.archAsString(
            app.endiq.turtlelauncher.Architecture.getProcessArchitecture()
        )
        val versionFolder = minecraftVersion.getVersionName().replace(Regex("[^A-Za-z0-9._-]"), "_")
        val lwjglExtractDir = File(
            PathManager.DIR_CACHE,
            "natives/$versionFolder/lwjgl/$lwjglModuleVersion/$androidAbi"
        )
        if (!lwjglExtractDir.isDirectory && !lwjglExtractDir.mkdirs() && !lwjglExtractDir.isDirectory) {
            Logging.w("LaunchArgs", "Could not create LWJGL extraction directory: ${lwjglExtractDir.absolutePath}")
        }
        argsList.add("-Dorg.lwjgl.system.SharedLibraryExtractPath=${lwjglExtractDir.absolutePath}")

        // Legacy Minecraft needs the launcher's Android-patched GLFW compatibility bundle.
        // SDL-era versions instead use the complete LWJGL module set from their own
        // version metadata, keeping Callback/FFICIF and generated SDL callbacks ABI-matched.
        // The independent turtle-filedialogs agent stays on the classpath for both modes.
        val lwjglAbiOverrideClasspath = Tools.getLwjglAbiOverrideClasspath(versionInfo)
        val lwjglClasspathSuffix = if (lwjglAbiOverrideClasspath.isNotEmpty()) ":$lwjglAbiOverrideClasspath" else ""
        val lwjglSupportClasspath = Tools.getLWJGL3ClassPath(useOfficialLwjgl)

        argsList.add("-cp")
        // Sealed LWJGL jars (LWJGL 2 seals org.lwjgl) cannot share a package with the bridge and
        // ABI-override jars, which also provide org.lwjgl classes. Handing the JVM unsealed copies
        // is what stops Forge 1.8.9 dying with "sealing violation: package org.lwjgl is sealed".
        argsList.add(
            JarSealing.unsealClasspath(
                "$lwjglSupportClasspath$lwjglClasspathSuffix:$launchClassPath"
            )
        )

        val lwjglNativeOverride = Tools.getLwjglNativeLibraryOverride(versionInfo)
        if (lwjglNativeOverride != null) {
            argsList.add("-Dorg.lwjgl.libname=$lwjglNativeOverride")
        }


        if (useOfficialLwjgl) {
            val pinnedSdl3 = File(PathManager.DIR_NATIVE_LIB, "libSDL3.so")
            if (pinnedSdl3.isFile) {
                argsList.add("-Dorg.lwjgl.sdl.libname=${pinnedSdl3.absolutePath}")
            }

            argsList.add("-Dturtlelauncher.sdlBootstrap=true")
        }
        // Renderer debug logging opts the guest into LWJGL Debug/DebugLoader (see
        // GameFileDialogs). Off by default: LWJGL debug mode's per-call checks and
        // allocation stack traces are a serious ongoing FPS/heat cost in-game.
        if (app.endiq.turtlelauncher.setting.AllSettings.rendererDebugLogging.getValue()) {
            argsList.add("-Dturtlelauncher.lwjglDebug=true")
        }
        argsList.add("-Dturtlelauncher.realMainClass=${versionInfo.mainClass}")
        argsList.add("app.endiq.turtlelauncher.bridge.GameFileDialogs")
        argsList.addAll(getMinecraftClientArgs())

        return argsList
    }

    private fun getJavaArgs(): List<String> {
        val argsList: MutableList<String> = ArrayList()

        if (AccountUtils.isOtherLoginAccount(account)) {
            val baseUrl = account.otherBaseUrl ?: ""
            if (baseUrl.contains("auth.mc-user.com") || baseUrl.contains("nide8auth")) {
                val serverId = extractNide8ServerId(baseUrl)
                argsList.add("-javaagent:${LibPath.NIDE_8_AUTH.absolutePath}=$serverId")
                argsList.add("-Dnide8auth.client=true")
            } else if (app.endiq.turtlelauncher.authenticator.BattlyAuthlibManager.isBattlyServer(baseUrl)) {
                // Battly ships its own authlib-injector build rather than the generic bundled
                // one, fetched from their file manifest — see BattlyAuthlibManager for why.
                app.endiq.turtlelauncher.authenticator.BattlyAuthlibManager.addJvmArgumentsIfAvailable(argsList)
            } else {
                argsList.add("-javaagent:${LibPath.AUTHLIB_INJECTOR.absolutePath}=$baseUrl")
            }
        } else if (account.accountType == app.endiq.turtlelauncher.feature.accounts.AccountType.LOCAL.type &&
            app.endiq.turtlelauncher.setting.AllSettings.localSkinServerEnabled.getValue()
        ) {
            val port = app.endiq.turtlelauncher.feature.skin.TurtleSkinServer.ensureStarted(
                app.endiq.turtlelauncher.setting.AllSettings.localSkinServerLanVisible.getValue()
            )
            if (port > 0 && LibPath.AUTHLIB_INJECTOR.isFile) {
                val apiRoot = app.endiq.turtlelauncher.feature.skin.TurtleSkinServer.apiRootUrl()
                argsList.add("-javaagent:${LibPath.AUTHLIB_INJECTOR.absolutePath}=$apiRoot")
            } else {
                Logging.e("LaunchArgs", "Local skin server unavailable (port=$port, authlib present=${LibPath.AUTHLIB_INJECTOR.isFile}) - local account will show the default skin")
            }
        }

        argsList.addAll(getCacioJavaArgs(runtime.javaVersion == 8))

        val is7 = VersionNumber.compare(VersionNumber.asVersion(versionInfo.id ?: "0.0").canonical, "1.12") < 0
        val configFilePath = if (is7) LibPath.LOG4J_XML_1_7 else LibPath.LOG4J_XML_1_12
        argsList.add("-Dlog4j.configurationFile=${configFilePath.absolutePath}")

        return argsList
    }

    private fun resolveNativeLibraryPath(): String {
        val versionSpecificNativesDir = File(PathManager.DIR_CACHE, "natives/${minecraftVersion.getVersionName()}")
        if (!versionSpecificNativesDir.exists()) versionSpecificNativesDir.mkdirs()
        return "${versionSpecificNativesDir.absolutePath}:${PathManager.DIR_NATIVE_LIB}"
    }

    private fun getCdsArgs(): List<String> {
        return emptyList()
    }

    private fun getMinecraftJVMArgs(): Array<String> {
        val versionInfo = Tools.getVersionInfo(minecraftVersion, true)

        val varArgMap: MutableMap<String, String?> = android.util.ArrayMap()
        varArgMap["classpath_separator"] = ":"
        varArgMap["library_directory"] = getLibrariesHome()
        varArgMap["version_name"] = versionInfo.id
        val writableNativesDir = File(PathManager.DIR_CACHE, "natives/${versionInfo.id}").apply {
            if (!exists()) mkdirs()
        }
        varArgMap["natives_directory"] = writableNativesDir.absolutePath

        val minecraftArgs: MutableList<String> = java.util.ArrayList()
        versionInfo.arguments?.let {
            fun String.addIgnoreListIfHas(): String {
                if (startsWith("-DignoreList=")) return "$this,$versionFileName.jar"
                return this
            }
            it.jvm?.forEach { arg ->
                if (arg is String) {
                    minecraftArgs.add(arg.addIgnoreListIfHas())
                }
            }
        }
        return JSONUtils.insertJSONValueList(minecraftArgs, varArgMap).toTypedArray()
    }

    private fun getMinecraftClientArgs(): Array<String> {
        val verArgMap: MutableMap<String, String> = ArrayMap()
        // These Java fields are platform types: a null sneaking in (partial account
        // JSON, legacy file, version inheriting from a parent) NPEs the non-null
        // map put / replace call and kills the launch. Defaults keep it alive.
        verArgMap["auth_session"] = account.accessToken ?: "0"
        verArgMap["auth_access_token"] = account.accessToken ?: "0"
        verArgMap["auth_player_name"] = account.username ?: "Steve"
        verArgMap["auth_uuid"] = (account.profileId ?: "00000000-0000-0000-0000-000000000000").replace("-", "")
        verArgMap["auth_xuid"] = account.xuid ?: "0"
        verArgMap["assets_root"] = ProfilePathHome.getAssetsHome()
        verArgMap["assets_index_name"] = versionInfo.assets ?: "legacy"
        verArgMap["game_assets"] = ProfilePathHome.getAssetsHome()
        verArgMap["game_directory"] = gameDirPath.absolutePath
        verArgMap["user_properties"] = "{}"
        verArgMap["user_type"] = if (account.accountType == AccountType.MICROSOFT.type) "msa" else "legacy"
        verArgMap["version_name"] = versionInfo.inheritsFrom ?: versionInfo.id ?: "unknown"

        setLauncherInfo(verArgMap)

        val minecraftArgs: MutableList<String> = ArrayList()
        versionInfo.arguments?.apply {
            game.forEach { if (it is String) minecraftArgs.add(it) }
        }

        val resolvedArgs = JSONUtils.insertJSONValueList(
            splitAndFilterEmpty(
                versionInfo.minecraftArguments ?:
                Tools.fromStringArray(minecraftArgs.toTypedArray())
            ).toList(), verArgMap
        )

        // MC 26.4+: "Default" graphics API now behaves as "Prefer Vulkan" (tries the
        // RenderPearl Vulkan backend first, falls back to OpenGL only if device creation
        // fails). That fallback is a vanilla engine bug: it never actually creates/makes
        // current a GL context for the fallback window, so GlDevice's constructor aborts
        // the whole JVM calling glGetString ("[LWJGL] ... No context is current") instead
        // of showing a normal crash screen - hit hard on GPUs whose Vulkan driver doesn't
        // meet RenderPearl's Vulkan 1.2 feature bar (synchronization2/timelineSemaphore/
        // hostQueryReset/shaderDrawParameters/samplerAnisotropy), which is common on older
        // mobile GPUs (PowerVR Rogue included) and isn't something any renderer choice in
        // this launcher fixes - none of GL4ES/LTW/MobileGlues/the Gallium renderers feed a
        // RenderPearl-conformant native Vulkan backend; Mojang's own Vulkan probe always
        // queries the raw system driver directly (see egl_bridge.c's load_vulkan()),
        // regardless of POJAV_RENDERER. Every one of this launcher's renderers ultimately
        // renders through Mojang's GlBackend anyway, so forcing OpenGL up front costs
        // nothing and just skips the broken auto-try/fallback path entirely.
        val baseVersionId = versionInfo.inheritsFrom ?: versionInfo.id ?: ""
        return if (isMinecraftVersionAtLeast(baseVersionId, 26, 4, 0)) {
            (resolvedArgs + arrayOf("--graphicsBackend", "opengl")).toTypedArray()
        } else {
            resolvedArgs.toTypedArray()
        }
    }

    private fun setLauncherInfo(verArgMap: MutableMap<String, String>) {
        verArgMap["launcher_name"] = InfoDistributor.LAUNCHER_NAME
        verArgMap["launcher_version"] = ZHTools.getVersionName()
        verArgMap["version_type"] = minecraftVersion.getCustomInfo()
            .takeIf { it.isNotEmpty() && it.isNotBlank() }
            ?: versionInfo.type
    }

    private fun splitAndFilterEmpty(arg: String): Array<String> {
        val list: MutableList<String> = ArrayList()
        arg.split(" ").forEach {
            if (it.isNotEmpty()) list.add(it)
        }
        return list.toTypedArray()
    }

    companion object {

        /** A newer installed JVM remains eligible, matching the launcher's historical fallback behavior. */
        @JvmStatic
        fun isRuntimeCompatible(requiredJava: Int, installedJava: Int): Boolean =
            installedJava >= requiredJava

        /**
         * Returns the actual Java major version required for [mcVersionId],
         * fully overriding Mojang's JSON value since it isn't reliable across
         * the whole version range (only used as a last-resort fallback for
         * versions we don't explicitly recognise, e.g. very old alphas).
         */
        @JvmStatic
        fun resolveRequiredJava(mcVersionId: String, jsonMajorVersion: Int): Int {
            val cleaned = mcVersionId.trim()
            // Legacy weekly snapshots ("13w36a", "20w51a", "24w14a", ...) are single-segment
            // YY + 'w' + WW strings, NOT major.minor dotted releases.
            if (isWeeklySnapshotId(cleaned)) {
                val year = cleaned.substring(0, 2).toIntOrNull() ?: 0
                val week = cleaned.substring(3).takeWhile { it.isDigit() }.toIntOrNull() ?: 0
                return when {
                    year > 24 || (year == 24 && week >= 14) -> 21 // 1.20.5 snapshots (24w14a+)
                    year > 21 || (year == 21 && week >= 19) -> 17 // 1.17 snapshots (21w19a+)
                    jsonMajorVersion > 0                    -> jsonMajorVersion
                    else                                    -> 8
                }
            }

            if (leadingVersionSegmentInt(cleaned, 0) >= 26) {
                // 26.x branch (new versioning scheme, no "1." prefix) — 26.1+ needs Java 25
                if (isMinecraftVersionAtLeast(cleaned, 26, 1, 0)) return 25
                // Very early 26.0.x betas that predate the 26.1 cutoff — no
                // explicit rule for these yet, defer to Mojang's JSON value.
                return if (jsonMajorVersion > 0) jsonMajorVersion else 25
            }

            // 1.x branch (1.17 switched to Java 16/17; bundled tier is Java 17)
            if (isMinecraftVersionAtLeast(cleaned, 1, 20, 5)) return 21
            if (isMinecraftVersionAtLeast(cleaned, 1, 17, 0)) return 17
            if (isMinecraftVersionAtLeast(cleaned, 1, 0, 0)) return 8
            if (cleaned.startsWith("0.") || cleaned.startsWith("a1.") ||
                cleaned.startsWith("b1.") || cleaned.startsWith("c0.") ||
                cleaned.startsWith("inf-") || cleaned.startsWith("in-") ||
                cleaned.startsWith("rd-")
            ) {
                return 8
            }

            // Unrecognised/non-numeric version id (e.g. custom modpack labels)
            // — fall back to whatever Mojang's JSON says rather than guessing.
            return if (jsonMajorVersion > 0) jsonMajorVersion else 8
        }

        private fun isWeeklySnapshotId(mcVersionId: String): Boolean {
            return mcVersionId.length >= 5 &&
                !mcVersionId.contains('.') &&
                mcVersionId[0].isDigit() &&
                mcVersionId[1].isDigit() &&
                mcVersionId[2].lowercaseChar() == 'w' &&
                mcVersionId[3].isDigit()
        }

        /**
         * Extracts the leading run of digits from the dot-segment at [index] of
         * [mcVersionId] (e.g. segment "3-snapshot-4" → 3, "21" → 21). Returns
         * [default] if the segment is missing or has no leading digits.
         */
        private fun leadingVersionSegmentInt(mcVersionId: String, index: Int, default: Int = 0): Int {
            val segment = mcVersionId.split(".").getOrNull(index) ?: return default
            val digits = segment.takeWhile { it.isDigit() }
            return digits.toIntOrNull() ?: default
        }

        /**
         * Returns true when [mcVersionId] is at least [major].[minor].[patch].
         *
         * Handles both new-style "26.x.y" and legacy "1.x.y" MC version IDs, as
         * well as snapshot/pre-release suffixes on any segment (e.g.
         * "26.3-snapshot-4", "1.21.4-rc1") by only reading the leading digits
         * of each dot-separated segment and ignoring everything after them.
         * Missing patch segment is treated as 0.
         */
        @JvmStatic
        fun isMinecraftVersionAtLeast(
            mcVersionId: String,
            major: Int,
            minor: Int,
            patch: Int = 0
        ): Boolean {
            return try {
                val cleaned = mcVersionId.trim()
                if (isWeeklySnapshotId(cleaned)) return false
                val vMajor = leadingVersionSegmentInt(cleaned, 0)
                val vMinor = leadingVersionSegmentInt(cleaned, 1)
                val vPatch = leadingVersionSegmentInt(cleaned, 2)
                when {
                    vMajor != major -> vMajor > major
                    vMinor != minor -> vMinor > minor
                    else            -> vPatch >= patch
                }
            } catch (_: Exception) {
                false
            }
        }

        @JvmStatic
        fun getCacioJavaArgs(isJava8: Boolean): List<String> {
            val argsList: MutableList<String> = ArrayList()

            argsList.add("-Djava.awt.headless=false")
            argsList.add("-Dcacio.managed.screensize=" + AWTCanvasView.AWT_CANVAS_WIDTH + "x" + AWTCanvasView.AWT_CANVAS_HEIGHT)
            argsList.add("-Dcacio.font.fontmanager=sun.awt.X11FontManager")
            argsList.add("-Dcacio.font.fontscaler=sun.font.FreetypeFontScaler")
            argsList.add("-Dswing.defaultlaf=javax.swing.plaf.nimbus.NimbusLookAndFeel")
            if (isJava8) {
                argsList.add("-Dawt.toolkit=net.java.openjdk.cacio.ctc.CTCToolkit")
                argsList.add("-Djava.awt.graphicsenv=net.java.openjdk.cacio.ctc.CTCGraphicsEnvironment")
            } else {
                argsList.add("-Dawt.toolkit=com.github.caciocavallosilano.cacio.ctc.CTCToolkit")
                argsList.add("-Djava.awt.graphicsenv=com.github.caciocavallosilano.cacio.ctc.CTCGraphicsEnvironment")
                argsList.add("-javaagent:" + LibPath.CACIO_17_AGENT.getAbsolutePath())
                argsList.add("--add-exports=java.desktop/java.awt=ALL-UNNAMED")
                argsList.add("--add-exports=java.desktop/java.awt.peer=ALL-UNNAMED")
                argsList.add("--add-exports=java.desktop/sun.awt.image=ALL-UNNAMED")
                argsList.add("--add-exports=java.desktop/sun.java2d=ALL-UNNAMED")
                argsList.add("--add-exports=java.desktop/java.awt.dnd.peer=ALL-UNNAMED")
                argsList.add("--add-exports=java.desktop/sun.awt=ALL-UNNAMED")
                argsList.add("--add-exports=java.desktop/sun.awt.event=ALL-UNNAMED")
                argsList.add("--add-exports=java.desktop/sun.awt.datatransfer=ALL-UNNAMED")
                argsList.add("--add-exports=java.desktop/sun.font=ALL-UNNAMED")
                argsList.add("--add-opens=java.base/java.util=ALL-UNNAMED")
                argsList.add("--add-opens=java.desktop/java.awt=ALL-UNNAMED")
                argsList.add("--add-opens=java.desktop/sun.font=ALL-UNNAMED")
                argsList.add("--add-opens=java.desktop/sun.java2d=ALL-UNNAMED")
                argsList.add("--add-opens=java.base/java.lang.reflect=ALL-UNNAMED")
                argsList.add("--add-opens=java.base/java.net=ALL-UNNAMED")
            }

            val cacioClassPath = StringBuilder()
            cacioClassPath.append("-Xbootclasspath/").append(if (isJava8) "p" else "a")
            val cacioFiles = if (isJava8) LibPath.CACIO_8 else LibPath.CACIO_17
            cacioFiles.listFiles()?.onEach {
                if (it.name.endsWith(".jar")) cacioClassPath.append(":").append(it.absolutePath)
            }
            argsList.add(cacioClassPath.toString())

            return argsList
        }

        fun extractNide8ServerId(baseUrl: String): String {
            val cleaned = baseUrl.trimEnd('/')
            val prefixes = listOf(
                "https://auth.mc-user.com:233/",
                "http://auth.mc-user.com:233/",
                "https://nide8auth.com:233/",
                "http://nide8auth.com:233/"
            )
            for (prefix in prefixes) {
                if (cleaned.startsWith(prefix)) {
                    return cleaned.removePrefix(prefix).trimEnd('/')
                }
            }
            val lastSlash = cleaned.lastIndexOf('/')
            return if (lastSlash >= 0 && lastSlash < cleaned.length - 1)
                cleaned.substring(lastSlash + 1)
            else
                cleaned
        }
    }
}
