package com.endiq.turtlelauncher.ui.miuix

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatViewInflater
import androidx.appcompat.widget.AppCompatAutoCompleteTextView
import androidx.appcompat.widget.AppCompatButton
import androidx.appcompat.widget.AppCompatCheckBox
import androidx.appcompat.widget.AppCompatCheckedTextView
import androidx.appcompat.widget.AppCompatEditText
import androidx.appcompat.widget.AppCompatImageButton
import androidx.appcompat.widget.AppCompatImageView
import androidx.appcompat.widget.AppCompatMultiAutoCompleteTextView
import androidx.appcompat.widget.AppCompatRadioButton
import androidx.appcompat.widget.AppCompatSeekBar
import androidx.appcompat.widget.AppCompatTextView
import com.endiq.turtlelauncher.context.BrandFont
import com.endiq.turtlelauncher.ui.view.AnimButton
import com.endiq.turtlelauncher.ui.view.AnimCheckBox
import com.endiq.turtlelauncher.ui.view.AnimEditText
import com.endiq.turtlelauncher.ui.view.AnimatedIconButton
import com.endiq.turtlelauncher.ui.view.AnimatedIconView

/**
 * Custom [AppCompatViewInflater] registered via `viewInflaterClass` in `AppTheme`
 * so all standard Android widgets (`<Button>`, `<CheckBox>`, `<RadioButton>`,
 * `<EditText>`, `<SeekBar>`, `<Switch>`, `<ProgressBar>`) automatically inflate
 * as Miuix components throughout the application.
 *
 * Because this inflater is the app-wide `viewInflaterClass`, every view inflated from
 * XML anywhere in the launcher — activities, fragments, dialogs, popups — passes through
 * one of the `create*` methods below. Each text-bearing method stamps the mandatory
 * 04b_30 brand font before returning its view, including plain `<TextView>` (the most
 * common tag in the layouts). [BrandFont.stampTextView] always wins over any
 * `android:fontFamily` / `android:typeface` supplied by a layout or theme.
 */
class MiuixViewInflater : AppCompatViewInflater() {

    override fun createTextView(context: Context, attrs: AttributeSet?): AppCompatTextView {
        return stampBrandFont(context, super.createTextView(context, attrs))
    }

    override fun createButton(context: Context, attrs: AttributeSet?): AppCompatButton {
        return stampBrandFont(context, AnimButton(context, attrs))
    }

    override fun createCheckBox(context: Context, attrs: AttributeSet?): AppCompatCheckBox {
        return stampBrandFont(context, AnimCheckBox(context, attrs))
    }

    override fun createRadioButton(context: Context, attrs: AttributeSet?): AppCompatRadioButton {
        return stampBrandFont(context, MiuixRadioButton(context, attrs))
    }

    override fun createEditText(context: Context, attrs: AttributeSet?): AppCompatEditText {
        return stampBrandFont(context, AnimEditText(context, attrs))
    }

    override fun createCheckedTextView(
        context: Context,
        attrs: AttributeSet?
    ): AppCompatCheckedTextView {
        return stampBrandFont(context, super.createCheckedTextView(context, attrs))
    }

    override fun createAutoCompleteTextView(
        context: Context,
        attrs: AttributeSet?
    ): AppCompatAutoCompleteTextView {
        return stampBrandFont(context, super.createAutoCompleteTextView(context, attrs))
    }

    override fun createMultiAutoCompleteTextView(
        context: Context,
        attrs: AttributeSet?
    ): AppCompatMultiAutoCompleteTextView {
        return stampBrandFont(context, super.createMultiAutoCompleteTextView(context, attrs))
    }

    /**
     * Blanket coverage for any `<ImageView>` that is still written as the platform tag:
     * it inflates as [AnimatedIconView], so it earns the same hover/press/click motion as
     * the explicit views already converted in `res/layout`. `<ImageButton>` becomes
     * [AnimatedIconButton] for the same reason. Both subclasses keep the exact
     * `ImageView`/`ImageButton` attribute + `ViewBinding` contract.
     */
    override fun createImageView(context: Context, attrs: AttributeSet?): AppCompatImageView {
        return AnimatedIconView(context, attrs)
    }

    override fun createImageButton(context: Context, attrs: AttributeSet?): AppCompatImageButton {
        return AnimatedIconButton(context, attrs)
    }

    override fun createSeekBar(context: Context, attrs: AttributeSet?): AppCompatSeekBar {
        return MiuixSlider(context, attrs)
    }

    override fun createView(context: Context, name: String?, attrs: AttributeSet?): View? {
        return when (name) {
            "Switch" -> stampBrandFont(context, MiuixSwitch(context, attrs))
            "ProgressBar" -> MiuixProgressBar(context, attrs)
            else -> super.createView(context, name, attrs)?.let { stampBrandFont(context, it) }
        }
    }

    /**
     * Stamp the mandatory brand font onto [view] if it is a [TextView]. Called on every
     * view this inflater produces, so the 04b_30 brand font applies app-wide to all
     * inflated launcher text (buttons, checkboxes, edit fields, labels, …) without
     * touching each layout and without any system-font exception.
     */
    private fun <T : View> stampBrandFont(context: Context, view: T): T {
        if (view is TextView) {
            BrandFont.stampTextView(context, view)
        }
        return view
    }
}
