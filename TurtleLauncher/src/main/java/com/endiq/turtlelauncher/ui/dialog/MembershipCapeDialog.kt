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
import com.endiq.turtlelauncher.feature.accounts.AccountType
import com.endiq.turtlelauncher.feature.accounts.AccountsManager
import com.endiq.turtlelauncher.feature.membership.MembershipCapes
import com.endiq.turtlelauncher.feature.membership.YouTubeCapeEntitlement
import com.endiq.turtlelauncher.feature.membership.JavaAnimatedCapeBridge
import com.endiq.turtlelauncher.feature.version.VersionsManager
import com.endiq.turtlelauncher.feature.unpack.BundledCosmeticAssets

/** Shows capes unlocked by redeemed campaign codes for the selected account. */
class MembershipCapeDialog(
    private val activity: AppCompatActivity,
    private val ownedCosmeticIds: Set<String>,
) {
    private val animators = mutableListOf<ValueAnimator>()

    fun show() {
        val density = activity.resources.displayMetrics.density
        fun dp(value: Int) = (value * density + .5f).toInt()
        val list = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(8), dp(14), dp(12))
        }
        val localOwned = ownedCosmeticIds.toMutableSet().apply {
            if (YouTubeCapeEntitlement.owns(activity)) add(YouTubeCapeEntitlement.COSMETIC_ID)
        }
        val availableCapes = MembershipCapes.available(localOwned)
        val intro = TextView(activity).apply {
            text = if (availableCapes.isEmpty()) {
                "Redeem a cape code to add a design to your collection."
            } else {
                "${availableCapes.size} redeemed design(s). Animated rendering currently needs a compatible Java + Fabric profile with Open Capes. Other setups can use the static texture with a local account skin override."
            }
            textSize = 12f
            setTextColor(Color.rgb(177, 196, 214))
            setPadding(0, 0, 0, dp(10))
        }
        list.addView(intro)

        availableCapes.forEach { cape ->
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
            if (cape.animatedPreview) animatePreview(preview, cape)
            else loadFrame(preview, cape.assetPath)
        }

        val scroll = ScrollView(activity).apply { addView(list) }
        dialog = AlertDialog.Builder(activity)
            .setTitle("Redeemed cape collection")
            .setView(scroll)
            .setNegativeButton("Done", null)
            .create()
        dialog.setOnDismissListener { animators.forEach(ValueAnimator::cancel) }
        dialog.show()
    }

    private lateinit var dialog: AlertDialog

    private fun applyCape(cape: com.endiq.turtlelauncher.feature.membership.MembershipCape) {
        TurtleToast.make(activity, "Checking redeemed cape…", android.widget.Toast.LENGTH_SHORT).show()
        Thread({
            val applied = MembershipCapes.apply(activity.applicationContext, cape)
            activity.runOnUiThread {
                if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                if (applied.isFailure) {
                    TurtleToast.make(
                        activity,
                        applied.exceptionOrNull()?.localizedMessage ?: "Could not apply cape",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                    return@runOnUiThread
                }
                finishCapeApply(cape)
            }
        }, "Turtle-Cape-Ownership-Check").start()
    }

    private fun finishCapeApply(cape: com.endiq.turtlelauncher.feature.membership.MembershipCape) {
        val version = VersionsManager.getCurrentVersion()
        if (!cape.animatedPreview || !JavaAnimatedCapeBridge.isJavaFabricProfile(version)) {
            showStaticCapeStatus()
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
            .setNegativeButton(R.string.membership_cape_java_static) { _, _ -> showStaticCapeStatus() }
            .show()
    }

    private fun showStaticCapeStatus() {
        val stringId = if (AccountsManager.currentAccount?.accountType == AccountType.LOCAL.type) {
            R.string.membership_cape_static_fallback_local
        } else {
            R.string.membership_cape_static_fallback_online
        }
        TurtleToast.make(activity, stringId, android.widget.Toast.LENGTH_LONG).show()
    }

    private fun loadFrame(view: ImageView, assetPath: String) {
        runCatching {
            BundledCosmeticAssets.open(activity, assetPath).use { BitmapFactory.decodeStream(it) }
        }.getOrNull()?.let(view::setImageBitmap)
    }

    private fun animatePreview(view: ImageView, cape: com.endiq.turtlelauncher.feature.membership.MembershipCape) {
        val frames = (0 until cape.frameCount.coerceAtLeast(1)).mapNotNull { frame ->
            runCatching {
                val path = if (cape.hdPreviewFrames) {
                    cape.hdPreviewFramePath(frame)
                } else {
                    val name = if (frame == 0) "${cape.id}.png" else "${cape.id}_frame$frame.png"
                    "${cape.assetDirectory}/$name"
                }
                // HD art is sampled down for the compact list cell; the original asset stays 1024².
                val options = BitmapFactory.Options().apply { inSampleSize = if (cape.hdPreviewFrames) 16 else 1 }
                BundledCosmeticAssets.open(activity, path)
                    .use { BitmapFactory.decodeStream(it, null, options) }
            }.getOrNull()
        }
        if (frames.isEmpty()) return
        view.setImageBitmap(frames[0])
        val animator = ValueAnimator.ofInt(0, frames.lastIndex).apply {
            duration = (frames.size * 1_000L / cape.animationFps.coerceAtLeast(1)).coerceAtLeast(1_000L)
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener { view.setImageBitmap(frames[it.animatedValue as Int]) }
        }
        animators += animator
        animator.start()
    }
}
