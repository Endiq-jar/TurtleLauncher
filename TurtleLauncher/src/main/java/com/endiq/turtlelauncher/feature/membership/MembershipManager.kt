package com.endiq.turtlelauncher.feature.membership

import com.endiq.turtlelauncher.setting.AllSettings

/** Plus and Turbo are unlocked without payment while the feature is in preview. */
enum class MembershipTier(
    val id: String,
    val displayName: String,
    val badge: String,
    val capeCount: Int,
    val animatedCapeCount: Int,
) {
    PLUS("PLUS", "Plus", "PLUS", 5, 1),
    TURBO("TURBO", "Turbo", "TURBO", 15, 6);

    companion object {
        fun parse(value: String?): MembershipTier =
            entries.firstOrNull { it.id.equals(value, ignoreCase = true) } ?: PLUS
    }
}

object MembershipManager {
    fun current(): MembershipTier = MembershipTier.parse(
        runCatching { AllSettings.membershipTier.getValue() }.getOrNull(),
    )

    fun select(tier: MembershipTier) {
        AllSettings.membershipTier.put(tier.id).save()
    }

    /** These preview tiers never gate existing launcher features or require payment. */
    fun isFreePreview(): Boolean = true
}
