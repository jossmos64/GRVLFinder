package be.kuleuven.gt.grvlfinder;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import java.util.Map;

public class CustomCriteriaDialog {

    private static final int BG_COLOR = Color.parseColor("#f2ead7");
    private static final int TEXT_COLOR = Color.parseColor("#475e41");
    private static final int ACCENT_COLOR = Color.parseColor("#d0b58a");
    private static final int CARD_BG = Color.WHITE;

    public interface CustomCriteriaCallback {
        void onCriteriaSaved(Map<String, Integer> weights);
    }

    public static void show(Context context, Map<String, Integer> currentWeights,
                            CustomCriteriaCallback callback) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        ScrollView scroll = new ScrollView(context);
        scroll.setBackgroundColor(BG_COLOR);

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(BG_COLOR);

        int padding = dpToPx(context, 24);
        container.setPadding(padding, padding, padding, padding);

        // Header
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(Gravity.CENTER);
        header.setPadding(0, 0, 0, dpToPx(context, 16));

        TextView icon = new TextView(context);
        icon.setText("⚙️");
        icon.setTextSize(48f);
        icon.setGravity(Gravity.CENTER);
        header.addView(icon);

        TextView title = new TextView(context);
        title.setText("Custom Criteria");
        title.setTextSize(26f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(TEXT_COLOR);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dpToPx(context, 8), 0, 0);
        header.addView(title);

        TextView instructions = new TextView(context);
        instructions.setText("Configure your scoring criteria\nHigher values give more weight to that factor");
        instructions.setTextSize(14f);
        instructions.setTextColor(Color.parseColor("#666666"));
        instructions.setGravity(Gravity.CENTER);
        instructions.setPadding(0, dpToPx(context, 4), 0, 0);
        header.addView(instructions);

        container.addView(header);

        // Create a copy of weights to modify
        Map<String, Integer> tempWeights = new java.util.HashMap<>(currentWeights);

        // Add sliders in cards
        addSliderCard(container, "surface", "Surface Type", tempWeights,
                "Gravel roads score higher, asphalt roads score lower", "🛣️");
        addSliderCard(container, "smoothness", "Surface Smoothness", tempWeights,
                "Rewards smoother surfaces, penalizes rough surfaces", "✨");
        addSliderCard(container, "tracktype", "Track Grade", tempWeights,
                "Grade 2-3 tracks score higher, Grade 1 (best) scores lower", "🏞️");
        addSliderCard(container, "bicycle", "Bicycle Access", tempWeights,
                "Rewards explicit bicycle access, penalizes restrictions", "🚴");
        addSliderCard(container, "width", "Path Width", tempWeights,
                "Wider paths score higher, very narrow paths score lower", "↔️");
        addSliderCard(container, "length", "Segment Length", tempWeights,
                "Longer segments score higher, very short segments score lower", "📏");
        addSliderCard(container, "slope", "Slope Penalty", tempWeights,
                "Penalizes steep slopes (12%+). Set to 0 to ignore slopes", "📐");

        // Buttons
        LinearLayout buttonLayout = new LinearLayout(context);
        buttonLayout.setOrientation(LinearLayout.HORIZONTAL);
        buttonLayout.setWeightSum(2);
        buttonLayout.setPadding(0, dpToPx(context, 16), 0, 0);

        Button cancelButton = createButton(context, "Cancel", false);
        cancelButton.setOnClickListener(v -> dialog.dismiss());

        Button saveButton = createButton(context, "💾 Save & Apply", true);
        saveButton.setOnClickListener(v -> {
            if (callback != null) {
                callback.onCriteriaSaved(tempWeights);
            }
            dialog.dismiss();
        });

        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        buttonParams.setMargins(dpToPx(context, 4), 0, dpToPx(context, 4), 0);

        buttonLayout.addView(cancelButton, buttonParams);
        buttonLayout.addView(saveButton, buttonParams);

