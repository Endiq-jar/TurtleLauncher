package com.endiq.turtlelauncher.ui.dialog

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.endiq.turtlelauncher.feature.membership.MembershipManager
import com.endiq.turtlelauncher.feature.membership.MembershipTier

/** A local, no-checkout plan picker. Tier selection only changes the profile badge/cosmetics. */
class SubscriptionDialog(
    private val activity: AppCompatActivity,
    private val onTierChanged: () -> Unit = {},
) {
    private var dialog: AlertDialog? = null
    private lateinit var cards: LinearLayout

    fun show() {
        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(4), dp(18), dp(12))
        }
        val note = text(
            "FREE PREVIEW · No checkout, no recurring charges. Pick a profile tier; you can change it any time.",
            13f, Color.rgb(182, 200, 216),
        ).apply { setPadding(0, dp(8), 0, dp(14)) }
        content.addView(note)
        cards = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        content.addView(cards)

        val scroll = ScrollView(activity).apply {
            isFillViewport = false
            addView(content)
        }
        dialog = AlertDialog.Builder(activity)
            .setTitle("Turtle Membership")
            .setView(scroll)
            .setNegativeButton("Done", null)
            .create()
        rebuildCards()
        dialog?.show()
    }

    private fun rebuildCards() {
        if (!::cards.isInitialized) return
        cards.removeAllViews()
        val selected = MembershipManager.current()
        MembershipTier.entries.forEach { tier ->
            val active = tier == selected
            val card = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = GradientDrawable().apply {
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.rgb(17, 27, 45))
                    setStroke(dp(if (active) 2 else 1), if (active) GOLD else Color.rgb(50, 67, 88))
                }
            }
            val heading = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val title = text(tier.displayName, 18f, Color.rgb(242, 239, 225)).apply {
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }
            heading.addView(title, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            val free = text("₹0 · FREE", 12f, GOLD).apply {
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }
            heading.addView(free)
            card.addView(heading)

            val subline = text(when (tier) {
                MembershipTier.PLUS -> "Everyday premium"
                MembershipTier.TURBO -> "Creator + AI tools"
            }, 12f, Color.rgb(0, 229, 196)).apply { setPadding(0, dp(3), 0, dp(7)) }
            card.addView(subline)

            features(tier).forEach { feature ->
                card.addView(text("•  $feature", 12f, Color.rgb(194, 207, 222)).apply {
                    setPadding(0, dp(2), 0, dp(2))
                })
            }

            val capes = Button(activity).apply {
                text = "View & apply ${tier.capeCount} cape designs"
                minHeight = dp(40)
                setOnClickListener { MembershipCapeDialog(activity, tier).show() }
            }
            card.addView(capes, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(8) })

            val select = Button(activity).apply {
                text = if (active) "Selected" else "Activate free tier"
                isEnabled = !active
                minHeight = dp(40)
                setOnClickListener {
                    MembershipManager.select(tier)
                    onTierChanged()
                    rebuildCards()
                }
            }
            card.addView(select, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(8) })
            cards.addView(card, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(10) })
        }
        val supportLabel = if (selected == MembershipTier.TURBO) {
            "Turbo priority support · Discord community"
        } else {
            "Community support · Discord"
        }
        val support = text(supportLabel, 12f, Color.rgb(158, 179, 199)).apply {
            gravity = Gravity.CENTER
            isClickable = true
            setOnClickListener {
                runCatching {
                    activity.startActivity(android.content.Intent(
                        android.content.Intent.ACTION_VIEW,
                        android.net.Uri.parse("https://discord.gg/8TfuMhM8tD"),
                    ))
                }
            }
        }
        cards.addView(support)
    }

    private fun features(tier: MembershipTier): List<String> = when (tier) {
        MembershipTier.PLUS -> listOf(
            "Plus badge and five original capes (one animates with Java + Fabric support)",
            "Launcher theme, custom backgrounds (including animated GIFs) and font selection",
            "Automatic mod, resource-pack and shader-pack update checks",
            "Standard community support",
        )
        MembershipTier.TURBO -> listOf(
            "Everything in Plus, plus 15 distinct capes (six animate with Java + Fabric support)",
            "Animated GIF backgrounds, launcher theme and font selection",
            "Automatic mod, resource-pack and shader-pack update checks",
            "Turtle AI in game; cloud answers require a Gemini key",
            "Device-aware performance presets and CPU core tuning",
            "AI-assisted crash analysis, safe repair attempts and sharing options",
            "Priority support and Turbo badge",
        )
    }

    private fun text(value: String, size: Float, color: Int) = TextView(activity).apply {
        text = value
        textSize = size
        setTextColor(color)
        includeFontPadding = true
    }

    private fun dp(value: Int): Int = (value * activity.resources.displayMetrics.density + .5f).toInt()

    private companion object {
        val GOLD = Color.rgb(241, 190, 82)
    }
}
