/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.endiq.turtlelauncher.ui.activities

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.Display
import android.view.InputDevice
import android.view.KeyEvent
import android.view.Surface
import android.view.TextureView
import android.view.TextureView.SurfaceTextureListener
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.annotation.Keep
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jakewharton.processphoenix.ProcessPhoenix
import com.movtery.inputmap.keycodes.LwjglGlfwKeycode
import com.endiq.turtlelauncher.BuildKeys
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.bridge.CURSOR_DISABLED
import com.endiq.turtlelauncher.bridge.FliteTts
import com.endiq.turtlelauncher.bridge.LoggerBridge
import com.endiq.turtlelauncher.bridge.ZLBridge
import com.endiq.turtlelauncher.bridge.ZLBridgeStates
import com.endiq.turtlelauncher.game.account.Account
import com.endiq.turtlelauncher.game.input.AWTCharSender
import com.endiq.turtlelauncher.game.input.CharacterSenderStrategy
import com.endiq.turtlelauncher.game.input.LWJGLCharSender
import com.endiq.turtlelauncher.game.launch.GameLauncher
import com.endiq.turtlelauncher.game.launch.GameService
import com.endiq.turtlelauncher.game.launch.JvmLaunchInfo
import com.endiq.turtlelauncher.game.launch.JvmLauncher
import com.endiq.turtlelauncher.game.launch.LaunchConfig
import com.endiq.turtlelauncher.game.launch.Launcher
import com.endiq.turtlelauncher.game.launch.handler.AbstractHandler
import com.endiq.turtlelauncher.game.launch.handler.GameHandler
import com.endiq.turtlelauncher.game.launch.handler.HandlerType
import com.endiq.turtlelauncher.game.launch.handler.JVMHandler
import com.endiq.turtlelauncher.game.multirt.RuntimesManager
import com.endiq.turtlelauncher.game.plugin.PluginLoader
import com.endiq.turtlelauncher.game.renderer.Renderers
import com.endiq.turtlelauncher.game.sdl.SdlBridge
import com.endiq.turtlelauncher.game.version.installed.Version
import com.endiq.turtlelauncher.setting.ControlSettings
import com.endiq.turtlelauncher.setting.GameUiSettings
import com.endiq.turtlelauncher.setting.MiscSettings
import com.endiq.turtlelauncher.feature.shizuku.ShizukuActions
import com.endiq.turtlelauncher.setting.RendererSettings
import com.endiq.turtlelauncher.ui.fragments.GameOverlayFragment
import com.endiq.turtlelauncher.setting.enums.ResolutionRule
import com.endiq.turtlelauncher.terracotta.TerracottaVPNService
import com.endiq.turtlelauncher.ui.base.BaseAppCompatActivity
import com.endiq.turtlelauncher.ui.base.BaseViewActivity
import com.endiq.turtlelauncher.ui.control.input.InputMagnifierState
import com.endiq.turtlelauncher.ui.control.input.TextInputMode
import com.endiq.turtlelauncher.ui.screens.game.elements.OpenFolderOperation
import com.endiq.turtlelauncher.ui.toAndroidString
import com.endiq.turtlelauncher.utils.computeGameDisplayLayout
import com.endiq.turtlelauncher.utils.computeGameRenderSize
import com.endiq.turtlelauncher.utils.device.PhysicalMouseChecker
import com.endiq.turtlelauncher.utils.getDisplayFriendlyRes
import com.endiq.turtlelauncher.utils.getParcelableSafely
import com.endiq.turtlelauncher.viewmodel.ErrorViewModel
import com.endiq.turtlelauncher.viewmodel.EventViewModel
import com.endiq.turtlelauncher.viewmodel.GamepadViewModel
import com.endiq.turtlelauncher.viewmodel.NoteWeaverOperation
import com.endiq.turtlelauncher.viewmodel.NoteWeaverViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.libsdl.app.SDLActivity
import org.libsdl.app.SDLSurface
import org.lwjgl.glfw.CallbackBridge
import java.io.File
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds
import android.graphics.Color as NativeColor
import android.util.Size
import android.view.WindowInsets as AndroidWindowInsets