        container.addView(buttonLayout);
        scroll.addView(container);
        dialog.setContentView(scroll);
        dialog.show();
    }

    private static void addSliderCard(LinearLayout parent, String key, String displayName,
                                      Map<String, Integer> weights, String description, String emoji) {
        Context context = parent.getContext();
        int currentVal = weights.getOrDefault(key, 0);

        LinearLayout card = createCard(context);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        // Header row
        LinearLayout headerRow = new LinearLayout(context);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView emojiView = new TextView(context);
        emojiView.setText(emoji + " ");
        emojiView.setTextSize(20f);

        TextView label = new TextView(context);
        label.setText(displayName);
        label.setTextSize(16f);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setTextColor(TEXT_COLOR);
        label.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView valueView = new TextView(context);
        valueView.setText(String.valueOf(currentVal));
        valueView.setTextSize(18f);
        valueView.setTypeface(Typeface.DEFAULT_BOLD);
        valueView.setTextColor(ACCENT_COLOR);

        headerRow.addView(emojiView);
        headerRow.addView(label);
        headerRow.addView(valueView);
        content.addView(headerRow);

        // Description
        TextView descText = new TextView(context);
        descText.setText(description);
        descText.setTextSize(12f);
        descText.setTextColor(Color.parseColor("#666666"));
        descText.setPadding(0, dpToPx(context, 4), 0, dpToPx(context, 8));
        content.addView(descText);

        // Seek bar
        SeekBar seekBar = new SeekBar(context);
        seekBar.setMax(15);
        seekBar.setProgress(Math.max(0, Math.min(15, currentVal)));

        // Style the seekbar
        seekBar.getProgressDrawable().setColorFilter(ACCENT_COLOR, android.graphics.PorterDuff.Mode.SRC_IN);
        seekBar.getThumb().setColorFilter(ACCENT_COLOR, android.graphics.PorterDuff.Mode.SRC_IN);

        content.addView(seekBar);

        // Value labels
        LinearLayout labelsRow = new LinearLayout(context);
        labelsRow.setOrientation(LinearLayout.HORIZONTAL);
        labelsRow.setPadding(0, dpToPx(context, 4), 0, 0);

        TextView minLabel = new TextView(context);
        minLabel.setText("0");
        minLabel.setTextSize(11f);
        minLabel.setTextColor(Color.parseColor("#999999"));
        minLabel.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView maxLabel = new TextView(context);
        maxLabel.setText("15");
        maxLabel.setTextSize(11f);
        maxLabel.setTextColor(Color.parseColor("#999999"));
        maxLabel.setGravity(Gravity.END);

        labelsRow.addView(minLabel);
        labelsRow.addView(maxLabel);
        content.addView(labelsRow);

        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser) {
                    weights.put(key, progress);
                    valueView.setText(String.valueOf(progress));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        card.addView(content);

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        cardParams.topMargin = dpToPx(context, 12);
        parent.addView(card, cardParams);
    }

    private static LinearLayout createCard(Context context) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);

        GradientDrawable background = new GradientDrawable();
        background.setColor(CARD_BG);
        background.setCornerRadius(dpToPx(context, 16));
        background.setStroke(dpToPx(context, 1), Color.parseColor("#E0E0E0"));
        card.setBackground(background);

        return card;
    }

    private static Button createButton(Context context, String text, boolean isPrimary) {
        Button button = new Button(context);
        button.setText(text);
        button.setTextSize(15f);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setAllCaps(false);

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dpToPx(context, 12));

        if (isPrimary) {
            bg.setColor(ACCENT_COLOR);
            button.setTextColor(Color.WHITE);
        } else {
            bg.setColor(CARD_BG);
            bg.setStroke(dpToPx(context, 2), ACCENT_COLOR);
            button.setTextColor(ACCENT_COLOR);
        }

        button.setBackground(bg);
        button.setPadding(dpToPx(context, 20), dpToPx(context, 14),
                dpToPx(context, 20), dpToPx(context, 14));

        return button;
    }

    private static int dpToPx(Context context, int dp) {
        float density = context.getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}