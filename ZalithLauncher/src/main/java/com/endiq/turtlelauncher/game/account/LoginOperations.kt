/*
 * Turtle Launcher
 * Copyright (C) 2025-2026 Endiq
 * Based on Zalith Launcher 2, Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.endiq.turtlelauncher.game.account

/**
 * UI state machines for the account login dialogs.
 *
 * These live outside the UI layer because the login flow in [AccountUtils] drives them;
 * the XML screens render them as MaterialAlertDialogs.
 */

/** Microsoft login dialog state. */
sealed interface MicrosoftLoginOperation {
    data object None : MicrosoftLoginOperation

    /** Show the Microsoft login info dialog. */
    data object Tip : MicrosoftLoginOperation

    /** Ask the user which verification method to use. */
    data object SelectBrowser : MicrosoftLoginOperation
}

/** Offline account dialog state. */
sealed interface LocalLoginOperation {
    data object None : LocalLoginOperation

    /** Editing the username. */
    data object Edit : LocalLoginOperation

    /** Creating an account. */
    data class Create(val userName: String, val userUUID: String?) : LocalLoginOperation

    /** Warning about an invalid username. */
    data class Alert(val userName: String, val userUUID: String?) : LocalLoginOperation
}

/** Auth server dialog state. */
sealed interface ServerOperation {
    data object None : ServerOperation

    /** Entering the server address. */
    data object Edit : ServerOperation
}