private const val INTENT_RUN_GAME = "BUNDLE_RUN_GAME"
private const val INTENT_RUN_JAR = "INTENT_RUN_JAR"
private const val INTENT_GAME_CONFIG = "INTENT_GAME_CONFIG"
private const val INTENT_JAR_INFO = "INTENT_JAR_INFO"

data class LaunchSession(
    val activityTitle: String,
    val launcher: Launcher,
    val handler: AbstractHandler,
    val inputSender: CharacterSenderStrategy
)

/** 初始化状态操作流程 */
sealed interface VMOperation {
    /** 初始化数据中 */
    data object Loading : VMOperation
    /** 初始化完成，进入布局阶段 */
    data class Layout(val session: LaunchSession) : VMOperation
}

/** 串行化进程内的重型初始化，覆盖 Activity 重建和多实例并发。 */
private val vmInitializationMutex = Mutex()

/**
 * 一些关键状态须在此存放
 */
class VMViewModel : ViewModel() {
    var isRunning = false

    /**
     * 是否允许VMActivity处理按键
     */
    var keyHandle = true

    private val _screenSize = MutableStateFlow(Size(0, 0))
    /** 屏幕大小 */
    val screenSize = _screenSize.asStateFlow()

    fun updateScreenSize(value: Size) {
        _screenSize.value = value
    }

    suspend fun awaitValidScreenSize(): Size {
        return screenSize.first { it.width > 0 && it.height > 0 }
    }

    private val _onConfigurationChanged = MutableStateFlow(false)
    val onConfigurationChanged = _onConfigurationChanged.asStateFlow()

    fun onConfigurationChanged(value: Boolean = true) {
        _onConfigurationChanged.update { value }
    }

    var sender: CharacterSenderStrategy = LWJGLCharSender
        private set

    private val _openFolderOperation = MutableStateFlow<OpenFolderOperation>(OpenFolderOperation.None)
    /** 启动器内浏览目录（将文件导入该目录） */
    val openFolderOperation = _openFolderOperation.asStateFlow()

    /** 关闭浏览目录 */
    fun clearFolder() {
        _openFolderOperation.update {
            OpenFolderOperation.None
        }
    }

    private val _operation = MutableStateFlow<VMOperation>(VMOperation.Loading)
    val operation = _operation.asStateFlow()

    val currentLayout: VMOperation.Layout?
        get() = operation.value as? VMOperation.Layout

    /**
     * 在后台构建 Session
     *
     * 只有所有启动前置条件完成后，才能通过 [publishSession] 发布
     */
    suspend fun createSession(
        activity: VMActivity,
        bundle: Bundle,
        errorViewModel: ErrorViewModel,
        eventViewModel: EventViewModel,
        gamepadViewModel: GamepadViewModel,
        exitListener: (Int, Boolean) -> Unit,
    ): LaunchSession {
        return when {
            bundle.getBoolean(INTENT_RUN_GAME) -> {
                val config: LaunchConfig = bundle.getParcelableSafely(INTENT_GAME_CONFIG, LaunchConfig::class.java)
                    ?: throw IllegalStateException("No launch config has been set.")

                val launcher = GameLauncher(
                    activity = activity,
                    config = config,
                    onExit = { code, isSignal ->
                        if (code == 0) {
                            val finishedCount = MiscSettings.finishedGame.getValue()
                            if (finishedCount < Int.MAX_VALUE)  {
                                MiscSettings.finishedGame.save(finishedCount + 1)
                            }
                        }
                        exitListener(code, isSignal)
                    },
                    openPath = { folder ->
                        _openFolderOperation.update {
                            OpenFolderOperation.OpenFolder(folder)
                        }
                    }
                )
                // 初始化渲染器设置
                launcher.initRendererConfig()

                sender = LWJGLCharSender

                LaunchSession(
                    activityTitle = config.version.getVersionName(),
                    launcher = launcher,
                    handler = GameHandler(
                        activity = activity,
                        config = config,
                        errorViewModel = errorViewModel,
                        eventViewModel = eventViewModel,
                        gamepadViewModel = gamepadViewModel,
                        gameLauncher = launcher
                    ) { code ->
                        exitListener(code, false)
                    },
                    inputSender = LWJGLCharSender
                )
            }
            bundle.getBoolean(INTENT_RUN_JAR) -> {
                val jvmLaunchInfo: JvmLaunchInfo = bundle.getParcelableSafely(INTENT_JAR_INFO, JvmLaunchInfo::class.java)
                    ?: throw IllegalStateException("No launch jar info has been set.")

                val launcher = JvmLauncher(
                    context = activity,
                    jvmLaunchInfo = jvmLaunchInfo,
                    onExit = exitListener,
                    openPath = { folder ->
                        _openFolderOperation.update {
                            OpenFolderOperation.OpenFolder(folder)
                        }
                    }
                )

                sender = AWTCharSender

                LaunchSession(
                    activityTitle = activity.getString(R.string.execute_jar_title),
                    launcher = launcher,
                    handler = JVMHandler(
                        jvmLauncher = launcher,
                        errorViewModel = errorViewModel,
                        eventViewModel = eventViewModel,
                    ) { code ->
                        exitListener(code, false)
                    },
                    inputSender = AWTCharSender
                )
            }
            else -> error("Unknown VM launch mode")
        }
    }

