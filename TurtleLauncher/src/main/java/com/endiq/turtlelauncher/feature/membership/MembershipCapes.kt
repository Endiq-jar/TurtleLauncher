package com.endiq.turtlelauncher.feature.membership

import android.content.Context
import android.graphics.BitmapFactory
import com.endiq.turtlelauncher.feature.accounts.AccountsManager
import com.endiq.turtlelauncher.feature.rewards.RedeemApi
import com.endiq.turtlelauncher.feature.skin.SkinCapeHistoryStore
import com.endiq.turtlelauncher.utils.path.PathManager
import com.endiq.turtlelauncher.feature.unpack.BundledCosmeticAssets
import java.io.File

/** Reward-gated cape textures. Each design is available only after its redeem code is claimed. */
data class MembershipCape(
    val id: String,
    val title: String,
    val animatedPreview: Boolean = false,
    val assetDirectory: String = "bundled_capes",
    val unlockCosmeticId: String = id,
    val assetFileName: String = "$id.png",
    val frameCount: Int = if (animatedPreview) 3 else 1,
    val hdPreviewFrames: Boolean = false,
    val animationFps: Int = 20,
    val openCapesHighRes: Boolean = false,
) {
    val assetPath: String get() = "$assetDirectory/$assetFileName"
    val assetBasePath: String get() = "$assetDirectory/${assetFileName.removeSuffix(".png")}"
    fun hdPreviewFramePath(frame: Int): String = "$assetDirectory/hd_${id}_${frame.toString().padStart(2, '0')}.png"
}

object MembershipCapes {
    val all: List<MembershipCape> = listOf(
        MembershipCape("aurora", "Polar Veil", true),
        MembershipCape("ember", "Cinderflare", true),
        MembershipCape("ocean", "Tempest Tide", true),
        MembershipCape("royal", "Amethyst Sovereign", true),
        MembershipCape("sakura", "Petal Eclipse", true),
        MembershipCape("prism", "Spectrum Shard", true),
        MembershipCape(
            id = "yt_hollow_violet",
            title = "Hollow Violet",
            animatedPreview = true,
            unlockCosmeticId = YouTubeCapeEntitlement.COSMETIC_ID,
            frameCount = 60,
        ),
        // ANI1 unlocks this licensed Open Capes animated collection, rather than the rejected turtle-head art.
        MembershipCape("ani1", "Aurora Drift", animatedPreview = true, unlockCosmeticId = "ani1", frameCount = 40, hdPreviewFrames = true, animationFps = 12, openCapesHighRes = true),
        MembershipCape("open_crystal", "Crystal Radiance", animatedPreview = true, unlockCosmeticId = "ani1", frameCount = 32, hdPreviewFrames = true, animationFps = 12, openCapesHighRes = true),
        MembershipCape("open_ember_runes", "Ember Runes", animatedPreview = true, unlockCosmeticId = "ani1", frameCount = 40, hdPreviewFrames = true, animationFps = 12, openCapesHighRes = true),
        MembershipCape("open_emblem_pulse", "Emblem Pulse", animatedPreview = true, unlockCosmeticId = "ani1", frameCount = 32, hdPreviewFrames = true, animationFps = 12, openCapesHighRes = true),
        MembershipCape("open_fire", "Firelight", animatedPreview = true, unlockCosmeticId = "ani1", frameCount = 24, hdPreviewFrames = true, animationFps = 12, openCapesHighRes = true),
        MembershipCape("open_galaxy", "Galaxy Spiral", animatedPreview = true, unlockCosmeticId = "ani1", frameCount = 32, hdPreviewFrames = true, animationFps = 8, openCapesHighRes = true),
        MembershipCape("open_gradient_flow", "Gradient Flow", animatedPreview = true, unlockCosmeticId = "ani1", frameCount = 40, hdPreviewFrames = true, animationFps = 12, openCapesHighRes = true),
        MembershipCape("open_matrix", "Matrix Pulse", animatedPreview = true, unlockCosmeticId = "ani1", frameCount = 32, hdPreviewFrames = true, animationFps = 12, openCapesHighRes = true),
        MembershipCape("open_neon_edge", "Neon Edge", animatedPreview = true, unlockCosmeticId = "ani1", frameCount = 40, hdPreviewFrames = true, animationFps = 20, openCapesHighRes = true),
        MembershipCape("open_ocean", "Ocean Current", animatedPreview = true, unlockCosmeticId = "ani1", frameCount = 24, hdPreviewFrames = true, animationFps = 8, openCapesHighRes = true),
        MembershipCape("open_portal", "Portal Rift", animatedPreview = true, unlockCosmeticId = "ani1", frameCount = 24, hdPreviewFrames = true, animationFps = 12, openCapesHighRes = true),
        MembershipCape("open_rainbow", "Rainbow Arc", animatedPreview = true, unlockCosmeticId = "ani1", frameCount = 24, hdPreviewFrames = true, animationFps = 12, openCapesHighRes = true),
        MembershipCape("open_sakura", "Sakura Fall", animatedPreview = true, unlockCosmeticId = "ani1", frameCount = 48, hdPreviewFrames = true, animationFps = 12, openCapesHighRes = true),
        MembershipCape("open_storm", "Storm Current", animatedPreview = true, unlockCosmeticId = "ani1", frameCount = 32, hdPreviewFrames = true, animationFps = 12, openCapesHighRes = true),
        MembershipCape("circuit", "Neon Current"),
        MembershipCape("frost", "Glacier Prism"),
        MembershipCape("desert", "Dune Mirage"),
        MembershipCape("nebula", "Starweaver"),
        MembershipCape("verdant", "Wildheart Canopy"),
        MembershipCape("crimson", "Crimson Oath"),
        MembershipCape("storm", "Thunderhead"),
        MembershipCape("solar", "Solaris Crown"),
        MembershipCape("moonlit", "Lunar Cartographer"),
        // These 19 supplied designs are granted by existing cape reward codes. A few established
        // campaigns intentionally unlock a pair of variants without adding or changing code strings.
        MembershipCape("skinmc_148953", "Golden Dune", assetDirectory = "bundled_capes", unlockCosmeticId = "moonlit", assetFileName = "golden_dune.png"),
        MembershipCape("moonlight_trail", "Moonpath", assetDirectory = "bundled_capes", unlockCosmeticId = "moonlit"),
        MembershipCape("skinmc_161945", "Tidal Breaker", assetDirectory = "bundled_capes", unlockCosmeticId = "sakura", assetFileName = "tidal_breaker.png"),
        MembershipCape("aurora_free", "Prismatic Aurora", assetDirectory = "bundled_capes", unlockCosmeticId = "sakura"),
        MembershipCape("skinmc_166449", "Frostlight Mosaic", assetDirectory = "bundled_capes", unlockCosmeticId = "royal", assetFileName = "frostlight_mosaic.png"),
        MembershipCape("black_spade", "Violet Ace", assetDirectory = "bundled_capes", unlockCosmeticId = "royal"),
        MembershipCape("skinmc_174360", "Cosmic Ember", assetDirectory = "bundled_capes", unlockCosmeticId = "prism", assetFileName = "cosmic_ember.png"),
        MembershipCape("community_bd645038", "Cyber Bloom", assetDirectory = "bundled_capes", unlockCosmeticId = "prism"),
        MembershipCape("skinmc_174369", "Deepsea Pulse", assetDirectory = "bundled_capes", unlockCosmeticId = "verdant", assetFileName = "deepsea_pulse.png"),
        MembershipCape("skinmc_174371", "Quartz Haze", assetDirectory = "bundled_capes", unlockCosmeticId = "ocean", assetFileName = "quartz_haze.png"),
        MembershipCape("skinmc_174625", "Neon Reef", assetDirectory = "bundled_capes", unlockCosmeticId = "aurora", assetFileName = "neon_reef.png"),
        MembershipCape("skinmc_174714", "Glacier Breeze", assetDirectory = "bundled_capes", unlockCosmeticId = "circuit", assetFileName = "glacier_breeze.png"),
        MembershipCape("skinmc_174722", "Celestial Drift", assetDirectory = "bundled_capes", unlockCosmeticId = "crimson", assetFileName = "celestial_drift.png"),
        MembershipCape("skinmc_174724", "Shadow Crest", assetDirectory = "bundled_capes", unlockCosmeticId = "solar", assetFileName = "shadow_crest.png"),
        MembershipCape("legacy_22923c6e", "Mosswood Relic", assetDirectory = "bundled_capes", unlockCosmeticId = "ember"),
        MembershipCape("crafter_twitchcon", "Copper Forge", assetDirectory = "bundled_capes", unlockCosmeticId = "nebula"),
        MembershipCape("millionth_customer", "Golden Milestone", assetDirectory = "bundled_capes", unlockCosmeticId = "frost"),
        MembershipCape("snow_man", "Snowfall Sprite", assetDirectory = "bundled_capes", unlockCosmeticId = "desert"),
        MembershipCape("warden", "Deep Warden", assetDirectory = "bundled_capes", unlockCosmeticId = "storm"),
    )

