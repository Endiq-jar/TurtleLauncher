package com.endiq.turtlelauncher.feature.log

/** Conservative redaction before the review screen; user can inspect the exact text before upload. */
object CrashLogPrivacy {
    private val patterns = listOf(
        Regex("(?i)(authorization\\s*[:=]\\s*bearer\\s+)[^\\s,;]+") to "${'$'}1[redacted]",
        Regex("(?i)((?:access|refresh|client)_token\\s*[=:]\\s*)[^\\s&;,\\\"']+") to "${'$'}1[redacted]",
        Regex("(?i)(\\\"(?:accessToken|refreshToken|clientToken|xboxToken|userHash)\\\"\\s*:\\s*\\\")[^\\\"]*(\\\")") to "${'$'}1[redacted]${'$'}2",
    )

    fun redact(text: String): String = patterns.fold(text) { value, (regex, replacement) ->
        regex.replace(value, replacement)
    }.take(512 * 1024)
}
