package be.kuleuven.gt.grvlfinder.main;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.osmdroid.views.overlay.Polyline;

import java.util.Map;

import be.kuleuven.gt.grvlfinder.bike_type.BikeType;
import be.kuleuven.gt.grvlfinder.bike_type.BikeTypeManager;
import be.kuleuven.gt.grvlfinder.bike_type.BikeTypeSelectionDialog;
import be.kuleuven.gt.grvlfinder.bike_type.CustomCriteriaDialog;
import be.kuleuven.gt.grvlfinder.gpx_analysis.FilterManager;
import be.kuleuven.gt.grvlfinder.gpx_analysis.PolylineResult;

/**
 * MainActivityHelpers.java
 *
 * Contains all utility classes and helpers for MainActivity and its delegates.
 * This file consolidates:
 * - BikeTypeMessageProvider
 * - PolylineRenderer
 * - BikeTypeDialogManager
 * - CustomCriteriaDialogManager
 * - DialogBuilder
 * - FavoritesMenuDialog
 * - BrowseFavoritesDialog
 */

/**
 * Provides bike type-specific messages for UI
 */
class BikeTypeMessageProvider {

    public static String getLoadingMessage(BikeType bikeType) {
        switch (bikeType) {
            case RACE_ROAD:
                return "Loading roads with elevation analysis...";
            case GRAVEL_BIKE:
                return "Loading gravel roads with elevation analysis...";
            case RACE_BIKEPACKING:
                return "Loading touring routes with elevation analysis...";
            case GRAVEL_BIKEPACKING:
                return "Loading adventure routes with elevation analysis...";
            case CUSTOM:
                return "Loading with custom criteria and elevation analysis...";
            default:
                return "Searching with elevation analysis...";
        }
    }

    public static String getResultMessage(BikeType bikeType, int count) {
        switch (bikeType) {
            case RACE_ROAD:
                return "Found: " + count + " roads";
            case GRAVEL_BIKE:
                return "Found: " + count + " gravel roads";
            case RACE_BIKEPACKING:
                return "Found: " + count + " touring routes";
            case GRAVEL_BIKEPACKING:
                return "Found: " + count + " adventure routes";
            case CUSTOM:
                return "Found: " + count + " routes (custom)";
            default:
                return "Found: " + count + " roads";
        }
    }

    public static String getFindButtonText(BikeType bikeType) {
        switch (bikeType) {
            case RACE_ROAD:
                return "Find Roads";
            case GRAVEL_BIKE:
                return "Find Gravel";
            case RACE_BIKEPACKING:
                return "Find Routes";
            case GRAVEL_BIKEPACKING:
                return "Find Touring";
            case CUSTOM:
                return "Find Custom";
            default:
                return "Find";
        }
    }
}

/**
 * Renders polylines with proper colors based on road category
 */
class PolylineRenderer {

    public static Polyline createPolyline(PolylineResult result,
                                          BikeTypeManager bikeTypeManager) {
        Polyline polyline = new Polyline();
        polyline.setPoints(result.getPoints());

        FilterManager.RoadCategory category = FilterManager.categorizeRoad(
                result.getScore(), result, bikeTypeManager);

        int color = getCategoryColor(category);
        polyline.setColor(color);
        polyline.setWidth(12.0f);

        return polyline;
    }

    private static int getCategoryColor(FilterManager.RoadCategory category) {
        switch (category) {
            case GREEN:
                return 0xDD228B22;  // Forest green
            case YELLOW:
                return 0xDDFFA500;  // Orange
            case RED:
                return 0xCCDC143C;  // Crimson red
            case BLUE:
                return 0xDD999999;  // Royal blue for asphalt
            default:
                return 0xDD999999;  // Gray
        }
    }
}

/**
 * Manages bike type selection dialog
 */
class BikeTypeDialogManager {

    public static void show(Activity activity, BikeTypeManager bikeTypeManager,
                            Callback callback) {
        BikeTypeSelectionDialog.show(activity,
                bikeTypeManager.getCurrentBikeType(),
                new BikeTypeSelectionDialog.BikeTypeSelectionCallback() {
                    @Override
                    public void onBikeTypeSelected(BikeType bikeType) {
                        bikeTypeManager.setBikeType(bikeType);
                        callback.onBikeTypeSelected(bikeType);
                    }

                    @Override
                    public void onCustomCriteriaRequested() {
                        callback.onCustomCriteriaRequested();
                    }
                });
    }

    interface Callback {
        void onBikeTypeSelected(BikeType bikeType);
        void onCustomCriteriaRequested();
    }
}

/**
 * Manages custom criteria dialog
 */
class CustomCriteriaDialogManager {

