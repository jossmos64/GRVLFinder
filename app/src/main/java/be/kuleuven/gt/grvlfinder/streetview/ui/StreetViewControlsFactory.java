package be.kuleuven.gt.grvlfinder.streetview.ui;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * Factory for creating street view UI controls
 */
public class StreetViewControlsFactory {

    /**
     * Create top bar with position text
     */
    public static LinearLayout createTopBar(Context context, TextView positionText) {
        LinearLayout topBar = new LinearLayout(context);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setBackgroundColor(Color.parseColor("#DD000000"));
        topBar.setPadding(
                StreetViewDialogBuilder.dpToPx(context, 16),
                StreetViewDialogBuilder.dpToPx(context, 10),
                StreetViewDialogBuilder.dpToPx(context, 16),
                StreetViewDialogBuilder.dpToPx(context, 10)
        );
        topBar.setGravity(Gravity.CENTER_VERTICAL);

        positionText.setTextColor(Color.WHITE);
        positionText.setTextSize(14f);
        positionText.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        positionText.setText("Loading...");

        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        );
        positionText.setLayoutParams(textParams);
        topBar.addView(positionText);

        return topBar;
    }

    /**
     * Create control bar with play button and slider
     */
    public static LinearLayout createControlBar(Context context, ImageButton playButton,
                                                SeekBar seekBar) {
        LinearLayout controlBar = new LinearLayout(context);
        controlBar.setOrientation(LinearLayout.HORIZONTAL);
        controlBar.setBackgroundColor(Color.parseColor("#DD000000"));
        controlBar.setPadding(
                StreetViewDialogBuilder.dpToPx(context, 16),
                StreetViewDialogBuilder.dpToPx(context, 12),
                StreetViewDialogBuilder.dpToPx(context, 16),
                StreetViewDialogBuilder.dpToPx(context, 12)
        );
        controlBar.setGravity(Gravity.CENTER_VERTICAL);

        // Configure play button
        playButton.setImageResource(android.R.drawable.ic_media_play);
        playButton.setBackgroundColor(Color.TRANSPARENT);
        playButton.setColorFilter(Color.WHITE);

        LinearLayout.LayoutParams playParams = new LinearLayout.LayoutParams(
                StreetViewDialogBuilder.dpToPx(context, 56),
                StreetViewDialogBuilder.dpToPx(context, 56)
        );
        controlBar.addView(playButton, playParams);

        // Configure seek bar
        seekBar.setMax(100);
        seekBar.setProgress(0);

        LinearLayout.LayoutParams sliderParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        );
        sliderParams.setMargins(
                StreetViewDialogBuilder.dpToPx(context, 16), 0,
                StreetViewDialogBuilder.dpToPx(context, 16), 0
        );
        controlBar.addView(seekBar, sliderParams);

        return controlBar;
    }

    /**
     * Create bottom bar with close button
     */
    public static LinearLayout createBottomBar(Context context, Button closeButton) {
        LinearLayout bottomBar = new LinearLayout(context);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setBackgroundColor(Color.parseColor("#DD000000"));
        bottomBar.setPadding(
                StreetViewDialogBuilder.dpToPx(context, 16),
                StreetViewDialogBuilder.dpToPx(context, 10),
                StreetViewDialogBuilder.dpToPx(context, 16),
                StreetViewDialogBuilder.dpToPx(context, 10)
        );
        bottomBar.setGravity(Gravity.CENTER);

        LinearLayout.LayoutParams closeParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        );
        closeParams.setMargins(
                StreetViewDialogBuilder.dpToPx(context, 4), 0,
                StreetViewDialogBuilder.dpToPx(context, 4), 0
        );
        bottomBar.addView(closeButton, closeParams);

        return bottomBar;
    }

    /**
     * Create a styled button
     */
    public static Button createStyledButton(Context context, String text) {
        Button button = new Button(context);
        button.setText(text);
        button.setTextSize(13f);
        button.setTextColor(Color.WHITE);
        button.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        button.setAllCaps(false);

        android.graphics.drawable.GradientDrawable bg =
                new android.graphics.drawable.GradientDrawable();
        bg.setCornerRadius(StreetViewDialogBuilder.dpToPx(context, 8));
        bg.setColor(Color.parseColor("#40FFFFFF"));
        button.setBackground(bg);

        button.setPadding(
                StreetViewDialogBuilder.dpToPx(context, 12),
                StreetViewDialogBuilder.dpToPx(context, 6),
                StreetViewDialogBuilder.dpToPx(context, 12),
                StreetViewDialogBuilder.dpToPx(context, 6)
        );

        return button;
    }
}