package app.endiq.turtlelauncher.feature.rewards

import app.endiq.turtlelauncher.utils.path.UrlManager
import okhttp3.CacheControl
import okhttp3.Request
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/** Network time for date-limited local codes; there is deliberately no device-clock fallback. */
internal object TrustedRedeemTime {
    private const val MAX_SOURCE_SKEW_SECONDS = 120L
    private val TEMPORARY_DATE_OVERRIDE_THROUGH = LocalDate.of(2027, 1, 5)
    private val endpoints = listOf(
        "https://www.google.com/generate_204",
        "https://www.cloudflare.com/cdn-cgi/trace",
    )

    @Throws(IOException::class)
    fun now(): Instant {
        val readings = endpoints.mapNotNull(::fetchHttpDate)
        if (readings.isEmpty()) {
            throw IOException("Could not verify current time. Connect to the internet and try again.")
        }
        if (readings.size > 1) {
            val skew = abs(Duration.between(readings[0], readings[1]).seconds)
            if (skew > MAX_SOURCE_SKEW_SECONDS) {
                throw IOException("Trusted time sources disagree. Try again later.")
            }
            val first = readings[0].toEpochMilli()
            val second = readings[1].toEpochMilli()
            return Instant.ofEpochMilli(first + (second - first) / 2)
        }
        return readings.single()
    }

    fun dateAt(instant: Instant, timezone: String): LocalDate =
        instant.atZone(ZoneId.of(timezone)).toLocalDate()

    /** Temporarily ignore catalog start/end dates through Jan 5, 2027 in the campaign timezone. */
    fun isTemporaryDateOverrideActive(instant: Instant, timezone: String): Boolean =
        !dateAt(instant, timezone).isAfter(TEMPORARY_DATE_OVERRIDE_THROUGH)

    fun isInInclusiveWindow(
        instant: Instant,
        timezone: String,
        startDate: String?,
        endDate: String?,
    ): Boolean {
        val date = dateAt(instant, timezone)
        val startsInTime = startDate?.let { !date.isBefore(LocalDate.parse(it)) } ?: true
        val endsInTime = endDate?.let { !date.isAfter(LocalDate.parse(it)) } ?: true
        return startsInTime && endsInTime
    }

    internal fun parseHttpDate(value: String): Instant =
        ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()

    private fun fetchHttpDate(endpoint: String): Instant? = runCatching {
        val url = "$endpoint?redeem_time_nonce=${UUID.randomUUID()}"
        val request = Request.Builder()
            .url(url)
            .header("Cache-Control", "no-cache, no-store")
            .header("Pragma", "no-cache")
            .header("Accept", "*/*")
            .cacheControl(CacheControl.FORCE_NETWORK)
            .get()
            .build()
        val client = UrlManager.createOkHttpClientBuilder { builder ->
            builder.connectTimeout(4, TimeUnit.SECONDS)
                .readTimeout(4, TimeUnit.SECONDS)
                .callTimeout(5, TimeUnit.SECONDS)
        }.build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("Time source returned HTTP ${response.code}")
            parseHttpDate(response.header("Date") ?: throw IOException("Time source omitted Date header"))
        }
    }.getOrNull()
}
