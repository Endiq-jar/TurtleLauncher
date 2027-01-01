package app.endiq.turtlelauncher.ui.fragment.settings.wrapper

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.CheckedTextView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.view.ContextThemeWrapper
import app.endiq.turtlelauncher.R
import app.endiq.turtlelauncher.context.LauncherThemeManager
import app.endiq.turtlelauncher.setting.Settings
import app.endiq.turtlelauncher.setting.unit.StringSettingUnit
import app.endiq.turtlelauncher.ui.miuix.MiuixIconsDrawables
import app.endiq.turtlelauncher.ui.miuix.MiuixSpring
import app.endiq.turtlelauncher.ui.miuix.MiuixSquircle
import app.endiq.turtlelauncher.ui.miuix.MiuixSquircleDrawable
import app.endiq.turtlelauncher.ui.miuix.MiuixTheme
import kotlin.math.roundToInt

/**
 * Miuix `OverlayDropdownPreference` / `WindowDropdownPreference` wrapper:
 * - Displays the selected entry label with Miuix `onSurfaceVariantActions` color and
 *   trailing `MiuixIcons.Basic.ArrowUpDown` indicator (`10x16dp`)
 * - Opens a Miuix-styled selection dialog with 28dp G2-continuous squircle surface and
 *   Folme spring entrance animation.
 */
@SuppressLint("UseSwitchCompatOrMaterialCode")
class ListSettingsWrapper(
    private val context: Context,
    private val unit: StringSettingUnit,
    val parentView: View,
    val titleView: TextView,
    val valueView: TextView,
    val items: Array<String>,
    val itemValues: Array<String>
) : AbstractSettingsWrapper(parentView) {

    /**
     * Resource-id convenience constructor: every settings fragment builds its picker from a
     * `<string-array>` pair (`R.array.all_font_family` / `R.array.all_font_family_value`, ...),
     * so this is the form all 17 call sites use. Dropping it makes them pass two Ints where the
     * primary constructor wants `Array<String>`.
     */
    constructor(
        context: Context,
        unit: StringSettingUnit,
        parentView: View,
        titleView: TextView,
        valueView: TextView,
        itemsId: Int,
        itemValuesId: Int
    ) : this(
        context, unit, parentView, titleView, valueView,
        context.resources.getStringArray(itemsId),
        context.resources.getStringArray(itemValuesId)
    )

    private var listener: OnItemChangedListener? = null

    init {
        require(items.size == itemValues.size) {
            "items (${items.size}) and itemValues (${itemValues.size}) must have the same length"
        }

        val colors = MiuixTheme.colors(context)
        valueView.setTextColor(colors.onSurfaceVariantActions)
        valueView.compoundDrawablePadding = MiuixTheme.dpToPx(context, 6f).roundToInt()
        valueView.setCompoundDrawablesRelativeWithIntrinsicBounds(
            null,
            null,
            MiuixIconsDrawables.arrowUpDown(context, colors.onSurfaceVariantActions),
            null
        )

        updateDisplayedValue()

        parentView.setOnClickListener {
            showMiuixPickerDialog()
        }
    }

    private fun currentIndex(): Int {
        val current = unit.getValue()
        val index = itemValues.indexOfFirst { it == current }
        return if (index >= 0) index else 0
    }

    private fun updateDisplayedValue() {
        val idx = currentIndex()
        if (items.isNotEmpty()) {
            valueView.text = items[idx]
        }
    }

    private fun showMiuixPickerDialog() {
        val currentIdx = currentIndex()
        val colors = MiuixTheme.colors(context)
        val dialogContext = ContextThemeWrapper(context, R.style.CustomAlertDialogTheme)
        // AlertController's stock row inherits OEM list colors (often white text on a
        // white dialog surface). Own the CheckedTextView colors at row inflation time so
        // recycled/off-screen rows stay legible too, not just the first visible children.
        val choicesAdapter = object : ArrayAdapter<String>(
            dialogContext,
            android.R.layout.select_dialog_singlechoice,
            items.toList()
        ) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val row = super.getView(position, convertView, parent)
                (row as? CheckedTextView)?.apply {
                    setTextColor(colors.onSurface)
                    checkMarkTintList = android.content.res.ColorStateList.valueOf(colors.primary)
                }
                return row
            }
        }
        val dialog = AlertDialog.Builder(dialogContext, R.style.CustomAlertDialogTheme)
            .setTitle(titleView.text)
            .setSingleChoiceItems(choicesAdapter, currentIdx) { dlg, which ->
                if (which in itemValues.indices) {
                    val chosen = itemValues[which]
                    Settings.Manager.put(unit.key, chosen).save()
                    updateDisplayedValue()
                    listener?.onChange(chosen)
                    checkShowRebootDialog(context)
                }
                dlg.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            val radiusPx = MiuixTheme.dpToPx(context, 28f)
            val strokePx = MiuixTheme.dpToPx(context, 0.75f)
            dialog.window?.let { win ->
                win.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                win.setDimAmount(if (MiuixTheme.isDarkMode(context)) 0.60f else 0.30f)
                val content = win.decorView.findViewById<View>(android.R.id.content)
                if (content != null) {
                    LauncherThemeManager.applyPaletteToDialog(content)
                    content.background = MiuixSquircleDrawable(
                        fillColor = colors.background,
                        cornerRadiusPx = radiusPx,
                        strokeColor = colors.outline,
                        strokeWidthPx = strokePx,
                        indicationBaseColor = colors.onSurface,
                        enableIndication = false
                    )
                    MiuixSquircle.applyOutline(content, radiusPx, clipToOutline = true)
                    content.alpha = 0f
                    content.scaleX = 0.88f
                    content.scaleY = 0.88f
                    content.animate()
                        .alpha(1f)
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(260L)
                        .setInterpolator(MiuixSpring.folmeInterpolator(0.9f, 0.3f, 260L))
                        .start()
                }
                dialog.listView?.apply {
                    setBackgroundColor(colors.background)
                    divider = ColorDrawable(colors.outline)
                    dividerHeight = MiuixTheme.dpToPx(context, 0.5f).roundToInt().coerceAtLeast(1)
                    // Re-apply to visible rows as a safeguard for AppCompat implementations
                    // which wrap the supplied adapter or reset the row tint on show.
                    post {
                        for (index in 0 until childCount) {
                            (getChildAt(index) as? CheckedTextView)?.apply {
                                setTextColor(colors.onSurface)
                                checkMarkTintList = android.content.res.ColorStateList.valueOf(colors.primary)
                            }
                        }
                    }
                }
                dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_NEGATIVE)
                    ?.setTextColor(colors.primary)
            }
        }
        dialog.show()
    }

    fun setOnItemChangedListener(listener: OnItemChangedListener): ListSettingsWrapper {
        this.listener = listener
        return this
    }

    fun interface OnItemChangedListener {
        fun onChange(value: String)
    }
}