    public static void show(Activity activity, BikeTypeManager bikeTypeManager,
                            DataManager dataManager) {
        CustomCriteriaDialog.show(activity,
                bikeTypeManager.getCustomWeights(),
                new CustomCriteriaDialog.CustomCriteriaCallback() {
                    @Override
                    public void onCriteriaSaved(Map<String, Integer> weights) {
                        for (Map.Entry<String, Integer> entry : weights.entrySet()) {
                            bikeTypeManager.updateCustomWeight(
                                    entry.getKey(), entry.getValue());
                        }
                        bikeTypeManager.saveCustomWeights();
                        dataManager.invalidateCache();
                    }
                });
    }
}

/**
 * Creates modern UI dialogs and components
 */
class DialogBuilder {

    public static Dialog createModernDialog(Context context, String title,
                                            String message, String buttonText) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(Color.parseColor("#f2ead7"));
        container.setPadding(dpToPx(context, 24), dpToPx(context, 24),
                dpToPx(context, 24), dpToPx(context, 24));

        // Title
        TextView titleView = new TextView(context);
        titleView.setText(title);
        titleView.setTextSize(20f);
        titleView.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        titleView.setTextColor(Color.parseColor("#475e41"));
        titleView.setGravity(Gravity.CENTER);
        container.addView(titleView);

        // Message
        if (message != null && !message.isEmpty()) {
            TextView messageView = new TextView(context);
            messageView.setText(message);
            messageView.setTextSize(14f);
            messageView.setTextColor(Color.parseColor("#666666"));
            messageView.setPadding(0, dpToPx(context, 12), 0, dpToPx(context, 24));
            container.addView(messageView);
        }

        // Button
        Button closeBtn = createModernButton(context, buttonText, false);
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        container.addView(closeBtn);

        dialog.setContentView(container);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        return dialog;
    }

    public static Button createModernButton(Context context, String text,
                                            boolean isPrimary) {
        Button button = new Button(context);
        button.setText(text);
        button.setTextSize(15f);
        button.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        button.setAllCaps(false);

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dpToPx(context, 12));

        if (isPrimary) {
            bg.setColor(Color.parseColor("#d0b58a"));
            button.setTextColor(Color.WHITE);
        } else {
            bg.setColor(Color.WHITE);
            bg.setStroke(dpToPx(context, 2), Color.parseColor("#d0b58a"));
            button.setTextColor(Color.parseColor("#d0b58a"));
        }

        button.setBackground(bg);
        button.setPadding(dpToPx(context, 20), dpToPx(context, 14),
                dpToPx(context, 20), dpToPx(context, 14));

        return button;
    }

    public static EditText createModernEditText(Context context) {
        EditText editText = new EditText(context);
        editText.setTextSize(16f);
        editText.setTextColor(Color.parseColor("#475e41"));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(dpToPx(context, 8));
        bg.setStroke(dpToPx(context, 2), Color.parseColor("#d0b58a"));
        editText.setBackground(bg);

        editText.setPadding(dpToPx(context, 16), dpToPx(context, 12),
                dpToPx(context, 16), dpToPx(context, 12));

        return editText;
    }

    public static LinearLayout createOptionCard(Context context, String text) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);

        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.WHITE);
        background.setCornerRadius(dpToPx(context, 12));
        background.setStroke(dpToPx(context, 1), Color.parseColor("#E0E0E0"));
        card.setBackground(background);

        TextView textView = new TextView(context);
        textView.setText(text);
        textView.setTextSize(16f);
        textView.setTextColor(Color.parseColor("#475e41"));
        textView.setPadding(dpToPx(context, 16), dpToPx(context, 14),
                dpToPx(context, 16), dpToPx(context, 14));

        card.addView(textView);
        return card;
    }

    public static void addSpacing(LinearLayout parent, int heightPx) {
        View spacer = new View(parent.getContext());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, heightPx);
        spacer.setLayoutParams(params);
        parent.addView(spacer);
    }

    public static int dpToPx(Context context, int dp) {
        float density = context.getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}

/**
 * Dialog for favorites menu
 */
class FavoritesMenuDialog {

    public static void show(Activity activity, MenuCallback callback) {
        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout mainLayout = new LinearLayout(activity);
        mainLayout.setOrientation(LinearLayout.VERTICAL);
        mainLayout.setBackgroundColor(Color.parseColor("#f2ead7"));

        // Header
        addHeader(activity, mainLayout);

        // Options
        addOptions(activity, mainLayout, dialog, callback);

        // Close button
        Button closeBtn = DialogBuilder.createModernButton(activity, "Close", false);
        closeBtn.setOnClickListener(v -> dialog.dismiss());

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnParams.setMargins(DialogBuilder.dpToPx(activity, 16), 0,
                DialogBuilder.dpToPx(activity, 16),
                DialogBuilder.dpToPx(activity, 16));
        mainLayout.addView(closeBtn, btnParams);

        dialog.setContentView(mainLayout);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
    }