    fun available(ownedCosmeticIds: Set<String>): List<MembershipCape> =
        all.filter { it.unlockCosmeticId in ownedCosmeticIds }

    /** Applies a cape only after checking the selected account's local redeemed collection. */
    fun apply(
        context: Context,
        cape: MembershipCape,
        account: net.endiq.launcher.value.MinecraftAccount? = AccountsManager.currentAccount,
    ): Result<File> = runCatching {
        require(cape in all) { "Unknown cape design." }
        val selectedAccount = requireNotNull(account) { "Add a Minecraft account first." }
        val owned = if (cape.unlockCosmeticId == YouTubeCapeEntitlement.COSMETIC_ID) {
            YouTubeCapeEntitlement.owns(context.applicationContext)
        } else {
            RedeemApi.collection(context.applicationContext, selectedAccount)
                .any { it.type.equals("cape", ignoreCase = true) && it.cosmeticId == cape.unlockCosmeticId }
        }
        require(owned) { "Redeem this cape before applying it." }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BundledCosmeticAssets.open(context, cape.assetPath).use { input ->
            BitmapFactory.decodeStream(input, null, bounds)
        }
        require(bounds.outWidth == 64 && bounds.outHeight == 32) {
            "${cape.title} must use a standard 64×32 Minecraft cape texture."
        }
        val destination = File(PathManager.DIR_USER_SKIN, "${selectedAccount.uniqueUUID}_cape.png")
        destination.parentFile?.mkdirs()
        BundledCosmeticAssets.open(context, cape.assetPath).use { input ->
            destination.outputStream().use { output -> input.copyTo(output) }
        }
        SkinCapeHistoryStore.recordApplied("cape", destination, "Turtle ${cape.title}")
        destination
    }
}
