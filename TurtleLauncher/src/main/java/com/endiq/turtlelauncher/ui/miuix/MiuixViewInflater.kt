package com.endiq.turtlelauncher.ui.miuix

import android.content.Context
import android.util.AttributeSet
import android.view.View
import androidx.appcompat.app.AppCompatViewInflater
import androidx.appcompat.widget.AppCompatButton
import androidx.appcompat.widget.AppCompatCheckBox
import androidx.appcompat.widget.AppCompatEditText
import androidx.appcompat.widget.AppCompatImageButton
import androidx.appcompat.widget.AppCompatImageView
import androidx.appcompat.widget.AppCompatRadioButton
import androidx.appcompat.widget.AppCompatSeekBar
import com.endiq.turtlelauncher.context.BrandFont
import com.endiq.turtlelauncher.ui.view.AnimButton
import com.endiq.turtlelauncher.ui.view.AnimCheckBox
import com.endiq.turtlelauncher.ui.view.AnimEditText
import com.endiq.turtlelauncher.ui.view.AnimatedIconButton
import com.endiq.turtlelauncher.ui.view.AnimatedIconView
import android.widget.TextView

/**
 * Custom [AppCompatViewInflater] registered via `viewInflaterClass` in `AppTheme`
 * so all standard Android widgets (`<Button>`, `<CheckBox>`, `<RadioButton>`,
 * `<EditText>`, `<SeekBar>`, `<Switch>`, `<ProgressBar>`) automatically inflate
 * as Miuix components throughout the application.
 *
 * Because this inflater is the app-wide `viewInflaterClass`, every view inflated from
 * XML anywhere in the app — activities, fragments, dialogs, popups — passes through
 * [createView]. We use that single choke point to stamp the brand font (04b_30, loaded
 * from assets) onto every TextView, so the font applies to all UI surfaces with no
 * per-screen wiring and no AppCompat `setFactory2` conflict.
 */
class MiuixViewInflater : AppCompatViewInflater() {

    override fun createButton(context: Context, attrs: AttributeSet?): AppCompatButton {
        return AnimButton(context, attrs)
    }

    override fun createCheckBox(context: Context, attrs: AttributeSet?): AppCompatCheckBox {
        return AnimCheckBox(context, attrs)
    }

    override fun createRadioButton(context: Context, attrs: AttributeSet?): AppCompatRadioButton {
        return MiuixRadioButton(context, attrs)
    }

    override fun createEditText(context: Context, attrs: AttributeSet?): AppCompatEditText {
        return AnimEditText(context, attrs)
    }

    /**
     * Blanket coverage for any `<ImageView>` that is still written as the platform tag:
     * it inflates as [AnimatedIconView], so it earns the same hover/press/click motion as
     * the 199 explicit views already converted in `res/layout`. `<ImageButton>` becomes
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
            else -> stampBrandFont(context, super.createView(context, name, attrs))
        }
    }

    /**
     * Stamp the brand font onto [view] if it is a [TextView]. Called on every view this
     * inflater produces, so the 04b_30 brand font applies app-wide to all inflated text
     * (buttons, checkboxes, edit fields, labels, …) without touching each layout. Widgets
     * that set an explicit system typeface via the accessibility font-family overlay are
     * left untouched by [BrandFont.stampTextView].
     */
    private fun stampBrandFont(context: Context, view: View?): View? {
        if (view is TextView) {
            BrandFont.stampTextView(context, view)
        }
        return view
    }
}
