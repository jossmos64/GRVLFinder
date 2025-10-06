package be.kuleuven.gt.grvlfinder;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.osmdroid.util.GeoPoint;

import java.util.List;
import java.util.Locale;

/**
 * Dialog that shows detailed elevation statistics for a drawn route
 */
public class ElevationStatsDialog {

    public static void show(Context context, List<GeoPoint> route, ElevationGraphView.ElevationStats stats) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout mainLayout = new LinearLayout(context);
        mainLayout.setOrientation(LinearLayout.VERTICAL);
        mainLayout.setBackgroundColor(Color.parseColor("#f2ead7"));
        mainLayout.setPadding(dpToPx(context, 24), dpToPx(context, 24),
                dpToPx(context, 24), dpToPx(context, 24));

        // Header
        TextView icon = new TextView(context);
        icon.setText("📈");
        icon.setTextSize(48f);
        icon.setGravity(android.view.Gravity.CENTER);
        mainLayout.addView(icon);

        TextView title = new TextView(context);
        title.setText("Elevation Statistics");
        title.setTextSize(24f);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.parseColor("#475e41"));
        title.setGravity(android.view.Gravity.CENTER);
        title.setPadding(0, dpToPx(context, 8), 0, dpToPx(context, 16));
        mainLayout.addView(title);

        // Calculate route distance
        double totalDistance = 0;
        for (int i = 1; i < route.size(); i++) {
            totalDistance += route.get(i - 1).distanceToAsDouble(route.get(i));
        }
        totalDistance = totalDistance / 1000.0; // Convert to km

        // Stats cards
        if (stats != null) {
            addStatCard(context, mainLayout, "Total Distance",
                    String.format(Locale.US, "%.2f km", totalDistance));

            addStatCard(context, mainLayout, "Elevation Gain",
                    String.format(Locale.US, "%.0f m", stats.elevationGain));

            addStatCard(context, mainLayout, "Elevation Loss",
                    String.format(Locale.US, "%.0f m", stats.elevationLoss));

            addStatCard(context, mainLayout, "Maximum Elevation",
                    String.format(Locale.US, "%.0f m", stats.maxElevation));

            addStatCard(context, mainLayout, "Minimum Elevation",
                    String.format(Locale.US, "%.0f m", stats.minElevation));

            double elevationRange = stats.maxElevation - stats.minElevation;
            addStatCard(context, mainLayout, "Elevation Range",
                    String.format(Locale.US, "%.0f m", elevationRange));

            // Average gradient
            if (totalDistance > 0) {
                double avgGradient = (stats.elevationGain / (totalDistance * 1000)) * 100;
                addStatCard(context, mainLayout, "Average Gradient (climbing)",
                        String.format(Locale.US, "%.1f%%", avgGradient));
            }
        } else {
            TextView noData = new TextView(context);
            noData.setText("No elevation data available");
            noData.setTextSize(16f);
            noData.setTextColor(Color.parseColor("#666666"));
            noData.setGravity(android.view.Gravity.CENTER);
            noData.setPadding(0, dpToPx(context, 16), 0, dpToPx(context, 16));
            mainLayout.addView(noData);
        }

        addSpacing(context, mainLayout, dpToPx(context, 16));

        // Close button
        Button closeBtn = createModernButton(context, "Close", false);
        closeBtn.setOnClickListener(v -> dialog.dismiss());

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnParams.setMargins(0, dpToPx(context, 8), 0, 0);
        mainLayout.addView(closeBtn, btnParams);

        dialog.setContentView(mainLayout);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
    }

    private static void addStatCard(Context context, LinearLayout parent, String label, String value) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.HORIZONTAL);

        android.graphics.drawable.GradientDrawable background = new android.graphics.drawable.GradientDrawable();
        background.setColor(Color.WHITE);
        background.setCornerRadius(dpToPx(context, 8));
        background.setStroke(dpToPx(context, 1), Color.parseColor("#E0E0E0"));
        card.setBackground(background);

        card.setPadding(dpToPx(context, 16), dpToPx(context, 12),
                dpToPx(context, 16), dpToPx(context, 12));

        // Label
        TextView labelView = new TextView(context);
        labelView.setText(label);
        labelView.setTextSize(14f);
        labelView.setTextColor(Color.parseColor("#666666"));
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        card.addView(labelView, labelParams);

        // Value
        TextView valueView = new TextView(context);
        valueView.setText(value);
        valueView.setTextSize(16f);
        valueView.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        valueView.setTextColor(Color.parseColor("#475e41"));
        valueView.setGravity(android.view.Gravity.END);
        card.addView(valueView);

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(0, 0, 0, dpToPx(context, 8));
        parent.addView(card, cardParams);
    }

    private static Button createModernButton(Context context, String text, boolean isPrimary) {
        Button button = new Button(context);
        button.setText(text);
        button.setTextSize(15f);
        button.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        button.setAllCaps(false);

        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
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

    private static void addSpacing(Context context, LinearLayout parent, int heightPx) {
        android.view.View spacer = new android.view.View(context);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, heightPx);
        spacer.setLayoutParams(params);
        parent.addView(spacer);
    }

    private static int dpToPx(Context context, int dp) {
        float density = context.getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}