package app.endiq.turtlelauncher.feature.rewards

import android.content.Context
import app.endiq.turtlelauncher.value.MinecraftAccount
import java.security.MessageDigest
import java.util.Locale

/** Stores one locally equipped collection badge per launcher account. */
object EquippedBadgeStore {
    private const val PREFS = "equipped_reward_badges"

    fun get(context: Context, account: MinecraftAccount): String? =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(key(account), null)

    @JvmStatic
    fun equippedReward(context: Context, account: MinecraftAccount): RedeemApi.Reward? {
        val rewardId = get(context, account) ?: return null
        return RedeemApi.collection(context, account)
            .firstOrNull { it.id == rewardId && it.type.equals("badge", ignoreCase = true) }
    }

    fun set(context: Context, account: MinecraftAccount, rewardId: String?) {
        val editor = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (rewardId.isNullOrBlank()) editor.remove(key(account)) else editor.putString(key(account), rewardId)
        check(editor.commit()) { "Could not save equipped badge on this device." }
    }

    private fun key(account: MinecraftAccount): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(account.uniqueUUID.lowercase(Locale.ROOT).toByteArray())
            .joinToString("") { "%02x".format(it) }
        return "account_$digest"
    }
}
