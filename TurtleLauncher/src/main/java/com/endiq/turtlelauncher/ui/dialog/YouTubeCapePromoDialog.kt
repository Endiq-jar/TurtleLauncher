package com.endiq.turtlelauncher.ui.dialog

import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.endiq.turtlelauncher.feature.unpack.BundledCosmeticAssets

/** First-launch promotion and 60-frame preview for the subscriber-exclusive cape. */
class YouTubeCapePromoDialog(private val activity: AppCompatActivity) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val animators = mutableListOf<ValueAnimator>()
    private val decodedFrames = mutableListOf<Bitmap>()

    fun show(onVerifySubscription: () -> Unit): AlertDialog {
        val density = activity.resources.displayMetrics.density
        fun dp(value: Int) = (value * density + .5f).toInt()

        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(20, 14, 44), Color.rgb(36, 17, 70), Color.rgb(13, 21, 43)),
            ).apply { cornerRadius = dp(20).toFloat() }
        }
        val preview = ImageView(activity).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            contentDescription = "60-frame purple energy cape animation with Turtle Launcher emblem"
            setBackgroundColor(Color.rgb(16, 9, 33))
        }
        content.addView(preview, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220)))
        content.addView(TextView(activity).apply {
            text = "HOLLOW VIOLET · 60-FRAME CAPE"
            textSize = 17f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(0, dp(13), 0, dp(4))
            typeface = android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.BOLD)
        })
        content.addView(TextView(activity).apply {
            text = "Subscribe to ${com.endiq.turtlelauncher.feature.membership.YouTubeSubscriptionVerifier.CHANNEL_HANDLE} and verify with YouTube to unlock the animated cape for free. The preview charges blue and red energy into a purple vortex, launches it forward, flashes violet, then reveals Turtle Launcher."
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(224, 216, 245))
            setPadding(0, 0, 0, dp(12))
        })
        val subscribe = Button(activity).apply {
            text = "Subscribe on YouTube"
            setOnClickListener {
                runCatching {
                    activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(
                        com.endiq.turtlelauncher.feature.membership.YouTubeSubscriptionVerifier.CHANNEL_URL
                    )))
                }
            }
        }
        content.addView(subscribe, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)))
        val verify = Button(activity).apply {
            text = "I subscribed — verify with Google"
            setOnClickListener { onVerifySubscription() }
        }
        content.addView(verify, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)).apply {
            topMargin = dp(5)
        })
        content.addView(TextView(activity).apply {
            text = "Verification requests YouTube read-only access. Turtle Launcher checks your subscription and does not store the Google access token."
            textSize = 10f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(172, 169, 194))
            setPadding(dp(4), dp(8), dp(4), 0)
        })

        val dialog = AlertDialog.Builder(activity)
            .setTitle("Free subscriber cape")
            .setView(content)
            .setNegativeButton("Maybe later", null)
            .create()
        dialog.setOnDismissListener {
            animators.forEach(ValueAnimator::cancel)
            decodedFrames.forEach { if (!it.isRecycled) it.recycle() }
            decodedFrames.clear()
        }
        dialog.show()
        loadPreview(preview, dialog)
        return dialog
    }

    private fun loadPreview(view: ImageView, dialog: AlertDialog) {
        Thread({
            val frames = (0 until 60).mapNotNull { index ->
                runCatching {
                    val options = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BundledCosmeticAssets.open(
                        activity,
                        "bundled_capes/promo_yt_hollow_violet_${index.toString().padStart(2, '0')}.png",
                    ).use { BitmapFactory.decodeStream(it, null, options) }
                }.getOrNull()
            }
            mainHandler.post {
                if (!dialog.isShowing || frames.isEmpty()) {
                    frames.forEach { if (!it.isRecycled) it.recycle() }
                    return@post
                }
                decodedFrames += frames
                view.setImageBitmap(frames.first())
                val animator = ValueAnimator.ofInt(0, frames.lastIndex).apply {
                    duration = (frames.size * 1_000L / 20L).coerceAtLeast(1_000L)
                    repeatCount = ValueAnimator.INFINITE
                    addUpdateListener { update ->
                        if (dialog.isShowing) view.setImageBitmap(frames[update.animatedValue as Int])
                    }
                }
                animators += animator
                animator.start()
            }
        }, "Turtle-YouTube-Cape-Preview").apply { isDaemon = true }.start()
    }
}
