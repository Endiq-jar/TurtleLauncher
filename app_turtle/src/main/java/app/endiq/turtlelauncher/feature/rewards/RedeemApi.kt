package app.endiq.turtlelauncher.feature.rewards

import android.content.Context
import app.endiq.turtlelauncher.feature.accounts.AccountsManager
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.IOException
import java.security.MessageDigest
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.Locale
import app.endiq.turtlelauncher.value.MinecraftAccount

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

    data class RedeemResult(val reward: Reward, val bonusRewards: List<Reward>, val message: String)

    class RedeemException(val code: String, message: String) : IOException(message)

    private data class BonusReward(
        val rewardId: String,
        val name: String,
        val rarity: String,
        val type: String,
        val artId: String,
        val cosmeticId: String?,
    ) {
        fun toReward(acquiredAt: String) = Reward(
            id = rewardId, name = name, rarity = rarity, type = type,
            artId = artId, cosmeticId = cosmeticId, acquiredAt = acquiredAt,
        )
    }

    private data class Campaign(
        val id: String,
        val code: String,
        val rewardId: String,
        val name: String,
        val rarity: String,
        val type: String,
        val artId: String,
        val cosmeticId: String?,
        val bonusReward: BonusReward?,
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
            if (!TrustedRedeemTime.isTemporaryDateOverrideActive(trustedNow, campaign.timezone)) {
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
        }

        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val accountKey = ownershipKey()
        val owned = readOwnership(prefs.getString(accountKey, null))
        if (owned.has(campaign.rewardId)) {
            throw RedeemException("ALREADY_REDEEMED", "This account has already redeemed that code.")
        }
        val acquiredAt = trustedNow.toString()
        owned.addProperty(campaign.rewardId, acquiredAt)
        campaign.bonusReward?.let { bonus ->
            if (!owned.has(bonus.rewardId)) owned.addProperty(bonus.rewardId, acquiredAt)
        }
        val edit = prefs.edit().putString(accountKey, owned.toString())
        val themeIds = listOfNotNull(
            campaign.cosmeticId.takeIf { campaign.type.equals("theme", ignoreCase = true) },
            campaign.bonusReward?.takeIf { it.type.equals("theme", ignoreCase = true) }?.cosmeticId,
        ).filter(String::isNotBlank)
        if (themeIds.isNotEmpty()) {
            val unlockedOnDevice = prefs.getStringSet(THEME_UNLOCKS, emptySet()).orEmpty()
                .mapTo(mutableSetOf()) { it.trim().lowercase(Locale.ROOT) }
            themeIds.mapTo(unlockedOnDevice) { it.trim().lowercase(Locale.ROOT) }
            edit.putStringSet(THEME_UNLOCKS, unlockedOnDevice)
        }
        if (!edit.commit()) {
            throw RedeemException("SAVE_FAILED", "Could not save this reward on this device.")
        }
        val bonusRewards = campaign.bonusReward?.let { listOf(it.toReward(acquiredAt)) }.orEmpty()
        val unlockedNames = listOf(campaign.name) + bonusRewards.map { it.name }
        return RedeemResult(
            reward = campaign.toReward(acquiredAt),
            bonusRewards = bonusRewards,
            message = "${unlockedNames.joinToString(" + ")} unlocked on this device.",
        )
    }

    /** Theme IDs claimed on this installation, including claims made under another account. */
    fun unlockedThemes(context: Context): Set<String> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // Resolve from preferences on every read: the reward picker and launcher theme picker
        // are separate fragments, so a cached empty set can otherwise hide a just-redeemed theme.
        val deviceUnlocks = prefs.getStringSet(THEME_UNLOCKS, emptySet()).orEmpty()
            .mapTo(mutableSetOf()) { it.trim().lowercase(Locale.ROOT) }
        // Campaign redemption is explicitly local to this installation. Keep a theme visible
        // across launcher-account switches by recognizing claims saved under any profile key.
        val allOwnership = prefs.all.asSequence()
            .filter { (key, value) -> key.startsWith(OWNERSHIP_PREFIX) && value is String }
            .map { (_, value) -> readOwnership(value as String) }
            .toList()
        val accountUnlocks = campaigns(context).flatMap { campaign ->
            val ownsCampaignReward = allOwnership.any { owned -> owned.has(campaign.rewardId) }
            buildList {
                if (campaign.type.equals("theme", ignoreCase = true) && ownsCampaignReward) {
                    campaign.cosmeticId?.takeIf(String::isNotBlank)?.let(::add)
                }
                campaign.bonusReward?.takeIf { bonus ->
                    bonus.type.equals("theme", ignoreCase = true) &&
                        (ownsCampaignReward || allOwnership.any { owned -> owned.has(bonus.rewardId) })
                }?.cosmeticId?.takeIf(String::isNotBlank)?.let(::add)
            }
        }.map { it.trim().lowercase(Locale.ROOT) }.toSet()
        return deviceUnlocks + accountUnlocks
    }

    fun ownsTheme(context: Context, themeId: String): Boolean =
        themeId.trim().lowercase(Locale.ROOT) in unlockedThemes(context)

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
        return campaigns(context).flatMap { campaign ->
            val primaryAcquiredAt = owned.get(campaign.rewardId)?.takeIf { it.isJsonPrimitive }?.asString
            val bonusAcquiredAt = campaign.bonusReward?.let { bonus ->
                owned.get(bonus.rewardId)?.takeIf { it.isJsonPrimitive }?.asString ?: primaryAcquiredAt
            }
            buildList {
                primaryAcquiredAt?.let { add(campaign.toReward(it)) }
                campaign.bonusReward?.let { bonus ->
                    bonusAcquiredAt?.let { add(bonus.toReward(it)) }
                }
            }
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
                bonusReward = item.get("bonusReward")?.takeUnless { it.isJsonNull }?.asJsonObject?.let { bonus ->
                    fun bonusString(name: String): String? = bonus.get(name)?.takeUnless { it.isJsonNull }?.asString
                    BonusReward(
                        rewardId = bonusString("rewardId") ?: error("missing bonus reward ID"),
                        name = bonusString("name") ?: error("missing bonus reward name"),
                        rarity = bonusString("rarity") ?: "COMMON",
                        type = bonusString("type") ?: error("missing bonus reward type"),
                        artId = bonusString("artId") ?: error("missing bonus artwork ID"),
                        cosmeticId = bonusString("cosmeticId"),
                    )
                },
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
}
