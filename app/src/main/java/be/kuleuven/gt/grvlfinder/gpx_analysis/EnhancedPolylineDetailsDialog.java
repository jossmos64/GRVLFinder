package be.kuleuven.gt.grvlfinder.gpx_analysis;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import org.osmdroid.util.GeoPoint;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import be.kuleuven.gt.grvlfinder.elevation.ElevationCleanerAdvanced;
import be.kuleuven.gt.grvlfinder.elevation.ImprovedElevationProcessor;
import be.kuleuven.gt.grvlfinder.elevation.OfflineElevationService;
import be.kuleuven.gt.grvlfinder.mud_analysis.EnhancedMudAnalysisDialog;
import be.kuleuven.gt.grvlfinder.mud_analysis.MudAnalysisDialog;
import be.kuleuven.gt.grvlfinder.mud_analysis.MudAwareScoreCalculator;
import be.kuleuven.gt.grvlfinder.mud_analysis.MudIndexCalculator;
import be.kuleuven.gt.grvlfinder.weather.WeatherAwareScoreCalculator;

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

        scroll.setFillViewport(true); // Better scroll behavior
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS); // Less aggressive scrolling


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

        // Elevation Graph Card
        LinearLayout elevationGraphCard = createElevationGraphCard(context, polylineResult);
        container.addView(elevationGraphCard);
        addSpacing(container, context, 12);

        // Slope Card (with average slope)
        LinearLayout slopeCard = createSlopeCard(context, polylineResult, weatherCalc);
        container.addView(slopeCard);
        addSpacing(container, context, 12);

        // OSM Tags Card
        LinearLayout tagsCard = createTagsCard(context, polylineResult.getTags());
        container.addView(tagsCard);
        addSpacing(container, context, 12);

        // Mud Analysis Button
        Button mudAnalysisButton = createModernButton(context, "🌧️ Check Current Road Status", true);
        mudAnalysisButton.setOnClickListener(v -> {
            dialog.dismiss();
            showMudAnalysisForRoad(context, polylineResult, weatherCalc);
        });
        container.addView(mudAnalysisButton);

        scroll.addView(container);
        dialog.setContentView(scroll);
        dialog.show();
    }

    private static void showMudAnalysisForRoad(Context context, PolylineResult road,
                                               WeatherAwareScoreCalculator weatherCalc) {
        if (road.getPoints() == null || road.getPoints().isEmpty()) {
            Toast.makeText(context, "No road data available", Toast.LENGTH_SHORT).show();
            return;
        }

        // Use midpoint of road
        List<GeoPoint> points = road.getPoints();
        GeoPoint midpoint = points.get(points.size() / 2);

        // Calculate average slope for better analysis
        double avgSlope = calculateAverageSlope(points);

        android.app.Dialog loadingDialog = EnhancedMudAnalysisDialog.showLoading(context);

        // Use MudAwareScoreCalculator if available
        if (weatherCalc instanceof MudAwareScoreCalculator) {
            MudAwareScoreCalculator mudCalc = (MudAwareScoreCalculator) weatherCalc;

            mudCalc.analyzeMudRisk(midpoint, avgSlope,
                    new MudAwareScoreCalculator.MudAnalysisCallback() {
                        @Override
                        public void onAnalysisComplete(MudIndexCalculator.MudAnalysis analysis) {
                            loadingDialog.dismiss();
                            MudAnalysisDialog.show(context, analysis);
                        }

                        @Override
                        public void onError(String error) {
                            loadingDialog.dismiss();
                            Toast.makeText(context,
                                    "Analysis failed: " + error,
                                    Toast.LENGTH_LONG).show();
                        }
                    });
        } else {
            loadingDialog.dismiss();
            Toast.makeText(context, "Mud analysis not available", Toast.LENGTH_SHORT).show();
        }
    }

    private static LinearLayout createElevationGraphCard(Context context, PolylineResult polylineResult) {
        LinearLayout card = createCard(context);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        TextView sectionTitle = new TextView(context);
        sectionTitle.setText("📊 Elevation Profile");
        sectionTitle.setTextSize(16f);
        sectionTitle.setTypeface(Typeface.DEFAULT_BOLD);
        sectionTitle.setTextColor(TEXT_COLOR);
        content.addView(sectionTitle);

        addSpacing(content, context, 12);

        List<GeoPoint> points = polylineResult.getPoints();

        if (points != null && points.size() >= 2) {
            // Check if we have elevation data
            int elevCount = 0;
            for (GeoPoint p : points) {
                if (p.getAltitude() != 0.0) elevCount++;
            }

            Log.d("EnhancedDialog", String.format("Elevation graph: %d/%d points have elevation data",
                    elevCount, points.size()));

            if (elevCount > points.size() / 2) {
                // We have sufficient elevation data - show graph immediately
                addElevationGraph(context, content, points);
            } else {
                // Need to fetch elevation data
                ProgressBar progressBar = new ProgressBar(context);
                progressBar.setIndeterminate(true);
                content.addView(progressBar);

                TextView loadingText = new TextView(context);
                loadingText.setText("Loading elevation data from SRTM tiles...");
                loadingText.setTextSize(12f);
                loadingText.setTextColor(Color.parseColor("#666666"));
                loadingText.setGravity(Gravity.CENTER);
                content.addView(loadingText);

                // Fetch elevation data asynchronously
                fetchElevationData(context, points, (updatedPoints) -> {
                    // Remove loading views
                    content.removeView(progressBar);
                    content.removeView(loadingText);

                    // Check if we got data
                    int newElevCount = 0;
                    for (GeoPoint p : updatedPoints) {
                        if (p.getAltitude() != 0.0) newElevCount++;
                    }

                    if (newElevCount > 0) {
                        // Add graph
                        addElevationGraph(context, content, updatedPoints);
                    } else {
                        // Still no data
                        TextView noData = new TextView(context);
                        noData.setText("No SRTM tiles available for this area.\nDownload tiles in Settings → Elevation Data.");
                        noData.setTextSize(13f);
                        noData.setTextColor(Color.parseColor("#F44336"));
                        noData.setGravity(Gravity.CENTER);
                        content.addView(noData);
                    }
                });
            }
        } else {
            TextView noData = new TextView(context);
            noData.setText("Not enough points for elevation profile");
            noData.setTextSize(13f);
            noData.setTextColor(Color.parseColor("#666666"));
            content.addView(noData);
        }

        card.addView(content);
        return card;
    }

    private static void fetchElevationData(Context context, List<GeoPoint> points,
                                           ElevationDataCallback callback) {
        new Thread(() -> {
            try {
                OfflineElevationService elevService = new OfflineElevationService(context);

                Log.d("ElevationDialog", "Starting elevation fetch for " + points.size() + " points");

                // Fetch elevations for ALL points
                List<Double> rawElevations = new ArrayList<>();
                for (int i = 0; i < points.size(); i++) {
                    GeoPoint point = points.get(i);
                    double elevation = elevService.getElevation(point);
                    rawElevations.add(elevation);

                    if (i % 20 == 0) {
                        Log.d("ElevationDialog", String.format("Point %d: lat=%.6f lon=%.6f elev=%.1fm",
                                i, point.getLatitude(), point.getLongitude(), elevation));
                    }
                }

                // Calculate distances for cleaning
                List<Double> distances = new ArrayList<>();
                double cumulative = 0.0;
                distances.add(0.0);
                for (int i = 1; i < points.size(); i++) {
                    cumulative += calculateDistance(points.get(i-1), points.get(i));
                    distances.add(cumulative);
                }

                Log.d("ElevationDialog", "Raw elevations sample: " +
                        rawElevations.subList(0, Math.min(5, rawElevations.size())));

                // Use advanced cleaner for better spike removal
                List<Double> cleanedElevations = ElevationCleanerAdvanced.clean(rawElevations, distances);

                Log.d("ElevationDialog", "Cleaned elevations sample: " +
                        cleanedElevations.subList(0, Math.min(5, cleanedElevations.size())));

                // Set cleaned elevations on points
                for (int i = 0; i < points.size() && i < cleanedElevations.size(); i++) {
                    points.get(i).setAltitude(cleanedElevations.get(i));
                }

                // Verify
                int nonZero = 0;
                for (GeoPoint p : points) {
                    if (p.getAltitude() != 0.0) nonZero++;
                }
                Log.d("ElevationDialog", "✓ Set " + nonZero + "/" + points.size() + " non-zero elevations");

                // Return to main thread
                ((android.app.Activity) context).runOnUiThread(() -> {
                    callback.onElevationDataReceived(points);
                });

            } catch (Exception e) {
                Log.e("ElevationDialog", "Error fetching elevation data", e);
                // Return original points on error
                ((android.app.Activity) context).runOnUiThread(() -> {
                    callback.onElevationDataReceived(points);
                });
            }
        }).start();
    }

    // Strategic sampling - same logic as old ElevationService
    private static RoadElevationRequest createElevationRequest(List<GeoPoint> roadPoints) {
        double totalDistance = calculateTotalDistance(roadPoints);

        RoadElevationRequest request = new RoadElevationRequest();
        request.totalDistance = totalDistance;
        request.elevationPoints = new ArrayList<>();
        request.segmentDistances = new ArrayList<>();

        int targetSamples;
        if (totalDistance < 100) {
            targetSamples = 3;
        } else if (totalDistance < 500) {
            targetSamples = Math.max(4, (int)(totalDistance / 75));
        } else {
            targetSamples = Math.min(10, (int)(totalDistance / 100));
        }

        double sampleInterval = totalDistance / (targetSamples - 1);
        double currentDistance = 0.0;
        double nextSampleDistance = 0.0;

        for (int i = 0; i < roadPoints.size() - 1; i++) {
            GeoPoint p1 = roadPoints.get(i);
            GeoPoint p2 = roadPoints.get(i + 1);
            double segmentDistance = calculateDistance(p1, p2);
            double segmentStart = currentDistance;
            double segmentEnd = currentDistance + segmentDistance;

            while (nextSampleDistance <= segmentEnd && request.elevationPoints.size() < targetSamples) {
                if (nextSampleDistance <= segmentStart) {
                    request.elevationPoints.add(p1);
                    request.segmentDistances.add(nextSampleDistance);
                } else {
                    double ratio = (nextSampleDistance - segmentStart) / segmentDistance;
                    double lat = p1.getLatitude() + ratio * (p2.getLatitude() - p1.getLatitude());
                    double lon = p1.getLongitude() + ratio * (p2.getLongitude() - p1.getLongitude());

                    GeoPoint samplePoint = new GeoPoint(lat, lon);
                    request.elevationPoints.add(samplePoint);
                    request.segmentDistances.add(nextSampleDistance);
                }

                nextSampleDistance += sampleInterval;
            }

            currentDistance += segmentDistance;
        }

        // Always include last point
        if (request.elevationPoints.size() < targetSamples ||
                !request.elevationPoints.get(request.elevationPoints.size() - 1).equals(roadPoints.get(roadPoints.size() - 1))) {
            request.elevationPoints.add(roadPoints.get(roadPoints.size() - 1));
            request.segmentDistances.add(totalDistance);
        }

        return request;
    }

    // Remove obvious outliers and spikes - same logic as old ElevationService
    private static List<Double> removeObviousOutliers(List<Double> rawElevations) {
        if (rawElevations.size() < 3) return rawElevations;

        List<Double> cleaned = new ArrayList<>(rawElevations);

        // Step 1: Remove invalid values
        for (int i = 0; i < cleaned.size(); i++) {
            double elev = cleaned.get(i);
            if (elev < -50.0 || elev > 5000.0 || Double.isNaN(elev) || Double.isInfinite(elev)) {
                cleaned.set(i, getNeighborAverage(cleaned, i));
            }
        }

        // Step 2: Remove vertical spikes
        for (int i = 1; i < cleaned.size() - 1; i++) {
            double prev = cleaned.get(i - 1);
            double curr = cleaned.get(i);
            double next = cleaned.get(i + 1);

            double jump1 = curr - prev;
            double jump2 = next - curr;

            boolean isLargeJump = Math.abs(jump1) > 20.0;
            boolean reversesDirection = (jump1 * jump2 < 0);
            boolean jumpsCancel = Math.abs(jump1 + jump2) < 10.0;

            if (isLargeJump && reversesDirection && jumpsCancel) {
                double corrected = (prev + next) / 2.0;
                cleaned.set(i, corrected);
            }
        }

        return cleaned;
    }

    private static double getNeighborAverage(List<Double> values, int index) {
        double sum = 0;
        int count = 0;

        if (index > 0 && isValidElevation(values.get(index - 1))) {
            sum += values.get(index - 1);
            count++;
        }

        if (index < values.size() - 1 && isValidElevation(values.get(index + 1))) {
            sum += values.get(index + 1);
            count++;
        }

        return count > 0 ? sum / count : 100.0;
    }

    private static boolean isValidElevation(double elev) {
        return elev >= -50.0 && elev <= 5000.0 && !Double.isNaN(elev) && !Double.isInfinite(elev);
    }

    // Set altitudes on all road points - same logic as old ElevationService
    private static void setAltitudesOnRoad(List<GeoPoint> roadPoints,
                                           List<GeoPoint> sampledPoints,
                                           List<Double> sampledElevations) {
        if (sampledPoints.size() != sampledElevations.size()) {
            return;
        }

        // For each road point, find nearest sampled point and use its elevation
        for (GeoPoint roadPoint : roadPoints) {
            double minDist = Double.MAX_VALUE;
            double closestElevation = 0.0;

            for (int i = 0; i < sampledPoints.size(); i++) {
                double dist = roadPoint.distanceToAsDouble(sampledPoints.get(i));
                if (dist < minDist) {
                    minDist = dist;
                    closestElevation = sampledElevations.get(i);
                }
            }

            roadPoint.setAltitude(closestElevation);
        }
    }

    private static double calculateTotalDistance(List<GeoPoint> points) {
        double total = 0.0;
        for (int i = 1; i < points.size(); i++) {
            total += calculateDistance(points.get(i-1), points.get(i));
        }
        return total;
    }

    private static double calculateDistance(GeoPoint p1, GeoPoint p2) {
        double lat1Rad = Math.toRadians(p1.getLatitude());
        double lat2Rad = Math.toRadians(p2.getLatitude());
        double deltaLatRad = Math.toRadians(p2.getLatitude() - p1.getLatitude());
        double deltaLonRad = Math.toRadians(p2.getLongitude() - p1.getLongitude());

        double a = Math.sin(deltaLatRad / 2) * Math.sin(deltaLatRad / 2) +
                Math.cos(lat1Rad) * Math.cos(lat2Rad) *
                        Math.sin(deltaLonRad / 2) * Math.sin(deltaLonRad / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

        return 6371000 * c;
    }

    // Helper class for elevation request
    private static class RoadElevationRequest {
        double totalDistance;
        List<GeoPoint> elevationPoints;
        List<Double> segmentDistances;

        RoadElevationRequest() {
            elevationPoints = new ArrayList<>();
            segmentDistances = new ArrayList<>();
        }
    }

    private static void addElevationGraph(Context context, LinearLayout parent, List<GeoPoint> points) {
        // Create mini elevation graph
        PremiumElevationGraphView graphView = new PremiumElevationGraphView(context);

        LinearLayout.LayoutParams graphParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(context, 200));
        graphView.setLayoutParams(graphParams);
        graphView.setTouchEnabled(true);

        // IMPORTANT: Prevent parent ScrollView from intercepting touch events
        graphView.setOnTouchListener((v, event) -> {
            // Request parent to not intercept touch events
            v.getParent().requestDisallowInterceptTouchEvent(true);

            // Handle touch event normally
            return false; // Let the view handle it
        });

        // Update with route points
        graphView.updateRoute(points);

        parent.addView(graphView);

        // Add stats below graph
        PremiumElevationGraphView.ElevationStats stats = graphView.getStats();
        if (stats != null) {
            addSpacing(parent, context, 8);

            LinearLayout statsRow = new LinearLayout(context);
            statsRow.setOrientation(LinearLayout.HORIZONTAL);
            statsRow.setWeightSum(2f);

            // Gain/Loss
            LinearLayout gainLossBox = createStatBox(context, "↗ Gain / ↘ Loss",
                    String.format("%.0fm / %.0fm", stats.elevationGain, stats.elevationLoss));
            statsRow.addView(gainLossBox);

            // Max/Min
            LinearLayout maxMinBox = createStatBox(context, "Max / Min",
                    String.format("%.0fm / %.0fm", stats.maxElevation, stats.minElevation));
            statsRow.addView(maxMinBox);

            parent.addView(statsRow);
        }
    }

    private static LinearLayout createStatBox(Context context, String label, String value) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dpToPx(context, 8), dpToPx(context, 8),
                dpToPx(context, 8), dpToPx(context, 8));

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        params.setMargins(dpToPx(context, 4), 0, dpToPx(context, 4), 0);
        box.setLayoutParams(params);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#F5F5F5"));
        bg.setCornerRadius(dpToPx(context, 8));
        box.setBackground(bg);

        TextView labelView = new TextView(context);
        labelView.setText(label);
        labelView.setTextSize(11f);
        labelView.setTextColor(Color.parseColor("#666666"));
        labelView.setGravity(Gravity.CENTER);
        box.addView(labelView);

        TextView valueView = new TextView(context);
        valueView.setText(value);
        valueView.setTextSize(14f);
        valueView.setTextColor(TEXT_COLOR);
        valueView.setTypeface(Typeface.DEFAULT_BOLD);
        valueView.setGravity(Gravity.CENTER);
        valueView.setPadding(0, dpToPx(context, 4), 0, 0);
        box.addView(valueView);

        return box;
    }

    private static LinearLayout createWarningCard(Context context, String warning) {
        LinearLayout card = createCard(context);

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

        if (score >= 20) {
            scoreValue.setTextColor(Color.parseColor("#4CAF50"));
        } else if (score >= 10) {
            scoreValue.setTextColor(Color.parseColor("#FF9800"));
        } else {
            scoreValue.setTextColor(Color.parseColor("#F44336"));
        }

        content.addView(scoreValue);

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

        List<GeoPoint> points = polylineResult.getPoints();

        // Calculate slopes DIRECTLY from points using ImprovedElevationProcessor
        // This is the SAME logic the graph uses, so if graph works, this will work
        double maxSlope = -1.0;
        double avgSlope = -1.0;

        if (points != null && points.size() >= 2) {
            try {
                // Use the EXACT same processor the graph uses
                ImprovedElevationProcessor.ProcessedElevation processed =
                        ImprovedElevationProcessor.processElevationData(points);

                if (processed != null && processed.metrics != null) {
                    maxSlope = processed.metrics.maxSlope;

                    // Calculate average slope
                    if (processed.metrics.totalDistance > 0) {
                        double totalElevChange = processed.metrics.totalGain + processed.metrics.totalLoss;
                        avgSlope = (totalElevChange / processed.metrics.totalDistance) * 100.0;
                    }

                    Log.d("SlopeCard", "✓ Calculated from processor: maxSlope=" + maxSlope + "%, avgSlope=" + avgSlope + "%");
                } else {
                    Log.e("SlopeCard", "✗ Processor returned null");
                }
            } catch (Exception e) {
                Log.e("SlopeCard", "✗ Error processing elevation", e);
            }
        } else {
            Log.e("SlopeCard", "✗ Not enough points: " + (points != null ? points.size() : 0));
        }

        // Max Slope Row
        LinearLayout maxSlopeRow = new LinearLayout(context);
        maxSlopeRow.setOrientation(LinearLayout.HORIZONTAL);
        maxSlopeRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView maxSlopeLabel = new TextView(context);
        maxSlopeLabel.setText("Max. Slope:");
        maxSlopeLabel.setTextSize(14f);
        maxSlopeLabel.setTextColor(Color.parseColor("#666666"));
        maxSlopeLabel.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView maxSlopeValue = new TextView(context);
        if (maxSlope >= 0) {
            maxSlopeValue.setText(String.format("%.1f%%", maxSlope));
            maxSlopeValue.setTextColor(getSlopeColor(maxSlope));
        } else {
            maxSlopeValue.setText("Unknown");
            maxSlopeValue.setTextColor(Color.parseColor("#9E9E9E"));
        }

        maxSlopeValue.setTextSize(18f);
        maxSlopeValue.setTypeface(Typeface.DEFAULT_BOLD);
        maxSlopeValue.setGravity(Gravity.END);

        maxSlopeRow.addView(maxSlopeLabel);
        maxSlopeRow.addView(maxSlopeValue);
        content.addView(maxSlopeRow);

        addSpacing(content, context, 8);

        // Average Slope Row
        LinearLayout avgSlopeRow = new LinearLayout(context);
        avgSlopeRow.setOrientation(LinearLayout.HORIZONTAL);
        avgSlopeRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView avgSlopeLabel = new TextView(context);
        avgSlopeLabel.setText("Avg. Slope:");
        avgSlopeLabel.setTextSize(14f);
        avgSlopeLabel.setTextColor(Color.parseColor("#666666"));
        avgSlopeLabel.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView avgSlopeValue = new TextView(context);
        if (avgSlope >= 0) {
            avgSlopeValue.setText(String.format("%.1f%%", avgSlope));
            avgSlopeValue.setTextColor(getSlopeColor(avgSlope));
        } else {
            avgSlopeValue.setText("Unknown");
            avgSlopeValue.setTextColor(Color.parseColor("#9E9E9E"));
        }

        avgSlopeValue.setTextSize(18f);
        avgSlopeValue.setTypeface(Typeface.DEFAULT_BOLD);
        avgSlopeValue.setGravity(Gravity.END);

        avgSlopeRow.addView(avgSlopeLabel);
        avgSlopeRow.addView(avgSlopeValue);
        content.addView(avgSlopeRow);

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

    private static int getSlopeColor(double slope) {
        if (slope > 12.0) {
            return Color.parseColor("#F44336"); // Red
        } else if (slope > 10.0) {
            return Color.parseColor("#FF5722"); // Deep Orange
        } else if (slope > 8.0) {
            return Color.parseColor("#FF9800"); // Orange
        } else if (slope > 6.0) {
            return Color.parseColor("#FFC107"); // Amber
        } else if (slope > 4.0) {
            return Color.parseColor("#CDDC39"); // Lime
        } else {
            return Color.parseColor("#4CAF50"); // Green
        }
    }

    private static double calculateAverageSlope(List<GeoPoint> points) {
        if (points == null || points.size() < 2) return -1.0;

        double totalSlope = 0.0;
        int validSegments = 0;

        for (int i = 1; i < points.size(); i++) {
            GeoPoint p1 = points.get(i - 1);
            GeoPoint p2 = points.get(i);

            double elevationDiff = Math.abs(p2.getAltitude() - p1.getAltitude());
            double horizontalDist = p1.distanceToAsDouble(p2);

            if (horizontalDist > 10.0) { // Ignore very short segments
                double slope = (elevationDiff / horizontalDist) * 100.0;
                totalSlope += slope;
                validSegments++;
            }
        }

        if (validSegments == 0) return -1.0;
        return totalSlope / validSegments;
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

    private static Button createModernButton(Context context, String text, boolean isPrimary) {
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
            bg.setColor(Color.WHITE);
            bg.setStroke(dpToPx(context, 2), ACCENT_COLOR);
            button.setTextColor(ACCENT_COLOR);
        }

        button.setBackground(bg);
        button.setPadding(dpToPx(context, 20), dpToPx(context, 14),
                dpToPx(context, 20), dpToPx(context, 14));

        return button;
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

    // Callback interface for elevation data
    interface ElevationDataCallback {
        void onElevationDataReceived(List<GeoPoint> points);
    }
}