package com.endiq.turtlelauncher.feature.rewards

import com.endiq.turtlelauncher.BuildConfig
import com.endiq.turtlelauncher.feature.accounts.AccountUtils
import com.endiq.turtlelauncher.feature.accounts.AccountsManager
import com.endiq.turtlelauncher.utils.path.UrlManager
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import net.endiq.launcher.value.MinecraftAccount
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URI

/** Server-authoritative redeem client. It never grants or persists ownership locally. */
object RedeemApi {
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    data class Reward(
        val id: String,
        val name: String,
        val rarity: String,
        val type: String,
        val artId: String,
        val cosmeticId: String?,
        val acquiredAt: String,
    )

    data class RedeemResult(val reward: Reward, val message: String)

    class RedeemException(val code: String, message: String) : IOException(message)

    fun redeem(code: String): RedeemResult {
        val normalized = code.trim()
        require(normalized.isNotEmpty()) { "Enter your redeem code first." }
        val response = requestWithAccount("POST", "/v1/redeem", JsonObject().apply {
            addProperty("code", normalized)
        })
        val reward = response.getAsJsonObject("reward")?.let(::parseReward)
            ?: throw RedeemException("INVALID_RESPONSE", "The redeem service returned no reward record.")
        return RedeemResult(reward, response.get("message")?.asString ?: "${reward.name} unlocked.")
    }

    fun collection(): List<Reward> {
        val response = requestWithAccount("GET", "/v1/collection", null)
        val rewards = response.getAsJsonArray("rewards") ?: return emptyList()
        return rewards.mapNotNull { item ->
            item.takeIf { it.isJsonObject }?.asJsonObject?.let { runCatching { parseReward(it) }.getOrNull() }
        }
    }

    /** Always rechecks server-owned account rewards before applying a cosmetic locally. */
    fun ownsCosmetic(cosmeticId: String, expectedType: String = "cape"): Boolean =
        collection().any { it.type == expectedType && it.cosmeticId == cosmeticId }

    private fun requestWithAccount(method: String, path: String, payload: JsonObject?): JsonObject {
        val base = BuildConfig.REDEEM_API_BASE_URL.trimEnd('/')
        if (base.isBlank()) {
            throw RedeemException("SERVICE_NOT_CONFIGURED", "Redeem service is not configured for this build.")
        }
        val uri = runCatching { URI(base) }.getOrElse {
            throw RedeemException("SERVICE_NOT_CONFIGURED", "Redeem service URL is invalid.")
        }
        if (uri.scheme != "https" || uri.host.isNullOrBlank()) {
            throw RedeemException("INSECURE_SERVICE", "Redeeming requires a configured HTTPS service.")
        }
        val account = AccountsManager.currentAccount
            ?: throw RedeemException("AUTH_REQUIRED", "Sign in with a Microsoft Minecraft account to redeem.")
        if (!AccountUtils.isMicrosoftAccount(account)) {
            throw RedeemException("AUTH_REQUIRED", "Redeem codes require a Microsoft Minecraft Java account.")
        }
        val token = account.accessToken?.takeIf { it.isNotBlank() && it != "0" }
            ?: throw RedeemException("AUTH_REQUIRED", "Your Minecraft sign-in has expired. Sign in again.")

        val body = payload?.toString()?.toRequestBody(jsonType)
        val builder = UrlManager.createRequestBuilder(base + path)
            .header("Authorization", "Bearer $token")
            .header("Cache-Control", "no-store")
            .header("Accept", "application/json")
        when (method) {
            "POST" -> builder.post(body ?: "{}".toRequestBody(jsonType))
            "GET" -> builder.get()
            else -> throw IllegalArgumentException("Unsupported redeem method")
        }
        val request = builder.build()
        UrlManager.createOkHttpClient().newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            val data = runCatching { JsonParser.parseString(text).asJsonObject }.getOrNull()
            if (!response.isSuccessful) {
                val code = data?.get("code")?.takeIf { it.isJsonPrimitive }?.asString ?: "SERVICE_ERROR"
                val message = data?.get("message")?.takeIf { it.isJsonPrimitive }?.asString
                    ?: "Redeem service request failed (${response.code})."
                throw RedeemException(code, message)
            }
            return data ?: throw RedeemException("INVALID_RESPONSE", "The redeem service returned invalid data.")
        }
    }

    private fun parseReward(json: JsonObject): Reward = Reward(
        id = json.get("rewardId")?.asString ?: json.get("id")?.asString ?: error("Missing reward ID"),
        name = json.get("name")?.asString ?: error("Missing reward name"),
        rarity = json.get("rarity")?.asString ?: "COMMON",
        type = json.get("type")?.asString ?: "badge",
        artId = json.get("artId")?.asString ?: error("Missing art ID"),
        cosmeticId = json.get("cosmeticId")?.takeUnless { it.isJsonNull }?.asString,
        acquiredAt = json.get("acquiredAt")?.asString ?: "",
    )
}
