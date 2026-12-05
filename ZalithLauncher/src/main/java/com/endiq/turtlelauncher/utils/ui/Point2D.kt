/*
 * Turtle Launcher
 * Copyright (C) 2025-2026 Endiq
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.endiq.turtlelauncher.utils.ui

import android.os.Parcel
import android.os.Parcelable
import kotlin.math.roundToInt

/**
 * An immutable 2D point/offset in pixels.
 *
 * Replaces the Compose Offset type for settings that persist a position
 * (e.g. the in-game menu ball). Values are packed into a single `Long` for MMKV storage,
 * which keeps the on-disk format identical to the previous implementation.
 */
@JvmInline
value class Point2D(val packed: Long) : Parcelable {

    constructor(x: Float, y: Float) : this(pack(x, y))

    val x: Float get() = Float.fromBits((packed shr 32).toInt())
    val y: Float get() = Float.fromBits(packed.toInt())

    val xInt: Int get() = x.roundToInt()
    val yInt: Int get() = y.roundToInt()

    /** Convert to an Android point for the View layer. */
    fun toPoint(): android.graphics.Point = android.graphics.Point(xInt, yInt)

    operator fun plus(other: Point2D) = Point2D(x + other.x, y + other.y)
    operator fun minus(other: Point2D) = Point2D(x - other.x, y - other.y)

    override fun toString(): String = "Point2D(x=$x, y=$y)"

    // --- Parcelable ---------------------------------------------------------
    override fun writeToParcel(parcel: Parcel, flags: Int) = parcel.writeLong(packed)
    override fun describeContents(): Int = 0

    companion object {
        @JvmField val Zero = Point2D(0f, 0f)

        private fun pack(x: Float, y: Float): Long =
            (x.toRawBits().toLong() shl 32) or (y.toRawBits().toLong() and 0xFFFFFFFFL)

        /** Read back the packed float pair, mirroring the old `Offset(Long)` constructor. */
        fun unpack(packed: Long): Point2D = Point2D(packed)

        @JvmField
        val CREATOR: Parcelable.Creator<Point2D> = object : Parcelable.Creator<Point2D> {
            override fun createFromParcel(parcel: Parcel) = Point2D(parcel.readLong())
            override fun newArray(size: Int) = arrayOfNulls<Point2D>(size)
        }
    }
}

/** Convenience factory. */
fun point2D(x: Number, y: Number) = Point2D(x.toFloat(), y.toFloat())
