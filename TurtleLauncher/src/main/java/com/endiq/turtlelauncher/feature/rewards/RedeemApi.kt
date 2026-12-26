package com.endiq.turtlelauncher.feature.rewards

import android.content.Context
import com.endiq.turtlelauncher.feature.accounts.AccountsManager
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.IOException
import java.security.MessageDigest
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.Locale
import net.endiq.launcher.value.MinecraftAccount

/**
 * Offline, device-local campaign redemption. Codes and ownership live in the app asset and
 * SharedPreferences; theme unlocks are device-wide so they survive account switches. This is
 * intentionally not presented as tamper-resistant or server-synced.
 */
object RedeemApi {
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

    @Volatile private var cachedThemeOwner: String? = null
    @Volatile private var cachedThemeUnlocks: Set<String> = emptySet()

    private data class Campaign(
        val id: String,
        val code: String,
        val rewardId: String,
        val name: String,
        val rarity: String,
        val type: String,
        val artId: String,
        val cosmeticId: String?,
        val startDate: String?,
        val endDate: String?,
        val timezone: String,
        val enabled: Boolean,
    )

    @Synchronized
    fun redeem(context: Context, value: String): RedeemResult {
        val code = value.trim().uppercase(Locale.ROOT)
        if (!Regex("^[A-Z0-9_-]{3,40}$").matches(code)) {
            throw RedeemException("INVALID_CODE", "That redeem code is not valid.")
        }
        val campaign = campaigns(context).firstOrNull { it.code.uppercase(Locale.ROOT) == code }
            ?: throw RedeemException("INVALID_CODE", "That redeem code is not valid.")
        if (!campaign.enabled) {
            throw RedeemException("CAMPAIGN_DISABLED", "This campaign is not active.")
        }
        val hasDateWindow = campaign.startDate != null || campaign.endDate != null
        val trustedNow = if (hasDateWindow) {
            try {
                TrustedRedeemTime.now()
            } catch (e: IOException) {
                throw RedeemException("TIME_UNAVAILABLE", e.localizedMessage ?: "Connect to the internet to verify this campaign date.")
            }
        } else {
            java.time.Instant.now()
        }
        if (hasDateWindow) {
            val today = try {
                TrustedRedeemTime.dateAt(trustedNow, campaign.timezone)
            } catch (e: Exception) {
                throw RedeemException("BAD_TIMEZONE", "This campaign has an invalid timezone.")
            }
            try {
                if (!TrustedRedeemTime.isInInclusiveWindow(
                        trustedNow, campaign.timezone, campaign.startDate, campaign.endDate,
                    )) {
                    if (campaign.startDate != null && today.isBefore(LocalDate.parse(campaign.startDate))) {
                        throw RedeemException("NOT_YET_ACTIVE", "This code is not active yet.")
                    }
                    throw RedeemException("EXPIRED", "This campaign has ended.")
                }
            } catch (e: DateTimeParseException) {
                throw RedeemException("BAD_CAMPAIGN_DATE", "This campaign has an invalid date.")
            }
        }

        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val accountKey = ownershipKey()
        val owned = readOwnership(prefs.getString(accountKey, null))
        if (owned.has(campaign.rewardId)) {
            throw RedeemException("ALREADY_REDEEMED", "This account has already redeemed that code.")
        }
        val acquiredAt = trustedNow.toString()
        owned.addProperty(campaign.rewardId, acquiredAt)
        val edit = prefs.edit().putString(accountKey, owned.toString())
        if (campaign.type.equals("theme", ignoreCase = true)) {
            campaign.cosmeticId?.takeIf(String::isNotBlank)?.let { themeId ->
                val unlockedOnDevice = prefs.getStringSet(THEME_UNLOCKS, emptySet()).orEmpty().toMutableSet()
                unlockedOnDevice.add(themeId)
                edit.putStringSet(THEME_UNLOCKS, unlockedOnDevice)
            }
        }
        if (!edit.commit()) {
            throw RedeemException("SAVE_FAILED", "Could not save this reward on this device.")
        }
        if (campaign.type.equals("theme", ignoreCase = true)) {
            synchronized(this) {
                cachedThemeOwner = null
                cachedThemeUnlocks = emptySet()
            }
        }
        return RedeemResult(campaign.toReward(acquiredAt), "${campaign.name} unlocked on this device.")
    }

