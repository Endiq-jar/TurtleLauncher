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

package com.endiq.turtlelauncher.utils.animation

/**
 * Timing helpers shared by the View animations.
 *
 * The Compose `FiniteAnimationSpec`/`tween` pair is replaced by plain duration queries;
 * screens feed these into `ObjectAnimator`/`ViewPropertyAnimator`.
 */

/** Duration of the standard content animation, honouring the user's speed setting. */
fun getAnimateDuration(): Int = SwapTimeline.time(SwapTimeline.CONTENT_BASE)

/** Duration of the standard content animation. */
fun getAnimateDuration(delayMillis: Int): Int = getAnimateDuration() + delayMillis

/** Duration of an entering element. */
fun getEnterDuration(): Int = getAnimateDuration()

/** Duration of an exiting element. */
fun getExitDuration(): Int = getAnimateDuration()

/** Easing curve for entering elements. */
val enterEasing: Easing get() = EnterTranslateEasing

/** Easing curve for exiting elements. */
val exitEasing: Easing get() = EaseOutFluent(3)
