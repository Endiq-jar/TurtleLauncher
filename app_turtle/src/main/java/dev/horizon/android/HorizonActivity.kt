package dev.horizon.android

import android.app.NativeActivity
import android.content.Intent
import android.os.Bundle
import android.system.Os
import android.util.Log
import android.view.MotionEvent
import android.util.DisplayMetrics
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.endiq.turtlelauncher.bridge.NativeFileDialogs
import java.io.File
import java.util.UUID
import app.endiq.turtlelauncher.LwjglGlfwKeycode
import app.endiq.turtlelauncher.Tools
import app.endiq.turtlelauncher.customcontrols.ControlData
import app.endiq.turtlelauncher.customcontrols.ControlLayout
import app.endiq.turtlelauncher.customcontrols.keyboard.CharacterSenderStrategy
import app.endiq.turtlelauncher.customcontrols.keyboard.TouchCharInput
import app.endiq.turtlelauncher.customcontrols.mouse.InGameEventProcessor
import app.endiq.turtlelauncher.customcontrols.mouse.TouchEventProcessor
import org.lwjgl.glfw.CallbackBridge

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
 * When HYPER_HORIZON_HOST_CONTROLS is enabled, TurtleLauncher adds its own configurable
 * ControlLayout above the NativeActivity surface and forwards its GLFW input through the
 * HorizonInput JNI callbacks. Otherwise Horizon's native touch controls remain in use.
 */
@Suppress("unused")
open class HorizonActivity : NativeActivity() {

    companion object {
        const val EXTRA_ENGINE_HOME = "dev.horizon.android.extra.ENGINE_HOME"
        const val EXTRA_GAME_DIR = "dev.horizon.android.extra.GAME_DIR"
        const val EXTRA_SESSION_FILE = "dev.horizon.android.extra.SESSION_FILE"
        const val EXTRA_HOST_CONTROLS = "dev.horizon.android.extra.HOST_CONTROLS"
        const val EXTRA_CONTROL_LAYOUT_PATH = "dev.horizon.android.extra.CONTROL_LAYOUT_PATH"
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

    private var turtleControlLayout: ControlLayout? = null
    private var touchCharInput: TouchCharInput? = null
    private var menuMouseCaptured = false
    private var originalWorkingDirectory: String? = null
    private lateinit var inGameTouch: InGameEventProcessor
    private val inMenuTouch = object : TouchEventProcessor {
        private var pointerId = MotionEvent.INVALID_POINTER_ID
        private var mousePressed = false
        private var lastX = 0f
        private var lastY = 0f

        private fun moveCursor(x: Float, y: Float) {
            // The Rust window renders at the NativeActivity's full surface size. Do not apply
            // TurtleLauncher's Java-runtime resolutionRatio to these coordinates.
            CallbackBridge.mouseX = x
            CallbackBridge.mouseY = y
            HorizonInput.nativeCursor(x, y)
        }

        override fun processTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    pointerId = event.getPointerId(event.actionIndex)
                    lastX = event.getX(event.actionIndex)
                    lastY = event.getY(event.actionIndex)
                    moveCursor(lastX, lastY)
                    HorizonInput.nativeMouseButton(LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT.toInt(), true)
                    mousePressed = true
                }
                MotionEvent.ACTION_MOVE -> {
                    val index = event.findPointerIndex(pointerId)
                    if (index >= 0) {
                        lastX = event.getX(index)
                        lastY = event.getY(index)
                        moveCursor(lastX, lastY)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                    if (event.actionMasked == MotionEvent.ACTION_CANCEL ||
                        event.getPointerId(event.actionIndex) == pointerId
                    ) {
                        if (event.actionMasked != MotionEvent.ACTION_CANCEL) {
                            val index = event.findPointerIndex(pointerId)
                            if (index >= 0) moveCursor(event.getX(index), event.getY(index))
                        }
                        if (mousePressed) {
                            HorizonInput.nativeMouseButton(LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT.toInt(), false)
                        }
                        mousePressed = false
                        pointerId = MotionEvent.INVALID_POINTER_ID
                    }
                }
            }
            return true
        }

