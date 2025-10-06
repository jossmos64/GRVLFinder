package be.kuleuven.gt.grvlfinder;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import java.util.Map;

public class EnhancedPolylineDetailsDialog {

    private static final int BG_COLOR = Color.parseColor("#f2ead7");
    private static final int TEXT_COLOR = Color.parseColor("#475e41");
    private static final int ACCENT_COLOR = Color.parseColor("#d0b58a");
    private static final int CARD_BG = Color.WHITE;

    public static void show(Context context, PolylineResult polylineResult,
                            WeatherAwareScoreCalculator weatherCalc) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        ScrollView scroll = new ScrollView(context);
        scroll.setBackgroundColor(BG_COLOR);

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(BG_COLOR);
        container.setPadding(dpToPx(context, 24), dpToPx(context, 24),
                dpToPx(context, 24), dpToPx(context, 24));

        // Header
        TextView icon = new TextView(context);
        icon.setText("🛣️");
        icon.setTextSize(48f);
        icon.setGravity(Gravity.CENTER);
        container.addView(icon);

        TextView title = new TextView(context);
        title.setText("Road Details");
        title.setTextSize(24f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(TEXT_COLOR);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dpToPx(context, 8), 0, 0);
        container.addView(title);

        addSpacing(container, context, 16);

        // Weather Warning (if applicable)
        if (weatherCalc != null && weatherCalc.hasWeatherData()) {
            String weatherWarning = weatherCalc.getWeatherWarning(polylineResult.getTags());
            if (weatherWarning != null) {
                LinearLayout warningCard = createWarningCard(context, weatherWarning);
                container.addView(warningCard);
                addSpacing(container, context, 12);
            }
        }

        // Score Card
        LinearLayout scoreCard = createScoreCard(context, polylineResult);
        container.addView(scoreCard);
        addSpacing(container, context, 12);

        // Slope Card
        LinearLayout slopeCard = createSlopeCard(context, polylineResult, weatherCalc);
        container.addView(slopeCard);
        addSpacing(container, context, 12);

        // OSM Tags Card
        LinearLayout tagsCard = createTagsCard(context, polylineResult.getTags());
        container.addView(tagsCard);