    private static void addHeader(Activity activity, LinearLayout mainLayout) {
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(Gravity.CENTER);
        header.setPadding(0, DialogBuilder.dpToPx(activity, 24), 0,
                DialogBuilder.dpToPx(activity, 16));

        TextView icon = new TextView(activity);
        icon.setText("⭐");
        icon.setTextSize(48f);
        icon.setGravity(Gravity.CENTER);
        header.addView(icon);

        TextView title = new TextView(activity);
        title.setText("Favorite Segments");
        title.setTextSize(24f);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.parseColor("#475e41"));
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, DialogBuilder.dpToPx(activity, 8), 0, 0);
        header.addView(title);

        mainLayout.addView(header);
    }

    private static void addOptions(Activity activity, LinearLayout mainLayout,
                                   Dialog dialog, MenuCallback callback) {
        String[] options = {
                "📁 Manage Categories",
                "👁️ Show/Hide Segments",
                "📋 Browse All Favorites",
                "💾 Save Current Route",
                "🎯 Select Road to Save",
                "✏️ Draw New Favorite"
        };

        LinearLayout optionsContainer = new LinearLayout(activity);
        optionsContainer.setOrientation(LinearLayout.VERTICAL);
        optionsContainer.setPadding(DialogBuilder.dpToPx(activity, 16), 0,
                DialogBuilder.dpToPx(activity, 16),
                DialogBuilder.dpToPx(activity, 16));

        for (int i = 0; i < options.length; i++) {
            final int index = i;
            LinearLayout optionCard = DialogBuilder.createOptionCard(activity, options[i]);

            optionCard.setOnClickListener(v -> {
                dialog.dismiss();
                switch (index) {
                    case 0: callback.onManageCategories(); break;
                    case 1: callback.onShowHideSegments(); break;
                    case 2: callback.onBrowseAllFavorites(); break;
                    case 3: callback.onSaveCurrentRoute(); break;
                    case 4: callback.onSelectRoadToSave(); break;
                    case 5: callback.onDrawNewFavorite(); break;
                }
            });

            optionsContainer.addView(optionCard);

            if (i < options.length - 1) {
                DialogBuilder.addSpacing(optionsContainer,
                        DialogBuilder.dpToPx(activity, 8));
            }
        }

        mainLayout.addView(optionsContainer);
    }

    interface MenuCallback {
        void onManageCategories();
        void onShowHideSegments();
        void onBrowseAllFavorites();
        void onSaveCurrentRoute();
        void onSelectRoadToSave();
        void onDrawNewFavorite();
    }
}

/**
 * Dialog for browsing favorites
 */
class BrowseFavoritesDialog {

    public static void show(Activity activity, BrowseCallback callback) {
        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout mainLayout = new LinearLayout(activity);
        mainLayout.setOrientation(LinearLayout.VERTICAL);
        mainLayout.setBackgroundColor(Color.parseColor("#f2ead7"));

        // Header
        TextView title = new TextView(activity);
        title.setText("Browse Favorites");
        title.setTextSize(24f);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.parseColor("#475e41"));
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, DialogBuilder.dpToPx(activity, 24), 0,
                DialogBuilder.dpToPx(activity, 16));
        mainLayout.addView(title);

        // Options
        LinearLayout optionsContainer = new LinearLayout(activity);
        optionsContainer.setOrientation(LinearLayout.VERTICAL);
        optionsContainer.setPadding(DialogBuilder.dpToPx(activity, 16), 0,
                DialogBuilder.dpToPx(activity, 16),
                DialogBuilder.dpToPx(activity, 16));

        LinearLayout allSegmentsCard = DialogBuilder.createOptionCard(
                activity, "📋 All Segments");
        allSegmentsCard.setOnClickListener(v -> {
            dialog.dismiss();
            callback.onViewAllSegments();
        });
        optionsContainer.addView(allSegmentsCard);

        DialogBuilder.addSpacing(optionsContainer, DialogBuilder.dpToPx(activity, 8));

        LinearLayout byCategoryCard = DialogBuilder.createOptionCard(
                activity, "📁 By Category");
        byCategoryCard.setOnClickListener(v -> {
            dialog.dismiss();
            callback.onViewByCategory();
        });
        optionsContainer.addView(byCategoryCard);

        mainLayout.addView(optionsContainer);

        // Close button
        Button closeBtn = DialogBuilder.createModernButton(activity, "Close", false);
        closeBtn.setOnClickListener(v -> dialog.dismiss());

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnParams.setMargins(DialogBuilder.dpToPx(activity, 16), 0,
                DialogBuilder.dpToPx(activity, 16),
                DialogBuilder.dpToPx(activity, 16));
        mainLayout.addView(closeBtn, btnParams);

        dialog.setContentView(mainLayout);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
    }

    interface BrowseCallback {
        void onViewAllSegments();
        void onViewByCategory();
    }
}