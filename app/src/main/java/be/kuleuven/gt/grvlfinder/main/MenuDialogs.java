package be.kuleuven.gt.grvlfinder.main;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import be.kuleuven.gt.grvlfinder.offline_maps.OfflineDataManager;

/**
 * Full control dialogs for offline settings
 */
public class MenuDialogs {

    // ==================== BIKE SETTINGS MENU ====================

    public interface BikeSettingsCallback {
        void onSelectBikeType();
        void onAdjustCriteria();
        void onMudAnalysis();
    }

    public static void showBikeSettingsMenu(Activity activity, BikeSettingsCallback callback) {
        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(Color.parseColor("#f2ead7"));
        container.setPadding(dpToPx(activity, 24), dpToPx(activity, 24),
                dpToPx(activity, 24), dpToPx(activity, 24));

        TextView header = new TextView(activity);
        header.setText("🚵‍♂️ Bike Settings");
        header.setTextSize(22f);
        header.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        header.setTextColor(Color.parseColor("#475e41"));
        header.setPadding(0, 0, 0, dpToPx(activity, 16));
        container.addView(header);

        Button bikeTypeBtn = createMenuButton(activity, "🚴 Select Bike Type");
        bikeTypeBtn.setOnClickListener(v -> {
            dialog.dismiss();
            callback.onSelectBikeType();
        });
        container.addView(bikeTypeBtn);

        Button criteriaBtn = createMenuButton(activity, "⚙️ Adjust Criteria");
        criteriaBtn.setOnClickListener(v -> {
            dialog.dismiss();
            callback.onAdjustCriteria();
        });
        container.addView(criteriaBtn);

        Button mudBtn = createMenuButton(activity, "🌧️ Mud Analysis");
        mudBtn.setOnClickListener(v -> {
            dialog.dismiss();
            callback.onMudAnalysis();
        });
        container.addView(mudBtn);

        Button closeBtn = createMenuButton(activity, "Close", true);
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        container.addView(closeBtn);

        dialog.setContentView(container);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }
        dialog.show();
    }

    // ==================== TOOLS MENU (WITH FULL OFFLINE CONTROL) ====================

    public interface ToolsCallback {
        void onGpxAnalyzer();
        void onDrawExplore();
        void onStreetView();
        void onWeather();
        void onManageOfflineMaps();
    }

    public static void showToolsMenu(Activity activity, ToolsCallback callback) {
        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(Color.parseColor("#f2ead7"));
        container.setPadding(dpToPx(activity, 24), dpToPx(activity, 24),
                dpToPx(activity, 24), dpToPx(activity, 24));

        TextView header = new TextView(activity);
        header.setText("🗺️ Tools");
        header.setTextSize(22f);
        header.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        header.setTextColor(Color.parseColor("#475e41"));
        header.setPadding(0, 0, 0, dpToPx(activity, 16));
        container.addView(header);

        // === OFFLINE SETTINGS CARD ===
        OfflineDataManager offlineDataManager = new OfflineDataManager(activity);
        LinearLayout offlineCard = createOfflineSettingsCard(activity, offlineDataManager);
        container.addView(offlineCard);

        addSpacing(container, dpToPx(activity, 8));

        // === MANAGE OFFLINE DATA BUTTON ===
        Button manageOfflineBtn = createMenuButton(activity, "📥 Manage Offline Data");
        manageOfflineBtn.setOnClickListener(v -> {
            dialog.dismiss();
            callback.onManageOfflineMaps();
        });
        container.addView(manageOfflineBtn);

        // === OTHER TOOLS ===
        Button gpxBtn = createMenuButton(activity, "📊 GPX Analyzer");
        gpxBtn.setOnClickListener(v -> {
            dialog.dismiss();
            callback.onGpxAnalyzer();
        });
        container.addView(gpxBtn);

        Button drawBtn = createMenuButton(activity, "✏️ Draw Route");
        drawBtn.setOnClickListener(v -> {
            dialog.dismiss();
            callback.onDrawExplore();
        });
        container.addView(drawBtn);

        Button streetViewBtn = createMenuButton(activity, "📸 Street View");
        streetViewBtn.setOnClickListener(v -> {
            dialog.dismiss();
            callback.onStreetView();
        });
        container.addView(streetViewBtn);

        Button weatherBtn = createMenuButton(activity, "☁️ Weather Info");
        weatherBtn.setOnClickListener(v -> {
            dialog.dismiss();
            callback.onWeather();
        });
        container.addView(weatherBtn);

        Button closeBtn = createMenuButton(activity, "Close", true);
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        container.addView(closeBtn);

        dialog.setContentView(container);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }
        dialog.show();
    }

    // ==================== HELP MENU ====================

    public interface HelpCallback {
        void onTutorial();
        void onDocumentation();
        void onTireGuide();
    }

    public static void showHelpMenu(Activity activity, HelpCallback callback) {
        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(Color.parseColor("#f2ead7"));
        container.setPadding(dpToPx(activity, 24), dpToPx(activity, 24),
                dpToPx(activity, 24), dpToPx(activity, 24));

        TextView header = new TextView(activity);
        header.setText("❓ Help");
        header.setTextSize(22f);
        header.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        header.setTextColor(Color.parseColor("#475e41"));
        header.setPadding(0, 0, 0, dpToPx(activity, 16));
        container.addView(header);

        Button tutorialBtn = createMenuButton(activity, "📚 Tutorial");
        tutorialBtn.setOnClickListener(v -> {
            dialog.dismiss();
            callback.onTutorial();
        });
        container.addView(tutorialBtn);

        Button docBtn = createMenuButton(activity, "📖 Documentation");
        docBtn.setOnClickListener(v -> {
            dialog.dismiss();
            callback.onDocumentation();
        });
        container.addView(docBtn);

        Button closeBtn = createMenuButton(activity, "Close", true);
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        container.addView(closeBtn);

        dialog.setContentView(container);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }
        dialog.show();
    }

    // ==================== OFFLINE SETTINGS CARD (FULL CONTROL) ====================

    private static LinearLayout createOfflineSettingsCard(Activity activity,
                                                          OfflineDataManager offlineDataManager) {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);

        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.WHITE);
        background.setCornerRadius(dpToPx(activity, 12));
        background.setStroke(dpToPx(activity, 2), Color.parseColor("#d0b58a"));
        card.setBackground(background);
        card.setPadding(dpToPx(activity, 16), dpToPx(activity, 12),
                dpToPx(activity, 16), dpToPx(activity, 12));

        // Title
        TextView title = new TextView(activity);
        title.setText("🗺️ Offline Mode");
        title.setTextSize(18f);
        title.setTextColor(Color.parseColor("#475e41"));
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleParams.setMargins(0, 0, 0, dpToPx(activity, 12));
        title.setLayoutParams(titleParams);
        card.addView(title);

        // === ROAD DATA TOGGLE ===
        LinearLayout roadDataRow = createToggleRow(activity, "🛣️ Road Data",
                offlineDataManager.shouldUseOfflineRoadData());
        Switch roadDataSwitch = (Switch) roadDataRow.getChildAt(1);

        TextView roadDataStatus = new TextView(activity);
        int roadRegions = offlineDataManager.getStatus().roadDataRegionsCount;
        if (roadRegions > 0) {
            roadDataStatus.setText(String.format("✅ %d regions available", roadRegions));
            roadDataStatus.setTextColor(Color.parseColor("#4CAF50"));
        } else {
            roadDataStatus.setText("⚠️ No offline data");
            roadDataStatus.setTextColor(Color.parseColor("#FF9800"));
        }
        roadDataStatus.setTextSize(12f);
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusParams.setMargins(dpToPx(activity, 4), dpToPx(activity, 4), 0, 0);
        roadDataStatus.setLayoutParams(statusParams);

        roadDataSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            offlineDataManager.setUseOfflineRoadData(isChecked);
            if (isChecked && roadRegions == 0) {
                Toast.makeText(activity, "⚠️ No offline road data downloaded yet",
                        Toast.LENGTH_LONG).show();
            } else if (isChecked) {
                Toast.makeText(activity, "✅ Using offline road data", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(activity, "Using online Overpass API", Toast.LENGTH_SHORT).show();
            }
        });

        card.addView(roadDataRow);
        card.addView(roadDataStatus);

        addSpacing(card, dpToPx(activity, 8));

        // === MAP TILES TOGGLE ===
        LinearLayout mapTilesRow = createToggleRow(activity, "🗺️ Map Tiles",
                offlineDataManager.isOfflineMode());
        Switch mapTilesSwitch = (Switch) mapTilesRow.getChildAt(1);

        TextView mapTilesStatus = new TextView(activity);
        long cacheSize = offlineDataManager.getTileCacheSize();
        int cachedTiles = offlineDataManager.getCachedTileCount();
        if (cachedTiles > 100) {
            mapTilesStatus.setText(String.format("✅ %,d tiles cached", cachedTiles));
            mapTilesStatus.setTextColor(Color.parseColor("#4CAF50"));
        } else {
            mapTilesStatus.setText("ℹ️ Browse map to cache tiles");
            mapTilesStatus.setTextColor(Color.parseColor("#999999"));
        }
        mapTilesStatus.setTextSize(12f);
        LinearLayout.LayoutParams mapStatusParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mapStatusParams.setMargins(dpToPx(activity, 4), dpToPx(activity, 4), 0, 0);
        mapTilesStatus.setLayoutParams(mapStatusParams);

        mapTilesSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            offlineDataManager.setOfflineMode(isChecked);
            if (isChecked && cachedTiles < 100) {
                Toast.makeText(activity,
                        "ℹ️ Offline mode enabled\nBrowse areas online first to cache tiles",
                        Toast.LENGTH_LONG).show();
            } else if (isChecked) {
                Toast.makeText(activity, "✅ Using cached map tiles only", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(activity, "Using online map tiles", Toast.LENGTH_SHORT).show();
            }
        });

        card.addView(mapTilesRow);
        card.addView(mapTilesStatus);

        // Info note
        addSpacing(card, dpToPx(activity, 12));
        TextView infoNote = new TextView(activity);
        infoNote.setText("💡 Road data enables offline \"Find Gravel\"\nMap tiles are cached automatically");
        infoNote.setTextSize(11f);
        infoNote.setTextColor(Color.parseColor("#666666"));
        infoNote.setTypeface(null, android.graphics.Typeface.ITALIC);
        card.addView(infoNote);

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(0, 0, 0, dpToPx(activity, 12));
        card.setLayoutParams(cardParams);

        return card;
    }

    /**
     * Create a toggle row (label + switch)
     */
    private static LinearLayout createToggleRow(Activity activity, String label, boolean checked) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView labelText = new TextView(activity);
        labelText.setText(label);
        labelText.setTextSize(15f);
        labelText.setTextColor(Color.parseColor("#475e41"));
        labelText.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        labelText.setLayoutParams(labelParams);
        row.addView(labelText);

        Switch toggle = new Switch(activity);
        toggle.setChecked(checked);
        row.addView(toggle);

        return row;
    }

    // ==================== HELPER METHODS ====================

    private static Button createMenuButton(Activity activity, String text) {
        return createMenuButton(activity, text, false);
    }

    private static Button createMenuButton(Activity activity, String text, boolean isClose) {
        Button button = new Button(activity);
        button.setText(text);
        button.setTextSize(16f);
        button.setTextColor(Color.WHITE);

        if (isClose) {
            button.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(
                            Color.parseColor("#999999")));
        } else {
            button.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(
                            Color.parseColor("#d0b58a")));
        }

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(0, 0, 0, dpToPx(activity, 12));
        button.setLayoutParams(params);

        return button;
    }

    private static void addSpacing(LinearLayout parent, int heightPx) {
        View spacer = new View(parent.getContext());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, heightPx);
        spacer.setLayoutParams(params);
        parent.addView(spacer);
    }

    private static int dpToPx(Activity activity, int dp) {
        float density = activity.getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}