    /** 在主线程原子发布已完全初始化的 [LaunchSession] */
    fun publishSession(session: LaunchSession): VMOperation.Layout {
        currentLayout?.let { return it } // 已经初始化完成了，拒绝本次发布
        return VMOperation.Layout(session).also { layout ->
            _operation.value = layout
        }
    }

    /**
     * 当前输入法开启状态
     */
    var textInputMode: TextInputMode = TextInputMode.DISABLE

    val inputMagnifierState = InputMagnifierState()

    fun disableInputMode() {
        if (textInputMode == TextInputMode.ENABLE) textInputMode = TextInputMode.DISABLE
    }


    /**
     * 直接发送文本到游戏
     */
    private fun String.sendText() {
        forEach { char ->
            sender.sendChar(char)
        }
    }

    fun sendInputText(text: String) {
        text.sendText()
    }

    fun sendBackspace() {
        sender.sendBackspace()
    }

    fun sendEnder() {
        sender.sendEnter()
    }

    /**
     * 仅处理特殊按键
     */
    fun handleSpecialKey(keyEvent: KeyEvent) {
        when (keyEvent.keyCode) {
            KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_ENTER -> {
                //忽略掉删除事件，避免状态不同步
            }

            KeyEvent.KEYCODE_DPAD_LEFT -> sender.sendLeft()
            KeyEvent.KEYCODE_DPAD_RIGHT -> sender.sendRight()
            KeyEvent.KEYCODE_DPAD_UP -> sender.sendUp()
            KeyEvent.KEYCODE_DPAD_DOWN -> sender.sendDown()

            KeyEvent.KEYCODE_TAB -> sender.sendTab()

            else -> {
                val isSoftKeyboard = (keyEvent.flags and KeyEvent.FLAG_SOFT_KEYBOARD) != 0
                val isTextInput = SDLActivity.isTextInputEvent(keyEvent)
                when {
                    shouldConsumeSdlTextInput(keyEvent) -> sender.sendChar(keyEvent.unicodeChar.toChar())
                    !isSoftKeyboard && !isTextInput -> sender.sendOther(keyEvent)
                }
            }
        }
    }

    /**
     * SDL 渲染路径没有输入代理的文本回调，物理字符键需直接发送文本并消费按键事件
     */
    fun shouldConsumeSdlTextInput(keyEvent: KeyEvent): Boolean {
        return SdlBridge.sdlEnabled && SdlBridge.isSdlRenderActive() &&
                (keyEvent.flags and KeyEvent.FLAG_SOFT_KEYBOARD) == 0 &&
                SDLActivity.isTextInputEvent(keyEvent)
    }

    /**
     * IME 可能清除后续按键的 Meta 状态，Ctrl 本身必须直接同步到 SDL
     */
    fun shouldConsumeSdlModifierKey(keyEvent: KeyEvent): Boolean {
        return SdlBridge.sdlEnabled && SdlBridge.isSdlRenderActive() &&
                (keyEvent.keyCode == KeyEvent.KEYCODE_CTRL_LEFT ||
                        keyEvent.keyCode == KeyEvent.KEYCODE_CTRL_RIGHT)
    }

