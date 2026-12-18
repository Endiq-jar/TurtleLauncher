package com.endiq.turtlelauncher.feature.membership

import android.content.Context
import com.endiq.turtlelauncher.feature.accounts.AccountsManager
import com.endiq.turtlelauncher.feature.rewards.RedeemApi
import com.endiq.turtlelauncher.feature.skin.SkinCapeHistoryStore
import com.endiq.turtlelauncher.utils.path.PathManager
import java.io.File

/** Reward-gated cape textures. Each design is available only after its redeem code is claimed. */
data class MembershipCape(
    val id: String,
    val title: String,
    val animatedPreview: Boolean = false,
    val assetDirectory: String = "membership_capes",
    val unlockCosmeticId: String = id,
) {
    val assetPath: String get() = "$assetDirectory/$id.png"
    val assetBasePath: String get() = "$assetDirectory/$id"
}

object MembershipCapes {
    val all: List<MembershipCape> = listOf(
        MembershipCape("aurora", "Aurora Veil", true),
        MembershipCape("ember", "Emberfall", true),
        MembershipCape("ocean", "Deep Current", true),
        MembershipCape("royal", "Amethyst Court", true),
        MembershipCape("sakura", "Sakura Dusk", true),
        MembershipCape("prism", "Prismatic Shards", true),
        MembershipCape("circuit", "Neon Circuit"),
        MembershipCape("frost", "Glacier Glass"),
        MembershipCape("desert", "Dune Horizon"),
        MembershipCape("nebula", "Nebula Drift"),
        MembershipCape("verdant", "Verdant Canopy"),
        MembershipCape("crimson", "Crimson Banner"),
        MembershipCape("storm", "Stormfront"),
        MembershipCape("solar", "Solar Flare"),
        MembershipCape("moonlit", "Moonlit Atlas"),
        // These 19 supplied designs are granted by existing cape reward codes. A few established
        // campaigns intentionally unlock a pair of variants without adding or changing code strings.
        MembershipCape("skinmc_148953", "SkinMC Cape 148953", assetDirectory = "bundled_capes", unlockCosmeticId = "moonlit"),
        MembershipCape("moonlight_trail", "Moonlight Trail", assetDirectory = "bundled_capes", unlockCosmeticId = "moonlit"),
        MembershipCape("skinmc_161945", "SkinMC Cape 161945", assetDirectory = "bundled_capes", unlockCosmeticId = "sakura"),
        MembershipCape("aurora_free", "Aurora Free", assetDirectory = "bundled_capes", unlockCosmeticId = "sakura"),
        MembershipCape("skinmc_166449", "SkinMC Cape 166449", assetDirectory = "bundled_capes", unlockCosmeticId = "royal"),
        MembershipCape("black_spade", "Black Spade", assetDirectory = "bundled_capes", unlockCosmeticId = "royal"),
        MembershipCape("skinmc_174360", "SkinMC Cape 174360", assetDirectory = "bundled_capes", unlockCosmeticId = "prism"),
        MembershipCape("community_bd645038", "Community Cape bd645038", assetDirectory = "bundled_capes", unlockCosmeticId = "prism"),
        MembershipCape("skinmc_174369", "SkinMC Cape 174369", assetDirectory = "bundled_capes", unlockCosmeticId = "verdant"),
        MembershipCape("skinmc_174371", "SkinMC Cape 174371", assetDirectory = "bundled_capes", unlockCosmeticId = "ocean"),
        MembershipCape("skinmc_174625", "SkinMC Cape 174625", assetDirectory = "bundled_capes", unlockCosmeticId = "aurora"),
        MembershipCape("skinmc_174714", "SkinMC Cape 174714", assetDirectory = "bundled_capes", unlockCosmeticId = "circuit"),
        MembershipCape("skinmc_174722", "SkinMC Cape 174722", assetDirectory = "bundled_capes", unlockCosmeticId = "crimson"),
        MembershipCape("skinmc_174724", "SkinMC Cape 174724", assetDirectory = "bundled_capes", unlockCosmeticId = "solar"),
        MembershipCape("legacy_22923c6e", "Legacy Cape 22923c6e", assetDirectory = "bundled_capes", unlockCosmeticId = "ember"),
        MembershipCape("crafter_twitchcon", "Crafter TwitchCon", assetDirectory = "bundled_capes", unlockCosmeticId = "nebula"),
        MembershipCape("millionth_customer", "Millionth Customer Lucky", assetDirectory = "bundled_capes", unlockCosmeticId = "frost"),
        MembershipCape("snow_man", "Snow Man", assetDirectory = "bundled_capes", unlockCosmeticId = "desert"),
        MembershipCape("warden", "Warden", assetDirectory = "bundled_capes", unlockCosmeticId = "storm"),
    )

    fun available(ownedCosmeticIds: Set<String>): List<MembershipCape> =
        all.filter { it.unlockCosmeticId in ownedCosmeticIds }

    /** Applies a cape only after checking the selected account's local redeemed collection. */
    fun apply(context: Context, cape: MembershipCape): Result<File> = runCatching {
        require(cape in all) { "Unknown cape design." }
        require(RedeemApi.ownsCosmetic(context.applicationContext, cape.unlockCosmeticId)) { "Redeem this cape before applying it." }
        val account = requireNotNull(AccountsManager.currentAccount) { "Add a Minecraft account first." }
        val destination = File(PathManager.DIR_USER_SKIN, "${account.uniqueUUID}_cape.png")
        destination.parentFile?.mkdirs()
        context.assets.open(cape.assetPath).use { input ->
            destination.outputStream().use { output -> input.copyTo(output) }
        }
        SkinCapeHistoryStore.recordApplied("cape", destination, "Turtle ${cape.title}")
        destination
    }
}
