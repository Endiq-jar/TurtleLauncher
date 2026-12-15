package com.endiq.turtlelauncher.ui.activity

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.SoundPool
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.endiq.turtlelauncher.R
import com.endiq.turtlelauncher.context.BrandFont

/** A brief, skippable, native-drawn opening sting. No video player or extra library required. */
class StartupIntroOverlay(
    private val activity: AppCompatActivity,
    private val host: ViewGroup,
) : DefaultLifecycleObserver {
    private val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private var soundEnabled = prefs.getBoolean(KEY_SOUND, true)
    private var soundPool: SoundPool? = null
    private var soundSample = 0
    private var soundLoaded = false
    private var soundPlayed = false
    private var dismissed = false
    private var soundStream = 0
    private val timeout = Runnable { dismiss() }
    private lateinit var overlay: FrameLayout
    private lateinit var logo: View
    private lateinit var title: TextView
    private lateinit var tagline: TextView
    private lateinit var accentRule: View
    private lateinit var soundToggle: TextView
    private lateinit var skipHint: TextView

    fun show() {
        buildViews()
        host.addView(overlay, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        ))
        // The brand font helper is also used for views added after setContentView().
        BrandFont.applyTo(activity, overlay)
        activity.lifecycle.addObserver(this)
        initializeSound()
        animateIn()
        overlay.postDelayed(timeout, INTRO_DURATION_MS)
    }

    private fun buildViews() {
        val accent = activity.getColor(R.color.accent_primary)
        overlay = FrameLayout(activity).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(8, 12, 23), Color.rgb(16, 26, 46), Color.rgb(8, 12, 23)),
            )
            isClickable = true
            isFocusable = true
            contentDescription = activity.getString(R.string.startup_intro_accessibility)
            setOnClickListener { dismiss() }
            alpha = 0f
        }

        val center = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            isClickable = false
        }
        val logoFrame = FrameLayout(activity).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(42, 0, 229, 196))
                setStroke(dp(1), Color.argb(120, 0, 229, 196))
            }
            elevation = dp(10).toFloat()
        }
        val logoImage = ImageView(activity).apply {
            setImageResource(R.drawable.ic_turtle_full)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = activity.getString(R.string.main_nav_logo)
        }
        logoFrame.addView(logoImage, FrameLayout.LayoutParams(dp(82), dp(82), Gravity.CENTER))
        logo = logoFrame
        center.addView(logoFrame, LinearLayout.LayoutParams(dp(118), dp(118)))

        title = BrandFont.newTextView(activity).apply {
            text = activity.getString(R.string.startup_intro_title)
            setTextColor(Color.rgb(236, 241, 248))
            textSize = 25f
            typeface = BrandFont.typeface(activity, Typeface.BOLD)
            gravity = Gravity.CENTER
            alpha = 0f
            translationY = dp(9).toFloat()
        }
        center.addView(title, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = dp(18) })

        tagline = BrandFont.newTextView(activity).apply {
            text = activity.getString(R.string.startup_intro_tagline)
            setTextColor(Color.rgb(172, 185, 204))
            textSize = 13f
            gravity = Gravity.CENTER
            alpha = 0f
            translationY = dp(6).toFloat()
        }
        center.addView(tagline, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = dp(7) })

        accentRule = View(activity).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(2).toFloat()
                setColor(accent)
            }
            pivotX = 0f
            scaleX = 0f
            alpha = 0f
        }
        center.addView(accentRule, LinearLayout.LayoutParams(dp(58), dp(2)).apply { topMargin = dp(20) })
        overlay.addView(center, FrameLayout.LayoutParams(dp(300), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))

        soundToggle = BrandFont.newTextView(activity).apply {
            setPadding(dp(12), dp(7), dp(12), dp(7))
            textSize = 11f
            setTextColor(Color.rgb(220, 232, 240))
            background = pillBackground()
            isClickable = true
            isFocusable = true
            text = activity.getString(
                if (soundEnabled) R.string.startup_intro_sound_on else R.string.startup_intro_sound_off,
            )
            contentDescription = text
            minimumHeight = dp(42)
            setOnClickListener {
                soundEnabled = !soundEnabled
                prefs.edit().putBoolean(KEY_SOUND, soundEnabled).apply()
                updateSoundLabel()
                if (soundEnabled) maybePlaySound() else soundPool?.autoPause()
            }
        }
        overlay.addView(soundToggle, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.END,
        ).apply { topMargin = dp(18); marginEnd = dp(18) })

        skipHint = BrandFont.newTextView(activity).apply {
            text = activity.getString(R.string.startup_intro_skip)
            textSize = 11f
            setTextColor(Color.argb(170, 205, 216, 230))
            gravity = Gravity.CENTER
            alpha = 0f
        }
        overlay.addView(skipHint, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
        ).apply { bottomMargin = dp(22) })
    }

    private fun animateIn() {
        overlay.animate().alpha(1f).setDuration(160).start()
        logo.scaleX = 0.78f
        logo.scaleY = 0.78f
        logo.alpha = 0f
        logo.animate().alpha(1f).scaleX(1f).scaleY(1f)
            .setStartDelay(35).setDuration(410).setInterpolator(DecelerateInterpolator(1.7f)).start()
        title.animate().alpha(1f).translationY(0f)
            .setStartDelay(160).setDuration(360).setInterpolator(DecelerateInterpolator()).start()
        tagline.animate().alpha(0.88f).translationY(0f)
            .setStartDelay(280).setDuration(330).setInterpolator(DecelerateInterpolator()).start()
        accentRule.animate().alpha(1f).scaleX(1f)
            .setStartDelay(370).setDuration(420).setInterpolator(DecelerateInterpolator()).start()
        skipHint.animate().alpha(0.82f).setStartDelay(560).setDuration(220).start()
    }

    private fun initializeSound() {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        soundPool = SoundPool.Builder()
            .setMaxStreams(1)
            .setAudioAttributes(attributes)
            .build()
            .also { pool ->
                pool.setOnLoadCompleteListener { _, sampleId, status ->
                    if (status == 0 && sampleId == soundSample) {
                        soundLoaded = true
                        maybePlaySound()
                    }
                }
                soundSample = pool.load(activity, R.raw.startup_chime, 1)
            }
    }

    private fun maybePlaySound() {
        if (!soundEnabled || !soundLoaded || soundPlayed || dismissed) return
        soundStream = soundPool?.play(soundSample, 0.34f, 0.34f, 1, 0, 1f) ?: 0
        soundPlayed = soundStream != 0
    }

    private fun updateSoundLabel() {
        soundToggle.text = activity.getString(
            if (soundEnabled) R.string.startup_intro_sound_on else R.string.startup_intro_sound_off,
        )
        soundToggle.contentDescription = soundToggle.text
    }

    private fun pillBackground() = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(18).toFloat()
        setColor(Color.argb(115, 18, 31, 51))
        setStroke(dp(1), Color.argb(70, 195, 215, 230))
    }

    private fun dismiss(immediate: Boolean = false) {
        if (dismissed) return
        dismissed = true
        overlay.removeCallbacks(timeout)
        if (soundStream != 0) soundPool?.stop(soundStream)
        overlay.animate().cancel()
        val cleanup = Runnable {
            (overlay.parent as? ViewGroup)?.removeView(overlay)
            soundPool?.release()
            soundPool = null
            activity.lifecycle.removeObserver(this)
        }
        if (immediate) {
            cleanup.run()
        } else {
            overlay.animate().alpha(0f).setDuration(190).withEndAction(cleanup).start()
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        // Never let the intro sound continue after the launcher leaves the foreground.
        dismiss(immediate = true)
    }

    private fun dp(value: Int): Int = (value * activity.resources.displayMetrics.density + 0.5f).toInt()

    private companion object {
        const val PREFS = "startup_intro"
        const val KEY_SOUND = "sound_enabled"
        const val INTRO_DURATION_MS = 1_450L
    }
}