    /** Theme IDs claimed on this installation, including claims made under another account. */
    @Synchronized
    fun unlockedThemes(context: Context): Set<String> {
        if (cachedThemeOwner == DEVICE_THEME_OWNER) return cachedThemeUnlocks
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val deviceUnlocks = prefs.getStringSet(THEME_UNLOCKS, emptySet()).orEmpty().toSet()
        // Campaign redemption is explicitly local to this installation. Keep a theme visible
        // across launcher-account switches by recognizing claims saved under any profile key.
        val allOwnership = prefs.all.asSequence()
            .filter { (key, value) -> key.startsWith(OWNERSHIP_PREFIX) && value is String }
            .map { (_, value) -> readOwnership(value as String) }
            .toList()
        val accountUnlocks = campaigns(context).asSequence()
            .filter { campaign ->
                campaign.type.equals("theme", ignoreCase = true) &&
                    allOwnership.any { owned -> owned.has(campaign.rewardId) }
            }
            .mapNotNull { it.cosmeticId?.takeIf(String::isNotBlank) }
            .toSet()
        val unlocked = deviceUnlocks + accountUnlocks
        cachedThemeOwner = DEVICE_THEME_OWNER
        cachedThemeUnlocks = unlocked
        return unlocked
    }

    fun ownsTheme(context: Context, themeId: String): Boolean = themeId in unlockedThemes(context)

    fun collection(context: Context): List<Reward> {
        val account = AccountsManager.currentAccount
            ?: throw RedeemException("ACCOUNT_REQUIRED", "Select a launcher account to view rewards.")
        return collection(context, account)
    }

    /** Reads a particular account's local collection; used by account rows and the wardrobe. */
    fun collection(context: Context, account: MinecraftAccount): List<Reward> {
        val owned = readOwnership(
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(ownershipKey(account), null),
        )
        return campaigns(context).mapNotNull { campaign ->
            owned.get(campaign.rewardId)?.takeIf { it.isJsonPrimitive }?.asString
                ?.let { acquiredAt -> campaign.toReward(acquiredAt) }
        }.sortedByDescending { it.acquiredAt }
    }

    /** Checks the local collection before applying a cosmetic; local files remain user-editable. */
    fun ownsCosmetic(context: Context, cosmeticId: String, expectedType: String = "cape"): Boolean =
        collection(context).any { it.type == expectedType && it.cosmeticId == cosmeticId }

    private fun campaigns(context: Context): List<Campaign> = try {
        val json = context.applicationContext.assets.open("redeem_campaigns.json")
            .bufferedReader().use { JsonParser.parseReader(it).asJsonArray }
        json.map { element ->
            val item = element.asJsonObject
            fun string(name: String): String? = item.get(name)?.takeUnless { it.isJsonNull }?.asString
            Campaign(
                id = string("id") ?: error("missing campaign id"),
                code = string("code") ?: error("missing campaign code"),
                rewardId = string("rewardId") ?: error("missing reward ID"),
                name = string("name") ?: error("missing reward name"),
                rarity = string("rarity") ?: "COMMON",
                type = string("type") ?: "badge",
                artId = string("artId") ?: error("missing artwork ID"),
                cosmeticId = string("cosmeticId"),
                startDate = string("startDate"),
                endDate = string("endDate"),
                timezone = string("timezone") ?: "Pacific/Auckland",
                enabled = item.get("enabled")?.asBoolean ?: false,
            )
        }
    } catch (e: Exception) {
        throw RedeemException("CATALOG_ERROR", "Could not read the bundled redeem catalog.")
    }

    private fun Campaign.toReward(acquiredAt: String) = Reward(
        id = rewardId,
        name = name,
        rarity = rarity,
        type = type,
        artId = artId,
        cosmeticId = cosmeticId,
        acquiredAt = acquiredAt,
    )

    private fun readOwnership(json: String?): JsonObject = runCatching {
        json?.let { JsonParser.parseString(it).asJsonObject } ?: JsonObject()
    }.getOrDefault(JsonObject())

    private fun ownershipKey(): String {
        val account = AccountsManager.currentAccount
            ?: throw RedeemException("ACCOUNT_REQUIRED", "Select a launcher account to redeem codes.")
        return ownershipKey(account)
    }

    private fun ownershipKey(account: MinecraftAccount): String {
        val profileId = account.profileId?.takeIf {
            it.isNotBlank() && !it.equals("00000000-0000-0000-0000-000000000000", true)
        }
        val identity = profileId ?: account.uniqueUUID
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(identity.lowercase(Locale.ROOT).toByteArray())
            .joinToString("") { "%02x".format(it) }
        return OWNERSHIP_PREFIX + digest
    }

    private const val PREFS = "local_redeem_collection"
    private const val THEME_UNLOCKS = "device_unlocked_theme_ids"
    private const val OWNERSHIP_PREFIX = "owned_"
    private const val DEVICE_THEME_OWNER = "device-theme-unlocks"
}
