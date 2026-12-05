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

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Parcelable
import android.view.View
import android.widget.TextView
import androidx.activity.viewModels
import androidx.core.view.isVisible
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.context.COPY_LABEL_LINK
import com.endiq.turtlelauncher.crashlogs.ShareLinkOperation
import com.endiq.turtlelauncher.path.PathManager
import com.endiq.turtlelauncher.ui.base.BaseViewActivity
import com.endiq.turtlelauncher.utils.copyText
import com.endiq.turtlelauncher.utils.file.shareFile
import com.endiq.turtlelauncher.utils.getParcelableSafely
import com.endiq.turtlelauncher.utils.getSerializableSafely
import com.endiq.turtlelauncher.utils.network.openLink
import com.endiq.turtlelauncher.utils.string.getMessageOrToString
import com.endiq.turtlelauncher.utils.string.throwableToString
import com.endiq.turtlelauncher.viewmodel.LogsUploadViewModel
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.jakewharton.processphoenix.ProcessPhoenix
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.parcelize.Parcelize
import java.io.File

private const val BUNDLE_EXIT_TYPE = "BUNDLE_EXIT_TYPE"
private const val BUNDLE_THROWABLE = "BUNDLE_THROWABLE"
private const val BUNDLE_JVM_CRASH = "BUNDLE_JVM_CRASH"
private const val BUNDLE_CAN_RESTART = "BUNDLE_CAN_RESTART"
private const val EXIT_JVM = "EXIT_JVM"
private const val EXIT_LAUNCHER = "EXIT_LAUNCHER"

/** Shows the game-exit report screen. */
fun showExitMessage(
    context: Context,
    code: Int,
    isSignal: Boolean,
    logPath: String
) {
    val intent = Intent(context, ErrorActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        putExtra(BUNDLE_EXIT_TYPE, EXIT_JVM)
        putExtra(BUNDLE_JVM_CRASH, JvmCrash(code, isSignal, logPath))
    }
    context.startActivity(intent)
}

@Parcelize
private data class JvmCrash(
    val code: Int,
    val isSignal: Boolean,
    val logPath: String
) : Parcelable

/**
 * Crash report screen.
 *
 * XML/View replacement for the Compose `ErrorScreen`. The activity keeps the same extras
 * contract, so [showExitMessage] / [showLauncherCrash] callers are unchanged.
 */
@AndroidEntryPoint
class ErrorActivity : BaseViewActivity() {

    private val viewModel: LogsUploadViewModel by viewModels()

    private lateinit var title: TextView
    private lateinit var crashType: TextView
    private lateinit var message: TextView
    private lateinit var messageBody: TextView
    private lateinit var upload: MaterialButton
    private lateinit var shareLogs: MaterialButton
    private lateinit var restart: MaterialButton
    private lateinit var exit: MaterialButton
    private lateinit var progress: LinearProgressIndicator

    private var logFile: File? = null
    private var canRestart: Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyLauncherTheme()
        setContentView(R.layout.activity_error)

        title = findViewById(R.id.error_title)
        crashType = findViewById(R.id.error_crash_type)
        message = findViewById(R.id.error_message)
        messageBody = findViewById(R.id.error_message_body)
        upload = findViewById(R.id.error_button_upload)
        shareLogs = findViewById(R.id.error_button_share_logs)
        restart = findViewById(R.id.error_button_restart)
        exit = findViewById(R.id.error_button_exit)
        progress = findViewById(R.id.error_upload_progress)

        val extras = intent.extras ?: return finish()
        extras.classLoader = javaClass.classLoader
        canRestart = extras.getBoolean(BUNDLE_CAN_RESTART, true)

        val errorMessage = when (extras.getString(BUNDLE_EXIT_TYPE, EXIT_LAUNCHER)) {
            EXIT_JVM -> {
                val jvmCrash = extras.getParcelableSafely(BUNDLE_JVM_CRASH, JvmCrash::class.java)
                    ?: return finish()
                val messageResId =
                    if (jvmCrash.isSignal) R.string.crash_singnal_message
                    else R.string.crash_exit_message
                ErrorMessage(
                    message = getString(messageResId, jvmCrash.code),
                    messageBody = getString(R.string.crash_exit_note),
                    crashType = CrashType.GAME_CRASH,
                    logFile = File(jvmCrash.logPath).also { viewModel.check(it) }
                )
            }
            else -> {
                val throwable = extras.getSerializableSafely(BUNDLE_THROWABLE, Throwable::class.java)
                    ?: return finish()
                ErrorMessage(
                    message = getString(R.string.crash_launcher_message),
                    messageBody = throwableToString(throwable),
                    crashType = CrashType.LAUNCHER_CRASH,
                    logFile = PathManager.FILE_CRASH_REPORT
                )
            }
        }

        render(errorMessage)
    }

    private fun render(errorMessage: ErrorMessage) {
        logFile = errorMessage.logFile
        title.text = getString(R.string.generic_error)
        crashType.text = getString(errorMessage.crashType.textRes)
        message.text = errorMessage.message
        messageBody.text = errorMessage.messageBody
        messageBody.isVisible = errorMessage.messageBody.isNotBlank()

        // Share logs only when a log file exists.
        val logExists = errorMessage.logFile.exists() && errorMessage.logFile.isFile
        shareLogs.isVisible = logExists
        upload.isVisible = logExists
        restart.isVisible = canRestart

        shareLogs.setOnClickListener {
            if (logExists) shareFile(this, errorMessage.logFile)
        }

        upload.setOnClickListener {
            // Confirm, then upload; a successful upload copies the link to the clipboard.
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.generic_share)
                .setMessage(R.string.generic_confirm)
                .setPositiveButton(R.string.generic_confirm) { _, _ ->
                    progress.isVisible = true
                    upload.isEnabled = false
                    viewModel.upload(errorMessage.logFile) { link ->
                        runOnUiThread {
                            progress.isVisible = false
                            upload.isEnabled = true
                            copyText(COPY_LABEL_LINK, link, this)
                            MaterialAlertDialogBuilder(this)
                                .setTitle(R.string.generic_copied)
                                .setMessage(link)
                                .setPositiveButton(R.string.generic_open_link) { _, _ -> openLink(link) }
                                .setNegativeButton(R.string.generic_close, null)
                                .show()
                        }
                    }
                }
                .setNegativeButton(R.string.generic_cancel, null)
                .show()
        }

        restart.setOnClickListener {
            ProcessPhoenix.triggerRebirth(this)
        }

        exit.setOnClickListener { finish() }
    }

    private data class ErrorMessage(
        val message: String,
        val messageBody: String,
        val crashType: CrashType,
        val logFile: File
    )
}

/** Crash kind. */
enum class CrashType(val textRes: Int) {
    /** The launcher itself crashed. */
    LAUNCHER_CRASH(R.string.crash_type_launcher),

    /** The game crashed while running. */
    GAME_CRASH(R.string.crash_type_game)
}

/** Opens the launcher crash screen. */
fun showLauncherCrash(context: Context, throwable: Throwable, canRestart: Boolean = true) {
    val intent = Intent(context, ErrorActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        putExtra(BUNDLE_EXIT_TYPE, EXIT_LAUNCHER)
        putExtra(BUNDLE_THROWABLE, throwable)
        putExtra(BUNDLE_CAN_RESTART, canRestart)
    }
    context.startActivity(intent)
}