        override fun cancelPendingActions() {
            if (mousePressed) {
                HorizonInput.nativeMouseButton(LwjglGlfwKeycode.GLFW_MOUSE_BUTTON_LEFT.toInt(), false)
            }
            mousePressed = false
            pointerId = MotionEvent.INVALID_POINTER_ID
        }
    }
    private val turtleTouch = object : TouchEventProcessor {
        private var activeProcessor: TouchEventProcessor? = null

        override fun processTouchEvent(event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_DOWN || activeProcessor == null) {
                // Query the native engine at gesture start instead of relying only on the
                // 250 ms UI poll. The game can enter/leave mouse capture between polls; using
                // stale state sends the first gameplay swipe to the menu cursor (or vice versa).
                activeProcessor = if (isNativeMouseGrabbed()) inGameTouch else inMenuTouch
            }
            val active = activeProcessor ?: inMenuTouch
            val handled = active.processTouchEvent(event)
            if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                activeProcessor = null
            }
            return handled
        }

        override fun cancelPendingActions() {
            activeProcessor?.cancelPendingActions()
            activeProcessor = null
        }
    }
    private val horizonInput = object : CallbackBridge.HostInput {
        override fun key(key: Int, pressed: Boolean) = HorizonInput.nativeKey(key, pressed)
        override fun text(text: String) = HorizonInput.nativeText(text)
        override fun cursor(x: Float, y: Float) = HorizonInput.nativeCursor(x, y)
        override fun mouseButton(button: Int, pressed: Boolean) = HorizonInput.nativeMouseButton(button, pressed)
        override fun scroll(x: Double, y: Double) = HorizonInput.nativeScroll(x, y)
        override fun isGrabbing(): Boolean = runCatching { HorizonInput.nativeIsGrabbed() }.getOrDefault(false)
    }
    private val refreshGrabState = object : Runnable {
        override fun run() {
            if (CallbackBridge.hasHostInput()) {
                isNativeMouseGrabbed()
                window.decorView.postDelayed(this, 250L)
            }
        }
    }

    /** Read the current native state and keep the launcher's cached control state in sync. */
    private fun isNativeMouseGrabbed(): Boolean {
        val grabbed = runCatching { horizonInput.isGrabbing() }
            .getOrDefault(CallbackBridge.isGrabbing())
        CallbackBridge.setGrabbingState(grabbed)
        return grabbed
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // NativeActivity starts android_main from super.onCreate. Set the hand-off first.
        setupHorizonHandoffEnvironment()
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (intent?.getBooleanExtra(EXTRA_HOST_CONTROLS, false) == true) {
            initializeTurtleInput()
            CallbackBridge.setHostInput(horizonInput)
            installTurtleControls()
            window.decorView.post(refreshGrabState)
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).let { controller ->
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun initializeTurtleInput() {
        val metrics = DisplayMetrics().apply { setTo(resources.displayMetrics) }
        Tools.currentDisplayMetrics = metrics
        CallbackBridge.physicalWidth = metrics.widthPixels
        CallbackBridge.physicalHeight = metrics.heightPixels
        CallbackBridge.windowWidth = metrics.widthPixels
        CallbackBridge.windowHeight = metrics.heightPixels
        inGameTouch = InGameEventProcessor(1.4 * (1080f / metrics.heightPixels.coerceAtLeast(1)))
    }

    /** Adds TurtleLauncher's own configurable touch controls above the native game surface. */
    private fun installTurtleControls() {
        val keyboardInput = TouchCharInput(this).apply {
            setCharacterSender(object : CharacterSenderStrategy {
                override fun sendBackspace() = sendNativeKeyTap(LwjglGlfwKeycode.GLFW_KEY_BACKSPACE.toInt())
                override fun sendEnter() = sendNativeKeyTap(LwjglGlfwKeycode.GLFW_KEY_ENTER.toInt())
                override fun sendChar(character: Char) = HorizonInput.nativeText(character.toString())
            })
        }
        touchCharInput = keyboardInput
        addContentView(keyboardInput, FrameLayout.LayoutParams(1, 1))

        val controls = ControlLayout(this)
        controls.setModifiable(false)
        controls.setHostTouchProcessor(turtleTouch)
        controls.setHostSpecialActionHandler { keyCode, isDown ->
            when (keyCode) {
                ControlData.SPECIALBTN_KEYBOARD -> {
                    if (isDown) keyboardInput.switchKeyboardState()
                    true
                }
                ControlData.SPECIALBTN_VIRTUALMOUSE -> {
                    if (isDown) toggleNativeMenuMouse()
                    true
                }
                else -> false
            }
        }
        // Horizon does not reliably signal cursor-grab changes on Android. Keep configured
        // touch controls visible rather than making the overlay disappear in active gameplay.
        controls.setHostControlsAlwaysVisible(true)
        val layoutPath = intent?.getStringExtra(EXTRA_CONTROL_LAYOUT_PATH)
        try {
            controls.loadLayout(layoutPath)
        } catch (error: Throwable) {
            Log.w(TAG, "Could not load TurtleLauncher controls; falling back to bundled default.json", error)
            runCatching { controls.loadLayout(null as String?) }
        }
        controls.setMenuListener {
            HorizonInput.nativeKey(LwjglGlfwKeycode.GLFW_KEY_ESCAPE.toInt(), true)
            HorizonInput.nativeKey(LwjglGlfwKeycode.GLFW_KEY_ESCAPE.toInt(), false)
        }
        controls.toggleControlVisible()
        turtleControlLayout = controls
        addContentView(
            controls,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )
    }

    private fun sendNativeKeyTap(keyCode: Int) {
        HorizonInput.nativeKey(keyCode, true)
        HorizonInput.nativeKey(keyCode, false)
    }

    private fun toggleNativeMenuMouse() {
        val next = !menuMouseCaptured
        try {
            HorizonInput.nativeSetMenuMouseCapture(next, CallbackBridge.mouseX, CallbackBridge.mouseY)
            menuMouseCaptured = next
        } catch (error: Throwable) {
            Log.w(TAG, "RustEngine does not support the host menu-mouse toggle", error)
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

        // The native client uses its process working directory as --gameDir (world saves,
        // options.txt and resources). NativeActivity otherwise inherits the launcher's cwd,
        // which can point outside the selected Minecraft instance and make world creation fail.
        try {
            originalWorkingDirectory = NativeFileDialogs.changeWorkingDirectory(gameHome.absolutePath)
                ?: throw IllegalStateException("chdir returned no previous directory")
            Log.i(TAG, "RustEngine game directory: ${gameHome.absolutePath}")
        } catch (error: Throwable) {
            Log.e(TAG, "Could not set RustEngine game directory to ${gameHome.absolutePath}", error)
        }

        File(gameHome, "logs").mkdirs()
        File(gameHome, "crash-reports").mkdirs()
        OPTIONAL_ENV_KEYS.forEach(::unsetEnv)

        // HYPER_HORIZON_HOME is the embedded host's engine/account home. HORIZON_HOME is the
        // selected instance's home for native logs and crash reports. HOME remains the engine
        // home for the native launcher.
        setEnv(ENV_HOME, engineHome.absolutePath)
        setEnv("HOME", engineHome.absolutePath)
        setEnv("HORIZON_HOME", gameHome.absolutePath)
        setEnv("RUST_LOG", "info")
        Log.i(TAG, "RustEngine log file: ${File(gameHome, "logs/latest.log").absolutePath}")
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

        // Host controls suppress the native touch overlay; TurtleLauncher supplies its own
        // ControlLayout and routes its GLFW callbacks through HorizonInput.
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
    override fun onDestroy() {
        window.decorView.removeCallbacks(refreshGrabState)
        if (CallbackBridge.hasHostInput()) {
            CallbackBridge.setHostInput(null)
        }
        turtleControlLayout = null
        touchCharInput?.disable()
        touchCharInput = null
        if (menuMouseCaptured) {
            runCatching {
                HorizonInput.nativeSetMenuMouseCapture(false, CallbackBridge.mouseX, CallbackBridge.mouseY)
            }
            menuMouseCaptured = false
        }
        originalWorkingDirectory?.let { directory ->
            if (NativeFileDialogs.changeWorkingDirectory(directory) == null) {
                Log.w(TAG, "Could not restore launcher working directory to $directory")
            }
            originalWorkingDirectory = null
        }
        super.onDestroy()
    }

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
