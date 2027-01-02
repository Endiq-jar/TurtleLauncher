package app.endiq.turtlelauncher.context

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.TextView
import android.widget.Toast

/** Toast helper whose visible message uses the selected launcher font. */
object TurtleToast {
    @JvmStatic
    fun make(context: Context, text: CharSequence, duration: Int): Toast =
        create(context, text, duration)

    @JvmStatic
    fun make(context: Context, textResId: Int, duration: Int): Toast =
        create(context, context.getText(textResId), duration)

    private fun create(context: Context, text: CharSequence, duration: Int): Toast {
        val density = context.resources.displayMetrics.density
        val label = TextView(context).apply {
            this.text = text
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = BrandFont.selectedTypeface(context, android.graphics.Typeface.NORMAL)
            gravity = Gravity.CENTER
            val pad = (16 * density).toInt()
            setPadding(pad, pad / 2, pad, pad / 2)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 18 * density
                setColor(0xEE252525.toInt())
            }
        }
        return Toast(context).apply {
            this.duration = duration
            view = label
            setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL, 0, (64 * density).toInt())
        }
    }
}
