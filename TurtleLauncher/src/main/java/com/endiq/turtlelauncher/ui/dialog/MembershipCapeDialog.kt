package com.endiq.turtlelauncher.ui.dialog

import android.animation.ValueAnimator
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.endiq.turtlelauncher.context.TurtleToast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.feature.membership.MembershipCapes
import com.endiq.turtlelauncher.feature.membership.MembershipTier
import com.endiq.turtlelauncher.feature.membership.JavaAnimatedCapeBridge
import com.endiq.turtlelauncher.feature.version.VersionsManager

/** Shows the cape textures included with the selected free tier and applies one locally. */
class MembershipCapeDialog(
    private val activity: AppCompatActivity,
    private val tier: MembershipTier,
) {
    private val animators = mutableListOf<ValueAnimator>()

    fun show() {
        val density = activity.resources.displayMetrics.density
        fun dp(value: Int) = (value * density + .5f).toInt()
        val list = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(8), dp(14), dp(12))
        }
        val intro = TextView(activity).apply {
            text = "${tier.capeCount} original designs · ${tier.animatedCapeCount} animated capes on compatible Java + Fabric profiles. Other profiles use the static cape texture."
            textSize = 12f
            setTextColor(Color.rgb(177, 196, 214))
            setPadding(0, 0, 0, dp(10))
        }
        list.addView(intro)

        MembershipCapes.available(tier).forEach { cape ->
            val row = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(8), dp(7), dp(8), dp(7))
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.rgb(18, 29, 44))
                }
            }
            val preview = ImageView(activity).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                contentDescription = cape.title
            }
            row.addView(preview, LinearLayout.LayoutParams(dp(88), dp(48)))
            val text = TextView(activity).apply {
                this.text = cape.title + if (cape.animatedPreview) "  ·  animated preview" else ""
                textSize = 12f
                setTextColor(Color.rgb(236, 237, 232))
                setPadding(dp(8), 0, dp(6), 0)
            }
            row.addView(text, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            val apply = Button(activity).apply {
                this.text = "Apply"
                minWidth = dp(58)
                setOnClickListener { applyCape(cape) }
            }
            row.addView(apply)
            list.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(7)
            })
            if (cape.animatedPreview) animatePreview(preview, cape.id)
            else loadFrame(preview, cape.id)
        }

        val scroll = ScrollView(activity).apply { addView(list) }
        dialog = AlertDialog.Builder(activity)
            .setTitle("${tier.displayName} cape collection")
            .setView(scroll)
            .setNegativeButton("Done", null)
            .create()
        dialog.setOnDismissListener { animators.forEach(ValueAnimator::cancel) }
        dialog.show()
    }

    private lateinit var dialog: AlertDialog

    private fun applyCape(cape: com.endiq.turtlelauncher.feature.membership.MembershipCape) {
        val applied = MembershipCapes.apply(activity, cape, tier)
        if (applied.isFailure) {
            TurtleToast.make(
                activity,
                applied.exceptionOrNull()?.localizedMessage ?: "Could not apply cape",
                android.widget.Toast.LENGTH_LONG
            ).show()
            return
        }

        val version = VersionsManager.getCurrentVersion()
        if (!cape.animatedPreview || !JavaAnimatedCapeBridge.isJavaFabricProfile(version)) {
            val message = if (cape.animatedPreview) {
                activity.getString(R.string.membership_cape_static_fallback)
            } else {
                activity.getString(R.string.membership_cape_applied, cape.title)
            }
            TurtleToast.make(activity, message, android.widget.Toast.LENGTH_LONG).show()
            return
        }

        androidx.appcompat.app.AlertDialog.Builder(activity)
            .setTitle(R.string.membership_cape_java_title)
            .setMessage(R.string.membership_cape_java_message)
            .setPositiveButton(R.string.membership_cape_java_install) { _, _ ->
                TurtleToast.make(activity, R.string.membership_cape_java_installing, android.widget.Toast.LENGTH_SHORT).show()
                Thread({
                    val result = runCatching {
                        JavaAnimatedCapeBridge.installAndApply(activity.applicationContext, version!!, cape)
                    }
                    activity.runOnUiThread {
                        if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                        if (result.isSuccess) {
                            TurtleToast.make(activity, result.getOrThrow(), android.widget.Toast.LENGTH_LONG).show()
                            dialog.dismiss()
                        } else {
                            TurtleToast.make(
                                activity,
                                result.exceptionOrNull()?.localizedMessage ?: activity.getString(R.string.membership_cape_setup_failed),
                                android.widget.Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }, "Turtle-Animated-Cape-Setup").start()
            }
            .setNegativeButton(R.string.membership_cape_java_static, null)
            .show()
    }

    private fun loadFrame(view: ImageView, asset: String) {
        runCatching {
            activity.assets.open("membership_capes/$asset.png").use { BitmapFactory.decodeStream(it) }
        }.getOrNull()?.let(view::setImageBitmap)
    }

    private fun animatePreview(view: ImageView, asset: String) {
        val frames = (0..2).mapNotNull { frame ->
            runCatching {
                activity.assets.open("membership_capes/" + if (frame == 0) "$asset.png" else "${asset}_frame$frame.png")
                    .use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
        }
        if (frames.isEmpty()) return
        view.setImageBitmap(frames[0])
        val animator = ValueAnimator.ofInt(0, frames.lastIndex).apply {
            duration = 1_500L
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener { view.setImageBitmap(frames[it.animatedValue as Int]) }
        }
        animators += animator
        animator.start()
    }
}
