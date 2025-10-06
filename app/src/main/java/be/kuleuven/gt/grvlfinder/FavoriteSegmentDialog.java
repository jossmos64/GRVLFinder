package be.kuleuven.gt.grvlfinder;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class FavoriteSegmentDialog {

    private static final int BG_COLOR = Color.parseColor("#f2ead7");
    private static final int TEXT_COLOR = Color.parseColor("#475e41");
    private static final int ACCENT_COLOR = Color.parseColor("#d0b58a");
    private static final int CARD_BG = Color.WHITE;

    public interface SegmentActionCallback {
        void onRename(String newName);
        void onDelete();
        void onExport();
        void onManageVisibility();
    }

    public static void show(Context context, FavoriteSegment segment, SegmentActionCallback callback) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        ScrollView scroll = new ScrollView(context);
        scroll.setBackgroundColor(BG_COLOR);

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dpToPx(context, 24), dpToPx(context, 24),
                dpToPx(context, 24), dpToPx(context, 24));

        // Header
        TextView icon = new TextView(context);
        icon.setText("📍");
        icon.setTextSize(48f);
        icon.setGravity(Gravity.CENTER);
        container.addView(icon);

        TextView title = new TextView(context);
        title.setText(segment.getName());
        title.setTextSize(22f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(TEXT_COLOR);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dpToPx(context, 8), 0, 0);
        container.addView(title);

        // Calculate segment metrics
        double totalDistance = 0;
        java.util.List<org.osmdroid.util.GeoPoint> points = segment.getPoints();
        for (int i = 1; i < points.size(); i++) {
            totalDistance += points.get(i-1).distanceToAsDouble(points.get(i));
        }

        // Info card
        LinearLayout infoCard = createCard(context);
        LinearLayout infoContent = new LinearLayout(context);
        infoContent.setOrientation(LinearLayout.VERTICAL);
        infoContent.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        addInfoRow(context, infoContent, "📏 Distance",
                String.format(Locale.US, "%.2f km", totalDistance / 1000.0));
        addInfoRow(context, infoContent, "📍 Points", String.valueOf(points.size()));
        addInfoRow(context, infoContent, "📅 Saved",
                new SimpleDateFormat("MMM dd, yyyy", Locale.US).format(new Date(segment.getTimestamp())));

        infoCard.addView(infoContent);

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.topMargin = dpToPx(context, 16);
        container.addView(infoCard, cardParams);

        // Action buttons
        addSpacing(container, context, 24);

        Button renameBtn = createButton(context, "✏️ Rename", false);
        renameBtn.setOnClickListener(v -> {
            dialog.dismiss();
            showRenameDialog(context, segment.getName(), callback);
        });
        addButtonWithMargin(container, context, renameBtn);

        Button exportBtn = createButton(context, "📤 Export", false);
        exportBtn.setOnClickListener(v -> {
            dialog.dismiss();
            if (callback != null) callback.onExport();
        });
        addButtonWithMargin(container, context, exportBtn);

        Button visibilityBtn = createButton(context, "👁️ Manage Visibility", false);
        visibilityBtn.setOnClickListener(v -> {
            dialog.dismiss();
            if (callback != null) callback.onManageVisibility();
        });
        addButtonWithMargin(container, context, visibilityBtn);

        Button deleteBtn = createDangerButton(context, "🗑️ Delete");
        deleteBtn.setOnClickListener(v -> {
            dialog.dismiss();
            showDeleteConfirmation(context, segment.getName(), callback);
        });
        addButtonWithMargin(container, context, deleteBtn);

        addSpacing(container, context, 16);

        Button closeBtn = createButton(context, "Close", false);
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        addButtonWithMargin(container, context, closeBtn);

        scroll.addView(container);
        dialog.setContentView(scroll);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
    }

    public static void showManageFavoritesDialog(Context context, FavoriteSegmentManager manager) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(BG_COLOR);
        container.setPadding(dpToPx(context, 24), dpToPx(context, 24),
                dpToPx(context, 24), dpToPx(context, 24));

        TextView icon = new TextView(context);
        icon.setText("⚙️");
        icon.setTextSize(48f);
        icon.setGravity(Gravity.CENTER);
        container.addView(icon);

        TextView title = new TextView(context);
        title.setText("Manage Favorites");
        title.setTextSize(22f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(TEXT_COLOR);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dpToPx(context, 8), 0, 0);
        container.addView(title);

        addSpacing(container, context, 24);

        Button visibilityBtn = createButton(context, "👁️ Show/Hide Favorites", true);
        visibilityBtn.setOnClickListener(v -> {
            dialog.dismiss();
            FavoritesVisibilityDialog.show(context, manager, () -> {});
        });
        addButtonWithMargin(container, context, visibilityBtn);

        Button viewAllBtn = createButton(context, "📋 View All Favorites", false);
        viewAllBtn.setOnClickListener(v -> {
            dialog.dismiss();
            java.util.List<FavoriteSegment> segments = manager.getAllSegments();
            FavoriteSegmentsListDialog.show(context, segments, segment -> {
                show(context, segment, createCallbackForSegment(context, manager, segment));
            });
        });
        addButtonWithMargin(container, context, viewAllBtn);

        Button refreshBtn = createButton(context, "🔄 Refresh Display", false);
        refreshBtn.setOnClickListener(v -> {
            manager.refreshSegments();
            android.widget.Toast.makeText(context, "Favorites refreshed",
                    android.widget.Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        });
        addButtonWithMargin(container, context, refreshBtn);

        addSpacing(container, context, 16);

        Button closeBtn = createButton(context, "Close", false);
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        addButtonWithMargin(container, context, closeBtn);

        dialog.setContentView(container);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
    }

    private static SegmentActionCallback createCallbackForSegment(Context context,
                                                                  FavoriteSegmentManager manager,
                                                                  FavoriteSegment segment) {
        return new SegmentActionCallback() {
            @Override
            public void onRename(String newName) {
                manager.renameSegment(segment.getId(), newName);
                android.widget.Toast.makeText(context, "Segment renamed",
                        android.widget.Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onDelete() {
                manager.deleteSegment(segment.getId(),
                        new FavoriteSegmentManager.DeleteCallback() {
                            @Override
                            public void onSuccess(String message) {
                                android.widget.Toast.makeText(context, message,
                                        android.widget.Toast.LENGTH_SHORT).show();
                            }

                            @Override
                            public void onError(String error) {
                                android.widget.Toast.makeText(context, error,
                                        android.widget.Toast.LENGTH_SHORT).show();
                            }
                        });
            }

            @Override
            public void onExport() {}

            @Override
            public void onManageVisibility() {
                showManageFavoritesDialog(context, manager);
            }
        };
    }

    private static void showRenameDialog(Context context, String currentName, SegmentActionCallback callback) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(BG_COLOR);
        container.setPadding(dpToPx(context, 24), dpToPx(context, 24),
                dpToPx(context, 24), dpToPx(context, 24));

        TextView title = new TextView(context);
        title.setText("✏️ Rename Segment");
        title.setTextSize(20f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(TEXT_COLOR);
        title.setGravity(Gravity.CENTER);
        container.addView(title);

        addSpacing(container, context, 16);

        final EditText input = createEditText(context);
        input.setText(currentName);
        input.setSelectAllOnFocus(true);
        container.addView(input);

        addSpacing(container, context, 24);

        LinearLayout buttonLayout = new LinearLayout(context);
        buttonLayout.setOrientation(LinearLayout.HORIZONTAL);
        buttonLayout.setWeightSum(2f);

        Button cancelBtn = createButton(context, "Cancel", false);
        cancelBtn.setOnClickListener(v -> dialog.dismiss());

        Button saveBtn = createButton(context, "💾 Save", true);
        saveBtn.setOnClickListener(v -> {
            String newName = input.getText().toString().trim();
            if (!newName.isEmpty() && callback != null) {
                callback.onRename(newName);
                dialog.dismiss();
            }
        });

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        btnParams.setMargins(dpToPx(context, 4), 0, dpToPx(context, 4), 0);

        buttonLayout.addView(cancelBtn, btnParams);
        buttonLayout.addView(saveBtn, btnParams);
        container.addView(buttonLayout);

        dialog.setContentView(container);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();

        input.requestFocus();
        android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.showSoftInput(input, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private static void showDeleteConfirmation(Context context, String segmentName, SegmentActionCallback callback) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(BG_COLOR);
        container.setPadding(dpToPx(context, 24), dpToPx(context, 24),
                dpToPx(context, 24), dpToPx(context, 24));

        TextView icon = new TextView(context);
        icon.setText("⚠️");
        icon.setTextSize(48f);
        icon.setGravity(Gravity.CENTER);
        container.addView(icon);

        TextView title = new TextView(context);
        title.setText("Delete Segment?");
        title.setTextSize(20f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(TEXT_COLOR);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dpToPx(context, 8), 0, 0);
        container.addView(title);

        TextView message = new TextView(context);
        message.setText("Are you sure you want to delete:\n\n\"" + segmentName +
                "\"\n\nThis action cannot be undone.");
        message.setTextSize(14f);
        message.setTextColor(Color.parseColor("#666666"));
        message.setGravity(Gravity.CENTER);
        message.setPadding(dpToPx(context, 16), dpToPx(context, 12),
                dpToPx(context, 16), dpToPx(context, 12));
        container.addView(message);

        addSpacing(container, context, 24);

        Button deleteBtn = createDangerButton(context, "🗑️ Delete");
        deleteBtn.setOnClickListener(v -> {
            if (callback != null) callback.onDelete();
            dialog.dismiss();
        });
        addButtonWithMargin(container, context, deleteBtn);

        Button cancelBtn = createButton(context, "Cancel", false);
        cancelBtn.setOnClickListener(v -> dialog.dismiss());
        addButtonWithMargin(container, context, cancelBtn);

        dialog.setContentView(container);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
    }

    // Helper methods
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

    private static void addInfoRow(Context context, LinearLayout parent, String label, String value) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dpToPx(context, 4), 0, dpToPx(context, 4));

        TextView labelView = new TextView(context);
        labelView.setText(label);
        labelView.setTextSize(14f);
        labelView.setTextColor(Color.parseColor("#666666"));
        labelView.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView valueView = new TextView(context);
        valueView.setText(value);
        valueView.setTextSize(14f);
        valueView.setTypeface(Typeface.DEFAULT_BOLD);
        valueView.setTextColor(TEXT_COLOR);
        valueView.setGravity(Gravity.END);

        row.addView(labelView);
        row.addView(valueView);
        parent.addView(row);
    }

    private static EditText createEditText(Context context) {
        EditText editText = new EditText(context);
        editText.setTextSize(16f);
        editText.setTextColor(TEXT_COLOR);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD_BG);
        bg.setCornerRadius(dpToPx(context, 8));
        bg.setStroke(dpToPx(context, 2), ACCENT_COLOR);
        editText.setBackground(bg);

        editText.setPadding(dpToPx(context, 16), dpToPx(context, 12),
                dpToPx(context, 16), dpToPx(context, 12));

        return editText;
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

    private static Button createDangerButton(Context context, String text) {
        Button button = new Button(context);
        button.setText(text);
        button.setTextSize(15f);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setAllCaps(false);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#DC143C"));
        bg.setCornerRadius(dpToPx(context, 12));

        button.setBackground(bg);
        button.setTextColor(Color.WHITE);
        button.setPadding(dpToPx(context, 20), dpToPx(context, 14),
                dpToPx(context, 20), dpToPx(context, 14));

        return button;
    }

    private static void addButtonWithMargin(LinearLayout parent, Context context, Button button) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dpToPx(context, 8);
        parent.addView(button, params);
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