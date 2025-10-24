package be.kuleuven.gt.grvlfinder.gpx_analysis;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import be.kuleuven.gt.grvlfinder.elevation.ElevationCleanerAdvanced;
import be.kuleuven.gt.grvlfinder.elevation.OfflineElevationService;
import be.kuleuven.gt.grvlfinder.mud_analysis.EnhancedMudAnalysisDialog;
import be.kuleuven.gt.grvlfinder.mud_analysis.MudAnalysisDialog;
import be.kuleuven.gt.grvlfinder.mud_analysis.MudAwareScoreCalculator;
import be.kuleuven.gt.grvlfinder.mud_analysis.MudIndexCalculator;
import be.kuleuven.gt.grvlfinder.streetview.MapillaryIntegrationManager;
import be.kuleuven.gt.grvlfinder.weather.WeatherAwareScoreCalculator;

import be.kuleuven.gt.grvlfinder.streetview.model.MapillaryImage;
import be.kuleuven.gt.grvlfinder.streetview.model.MapillarySequence;
import be.kuleuven.gt.grvlfinder.streetview.repository.MapillaryRepository;
import be.kuleuven.gt.grvlfinder.streetview.util.ImageLoader;

import be.kuleuven.gt.grvlfinder.tire_recommendations.TireRecommendationEngine;

public class EnhancedPolylineDetailsDialog {

    private static final int BG_COLOR = Color.parseColor("#f2ead7");
    private static final int TEXT_COLOR = Color.parseColor("#475e41");
    private static final int ACCENT_COLOR = Color.parseColor("#d0b58a");
    private static final int CARD_BG = Color.WHITE;

    // Shared state for synchronized interaction
    private static MapView sharedMapView;
    private static PremiumElevationGraphView sharedGraphView;
    private static SeekBar sharedSeekBar;
    private static Marker sharedPositionMarker;
    private static List<GeoPoint> sharedRoutePoints;
    private static boolean isUpdatingFromTouch = false;

    // Mapillary integration
    private static MapillaryIntegrationManager streetViewManager;
    private static MapillarySequence streetViewSequenceData = null;
    private static int currentStreetViewIndex = -1;
    private static ImageView streetViewThumbnail;

    public static void show(Context context, PolylineResult polylineResult,
                            WeatherAwareScoreCalculator weatherCalc) {
        // Reset shared state
        sharedMapView = null;
        sharedGraphView = null;
        sharedSeekBar = null;
        sharedPositionMarker = null;
        sharedRoutePoints = polylineResult.getPoints();
        isUpdatingFromTouch = false;
        streetViewSequenceData = null;
        currentStreetViewIndex = -1;

        streetViewManager = new MapillaryIntegrationManager(context, null);

        BottomSheetDialog dialog = new BottomSheetDialog(context);
        ScrollView scroll = new ScrollView(context);
        scroll.setBackgroundColor(BG_COLOR);

        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);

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

        // Road Location Map Card (under score)
        LinearLayout mapCard = createRoadLocationMapCard(context, polylineResult);
        container.addView(mapCard);
        addSpacing(container, context, 12);

        // Elevation Graph Card
        LinearLayout elevationGraphCard = createElevationGraphCard(context, polylineResult);
        container.addView(elevationGraphCard);
        addSpacing(container, context, 12);

        LinearLayout streetViewCard = createStreetViewCard(context);
        container.addView(streetViewCard);
        addSpacing(container, context, 12);

        // Interactive Slider Card
        LinearLayout sliderCard = createInteractiveSliderCard(context);
        container.addView(sliderCard);
        addSpacing(container, context, 12);

        // Slope Card (with average slope)
        LinearLayout slopeCard = createSlopeCard(context, polylineResult, weatherCalc);
        container.addView(slopeCard);
        addSpacing(container, context, 12);

        LinearLayout tireCard = createTireRecommendationCard(context, polylineResult, weatherCalc);
        container.addView(tireCard);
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

