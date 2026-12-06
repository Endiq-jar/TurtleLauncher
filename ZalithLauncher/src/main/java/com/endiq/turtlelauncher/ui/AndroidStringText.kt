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

package com.endiq.turtlelauncher.ui

import android.content.Context
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.widget.TextView
import androidx.annotation.StringRes

/**
 * A displayable string that may be a plain string, a string resource with format
 * arguments, or several of those concatenated.
 *
 * This is the View-system version of the original Compose model: rich text is now a
 * [SpannableString] instead of an `AnnotatedString`, and it is applied to a [TextView]
 * through [into].
 */
sealed interface AndroidStringText {

    /** A plain string. */
    data class Text(val value: String) : AndroidStringText

    /** Rich text with spans. */
    data class Annotated(val value: SpannableString) : AndroidStringText

    /** A string resource, optionally with format arguments (which may be nested). */
    data class StringRes(
        @param:androidx.annotation.StringRes val key: Int,
        val args: Array<out Any>?
    ) : AndroidStringText {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false
            other as StringRes
            return key == other.key && args.contentEquals(other.args)
        }

        override fun hashCode(): Int {
            var result = key
            result = 31 * result + (args?.contentHashCode() ?: 0)
            return result
        }
    }

    /** Several strings concatenated. */
    data class Appended(val texts: List<AndroidStringText>) : AndroidStringText
}

/** Creates an [AndroidStringText.Text]. */
fun androidText(string: String) = AndroidStringText.Text(string)

/** Creates an [AndroidStringText.Annotated]. */
fun androidText(annotated: SpannableString) = AndroidStringText.Annotated(annotated)

/** Creates an [AndroidStringText.StringRes]. */
fun androidText(@StringRes key: Int) = AndroidStringText.StringRes(key, null)

/** Creates an [AndroidStringText.StringRes] with format arguments. */
fun androidText(@StringRes key: Int, vararg args: Any) =
    AndroidStringText.StringRes(key, args)

/** Creates an [AndroidStringText.Appended]. */
fun androidText(vararg texts: AndroidStringText) =
    AndroidStringText.Appended(texts.toList())

/** DSL for building an [AndroidStringText.Appended]. */
inline fun buildAppendedText(
    block: AndroidStringTextBuilder.() -> Unit
): AndroidStringText = AndroidStringTextBuilder().apply(block).build()

@DslMarker
private annotation class AndroidStringTextDsl

@AndroidStringTextDsl
class AndroidStringTextBuilder {
    private val texts = mutableListOf<AndroidStringText>()

    fun append(text: String) {
        texts.add(AndroidStringText.Text(text))
    }

    fun append(text: SpannableString) {
        texts.add(AndroidStringText.Annotated(text))
    }

    fun append(@StringRes resId: Int) {
        texts.add(AndroidStringText.StringRes(resId, null))
    }

    fun append(@StringRes resId: Int, vararg args: Any) {
        texts.add(AndroidStringText.StringRes(resId, args))
    }

    fun append(other: AndroidStringText) {
        texts.add(other)
    }

    fun build(): AndroidStringText = AndroidStringText.Appended(texts.toList())
}

/**
 * Resolve this model into plain text.
 *
 * @param context used to load [AndroidStringText.StringRes] entries
 */
fun AndroidStringText.toAndroidString(context: Context): String = when (this) {
    is AndroidStringText.Text -> value
    is AndroidStringText.Annotated -> value.toString()
    is AndroidStringText.StringRes -> if (args == null) {
        context.getString(key)
    } else {
        val resolved = args.map { arg ->
            if (arg is AndroidStringText) arg.toAndroidString(context) else arg
        }.toTypedArray()
        context.getString(key, *resolved)
    }
    is AndroidStringText.Appended -> texts.joinToString("") { it.toAndroidString(context) }
}

/**
 * Resolve this model into a [SpannableString] so it can be shown in a [TextView]
 * with its spans intact.
 */
fun AndroidStringText.toSpannable(context: Context): SpannableString {
    val plain = toAndroidString(context)
    val spannable = SpannableString(plain)
    if (this is AndroidStringText.Annotated) {
        // Keep the spans of the annotated text when it maps 1:1 onto the plain text.
        value.getSpans(0, value.length, Any::class.java).forEach { span ->
            val start = value.getSpanStart(span)
            val end = value.getSpanEnd(span)
            if (start >= 0 && end <= spannable.length) {
                spannable.setSpan(span, start, end, value.getSpanFlags(span))
            }
        }
    }
    return spannable
}

/** Render this text into [textView]. */
fun AndroidStringText.into(textView: TextView) {
    textView.text = toSpannable(textView.context)
}

/** Bold helper used by a few screens for the "title: value" pattern. */
fun bold(text: String): SpannableString = SpannableString(text).apply {
    setSpan(StyleSpan(android.graphics.Typeface.BOLD), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
}
