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

package com.endiq.turtlelauncher.ui.control.gamepad

import android.view.KeyEvent
import android.view.MotionEvent
import com.endiq.turtlelauncher.R

enum class GamepadRemap(
    val code: Int,
    val isMotion: Boolean = false
) {
    ButtonA(KeyEvent.KEYCODE_BUTTON_A) {
        override val label: String = "Press " + "A"
        override val iconRes: Int get() = R.drawable.img_controller_button_a
    },
    ButtonB(KeyEvent.KEYCODE_BUTTON_B) {
        override val label: String = "Press " + "B"
        override val iconRes: Int get() = R.drawable.img_controller_button_b
    },
    ButtonX(KeyEvent.KEYCODE_BUTTON_X) {
        override val label: String = "Press " + "X"
        override val iconRes: Int get() = R.drawable.img_controller_button_x
    },
    ButtonY(KeyEvent.KEYCODE_BUTTON_Y) {
        override val label: String = "Press " + "Y"
        override val iconRes: Int get() = R.drawable.img_controller_button_y
    },
    ButtonStart(KeyEvent.KEYCODE_BUTTON_START) {
        override val label: String = "Press " + "Start"
        override val iconRes: Int get() = R.drawable.img_controller_menu
    },
    ButtonSelect(KeyEvent.KEYCODE_BUTTON_SELECT) {
        override val label: String = "Press " + "Select"
        override val iconRes: Int get() = R.drawable.img_controller_view
    },
    MotionX(MotionEvent.AXIS_X, true) {
        override val label: String = "Left stick Right"
        override val iconRes: Int get() = R.drawable.img_controller_stick_left
    },
    MotionY(MotionEvent.AXIS_Y, true) {
        override val label: String = "Left stick Bottom"
        override val iconRes: Int get() = R.drawable.img_controller_stick_left
    },
    ButtonLeftStick(KeyEvent.KEYCODE_BUTTON_THUMBL) {
        override val label: String = "Press " + "ThumbL"
        override val iconRes: Int get() = R.drawable.img_controller_stick_left_press
    },
    MotionZ(MotionEvent.AXIS_Z, true) {
        override val label: String = "Right stick Right"
        override val iconRes: Int get() = R.drawable.img_controller_stick_right
    },
    MotionRZ(MotionEvent.AXIS_RZ, true) {
        override val label: String = "Right stick Bottom"
        override val iconRes: Int get() = R.drawable.img_controller_stick_right
    },
    ButtonRightStick(KeyEvent.KEYCODE_BUTTON_THUMBR) {
        override val label: String = "Press " + "ThumbR"
        override val iconRes: Int get() = R.drawable.img_controller_stick_right_press
    },
    ButtonL1(KeyEvent.KEYCODE_BUTTON_L1) {
        override val label: String = "Press " + "LB"
        override val iconRes: Int get() = R.drawable.img_controller_lb
    },
    ButtonR1(KeyEvent.KEYCODE_BUTTON_R1) {
        override val label: String = "Press " + "RB"
        override val iconRes: Int get() = R.drawable.img_controller_rb
    },
    MotionLeftTrigger(MotionEvent.AXIS_LTRIGGER, true) {
        override val label: String = "Press " + "LT"
        override val iconRes: Int get() = R.drawable.img_controller_lt
    },
    MotionRightTrigger(MotionEvent.AXIS_RTRIGGER, true) {
        override val label: String = "Press " + "RT"
        override val iconRes: Int get() = R.drawable.img_controller_rt
    },
    MotionHatX(MotionEvent.AXIS_HAT_X, true) {
        override val label: String = "D-pad " + "right"
        override val iconRes: Int get() = R.drawable.img_controller_digi_right
    },
    MotionHatY(MotionEvent.AXIS_HAT_Y, true) {
        override val label: String = "D-pad " + "down"
        override val iconRes: Int get() = R.drawable.img_controller_digi_down
    };

    /** Label shown while remapping. */
    abstract val label: String

    /**
     * Icon drawn on the remap dialog.
     *
     * https://opengameart.org/content/controller-input-icons
     * This project contains assets by ElDuderino, licensed under CC0 1.0 Universal.
     */
    abstract val iconRes: Int
}