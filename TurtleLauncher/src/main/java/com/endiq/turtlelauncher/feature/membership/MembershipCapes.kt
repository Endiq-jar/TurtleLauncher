package com.endiq.turtlelauncher.feature.membership

import android.content.Context
import com.endiq.turtlelauncher.feature.accounts.AccountsManager
import com.endiq.turtlelauncher.feature.rewards.RedeemApi
import com.endiq.turtlelauncher.feature.skin.SkinCapeHistoryStore
import com.endiq.turtlelauncher.utils.path.PathManager
import java.io.File

/** Original, locally bundled cape textures. The designs use distinct palettes and motifs. */
data class MembershipCape(val id: String, val title: String, val animatedPreview: Boolean = false)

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
    )

    fun available(ownedCosmeticIds: Set<String>): List<MembershipCape> =
        all.filter { it.id in ownedCosmeticIds }

    /** Applies a cape only after a live, account-bound server collection check. Call off the UI thread. */
    fun apply(context: Context, cape: MembershipCape): Result<File> = runCatching {
        require(cape in all) { "Unknown cape design." }
        require(RedeemApi.ownsCosmetic(context.applicationContext, cape.id)) { "Redeem this cape before applying it." }
        val account = requireNotNull(AccountsManager.currentAccount) { "Add a Minecraft account first." }
        val destination = File(PathManager.DIR_USER_SKIN, "${account.uniqueUUID}_cape.png")
        destination.parentFile?.mkdirs()
        context.assets.open("membership_capes/${cape.id}.png").use { input ->
            destination.outputStream().use { output -> input.copyTo(output) }
        }
        SkinCapeHistoryStore.recordApplied("cape", destination, "Turtle ${cape.title}")
        destination
    }
}