    private static LinearLayout createRoadLocationMapCard(Context context, PolylineResult polylineResult) {
        LinearLayout card = createCard(context);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        TextView sectionTitle = new TextView(context);
        sectionTitle.setText("📍 Road Location");
        sectionTitle.setTextSize(16f);
        sectionTitle.setTypeface(Typeface.DEFAULT_BOLD);
        sectionTitle.setTextColor(TEXT_COLOR);
        content.addView(sectionTitle);

        addSpacing(content, context, 12);

        List<GeoPoint> points = polylineResult.getPoints();

        if (points != null && points.size() >= 2) {
            // Create map view
            sharedMapView = new MapView(context);
            LinearLayout.LayoutParams mapParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(context, 250));
            sharedMapView.setLayoutParams(mapParams);

            sharedMapView.setTileSource(TileSourceFactory.MAPNIK);
            sharedMapView.setMultiTouchControls(true);
            sharedMapView.setBuiltInZoomControls(false);

            // Add the road polyline
            Polyline roadLine = new Polyline();
            roadLine.setPoints(points);
            roadLine.setWidth(10.0f);

            // Color based on quality score
            int score = polylineResult.getScore();
            int roadColor;
            if (score >= 20) {
                roadColor = Color.parseColor("#DD228B22"); // Green
            } else if (score >= 10) {
                roadColor = Color.parseColor("#DDFFA500"); // Orange
            } else if (score >= 0) {
                roadColor = Color.parseColor("#CCDC143C"); // Red
            } else {
                roadColor = Color.parseColor("#CC999999"); // Gray
            }

            roadLine.setColor(roadColor);
            sharedMapView.getOverlays().add(roadLine);

            // Add start and end markers
            Marker startMarker = new Marker(sharedMapView);
            startMarker.setPosition(points.get(0));
            startMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            startMarker.setTitle("Start");
            startMarker.setIcon(context.getResources().getDrawable(android.R.drawable.ic_menu_mylocation));
            sharedMapView.getOverlays().add(startMarker);

            Marker endMarker = new Marker(sharedMapView);
            endMarker.setPosition(points.get(points.size() - 1));
            endMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            endMarker.setTitle("End");
            endMarker.setIcon(context.getResources().getDrawable(android.R.drawable.ic_menu_compass));
            sharedMapView.getOverlays().add(endMarker);

            // Add position marker (initially at start) - RED DOT
            sharedPositionMarker = new Marker(sharedMapView);
            sharedPositionMarker.setPosition(points.get(0));
            sharedPositionMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
            sharedPositionMarker.setTitle("Current Position");
            sharedPositionMarker.setIcon(context.getResources().getDrawable(android.R.drawable.presence_online));
            sharedMapView.getOverlays().add(sharedPositionMarker);

            // Calculate bounding box with padding
            double minLat = Double.MAX_VALUE, maxLat = Double.MIN_VALUE;
            double minLon = Double.MAX_VALUE, maxLon = Double.MIN_VALUE;

            for (GeoPoint point : points) {
                minLat = Math.min(minLat, point.getLatitude());
                maxLat = Math.max(maxLat, point.getLatitude());
                minLon = Math.min(minLon, point.getLongitude());
                maxLon = Math.max(maxLon, point.getLongitude());
            }

            double latPadding = (maxLat - minLat) * 0.2;
            double lonPadding = (maxLon - minLon) * 0.2;

            BoundingBox bbox = new BoundingBox(
                    maxLat + latPadding, maxLon + lonPadding,
                    minLat - latPadding, minLon - lonPadding
            );

            // Zoom to show entire road
            sharedMapView.post(() -> {
                sharedMapView.zoomToBoundingBox(bbox, false, 100);
                sharedMapView.invalidate();
            });

            content.addView(sharedMapView);

            // Add distance info below map
            addSpacing(content, context, 8);
            double totalDistance = calculateTotalDistance(points);
            TextView distanceInfo = new TextView(context);
            distanceInfo.setText(String.format(Locale.US, "📏 Road Length: %.0fm (%.2fkm)",
                    totalDistance, totalDistance / 1000.0));
            distanceInfo.setTextSize(13f);
            distanceInfo.setTextColor(Color.parseColor("#666666"));
            distanceInfo.setGravity(Gravity.CENTER);
            content.addView(distanceInfo);

        } else {
            TextView noData = new TextView(context);
            noData.setText("Road location data not available");
            noData.setTextSize(13f);
            noData.setTextColor(Color.parseColor("#666666"));
            content.addView(noData);
        }

