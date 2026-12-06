/*
 * Turtle Launcher
 * Copyright (C) 2025-2026 Endiq
 * Based on Zalith Launcher 2, Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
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

import android.content.Intent
import android.os.Bundle

import androidx.core.view.isVisible
import android.view.MotionEvent
import android.widget.Toast
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.filemanager.FileManagerLauncher
import com.endiq.turtlelauncher.game.control.ControlManager
import com.endiq.turtlelauncher.game.plugin.PluginLoader
import com.endiq.turtlelauncher.game.renderer.Renderers
import com.endiq.turtlelauncher.notification.NotificationManager
import com.endiq.turtlelauncher.path.PathManager
import com.endiq.turtlelauncher.setting.LauncherSettings
import com.endiq.turtlelauncher.ui.base.BaseViewActivity
import com.endiq.turtlelauncher.ui.base.ThemeController
import com.endiq.turtlelauncher.ui.toAndroidString
import com.endiq.turtlelauncher.utils.device.PhysicalMouseChecker
import com.endiq.turtlelauncher.utils.logging.Logger
import com.endiq.turtlelauncher.viewmodel.ErrorViewModel
import com.endiq.turtlelauncher.viewmodel.EventViewModel
import com.endiq.turtlelauncher.viewmodel.LaunchGameViewModel
import com.endiq.turtlelauncher.viewmodel.VulkanCheckerViewModel
import com.google.android.material.color.DynamicColors
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "MainActivity"

/**
 * The single activity of the launcher.
 *
 * Every screen — home, versions, accounts, download, multiplayer, settings and the
 * settings sub-pages — is a Fragment hosted by `activity_main.xml`'s NavHostFragment.
 * This replaces the Compose `setContent { ... MainScreen(...) }` host of the original app.
 */
@AndroidEntryPoint
class MainActivity : BaseViewActivity() {

    override fun isIgnoreNotch(): Boolean = LauncherSettings.launcherFullScreen.getValue()

    private val launchGameViewModel: LaunchGameViewModel by viewModels()
    private val errorViewModel: ErrorViewModel by viewModels()
    val eventViewModel: EventViewModel by viewModels()
    private val vulkanCheckerViewModel: VulkanCheckerViewModel by viewModels()

    private lateinit var navController: NavController

    override fun onCreate(savedInstanceState: Bundle?) {
        // Resolve dark/light + palette before the layout is inflated.
        ThemeController.applyMode()
        super.onCreate(savedInstanceState)
        applyLauncherTheme()

        setContentView(R.layout.activity_main)

        val navHost = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        navController = navHost.navController
        findViewById<com.google.android.material.bottomnavigation.BottomNavigationView>(R.id.bottom_nav)
            .setupWithNavController(navController)

        // Keep the toolbar title in sync with the current destination label, and hide the
        // shared chrome on the home dashboard: the ported turtle home screen brings its own
        // top bar, footer and side rail, so the app bar and bottom nav would double up.
        val appBar = findViewById<com.google.android.material.appbar.AppBarLayout>(R.id.app_bar)
        val bottomNav =
            findViewById<com.google.android.material.bottomnavigation.BottomNavigationView>(R.id.bottom_nav)
        navController.addOnDestinationChangedListener { _, destination, _ ->
            findViewById<com.google.android.material.appbar.MaterialToolbar>(R.id.toolbar)
                .setTitle(destination.label ?: getString(R.string.xml_main_title))

            val isHome = destination.id == R.id.nav_home
            appBar.isVisible = !isHome
            bottomNav.isVisible = !isHome
        }

        // --- Unchanged launcher start-up sequence ---------------------------------
        Renderers.init()
        PluginLoader.loadAllPlugins(this, false)
        refreshData()
        NotificationManager.initManager(this)

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                errorViewModel.errorEvents.collect { tm ->
                    errorViewModel.showErrorDialog(context = this@MainActivity, tm = tm)
                }
            }
        }

        lifecycleScope.launch {
            eventViewModel.events.collect { event ->
                when (event) {
                    is EventViewModel.Event.Key.StartKeyCapture -> Logger.info("CollectEvent", "Start key capture!")
                    is EventViewModel.Event.Key.StopKeyCapture -> Logger.info("CollectEvent", "Stop key capture!")
                    is EventViewModel.Event.OpenLink -> withContext(Dispatchers.Main) {
                        openLink(event.url)
                    }
                    is EventViewModel.Event.KeepScreen -> keepScreen(event.on)
                    is EventViewModel.Event.ImportControls -> event.uris.forEach { uri ->
                        runCatching {
                            contentResolver.openInputStream(uri)?.let { stream ->
                                ControlManager.importControl(
                                    inputStream = stream,
                                    onSerializationError = {
                                        Logger.warning(TAG, "Control import: invalid layout", it)
                                    },
                                    catchedError = {
                                        Logger.warning(TAG, "Control import failed", it)
                                    }
                                )
                            }
                        }.onFailure { Logger.warning(TAG, "Control import failed", it) }
                    }
                    is EventViewModel.Event.Launch.Game -> launchGameViewModel.tryLaunch(event.version)
                    is EventViewModel.Event.Launch.PlayServer ->
                        launchGameViewModel.quickPlayServer(event.version, event.address)
                    is EventViewModel.Event.Launch.PlaySave ->
                        launchGameViewModel.quickPlaySave(event.version, event.saveName)
                    is EventViewModel.Event.ShowToast -> Toast.makeText(
                        this@MainActivity,
                        event.text.toAndroidString(this@MainActivity),
                        event.duration
                    ).show()
                    is EventViewModel.Event.OpenFileManager -> FileManagerLauncher.launch(
                        context = this@MainActivity,
                        rootPath = event.rootPath,
                        currentPath = event.currentPath,
                        logsDir = PathManager.DIR_LAUNCHER_LOGS.absolutePath
                    )
                    else -> Unit
                }
            }
        }

        // The upgrade check is driven by LauncherUpgradeViewModel, which is part of the
        // settings/upgrade screen port and therefore not wired in yet.
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Import requests (modpack / controls) arrive here; handled by the home fragment.
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean = super.dispatchTouchEvent(event)

    override fun onBackPressed() {
        if (navController.currentDestination?.id != R.id.nav_home) {
            navController.navigateUp()
        } else {
            super.onBackPressed()
        }
    }

    private fun refreshData() {
        ControlManager.checkDefaultAndRefresh(this)
    }

    private fun keepScreen(on: Boolean) {
        if (on) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun openLink(url: String) {
        com.endiq.turtlelauncher.utils.network.openLink(this, url)
    }
}