    /**
     * 返回这个按键事件是否允许被处理
     */
    fun keyCanHandle(keyEvent: KeyEvent): Boolean {
        val keyCode = keyEvent.keyCode
        //因为输入法选区时会发出Shift键的事件，但同步为游戏内的文本进行选区会比较复杂
        //比如选区时没法拿到当前输入框选择了哪些文本，极容易导致输入框与游戏内的文本出现状态差异
        //这类比较打破预期的情况应该尽量避免，所以应该忽略Shift
        val isShift = keyCode == KeyEvent.KEYCODE_SHIFT_LEFT || keyCode == KeyEvent.KEYCODE_SHIFT_RIGHT
        //避免处理Ctrl，大部分输入法不支持处理这个，而在游戏内可能会影响到指针位置
        val isCtrl = keyCode == KeyEvent.KEYCODE_CTRL_LEFT || keyCode == KeyEvent.KEYCODE_CTRL_RIGHT
        return !isShift && !isCtrl
    }
}

class VMActivity : BaseViewActivity(), SurfaceTextureListener {
    override fun isIgnoreNotch(): Boolean = RendererSettings.gameFullScreen.getValue()

    private val errorViewModel: ErrorViewModel by viewModels()

    private val eventViewModel: EventViewModel by viewModels()
    /**
     * 手柄状态存储 ViewModel
     */
    private val gamepadViewModel: GamepadViewModel by viewModels()

    private val vmViewModel: VMViewModel by viewModels()

    private val noteWeaverViewModel: NoteWeaverViewModel by viewModels()

    /** View used to locate the layout hosting SDL's text input bridge. */
    private var gameTextureView: TextureView? = null

    // 当前可用的 SurfaceTexture 及其代次，用于取消尚未执行的旧启动尝试
    private var availableSurfaceTexture: SurfaceTexture? = null
    private var surfaceGeneration = 0L
    private var surfaceLaunchJob: Job? = null


    // Loading 期间仅记录窗口状态，CallbackBridge 就绪后再统一同步
    private var nativeWindowFocused = 0
    private var nativeWindowHovered = 0


    private var magnifierBitmap: Bitmap? = null

    /** Latest captured frame handed to the magnifier view. */
    var magnifierFrame: Bitmap? = null
        private set

    /** Bumped on every captured frame so observers can refresh. */
    var magnifierFrameVersion: Long = 0L
        private set

    private fun captureMagnifierFrame() {
        if (!vmViewModel.inputMagnifierState.isVisible) return
        val textureView = gameTextureView ?: return
        val width = textureView.width
        val height = textureView.height
        if (!textureView.isAvailable || width <= 0 || height <= 0) return

        val bitmap = magnifierBitmap
            ?.takeIf { it.width == width && it.height == height }
            ?: createBitmap(width, height).also {
                magnifierBitmap = it
            }
        val captured = runCatching {
            textureView.getBitmap(bitmap)
        }.getOrNull() ?: return

        magnifierFrame = captured.copy(captured.config ?: Bitmap.Config.ARGB_8888, true)
        magnifierFrameVersion++
    }

    // --- TextureView.SurfaceTextureListener --------------------------------

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        surfaceGeneration++
        availableSurfaceTexture = surface
        val nativeSurface = Surface(surface)
        SdlBridge.prepareSurface(this, nativeSurface, gameTextureView?.parent as? ViewGroup, surface)
        vmViewModel.currentLayout?.session?.handler?.mIsSurfaceDestroyed = false
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        // Window-size refreshes are driven by EventViewModel.Event.Game.RefreshSize.
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        surfaceGeneration++
        if (availableSurfaceTexture === surface) availableSurfaceTexture = null
        surfaceLaunchJob?.cancel()
        surfaceLaunchJob = null

