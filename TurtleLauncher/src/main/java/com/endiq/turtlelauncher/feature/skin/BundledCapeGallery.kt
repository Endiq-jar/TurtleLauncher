package com.endiq.turtlelauncher.feature.skin

/** A cape texture bundled in the launcher and offered in the cape picker. */
data class BundledCape(val id: String, val title: String) {
    val assetPath: String get() = "bundled_capes/$id.png"
}

/** Community-provided cape textures included as ready-to-apply options in the cape gallery. */
object BundledCapeGallery {
    val capes: List<BundledCape> = listOf(
        BundledCape("skinmc_148953", "SkinMC Cape 148953"),
        BundledCape("skinmc_161945", "SkinMC Cape 161945"),
        BundledCape("skinmc_166449", "SkinMC Cape 166449"),
        BundledCape("skinmc_174360", "SkinMC Cape 174360"),
        BundledCape("skinmc_174369", "SkinMC Cape 174369"),
        BundledCape("skinmc_174371", "SkinMC Cape 174371"),
        BundledCape("skinmc_174625", "SkinMC Cape 174625"),
        BundledCape("skinmc_174714", "SkinMC Cape 174714"),
        BundledCape("skinmc_174722", "SkinMC Cape 174722"),
        BundledCape("skinmc_174724", "SkinMC Cape 174724"),
        BundledCape("legacy_22923c6e", "Legacy Cape 22923c6e"),
        BundledCape("aurora_free", "Aurora Free"),
        BundledCape("community_bd645038", "Community Cape bd645038"),
        BundledCape("crafter_twitchcon", "Crafter TwitchCon"),
        BundledCape("millionth_customer", "Millionth Customer Lucky"),
        BundledCape("moonlight_trail", "Moonlight Trail"),
        BundledCape("snow_man", "Snow Man"),
        BundledCape("black_spade", "Black Spade"),
        BundledCape("warden", "Warden"),
    )
}
