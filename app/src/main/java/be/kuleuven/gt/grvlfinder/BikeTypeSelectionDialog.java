package be.kuleuven.gt.grvlfinder;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.google.android.material.bottomsheet.BottomSheetDialog;

public class BikeTypeSelectionDialog {

    private static final int BG_COLOR = Color.parseColor("#f2ead7");
    private static final int TEXT_COLOR = Color.parseColor("#475e41");
    private static final int ACCENT_COLOR = Color.parseColor("#d0b58a");
    private static final int CARD_BG = Color.WHITE;
    private static final int SELECTED_BG = Color.parseColor("#E8DCC8");

    public interface BikeTypeSelectionCallback {
        void onBikeTypeSelected(BikeType bikeType);
        void onCustomCriteriaRequested();
        void onElevationSettingChanged(boolean enabled);
    }

    public static void show(Context context, BikeType currentType, boolean elevationEnabled,
                            BikeTypeSelectionCallback callback) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        ScrollView scroll = new ScrollView(context);
        scroll.setBackgroundColor(BG_COLOR);

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(BG_COLOR);

        int padding = dpToPx(context, 24);
        container.setPadding(padding, padding, padding, padding);

        // Header with icon and title
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(Gravity.CENTER);
        header.setPadding(0, 0, 0, dpToPx(context, 16));

        TextView icon = new TextView(context);
        icon.setText("🚴");
        icon.setTextSize(48f);
        icon.setGravity(Gravity.CENTER);
        header.addView(icon);

        TextView title = new TextView(context);
        title.setText("Select Your Bicycle Type");
        title.setTextSize(24f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(TEXT_COLOR);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dpToPx(context, 8), 0, 0);
        header.addView(title);

