package app.endiq.turtlelauncher.feature.membership

import android.content.Context
import android.content.Intent
import app.endiq.turtlelauncher.BuildConfig
import app.endiq.turtlelauncher.feature.log.Logging
import app.endiq.turtlelauncher.utils.path.UrlManager
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.gson.JsonParser
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import java.io.IOException

/** Device-local record of a successful, live YouTube subscription check. */
object YouTubeCapeEntitlement {
    const val COSMETIC_ID = "yt_hollow_violet"
    private const val PREFS = "youtube_cape_entitlement"
    private const val KEY_ACQUIRED_AT = "hollow_violet_acquired_at"

    fun owns(context: Context): Boolean = acquiredAt(context).isNotBlank()

    fun acquiredAt(context: Context): String = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getString(KEY_ACQUIRED_AT, "").orEmpty()

    fun grant(context: Context): Boolean = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_ACQUIRED_AT, java.time.Instant.now().toString())
        .commit()
}

/** OAuth and YouTube Data API read-only checks for the subscribe-to-unlock cape. */
object YouTubeSubscriptionVerifier {
    const val CHANNEL_HANDLE = "@endiq-jar"
    const val CHANNEL_URL = "https://www.youtube.com/@endiq-jar"
    const val READ_SCOPE = "https://www.googleapis.com/auth/youtube.readonly"
    private const val API_ROOT = "https://www.googleapis.com/youtube/v3"
    private const val TAG = "YouTubeCape"

    fun authorizationRequest(): AuthorizationRequest = AuthorizationRequest.builder()
        .setRequestedScopes(listOf(Scope(READ_SCOPE)))
        .build()

    fun authorizationResult(context: Context, intent: Intent?): AuthorizationResult {
        requireNotNull(intent) { "Google sign-in was canceled." }
        return Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(intent)
    }

    /** Must be called off the main thread. Uses only the read-only YouTube scope. */
    @Throws(IOException::class)
    fun isSubscribed(accessToken: String): Boolean {
        require(accessToken.isNotBlank()) { "Google did not return a YouTube access token." }
        val apiKey = BuildConfig.YOUTUBE_API_KEY.trim()
        if (apiKey.isBlank()) {
            throw IllegalStateException(
                "YouTube verification is not configured in this build. The launcher maintainer must add the YOUTUBE_API_KEY build secret."
            )
        }
        val channelId = request(
            "$API_ROOT/channels".toHttpUrlOrNull()!!.newBuilder()
                .addQueryParameter("part", "id")
                .addQueryParameter("forHandle", CHANNEL_HANDLE)
                .addQueryParameter("key", apiKey)
                .build(),
            accessToken,
        ).getAsJsonArray("items")?.firstOrNull()?.asJsonObject?.get("id")?.asString
            ?: throw IllegalStateException("Could not find the configured YouTube channel.")

        var pageToken: String? = null
        repeat(50) {
            val builder = "$API_ROOT/subscriptions".toHttpUrlOrNull()!!.newBuilder()
                .addQueryParameter("part", "snippet")
                .addQueryParameter("mine", "true")
                .addQueryParameter("maxResults", "50")
                .addQueryParameter("key", apiKey)
            pageToken?.let { builder.addQueryParameter("pageToken", it) }
            val result = request(builder.build(), accessToken)
            val items = result.getAsJsonArray("items")
            if (items != null && items.any { item ->
                    item.asJsonObject.getAsJsonObject("snippet")
                        ?.getAsJsonObject("resourceId")?.get("channelId")?.asString == channelId
                }
            ) return true
            pageToken = result.get("nextPageToken")?.takeUnless { it.isJsonNull }?.asString
            if (pageToken.isNullOrBlank()) return false
        }
        throw IllegalStateException("Your subscription list is unusually large; try verification again later.")
    }

    private fun request(url: HttpUrl, accessToken: String) = runCatching {
        val response = UrlManager.createOkHttpClient().newCall(
            Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .header("User-Agent", "TurtleLauncher YouTube cape verification")
                .get()
                .build(),
        ).execute()
        response.use {
            val body = it.body?.string().orEmpty()
            if (!it.isSuccessful) {
                val message = runCatching {
                    JsonParser.parseString(body).asJsonObject.getAsJsonObject("error")
                        ?.get("message")?.asString
                }.getOrNull()
                throw IOException(message?.takeIf(String::isNotBlank)
                    ?: "YouTube verification failed (HTTP ${it.code}).")
            }
            JsonParser.parseString(body).asJsonObject
        }
    }.onFailure { error ->
        Logging.w(TAG, "YouTube subscription API request failed", error)
    }.getOrThrow()
}
