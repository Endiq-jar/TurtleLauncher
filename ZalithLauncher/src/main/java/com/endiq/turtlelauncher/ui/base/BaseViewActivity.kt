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

package com.endiq.turtlelauncher.ui.base

import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsetsController
import androidx.annotation.LayoutRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.endiq.turtlelauncher.setting.LauncherSettings

/**
 * Base class for every screen in the app.
 *
 * Replaces the Compose [androidx.activity.compose.setContent] host: an activity only
 * inflates an XML layout and Material 3 widgets are driven from Kotlin through generated
 * ViewBinding / `findViewById`.
 */
abstract class BaseViewActivity : AppCompatActivity() {

    /** Whether the activity should draw edge to edge (behind the system bars). */
    protected open val edgeToEdge: Boolean = true

    /** Whether the system bars should be hidden entirely. */
    protected open val hideSystemBars: Boolean = false

    /** Whether the launcher setting should force immersive fullscreen. */
    protected open fun isIgnoreNotch(): Boolean = false

    /**
     * Applies the user's saved color theme.
     *
     * Replaces the Compose `ZalithLauncherTheme` wrapper: [ColorThemeType.DYNAMIC] maps to
     * Material You, every other entry maps to one of the seeded palettes declared in
     * `values/colors.xml` (see [ThemeController]).
     */
    protected fun applyLauncherTheme() {
        ThemeController.apply(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, !edgeToEdge && !hideSystemBars)

        if (hideSystemBars || (isIgnoreNotch() && LauncherSettings.launcherFullScreen.getValue())) {
            enterImmersiveMode()
        } else {
            updateSystemBarIcons()
        }
    }

    /** Inflate a layout resource with view binding friendly options. */
    protected fun <T : View> bind(@LayoutRes layoutId: Int, binder: (View) -> T): T {
        setContentView(layoutId)
        return binder(window.decorView.findViewById(android.R.id.content))
    }

    /** Pads a view by the system bar insets. Attach this to a root container in XML. */
    protected fun View.applySystemBarInsets(
        left: Boolean = true,
        top: Boolean = true,
        right: Boolean = true,
        bottom: Boolean = true
    ) {
        ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(
                left = if (left) bars.left else 0,
                top = if (top) bars.top else 0,
                right = if (right) bars.right else 0,
                bottom = if (bottom) bars.bottom else 0
            )
            insets
        }
    }

    protected fun enterImmersiveMode() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior =
                WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    /** Recents-screen task label; subclasses override when they want a custom one. */
    protected open fun getTaskDescriptionTitle(): String? = null

    /** Finishes the whole task rather than just this activity (legacy behaviour). */
    protected fun runFinish() {
        finishAndRemoveTask()
    }

    protected fun updateSystemBarIcons() {
        val darkTheme = (resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !darkTheme
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
}