        val nativeSurface = SDLSurface.getNativeSurface()
        if (SdlBridge.beginSurfaceDestroy(surface, nativeSurface)) {
            if (SdlBridge.sdlEnabled) {
                SDLActivity.getSDLSurface()?.surfaceDestroyed()
            }
            SdlBridge.unregisterSurface(nativeSurface)
        }
        vmViewModel.currentLayout?.session?.handler?.mIsSurfaceDestroyed = true
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
        captureMagnifierFrame()
    }

    /** 已请求的目标刷新率，0 表示未请求 */
    private var requestedRefreshRate = 0f

    /** 显示模式变化且当前刷新率低于请求档位时重新选档（如切换分辨率后，同分辨率的最高档位变了） */
    private val displayListener = object : DisplayManager.DisplayListener {
        private var lastRequestAt = 0L

        override fun onDisplayAdded(displayId: Int) {}

        override fun onDisplayRemoved(displayId: Int) {}

        override fun onDisplayChanged(displayId: Int) {
            if (SystemClock.uptimeMillis() - lastRequestAt < 1000L) return // 1 秒冷却防御部分 ROM 频繁回调
            val display = currentDisplay() ?: return
            if (
                display.displayId != displayId ||
                requestedRefreshRate <= 0f ||
                display.mode.refreshRate >= requestedRefreshRate - 0.1f
            ) return
            lastRequestAt = SystemClock.uptimeMillis()
            applyMaxRefreshRatePolicy()
        }
    }

    /** 应用“请求最高刷新率”策略 */
    fun applyMaxRefreshRatePolicy() {
        val display = currentDisplay() ?: return
        if (!RendererSettings.requestMaxRefreshRate.getValue()) {
            requestedRefreshRate = 0f
            setPreferredDisplayModeId(0)
            return
        }
        val best = maxRefreshRateMode(display)
        requestedRefreshRate = best.refreshRate
        setPreferredDisplayModeId(best.modeId)
    }

    /** 当前关联的 Display；API 30 前走已废弃的 getDefaultDisplay */
    private fun currentDisplay(): Display? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display
        else @Suppress("DEPRECATION") windowManager.defaultDisplay
    }

    /** 在与当前模式同分辨率的档位中取最高刷新率档（只比同分辨率，避免选到低分辨率高刷档） */
    private fun maxRefreshRateMode(display: Display): Display.Mode {
        val current = display.mode
        return display.supportedModes.fold(current) { best, mode ->
            if (mode.physicalWidth == current.physicalWidth &&
                mode.physicalHeight == current.physicalHeight &&
                mode.refreshRate > best.refreshRate
            ) mode else best
        }
    }

    /** modeId 传 0 表示清除窗口的显示模式偏好 */
    private fun setPreferredDisplayModeId(modeId: Int) {
        val attributes = window.attributes
        if (attributes.preferredDisplayModeId == modeId) return
        attributes.preferredDisplayModeId = modeId
        window.attributes = attributes
    }

    override fun onDestroy() {
        getSystemService(DisplayManager::class.java)?.unregisterDisplayListener(displayListener)
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        noteWeaverViewModel.attach(this)

        //初始化物理鼠标连接检查器
        PhysicalMouseChecker.initChecker(this)

        //启动前台服务，防止后台网络中断
        runCatching {
            //应用处于后台等受限状态时系统会拒绝启动，此时无需保活，忽略即可
            startService(Intent(this, GameService::class.java))
        }

        window?.apply {
            setBackgroundDrawable(NativeColor.BLACK.toDrawable())
            if (RendererSettings.sustainedPerformance.getValue()) {
                setSustainedPerformanceMode(true)
            }
            addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) // 防止系统息屏
        }

        getSystemService(DisplayManager::class.java)?.registerDisplayListener(displayListener, null)
        applyMaxRefreshRatePolicy()

        //错误信息展示
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                errorViewModel.errorEvents.collect { tm ->
                    errorViewModel.showErrorDialog(
                        context = this@VMActivity,
                        tm = tm
                    )
                }
            }
        }

        lifecycleScope.launch {
            //开始接收事件
            eventViewModel.events.collect { event ->
                when (event) {
                    is EventViewModel.Event.Game.RefreshSize -> {
                        vmViewModel.onConfigurationChanged()
                    }
                    is EventViewModel.Event.Game.OpenNoteWeaver -> {
                        noteWeaverViewModel.openPlayer()
                    }
                    is EventViewModel.Event.Game.SwitchIme -> {
                        vmViewModel.textInputMode = event.mode ?: vmViewModel.textInputMode.switch()
                    }
                    is EventViewModel.Event.Game.KeyHandle -> {
                        vmViewModel.keyHandle = event.handle
                    }
                    is EventViewModel.Event.ShowToast -> {
                        Toast.makeText(
                            this@VMActivity,
                            event.text.toAndroidString(this@VMActivity),
                            event.duration
                        ).show()
                    }
                    else -> { /* Ignore */ }
                }
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (vmViewModel.textInputMode == TextInputMode.ENABLE) {
                    //那应该是想退出输入框了
                    vmViewModel.disableInputMode()
                    return
                }
                // 真实游戏布局尚未挂载，不能发送或缓存无人接收的返回事件
                if (vmViewModel.currentLayout == null) return
                if (!vmViewModel.keyHandle) return

                eventViewModel.sendEvent(EventViewModel.Event.Game.OnBack)
            }
        })

        //关闭菜单之后，每次启动游戏都提醒，防止部分人误触了不知道怎么解决 >:(
        if (!GameUiSettings.showMenuBall.getValue()) {
            Toast.makeText(
                this@VMActivity,
                getString(R.string.game_menu_option_show_menu_hided),
                Toast.LENGTH_LONG
            ).show()
        }

        // The game surface, in-game menu and control overlay are hosted by
        // GameOverlayFragment; VMActivity only owns the session lifecycle.
        setContentView(R.layout.activity_vm)
        applyLauncherTheme()

        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.vm_overlay_container, GameOverlayFragment())
                .commit()
        }
    }

    /**
     * Periodically delivers [VMOperation] updates to the overlay fragment.
     *
     * The Compose build used `collectAsStateWithLifecycle`; the View layer observes the
     * same flow from the fragment instead and is re-bound on every change.
     */
    fun observeOperation(onChange: (VMOperation) -> Unit) {
        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                vmViewModel.operation.collect { onChange(it) }
            }
        }
    }
}