        card.addView(content);
        return card;
    }

    private static LinearLayout createInteractiveSliderCard(Context context) {
        LinearLayout card = createCard(context);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        TextView sectionTitle = new TextView(context);
        sectionTitle.setText("🎯 Explore Route");
        sectionTitle.setTextSize(16f);
        sectionTitle.setTypeface(Typeface.DEFAULT_BOLD);
        sectionTitle.setTextColor(TEXT_COLOR);
        content.addView(sectionTitle);

        addSpacing(content, context, 8);

        TextView instructions = new TextView(context);
        instructions.setText("Move the slider to explore different points along the route");
        instructions.setTextSize(12f);
        instructions.setTextColor(Color.parseColor("#666666"));
        content.addView(instructions);

        addSpacing(content, context, 12);

        if (sharedRoutePoints != null && sharedRoutePoints.size() > 1) {
            // Create SeekBar
            sharedSeekBar = new SeekBar(context);
            sharedSeekBar.setMax(sharedRoutePoints.size() - 1);
            sharedSeekBar.setProgress(0);

            LinearLayout.LayoutParams seekBarParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            sharedSeekBar.setLayoutParams(seekBarParams);

            // SeekBar change listener
            sharedSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    if (fromUser && !isUpdatingFromTouch) {
                        updatePositionFromSlider(progress);
                    }
                }

                @Override
                public void onStartTrackingTouch(SeekBar seekBar) {}

                @Override
                public void onStopTrackingTouch(SeekBar seekBar) {}
            });

            content.addView(sharedSeekBar);

            addSpacing(content, context, 8);

            // Position info text
            TextView positionInfo = new TextView(context);
            positionInfo.setText("Position: Start (0%)");
            positionInfo.setTextSize(13f);
            positionInfo.setTextColor(Color.parseColor("#666666"));
            positionInfo.setGravity(Gravity.CENTER);
            content.addView(positionInfo);

        } else {
            TextView noData = new TextView(context);
            noData.setText("Not enough route data");
            noData.setTextSize(13f);
            noData.setTextColor(Color.parseColor("#666666"));
            content.addView(noData);
        }

        card.addView(content);
        return card;
    }

    private static LinearLayout createStreetViewCard(Context context) {
        LinearLayout card = createCard(context);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        TextView sectionTitle = new TextView(context);
        sectionTitle.setText("📸 Street View");
        sectionTitle.setTextSize(16f);
        sectionTitle.setTypeface(Typeface.DEFAULT_BOLD);
        sectionTitle.setTextColor(TEXT_COLOR);
        content.addView(sectionTitle);

        addSpacing(content, context, 12);

        // Street view thumbnail
        streetViewThumbnail = new ImageView(context);
        streetViewThumbnail.setScaleType(ImageView.ScaleType.CENTER_CROP);
        LinearLayout.LayoutParams thumbParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(context, 180));
        streetViewThumbnail.setLayoutParams(thumbParams);
        streetViewThumbnail.setBackgroundColor(Color.parseColor("#E0E0E0"));

        android.graphics.drawable.GradientDrawable thumbBg = new android.graphics.drawable.GradientDrawable();
        thumbBg.setCornerRadius(dpToPx(context, 8));
        thumbBg.setColor(Color.parseColor("#E0E0E0"));
        streetViewThumbnail.setBackground(thumbBg);

        content.addView(streetViewThumbnail);

        addSpacing(content, context, 12);

        // Status text
        TextView statusText = new TextView(context);
        statusText.setId(android.view.View.generateViewId());
        statusText.setText("Loading street view images...");
        statusText.setTextSize(13f);
        statusText.setTextColor(Color.parseColor("#666666"));
        statusText.setGravity(Gravity.CENTER);
        content.addView(statusText);

        addSpacing(content, context, 8);

        // Open full viewer button
        Button openViewerBtn = createModernButton(context, "🔍 Open Full Viewer", false);
        openViewerBtn.setEnabled(false);
        openViewerBtn.setId(android.view.View.generateViewId());
        openViewerBtn.setOnClickListener(v -> {
            if (streetViewManager != null && sharedRoutePoints != null) {
                streetViewManager.showStreetViewForRoad(sharedRoutePoints);
            }
        });
        content.addView(openViewerBtn);

        // Fetch street view sequence
        fetchStreetViewSequence(context, content, statusText, openViewerBtn);

        card.addView(content);
        return card;
    }

    private static void fetchStreetViewSequence(Context context, LinearLayout content,
                                                TextView statusText, Button openViewerBtn) {
        if (sharedRoutePoints == null || sharedRoutePoints.isEmpty()) {
            statusText.setText("No road data available");
            return;
        }

        MapillaryRepository repository = new MapillaryRepository();

        repository.findSequenceAlongRoad(sharedRoutePoints,
                new MapillaryRepository.SequenceCallback() {
                    @Override
                    public void onSequenceFound(MapillarySequence sequence) {
                        ((android.app.Activity) context).runOnUiThread(() -> {
                            streetViewSequenceData = sequence;

                            statusText.setText(String.format("%d street view images available",
                                    sequence.size()));
                            openViewerBtn.setEnabled(true);

                            // Show first image thumbnail
                            if (sequence.size() > 0) {
                                MapillaryImage firstImage = sequence.getImageAt(0);
                                if (firstImage != null) {
                                    loadStreetViewThumbnail(firstImage);
                                    currentStreetViewIndex = 0;
                                }
                            }

                            Log.d("StreetView", "Loaded " + sequence.size() + " images");
                        });
                    }

                    @Override
                    public void onNoImagesFound() {
                        ((android.app.Activity) context).runOnUiThread(() -> {
                            statusText.setText("No street view images available for this road");
                            streetViewThumbnail.setImageResource(android.R.drawable.ic_menu_gallery);
                        });
                    }

                    @Override
                    public void onError(String error) {
                        ((android.app.Activity) context).runOnUiThread(() -> {
                            statusText.setText("Error loading street view: " + error);
                            Log.e("StreetView", "Error: " + error);
                        });
                    }
                });
    }

    private static void loadStreetViewThumbnail(MapillaryImage image) {
        if (streetViewThumbnail == null || image == null) return;

        String thumbnailUrl = image.getThumbnailUrl();
        if (thumbnailUrl == null || thumbnailUrl.isEmpty()) {
            Log.w("StreetView", "No thumbnail URL available");
            return;
        }

        // Use ImageLoader utility for consistent image loading
        ImageLoader.loadImage(thumbnailUrl, streetViewThumbnail, () -> {
            Log.d("StreetView", "Thumbnail loaded successfully");
        });
    }

    private static void updatePositionFromSlider(int index) {
        if (sharedRoutePoints == null || index < 0 || index >= sharedRoutePoints.size()) {
            return;
        }

        isUpdatingFromTouch = true;

        GeoPoint position = sharedRoutePoints.get(index);

        // Update map marker
        if (sharedMapView != null && sharedPositionMarker != null) {
            sharedPositionMarker.setPosition(position);
            sharedMapView.invalidate();
        }

        // Update graph by simulating a touch at the correct position
        if (sharedGraphView != null) {
            float graphWidth = sharedGraphView.getWidth();
            if (graphWidth > 0 && sharedRoutePoints.size() > 1) {
                float normalizedPosition = (float) index / (sharedRoutePoints.size() - 1);
                float touchX = normalizedPosition * graphWidth;

                long downTime = android.os.SystemClock.uptimeMillis();
                android.view.MotionEvent event = android.view.MotionEvent.obtain(downTime, downTime,
                        android.view.MotionEvent.ACTION_DOWN, touchX, sharedGraphView.getHeight() / 2f, 0);
                sharedGraphView.dispatchTouchEvent(event);
                event.recycle();
            }
        }

        // Update street view thumbnail - FIX: Use MapillarySequence
        if (streetViewSequenceData != null && streetViewSequenceData.size() > 0) {
            float progress = (float) index / (sharedRoutePoints.size() - 1);
            int imageIndex = Math.round(progress * (streetViewSequenceData.size() - 1));
            imageIndex = Math.max(0, Math.min(streetViewSequenceData.size() - 1, imageIndex));

            if (imageIndex != currentStreetViewIndex) {
                currentStreetViewIndex = imageIndex;
                MapillaryImage image = streetViewSequenceData.getImageAt(imageIndex);
                if (image != null) {
                    loadStreetViewThumbnail(image);
                }
            }
        }

        isUpdatingFromTouch = false;

        Log.d("EnhancedDialog", "Updated position from slider to index: " + index);
    }

    private static void updatePositionFromGraph(int index) {
        if (sharedRoutePoints == null || index < 0 || index >= sharedRoutePoints.size()) {
            return;
        }

        isUpdatingFromTouch = true;

        GeoPoint position = sharedRoutePoints.get(index);

        // Update map marker
        if (sharedMapView != null && sharedPositionMarker != null) {
            sharedPositionMarker.setPosition(position);
            sharedMapView.invalidate();
        }

        // Update slider
        if (sharedSeekBar != null) {
            sharedSeekBar.setProgress(index);
        }

        // Update street view thumbnail - FIX: Use MapillarySequence
        if (streetViewSequenceData != null && streetViewSequenceData.size() > 0) {
            float progress = (float) index / (sharedRoutePoints.size() - 1);
            int imageIndex = Math.round(progress * (streetViewSequenceData.size() - 1));
            imageIndex = Math.max(0, Math.min(streetViewSequenceData.size() - 1, imageIndex));

            if (imageIndex != currentStreetViewIndex) {
                currentStreetViewIndex = imageIndex;
                MapillaryImage image = streetViewSequenceData.getImageAt(imageIndex);
                if (image != null) {
                    loadStreetViewThumbnail(image);
                }
            }
        }

        isUpdatingFromTouch = false;

        Log.d("EnhancedDialog", "Updated position from graph to index: " + index);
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

        // Get OSM tags from the road (IMPORTANT!)
        Map<String, String> osmTags = road.getTags();

        // Get slope data
        double avgSlope = road.getMaxSlopePercent();
        if (avgSlope < 0) {
            avgSlope = calculateAverageSlope(points);
        }

        Log.d("MudAnalysis", String.format("Analyzing road: location=%.6f,%.6f slope=%.1f%% surface=%s",
                midpoint.getLatitude(), midpoint.getLongitude(), avgSlope,
                osmTags != null ? osmTags.get("surface") : "unknown"));

        android.app.Dialog loadingDialog = be.kuleuven.gt.grvlfinder.mud_analysis.MudAnalysisDialog.showLoading(context);

        // Use V1 calculator with OSM tags
        if (weatherCalc instanceof be.kuleuven.gt.grvlfinder.mud_analysis.MudAwareScoreCalculator) {
            be.kuleuven.gt.grvlfinder.mud_analysis.MudAwareScoreCalculator mudCalc =
                    (be.kuleuven.gt.grvlfinder.mud_analysis.MudAwareScoreCalculator) weatherCalc;

            // PASS OSM TAGS to the analysis
            mudCalc.analyzeMudRisk(midpoint, osmTags, avgSlope,
                    new be.kuleuven.gt.grvlfinder.mud_analysis.MudAwareScoreCalculator.MudAnalysisCallback() {
                        @Override
                        public void onAnalysisComplete(be.kuleuven.gt.grvlfinder.mud_analysis.MudIndexCalculator.MudAnalysis analysis) {
                            loadingDialog.dismiss();
                            be.kuleuven.gt.grvlfinder.mud_analysis.MudAnalysisDialog.show(context, analysis);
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

    private static void addElevationGraph(Context context, LinearLayout parent, List<GeoPoint> points) {
        // Create mini elevation graph
        sharedGraphView = new PremiumElevationGraphView(context);

        LinearLayout.LayoutParams graphParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(context, 200));
        sharedGraphView.setLayoutParams(graphParams);
        sharedGraphView.setTouchEnabled(true);

        // IMPORTANT: Prevent parent ScrollView from intercepting touch events
        sharedGraphView.setOnTouchListener((v, event) -> {
            // Request parent to not intercept touch events
            v.getParent().requestDisallowInterceptTouchEvent(true);

            // Update slider and map when graph is touched
            if (event.getAction() == MotionEvent.ACTION_DOWN || event.getAction() == MotionEvent.ACTION_MOVE) {
                if (sharedRoutePoints != null && sharedRoutePoints.size() > 1) {
                    float touchX = event.getX();
                    float viewWidth = v.getWidth();
                    float normalizedX = Math.max(0, Math.min(1, touchX / viewWidth));
                    int index = Math.round(normalizedX * (sharedRoutePoints.size() - 1));
                    index = Math.max(0, Math.min(sharedRoutePoints.size() - 1, index));

                    updatePositionFromGraph(index);
                }
            }

            return false; // Let the view handle it
        });

        // Update with route points
        sharedGraphView.updateRoute(points);

        parent.addView(sharedGraphView);

        // Add stats below graph
        PremiumElevationGraphView.ElevationStats stats = sharedGraphView.getStats();
        if (stats != null) {
            addSpacing(parent, context, 8);

            LinearLayout statsRow = new LinearLayout(context);
            statsRow.setOrientation(LinearLayout.HORIZONTAL);
            statsRow.setWeightSum(2f);

            // Gain/Loss
            LinearLayout gainLossBox = createStatBox(context, "↗ Gain / ↘ Loss",
                    String.format(Locale.US, "%.0fm / %.0fm", stats.elevationGain, stats.elevationLoss));
            statsRow.addView(gainLossBox);

            // Max/Min
            LinearLayout maxMinBox = createStatBox(context, "Max / Min",
                    String.format(Locale.US, "%.0fm / %.0fm", stats.maxElevation, stats.minElevation));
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
        LinearLayout content = new LinearLayout(context
        );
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
        sectionTitle.setText("🏔 Elevation Analysis");
        sectionTitle.setTextSize(16f);
        sectionTitle.setTypeface(Typeface.DEFAULT_BOLD);
        sectionTitle.setTextColor(TEXT_COLOR);
        content.addView(sectionTitle);

        addSpacing(content, context, 12);

        List<GeoPoint> points = polylineResult.getPoints();

        boolean hasElevation = false;
        if (points != null && points.size() >= 2) {
            for (GeoPoint p : points) {
                if (p.getAltitude() != 0.0) {
                    hasElevation = true;
                    break;
                }
            }
        }

        if (!hasElevation) {
            // Show loading message
            TextView loading = new TextView(context);
            loading.setText("⏳ Fetching elevation data...");
            loading.setTextSize(14f);
            loading.setTextColor(Color.parseColor("#666666"));
            content.addView(loading);

            card.addView(content);
            return card;
        }

        // Calculate slopes using SlopeUtils (centralized slope calculation)
        double maxSlope = -1.0;
        double avgSlope = -1.0;

        if (points != null && points.size() >= 2) {
            try {
                // Use SlopeUtils for consistent slope calculation
                double[] slopes = SlopeUtils.calculateSlopes(points);
                avgSlope = slopes[0];  // avgSlope is at index 0
                maxSlope = slopes[1];  // maxSlope is at index 1

                Log.d("SlopeCard", "✓ Calculated slopes: avgSlope=" + avgSlope + "%, maxSlope=" + maxSlope + "%");
            } catch (Exception e) {
                Log.e("SlopeCard", "✗ Error calculating slopes", e);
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
            maxSlopeValue.setText(String.format(Locale.US, "%.1f%%", maxSlope));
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
            avgSlopeValue.setText(String.format(Locale.US, "%.1f%%", avgSlope));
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
                weatherCalc.getCurrentWeatherCondition().isMuddy()) {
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

    private static LinearLayout createTireRecommendationCard(Context context, PolylineResult polylineResult,
                                                             WeatherAwareScoreCalculator weatherCalc) {
        LinearLayout card = createCard(context);
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        TextView sectionTitle = new TextView(context);
        sectionTitle.setText("🚴 Tire Recommendation");
        sectionTitle.setTextSize(16f);
        sectionTitle.setTypeface(Typeface.DEFAULT_BOLD);
        sectionTitle.setTextColor(TEXT_COLOR);
        content.addView(sectionTitle);

        addSpacing(content, context, 12);

        // Generate recommendation
        double msi = 0.0;
        boolean hasWeather = false;

        if (weatherCalc != null && weatherCalc instanceof MudAwareScoreCalculator) {
            MudAwareScoreCalculator mudCalc = (MudAwareScoreCalculator) weatherCalc;
            hasWeather = weatherCalc.hasWeatherData();

            // Try to get cached mud analysis for this road
            if (polylineResult.getPoints() != null && !polylineResult.getPoints().isEmpty()) {
                List<GeoPoint> points = polylineResult.getPoints();
                GeoPoint midpoint = points.get(points.size() / 2);

                MudIndexCalculator.MudAnalysis cachedAnalysis = mudCalc.getCachedMudAnalysis(midpoint);
                if (cachedAnalysis != null) {
                    msi = cachedAnalysis.mudSusceptibilityIndex;
                    Log.d("TireCard", String.format("Using cached MSI: %.2f", msi));
                } else if (weatherCalc.getCurrentWeatherCondition().isMuddy()) {
                    // Fallback: if muddy but no cached analysis, use moderate MSI
                    msi = 0.5;
                    Log.d("TireCard", "No cached MSI, using fallback for muddy conditions: 0.5");
                }
            }
        }

        double maxSlope = calculateMaxSlope(polylineResult.getPoints());
        double lengthKm = calculateTotalDistance(polylineResult.getPoints()) / 1000.0;

        TireRecommendationEngine.TireRecommendation tireRec =
                TireRecommendationEngine.generateRecommendation(
                        polylineResult.getTags(),
                        msi,
                        maxSlope,
                        lengthKm,
                        hasWeather
                );

        // Display primary recommendation with icon
        LinearLayout primaryBox = new LinearLayout(context);
        primaryBox.setOrientation(LinearLayout.VERTICAL);
        primaryBox.setPadding(dpToPx(context, 12), dpToPx(context, 12),
                dpToPx(context, 12), dpToPx(context, 12));

        GradientDrawable primaryBg = new GradientDrawable();
        primaryBg.setColor(Color.parseColor("#E8F5E9")); // Light green
        primaryBg.setCornerRadius(dpToPx(context, 8));
        primaryBg.setStroke(dpToPx(context, 2), Color.parseColor("#4CAF50"));
        primaryBox.setBackground(primaryBg);

        TextView primaryText = new TextView(context);
        primaryText.setText(tireRec.primaryRecommendation);
        primaryText.setTextSize(14f);
        primaryText.setTextColor(Color.parseColor("#2E7D32"));
        primaryText.setTypeface(Typeface.DEFAULT_BOLD);
        primaryBox.addView(primaryText);

        content.addView(primaryBox);

        addSpacing(content, context, 12);

        // Width section
        addTireDetailSection(context, content, "📏 Width", tireRec.widthRecommendation);

        // Tread section
        addTireDetailSection(context, content, "🔧 Tread Pattern", tireRec.treadRecommendation);

        // Casing section
        addTireDetailSection(context, content, "🛡️ Casing", tireRec.casingRecommendation);

        // Warning if present
        if (tireRec.warningMessage != null && !tireRec.warningMessage.isEmpty()) {
            addSpacing(content, context, 12);

            LinearLayout warningBox = new LinearLayout(context);
            warningBox.setOrientation(LinearLayout.VERTICAL);
            warningBox.setPadding(dpToPx(context, 12), dpToPx(context, 12),
                    dpToPx(context, 12), dpToPx(context, 12));

            GradientDrawable warningBg = new GradientDrawable();
            warningBg.setColor(Color.parseColor("#FFF3E0")); // Light orange
            warningBg.setCornerRadius(dpToPx(context, 8));
            warningBg.setStroke(dpToPx(context, 2), Color.parseColor("#FF9800"));
            warningBox.setBackground(warningBg);

            TextView warningText = new TextView(context);
            warningText.setText(tireRec.warningMessage);
            warningText.setTextSize(12f);
            warningText.setTextColor(Color.parseColor("#E65100"));
            warningBox.addView(warningText);

            content.addView(warningBox);
        }

        addSpacing(content, context, 12);

        // "View Full Report" button
        Button fullReportBtn = createModernButton(context, "📋 View Full Tire Guide", false);
        fullReportBtn.setOnClickListener(v -> {
            showFullTireReport(context, tireRec);
        });
        content.addView(fullReportBtn);

        // Confidence indicator
        addSpacing(content, context, 8);
        TextView confidenceText = new TextView(context);
        confidenceText.setText(String.format(Locale.US,
                "Confidence: %d%% (based on road data quality)",
                tireRec.confidenceScore));
        confidenceText.setTextSize(11f);
        confidenceText.setTextColor(Color.parseColor("#666666"));
        confidenceText.setGravity(Gravity.CENTER);
        content.addView(confidenceText);

        card.addView(content);
        return card;
    }

    /**
     * Helper method to add tire detail sections
     */
    private static void addTireDetailSection(Context context, LinearLayout parent,
                                             String title, String content) {
        addSpacing(parent, context, 8);

        TextView titleView = new TextView(context);
        titleView.setText(title);
        titleView.setTextSize(13f);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setTextColor(Color.parseColor("#555555"));
        parent.addView(titleView);

        addSpacing(parent, context, 4);

        TextView contentView = new TextView(context);
        contentView.setText(content);
        contentView.setTextSize(12f);
        contentView.setTextColor(Color.parseColor("#666666"));
        contentView.setLineSpacing(dpToPx(context, 2), 1.0f);
        parent.addView(contentView);
    }

    /**
     * Show full tire recommendation report in a dialog
     */
    private static void showFullTireReport(Context context,
                                           TireRecommendationEngine.TireRecommendation rec) {
        android.app.AlertDialog.Builder builder = new android.app.AlertDialog.Builder(context);

        ScrollView scrollView = new ScrollView(context);
        TextView reportText = new TextView(context);
        reportText.setText(rec.getFullReport());
        reportText.setTextSize(12f);
        reportText.setTextColor(Color.parseColor("#333333"));
        reportText.setTypeface(Typeface.MONOSPACE);
        reportText.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));
        reportText.setLineSpacing(dpToPx(context, 4), 1.0f);

        scrollView.addView(reportText);

        builder.setTitle("Complete Tire Guide")
                .setView(scrollView)
                .setPositiveButton("Close", null)
                .setNeutralButton("Share", (dialog, which) -> {
                    // Share functionality
                    android.content.Intent shareIntent = new android.content.Intent(android.content.Intent.ACTION_SEND);
                    shareIntent.setType("text/plain");
                    shareIntent.putExtra(android.content.Intent.EXTRA_SUBJECT, "Tire Recommendation");
                    shareIntent.putExtra(android.content.Intent.EXTRA_TEXT, rec.getFullReport());
                    context.startActivity(android.content.Intent.createChooser(shareIntent, "Share via"));
                })
                .show();
    }

    /**
     * Calculate maximum slope from points (helper method)
     */
    private static double calculateMaxSlope(List<GeoPoint> points) {
        if (points == null || points.size() < 2) return 0.0;

        double maxSlope = 0.0;

        for (int i = 1; i < points.size(); i++) {
            GeoPoint p1 = points.get(i - 1);
            GeoPoint p2 = points.get(i);

            double elevationDiff = Math.abs(p2.getAltitude() - p1.getAltitude());
            double horizontalDist = calculateDistance(p1, p2);

            if (horizontalDist > 10.0) { // Ignore very short segments
                double slope = (elevationDiff / horizontalDist) * 100.0;
                maxSlope = Math.max(maxSlope, slope);
            }
        }

        return maxSlope;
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

    // Callback interface for elevation data
    interface ElevationDataCallback {
        void onElevationDataReceived(List<GeoPoint> points);
    }
}