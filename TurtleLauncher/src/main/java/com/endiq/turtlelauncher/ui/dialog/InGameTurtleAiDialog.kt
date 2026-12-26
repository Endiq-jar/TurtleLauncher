package com.endiq.turtlelauncher.ui.dialog

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.setPadding
import com.endiq.turtlelauncher.feature.ai.TurtleAssistant
import kotlin.math.max
import kotlin.math.min

/** Small, movable in-game Turtle AI panel; replies grow the panel rather than hiding behind it. */
class InGameTurtleAiDialog(private val activity: AppCompatActivity) {
    private var dialog: Dialog? = null
    private lateinit var root: LinearLayout
    private lateinit var answer: TextView
    private lateinit var prompt: EditText
    private var downX = 0f
    private var downY = 0f
    private var originX = 0
    private var originY = 0

    fun show() {
        val density = activity.resources.displayMetrics.density
        fun dp(n: Int) = (n * density + .5f).toInt()
        val panel = Dialog(activity)
        root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.rgb(12, 20, 33))
                setStroke(dp(1), Color.rgb(38, 193, 165))
            }
        }

        val titlebar = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(activity).apply {
            text = "Turtle AI"
            textSize = 15f
            setTextColor(Color.rgb(239, 224, 174))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        titlebar.addView(title, LinearLayout.LayoutParams(0, dp(36), 1f))
        val close = TextView(activity).apply {
            text = "×"
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            contentDescription = "Close Turtle AI"
            setOnClickListener { panel.dismiss() }
        }
        titlebar.addView(close, LinearLayout.LayoutParams(dp(36), dp(36)))
        root.addView(titlebar)
        titlebar.setOnTouchListener(::dragPanel)

        answer = TextView(activity).apply {
            text = "Ask about the launcher, your game, or troubleshooting."
            textSize = 12f
            setTextColor(Color.rgb(212, 222, 234))
            setPadding(dp(4), dp(6), dp(4), dp(8))
        }
        val scroll = ScrollView(activity).apply {
            isFillViewport = false
            addView(answer)
        }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val compose = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        prompt = EditText(activity).apply {
            hint = "Ask Turtle…"
            textSize = 12f
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            maxLines = 3
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(Color.rgb(27, 39, 55))
            }
        }
        compose.addView(prompt, LinearLayout.LayoutParams(0, dp(44), 1f))
        val send = Button(activity).apply {
            text = "Ask"
            minWidth = dp(48)
            setOnClickListener { submit() }
        }
        compose.addView(send, LinearLayout.LayoutParams(-2, dp(44)).apply { marginStart = dp(6) })
        root.addView(compose)

        panel.setContentView(root)
        panel.setCanceledOnTouchOutside(false)
        panel.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            val screenWidth = activity.resources.displayMetrics.widthPixels
            val width = max(dp(140), screenWidth / 4)
            setLayout(min(width, screenWidth - dp(24)), dp(185))
            setGravity(Gravity.TOP or Gravity.END)
            attributes = attributes.apply {
                x = dp(8)
                y = dp(100)
            }
            originX = attributes.x
            originY = attributes.y
        }
        // Keep the body compact until an answer arrives; then let it use roughly half the display.
        dialog = panel
        panel.show()
        panel.window?.setLayout(min(max(dp(140), activity.resources.displayMetrics.widthPixels / 4), activity.resources.displayMetrics.widthPixels - dp(24)), dp(185))
        panel.window?.setGravity(Gravity.TOP or Gravity.END)
        panel.window?.attributes = panel.window!!.attributes.apply { x = dp(8); y = dp(100) }
    }

    private fun submit() {
        val question = prompt.text?.toString()?.trim().orEmpty()
        if (question.isEmpty()) return
        prompt.isEnabled = false
        answer.text = "Thinking…"
        Thread({
            val reply = runCatching { TurtleAssistant.respond(activity, question).text }
                .getOrElse { "I couldn't answer just now. Please try again." }
            activity.runOnUiThread {
                if (dialog?.isShowing != true) return@runOnUiThread
                answer.text = reply
                prompt.isEnabled = true
                val density = activity.resources.displayMetrics.density
                val screenWidth = activity.resources.displayMetrics.widthPixels
                val width = min(max((140 * density).toInt(), screenWidth / 4), screenWidth - (24 * density).toInt())
                val height = (activity.resources.displayMetrics.heightPixels * .48f).toInt()
                dialog?.window?.setLayout(width, height)
                prompt.requestFocus()
            }
        }, "Turtle-AI-reply").start()
    }

    private fun dragPanel(view: View, event: MotionEvent): Boolean {
        val window = dialog?.window ?: return false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                window.attributes.let { originX = it.x; originY = it.y }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val params = window.attributes
                params.x = (originX - (event.rawX - downX).toInt()).coerceAtLeast(0)
                params.y = (originY + (event.rawY - downY).toInt()).coerceAtLeast(0)
                window.attributes = params
                return true
            }
        }
        return true
    }
}