/**
 * 让VMActivity进入运行游戏模式
 * @param version 指定版本
 */
fun runGame(
    context: Context,
    version: Version,
    account: Account,
) {
    startGameService(context)
    // Best-effort, off the launch path: raises priorities and lifts the Android 14
    // phantom-process cap when Shizuku is available.
    ShizukuActions.applyBeforeLaunchIfEnabled()
    val intent = Intent(context, VMActivity::class.java).apply {
        putExtra(INTENT_RUN_GAME, true)
        putExtra(INTENT_GAME_CONFIG, LaunchConfig(version, account))
    }
    context.startActivity(intent)
}

/**
 * 让VMActivity进入运行Jar模式
 * @param jarFile 指定 jar 文件
 * @param jreName 指定使用的 Java 环境，null 则为自动选择
 * @param customArgs 指定 jvm 参数
 */
fun runJar(
    context: Context,
    jarFile: File,
    jreName: String? = null,
    customArgs: String? = null
) {
    RuntimesManager.getExactJreName(8) ?: run {
        Toast.makeText(context, R.string.multirt_no_java_8, Toast.LENGTH_SHORT).show()
        return
    }

    val jvmArgsPrefix = customArgs?.let { "$it " } ?: ""
    val jvmArgs = "$jvmArgsPrefix-jar ${jarFile.absolutePath}"

    val jvmLaunchInfo = JvmLaunchInfo(
        jvmArgs = jvmArgs,
        jreName = jreName
    )

    startGameService(context)

    val intent = Intent(context, VMActivity::class.java).apply {
        putExtra(INTENT_RUN_JAR, true)
        putExtra(INTENT_JAR_INFO, jvmLaunchInfo)
    }
    context.startActivity(intent)
}

private fun startGameService(context: Context) {
    runCatching {
        //应用处于后台等受限状态时系统会拒绝启动，此时无需保活，忽略即可
        context.startService(Intent(context, GameService::class.java))
    }
}