        scroll.addView(container);
        dialog.setContentView(scroll);
        dialog.show();
    }

    private static LinearLayout createWarningCard(Context context, String warning) {
        LinearLayout card = createCard(context);

        // Orange gradient background
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dpToPx(context, 16));
        bg.setColor(Color.parseColor("#FFF3E0"));
        bg.setStroke(dpToPx(context, 2), Color.parseColor("#FF9800"));
        card.setBackground(bg);

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        TextView iconView = new TextView(context);
        iconView.setText("⚠️");
        iconView.setTextSize(32f);
        iconView.setGravity(Gravity.CENTER);
        content.addView(iconView);

        TextView warningView = new TextView(context);
        warningView.setText(warning);
        warningView.setTextSize(14f);
        warningView.setTextColor(Color.parseColor("#E65100"));
        warningView.setTypeface(Typeface.DEFAULT_BOLD);
        warningView.setGravity(Gravity.CENTER);
        warningView.setPadding(0, dpToPx(context, 8), 0, 0);
        content.addView(warningView);

        card.addView(content);
        return card;
    }

    private static LinearLayout createScoreCard(Context context, PolylineResult polylineResult) {
        LinearLayout card = createCard(context);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        int score = polylineResult.getScore();

        TextView scoreLabel = new TextView(context);
        scoreLabel.setText("Quality Score");
        scoreLabel.setTextSize(14f);
        scoreLabel.setTextColor(Color.parseColor("#666666"));
        scoreLabel.setGravity(Gravity.CENTER);
        content.addView(scoreLabel);

        TextView scoreValue = new TextView(context);
        scoreValue.setText(String.valueOf(score));
        scoreValue.setTextSize(48f);
        scoreValue.setTypeface(Typeface.DEFAULT_BOLD);
        scoreValue.setGravity(Gravity.CENTER);
        scoreValue.setPadding(0, dpToPx(context, 4), 0, dpToPx(context, 4));

        // Color code score
        if (score >= 20) {
            scoreValue.setTextColor(Color.parseColor("#4CAF50")); // Green
        } else if (score >= 10) {
            scoreValue.setTextColor(Color.parseColor("#FF9800")); // Orange
        } else {
            scoreValue.setTextColor(Color.parseColor("#F44336")); // Red
        }

        content.addView(scoreValue);

        // Assessment text
        TextView assessment = new TextView(context);
        assessment.setTextSize(13f);
        assessment.setGravity(Gravity.CENTER);
        assessment.setTextColor(Color.parseColor("#666666"));

        if (score >= 20) {
            assessment.setText("Excellent gravel road");
        } else if (score >= 10) {
            assessment.setText("Acceptable quality");
        } else {
            assessment.setText("Not recommended");
        }

        content.addView(assessment);

        card.addView(content);
        return card;
    }

    private static LinearLayout createSlopeCard(Context context, PolylineResult polylineResult,
                                                WeatherAwareScoreCalculator weatherCalc) {
        LinearLayout card = createCard(context);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        TextView sectionTitle = new TextView(context);
        sectionTitle.setText("📐 Elevation Analysis");
        sectionTitle.setTextSize(16f);
        sectionTitle.setTypeface(Typeface.DEFAULT_BOLD);
        sectionTitle.setTextColor(TEXT_COLOR);
        content.addView(sectionTitle);

        addSpacing(content, context, 12);

        double maxSlope = polylineResult.getMaxSlopePercent();

        LinearLayout slopeRow = new LinearLayout(context);
        slopeRow.setOrientation(LinearLayout.HORIZONTAL);
        slopeRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView slopeLabel = new TextView(context);
        slopeLabel.setText("Max. Slope:");
        slopeLabel.setTextSize(14f);
        slopeLabel.setTextColor(Color.parseColor("#666666"));
        slopeLabel.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView slopeValue = new TextView(context);
        if (maxSlope >= 0) {
            slopeValue.setText(String.format("%.1f%%", maxSlope));

            // Color code based on slope severity
            if (maxSlope > 12.0) {
                slopeValue.setTextColor(Color.parseColor("#F44336"));
            } else if (maxSlope > 10.0) {
                slopeValue.setTextColor(Color.parseColor("#FF5722"));
            } else if (maxSlope > 8.0) {
                slopeValue.setTextColor(Color.parseColor("#FF9800"));
            } else if (maxSlope > 6.0) {
                slopeValue.setTextColor(Color.parseColor("#FFC107"));
            } else if (maxSlope > 4.0) {
                slopeValue.setTextColor(Color.parseColor("#CDDC39"));
            } else {
                slopeValue.setTextColor(Color.parseColor("#4CAF50"));
            }
        } else {
            slopeValue.setText("Unknown");
            slopeValue.setTextColor(Color.parseColor("#9E9E9E"));
        }

        slopeValue.setTextSize(18f);
        slopeValue.setTypeface(Typeface.DEFAULT_BOLD);
        slopeValue.setGravity(Gravity.END);

        slopeRow.addView(slopeLabel);
        slopeRow.addView(slopeValue);
        content.addView(slopeRow);

        // Slope warnings
        if (maxSlope > 12.0) {
            addSpacing(content, context, 8);
            TextView warning = createSlopeWarning(context,
                    "Very steep slope - may be difficult to ride", Color.parseColor("#F44336"));
            content.addView(warning);
        } else if (maxSlope > 8.0) {
            addSpacing(content, context, 8);
            TextView warning = createSlopeWarning(context,
                    "Steep slope - challenging", Color.parseColor("#FF9800"));
            content.addView(warning);
        } else if (maxSlope < 0) {
            addSpacing(content, context, 8);
            TextView info = new TextView(context);
            info.setText("No elevation data available");
            info.setTextSize(12f);
            info.setTextColor(Color.parseColor("#9E9E9E"));
            content.addView(info);
        }

        // Weather impact explanation
        if (weatherCalc != null && weatherCalc.hasWeatherData() &&
                weatherCalc.getCurrentWeatherCondition().isMuddy) {
            String surface = polylineResult.getTags().get("surface");
            String impactExplanation = getWeatherImpactExplanation(surface);

            if (impactExplanation != null) {
                addSpacing(content, context, 8);
                TextView impactText = new TextView(context);
                impactText.setText(impactExplanation);
                impactText.setTextSize(12f);
                impactText.setTextColor(Color.parseColor("#666666"));
                content.addView(impactText);
            }
        }

        card.addView(content);
        return card;
    }

    private static LinearLayout createTagsCard(Context context, Map<String, String> tags) {
        LinearLayout card = createCard(context);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        TextView sectionTitle = new TextView(context);
        sectionTitle.setText("🗺️ OpenStreetMap Tags");
        sectionTitle.setTextSize(16f);
        sectionTitle.setTypeface(Typeface.DEFAULT_BOLD);
        sectionTitle.setTextColor(TEXT_COLOR);
        content.addView(sectionTitle);

        addSpacing(content, context, 12);

        if (tags != null && !tags.isEmpty()) {
            for (Map.Entry<String, String> entry : tags.entrySet()) {
                LinearLayout tagRow = new LinearLayout(context);
                tagRow.setOrientation(LinearLayout.HORIZONTAL);
                tagRow.setPadding(0, dpToPx(context, 4), 0, dpToPx(context, 4));

                TextView keyView = new TextView(context);
                keyView.setText(entry.getKey());
                keyView.setTextSize(13f);
                keyView.setTextColor(Color.parseColor("#666666"));
                keyView.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL));
                keyView.setLayoutParams(new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.4f));

                TextView valueView = new TextView(context);
                valueView.setText(entry.getValue());
                valueView.setTextSize(13f);
                valueView.setTextColor(TEXT_COLOR);
                valueView.setTypeface(Typeface.DEFAULT_BOLD);
                valueView.setLayoutParams(new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.6f));

                tagRow.addView(keyView);
                tagRow.addView(valueView);
                content.addView(tagRow);
            }
        } else {
            TextView noTags = new TextView(context);
            noTags.setText("No OSM tags available");
            noTags.setTextSize(13f);
            noTags.setTextColor(Color.parseColor("#9E9E9E"));
            content.addView(noTags);
        }

        card.addView(content);
        return card;
    }

    private static TextView createSlopeWarning(Context context, String text, int color) {
        TextView warning = new TextView(context);
        warning.setText("⚠️ " + text);
        warning.setTextSize(13f);
        warning.setTextColor(color);
        warning.setTypeface(Typeface.DEFAULT_BOLD);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(String.format("#%02X%06X", 0x20, color & 0xFFFFFF)));
        bg.setCornerRadius(dpToPx(context, 8));
        warning.setBackground(bg);

        warning.setPadding(dpToPx(context, 12), dpToPx(context, 8),
                dpToPx(context, 12), dpToPx(context, 8));

        return warning;
    }

    private static String getWeatherImpactExplanation(String surface) {
        if (surface == null) {
            return "Recent rain may affect unpaved road conditions.";
        }

        surface = surface.toLowerCase();

        if (surface.contains("dirt") || surface.contains("ground") ||
                surface.contains("earth") || surface.contains("unpaved")) {
            return "This dirt road is likely to be muddy and difficult to ride after recent rain.";
        }

        if (surface.contains("gravel") || surface.contains("compacted")) {
            return "This gravel road may have muddy sections after recent rain.";
        }

        return null;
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

    private static void addSpacing(LinearLayout parent, Context context, int dp) {
        android.view.View spacer = new android.view.View(context);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(context, dp));
        spacer.setLayoutParams(params);
        parent.addView(spacer);
    }

    private static int dpToPx(Context context, int dp) {
        float density = context.getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}