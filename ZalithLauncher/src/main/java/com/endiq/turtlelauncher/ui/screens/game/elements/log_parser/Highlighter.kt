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

package com.endiq.turtlelauncher.ui.screens.game.elements.log_parser

import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan

class LogHighlighter(
    val defaultColor: Int = 0xFFFFFFFF.toInt(),
    val timeColor: Int = 0xFF6E7C83.toInt(),
    val stringColor: Int = 0xFF6AAB73.toInt(),
    val numberColor: Int = 0xFFC67CBA.toInt(),
    val packageColor: Int = 0xFFC67CBA.toInt(),
    val linkColor: Int = 0xFFC67CBA.toInt()
) {
    fun highlight(logText: String): CharSequence {
        return runCatching {
            highlightInternal(logText)
        }.getOrElse {
            //一旦出现错误，需要使用默认颜色
            SpannableStringBuilder(logText).apply {
                setSpan(
                    ForegroundColorSpan(defaultColor), 0, logText.length,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
        }
    }

    fun highlightInternal(logText: String): CharSequence {
        val builder = SpannableStringBuilder()
        highlightInto(builder, logText)
        return builder
    }

    /** Replace Compose's `withStyle(...) { append(text) }` with an explicit span. */
    private fun SpannableStringBuilder.styled(
        text: String,
        @androidx.annotation.ColorInt color: Int,
        @androidx.annotation.ColorInt background: Int? = null
    ) {
        val start = length
        append(text)
        setSpan(ForegroundColorSpan(color), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        if (background != null) {
            setSpan(BackgroundColorSpan(background), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun highlightInto(out: SpannableStringBuilder, logText: String) {
        val builder = out
        var i = 0
        val n = logText.length
        var inStackTrace = false

        while (i < n) {
            //Java 异常堆栈
            if (LogParseCore.isLineStart(logText, i) && LogParseCore.isStackTraceStart(logText, i)) {
                inStackTrace = true
            }

            if (inStackTrace) {
                val lineEnd = logText.indexOf('\n', i).let { if (it == -1) n else it + 1 }
                builder.styled(logText.substring(i, lineEnd), stringColor)

                //判断是否退出堆栈
                if (lineEnd < n && !LogParseCore.isStackTraceLine(logText, lineEnd)) {
                    inStackTrace = false
                }

                i = lineEnd
                continue
            }

            //字符串
            if (logText[i] == '"' || logText[i] == '\'') {
                fun styleString(): Boolean {
                    val quote = logText[i]
                    val end = LogParseCore.findClosingQuote(logText, i, quote)

                    if (end != -1) {
                        builder.styled(logText.substring(i, end + 1), stringColor)
                        i = end + 1
                        return true
                    }
                    return false
                }

                if (logText[i] == '\'') {
                    //单引号字符串开始前要求必须为空格
                    logText.getOrNull(i - 1)?.let { before ->
                        if (before == ' ' && styleString()) {
                            continue
                        }
                    }
                } else if (styleString()) {
                    continue
                }
            }

            //网站链接
            val linkMatch = LogParseCore.matchWebLink(logText, i)
            if (linkMatch != null) {
                builder.styled(linkMatch, linkColor)
                i += linkMatch.length
                continue
            }

            //时间
            val timeMatch = LogParseCore.matchTime(logText, i)
            if (timeMatch != null) {
                builder.styled(timeMatch, timeColor)
                i += timeMatch.length
                continue
            }

            //日志等级
            if (LogParseCore.isLogLevel(logText, i)) {
                val level = LogParseCore.matchLogLevel(logText, i)
                if (level != null) {
                    val rule = LogParseCore.findLevelRule(level)
                    builder.styled(
                        text = level,
                        color = rule?.textColor ?: defaultColor,
                        background = rule?.backgroundColor
                    )
                    i += level.length
                    continue
                }
            }

            //数字
            if (logText[i].isDigit()) {
                val segment = LogParseCore.scanNumericSegment(logText, i)
                if (segment != null) {
                    if (LogParseCore.isIndependentNumber(logText, i, segment.length)) {
                        builder.styled(segment, numberColor)
                    } else {
                        builder.append(segment)
                    }
                    i += segment.length
                    continue
                }
            }

            //包名
            val packageName = LogParseCore.scanPackageName(logText, i)
            if (packageName != null) {
                builder.styled(packageName, packageColor)
                i += packageName.length
                continue
            }

            builder.append(logText[i])
            i++
        }
    }
}