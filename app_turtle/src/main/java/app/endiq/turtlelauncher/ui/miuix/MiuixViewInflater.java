package app.endiq.turtlelauncher.ui.miuix;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatViewInflater;
import androidx.appcompat.widget.AppCompatAutoCompleteTextView;
import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.AppCompatCheckBox;
import androidx.appcompat.widget.AppCompatCheckedTextView;
import androidx.appcompat.widget.AppCompatEditText;
import androidx.appcompat.widget.AppCompatImageButton;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatMultiAutoCompleteTextView;
import androidx.appcompat.widget.AppCompatRadioButton;
import androidx.appcompat.widget.AppCompatSeekBar;
import androidx.appcompat.widget.AppCompatTextView;

import app.endiq.turtlelauncher.context.BrandFont;
import app.endiq.turtlelauncher.ui.view.AnimButton;
import app.endiq.turtlelauncher.ui.view.AnimCheckBox;
import app.endiq.turtlelauncher.ui.view.AnimEditText;
import app.endiq.turtlelauncher.ui.view.AnimatedIconButton;
import app.endiq.turtlelauncher.ui.view.AnimatedIconView;

/**
 * Custom {@link AppCompatViewInflater} registered via {@code viewInflaterClass}
 * in the app theme so all standard Android widgets ({@code <Button>},
 * {@code <CheckBox>}, {@code <RadioButton>}, {@code <EditText>},
 * {@code <SeekBar>}, {@code <Switch>}, {@code <ProgressBar>}) automatically
 * inflate as Miuix components throughout the application.
 *
 * Every text-bearing method stamps the 04b_30 brand font (or the user's
 * selected system family) before returning its view, including plain
 * {@code <TextView>}. {@code <ImageView>} inflates as {@link AnimatedIconView}
 * and {@code <ImageButton>} as {@link AnimatedIconButton}, so every icon earns
 * the kinetic hover/press/click motion with the exact same attribute contract.
 *
 * SeekBar/Switch/ProgressBar keep the AppCompat implementations and take their
 * source appearance from the Widget.Turtle theme styles + copied drawables.
 */
public class MiuixViewInflater extends AppCompatViewInflater {

    @Override
    public AppCompatTextView createTextView(Context context, AttributeSet attrs) {
        return stampBrandFont(context, super.createTextView(context, attrs));
    }

    @Override
    public AppCompatButton createButton(Context context, AttributeSet attrs) {
        return stampBrandFont(context, new AnimButton(context, attrs));
    }

    @Override
    public AppCompatCheckBox createCheckBox(Context context, AttributeSet attrs) {
        return stampBrandFont(context, new AnimCheckBox(context, attrs));
    }

    @Override
    public AppCompatRadioButton createRadioButton(Context context, AttributeSet attrs) {
        return stampBrandFont(context, new MiuixRadioButton(context, attrs));
    }

    @Override
    public AppCompatEditText createEditText(Context context, AttributeSet attrs) {
        return stampBrandFont(context, new AnimEditText(context, attrs));
    }

    @Override
    public AppCompatCheckedTextView createCheckedTextView(Context context, AttributeSet attrs) {
        return stampBrandFont(context, super.createCheckedTextView(context, attrs));
    }

    @Override
    public AppCompatAutoCompleteTextView createAutoCompleteTextView(Context context, AttributeSet attrs) {
        return stampBrandFont(context, super.createAutoCompleteTextView(context, attrs));
    }

    @Override
    public AppCompatMultiAutoCompleteTextView createMultiAutoCompleteTextView(Context context, AttributeSet attrs) {
        return stampBrandFont(context, super.createMultiAutoCompleteTextView(context, attrs));
    }

    @Override
    public AppCompatImageView createImageView(Context context, AttributeSet attrs) {
        return new AnimatedIconView(context, attrs);
    }

    @Override
    public AppCompatImageButton createImageButton(Context context, AttributeSet attrs) {
        return new AnimatedIconButton(context, attrs);
    }

    @Override
    public AppCompatSeekBar createSeekBar(Context context, AttributeSet attrs) {
        return super.createSeekBar(context, attrs);
    }

    @Override
    public View createView(Context context, String name, AttributeSet attrs) {
        View created = super.createView(context, name, attrs);
        if (created != null) {
            return stampBrandFont(context, created);
        }
        return null;
    }

    /**
     * Stamp the brand font onto {@code view} if it is a {@link TextView}. Called on
     * every view this inflater produces, so the brand font applies app-wide to all
     * inflated launcher text without touching each layout.
     */
    private <T extends View> T stampBrandFont(Context context, T view) {
        if (view instanceof TextView) {
            BrandFont.stampTextView(context, (TextView) view);
        }
        return view;
    }
}