        TextView subtitle = new TextView(context);
        subtitle.setText("Choose the profile that matches your riding style");
        subtitle.setTextSize(14f);
        subtitle.setTextColor(Color.parseColor("#666666"));
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, dpToPx(context, 4), 0, 0);
        header.addView(subtitle);

        container.addView(header);

        // Add bike type options
        for (BikeType bikeType : BikeType.values()) {
            addModernBikeTypeOption(context, container, bikeType, currentType, callback, dialog);
        }

        // Create elevation checkbox container
        LinearLayout elevationContainer = createModernElevationCheckbox(context, elevationEnabled, callback);

        LinearLayout.LayoutParams checkboxParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        checkboxParams.topMargin = dpToPx(context, 20);
        container.addView(elevationContainer, checkboxParams);

        // Update checkbox visibility based on current bike type
        updateElevationCheckboxVisibility(elevationContainer, currentType);

        scroll.addView(container);
        dialog.setContentView(scroll);
        dialog.show();
    }

    private static LinearLayout createModernElevationCheckbox(Context context, boolean elevationEnabled,
                                                              BikeTypeSelectionCallback callback) {
        LinearLayout card = createCard(context);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        CheckBox elevationCheckbox = new CheckBox(context);
        elevationCheckbox.setText("Use elevation data for accurate slopes");
        elevationCheckbox.setTextSize(15f);
        elevationCheckbox.setTextColor(TEXT_COLOR);
        elevationCheckbox.setTypeface(Typeface.DEFAULT_BOLD);
        elevationCheckbox.setChecked(elevationEnabled);

        TextView explanation = new TextView(context);
        explanation.setText("Increases accuracy but makes searching slower");
        explanation.setTextSize(13f);
        explanation.setTextColor(Color.parseColor("#666666"));
        explanation.setPadding(dpToPx(context, 32), dpToPx(context, 4), 0, 0);

        content.addView(elevationCheckbox);
        content.addView(explanation);

        elevationCheckbox.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (callback != null) {
                callback.onElevationSettingChanged(isChecked);
            }
        });

        card.addView(content);
        return card;
    }

    private static void addModernBikeTypeOption(Context context, LinearLayout container,
                                                BikeType bikeType, BikeType currentType,
                                                BikeTypeSelectionCallback callback,
                                                BottomSheetDialog dialog) {
        LinearLayout card = createCard(context);
        boolean isSelected = (bikeType == currentType);

        if (isSelected) {
            card.setBackgroundColor(SELECTED_BG);
            GradientDrawable border = new GradientDrawable();
            border.setColor(SELECTED_BG);
            border.setStroke(dpToPx(context, 3), ACCENT_COLOR);
            border.setCornerRadius(dpToPx(context, 16));
            card.setBackground(border);
        }

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dpToPx(context, 20), dpToPx(context, 16),
                dpToPx(context, 20), dpToPx(context, 16));

        // Title with emoji
        TextView nameView = new TextView(context);
        nameView.setText(bikeType.getFullDisplayName());
        nameView.setTextSize(18f);
        nameView.setTypeface(Typeface.DEFAULT_BOLD);
        nameView.setTextColor(isSelected ? ACCENT_COLOR : TEXT_COLOR);

        // Description
        TextView descView = new TextView(context);
        descView.setText(bikeType.getDescription());
        descView.setTextSize(14f);
        descView.setTextColor(Color.parseColor("#666666"));
        descView.setPadding(0, dpToPx(context, 6), 0, 0);

        // Elevation info badge
        TextView elevationInfo = new TextView(context);
        elevationInfo.setTextSize(12f);
        elevationInfo.setPadding(dpToPx(context, 8), dpToPx(context, 4),
                dpToPx(context, 8), dpToPx(context, 4));

        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setCornerRadius(dpToPx(context, 12));

        switch (bikeType) {
            case RACE_ROAD:
            case GRAVEL_BIKE:
                elevationInfo.setText("📊 Elevation optional");
                badgeBg.setColor(Color.parseColor("#E3F2FD"));
                elevationInfo.setTextColor(Color.parseColor("#1976D2"));
                break;
            case RACE_BIKEPACKING:
            case GRAVEL_BIKEPACKING:
                elevationInfo.setText("📊 Elevation always enabled");
                badgeBg.setColor(Color.parseColor("#FFF3E0"));
                elevationInfo.setTextColor(Color.parseColor("#F57C00"));
                break;
            case CUSTOM:
                elevationInfo.setText("⚙️ Configurable");
                badgeBg.setColor(Color.parseColor("#F3E5F5"));
                elevationInfo.setTextColor(Color.parseColor("#7B1FA2"));
                break;
        }
        elevationInfo.setBackground(badgeBg);

        LinearLayout.LayoutParams elevationParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        elevationParams.topMargin = dpToPx(context, 8);

        content.addView(nameView);
        content.addView(descView);
        content.addView(elevationInfo, elevationParams);

        // Add custom criteria button for CUSTOM mode
        if (bikeType == BikeType.CUSTOM) {
            Button customButton = createButton(context, "⚙️ Configure Criteria", false);
            customButton.setOnClickListener(v -> {
                if (callback != null) {
                    callback.onCustomCriteriaRequested();
                }
            });

            LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            buttonParams.topMargin = dpToPx(context, 12);
            content.addView(customButton, buttonParams);
        }

        card.addView(content);

        // Click listener for the whole card
        card.setOnClickListener(v -> {
            if (callback != null) {
                callback.onBikeTypeSelected(bikeType);
            }
            dialog.dismiss();
        });

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        cardParams.topMargin = dpToPx(context, 12);
        container.addView(card, cardParams);
    }

    private static void updateElevationCheckboxVisibility(LinearLayout elevationContainer, BikeType bikeType) {
        if (elevationContainer == null) return;

        switch (bikeType) {
            case RACE_ROAD:
            case GRAVEL_BIKE:
            case CUSTOM:
                elevationContainer.setVisibility(View.VISIBLE);
                break;
            case RACE_BIKEPACKING:
            case GRAVEL_BIKEPACKING:
                elevationContainer.setVisibility(View.GONE);
                break;
            default:
                elevationContainer.setVisibility(View.VISIBLE);
                break;
        }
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
        button.setTextSize(14f);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setAllCaps(false);

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dpToPx(context, 12));

        if (isPrimary) {
            bg.setColor(ACCENT_COLOR);
            button.setTextColor(Color.WHITE);
        } else {
            bg.setColor(Color.WHITE);
            bg.setStroke(dpToPx(context, 2), ACCENT_COLOR);
            button.setTextColor(ACCENT_COLOR);
        }

        button.setBackground(bg);
        button.setPadding(dpToPx(context, 16), dpToPx(context, 12),
                dpToPx(context, 16), dpToPx(context, 12));

        return button;
    }

    private static int dpToPx(Context context, int dp) {
        float density = context.getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}