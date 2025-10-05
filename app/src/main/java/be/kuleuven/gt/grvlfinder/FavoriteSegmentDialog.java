package be.kuleuven.gt.grvlfinder;

import android.app.AlertDialog;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class FavoriteSegmentDialog {

    public interface SegmentActionCallback {
        void onRename(String newName);
        void onDelete();
        void onExport();
        void onManageVisibility();
    }

    /**
     * Show modern dialog with segment details and actions
     */
    public static void show(Context context, FavoriteSegment segment, SegmentActionCallback callback) {
        AlertDialog.Builder builder = new AlertDialog.Builder(context);

        // Calculate segment length
        double totalDistance = 0;
        java.util.List<org.osmdroid.util.GeoPoint> points = segment.getPoints();
        for (int i = 1; i < points.size(); i++) {
            totalDistance += points.get(i-1).distanceToAsDouble(points.get(i));
        }

        String message = String.format(Locale.US,
                "Distance: %.2f km\nPoints: %d\nSaved: %s",
                totalDistance / 1000.0,
                points.size(),
                new SimpleDateFormat("MMM dd, yyyy", Locale.US).format(new Date(segment.getTimestamp())));

        builder.setTitle(segment.getName())
                .setMessage(message);

        // Action buttons in modern style
        builder.setPositiveButton("✏️ Rename", (dialog, which) -> {
            showRenameDialog(context, segment.getName(), callback);
        });

        builder.setNeutralButton("📤 Export", (dialog, which) -> {
            if (callback != null) callback.onExport();
        });

        builder.setNegativeButton("🗑️ Delete", (dialog, which) -> {
            showDeleteConfirmation(context, segment.getName(), callback);
        });

        // Add manage visibility button as a custom action
        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(dialogInterface -> {
            Button neutralButton = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
            neutralButton.setOnLongClickListener(v -> {
                dialog.dismiss();
                if (callback != null) callback.onManageVisibility();
                return true;
            });
        });

        dialog.show();

        // Add hint for manage visibility
        if (callback != null) {
            android.widget.Toast.makeText(context,
                    "💡 Long press Export to manage all favorites visibility",
                    android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Show dialog to manage all favorites (called from anywhere)
     */
    public static void showManageFavoritesDialog(Context context, FavoriteSegmentManager manager) {
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle("⚙️ Manage Favorites");

        String[] options = {
                "👁️ Show/Hide Favorites",
                "📋 View All Favorites",
                "🔄 Refresh Display"
        };

        builder.setItems(options, (dialog, which) -> {
            switch (which) {
                case 0:
                    FavoritesVisibilityDialog.show(context, manager, () -> {
                        // Callback when visibility changes
                    });
                    break;
                case 1:
                    java.util.List<FavoriteSegment> segments = manager.getAllSegments();
                    FavoriteSegmentsListDialog.show(context, segments, segment -> {
                        show(context, segment, createCallbackForSegment(context, manager, segment));
                    });
                    break;
                case 2:
                    manager.refreshSegments();
                    android.widget.Toast.makeText(context, "Favorites refreshed",
                            android.widget.Toast.LENGTH_SHORT).show();
                    break;
            }
        });

        builder.setNegativeButton("Close", null);
        builder.show();
    }

    private static SegmentActionCallback createCallbackForSegment(Context context,
                                                                  FavoriteSegmentManager manager, FavoriteSegment segment) {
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
            public void onExport() {
                // Handled by manager
            }

            @Override
            public void onManageVisibility() {
                showManageFavoritesDialog(context, manager);
            }
        };
    }

    private static void showRenameDialog(Context context, String currentName, SegmentActionCallback callback) {
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle("✏️ Rename Segment");

        final EditText input = new EditText(context);
        input.setText(currentName);
        input.setSelectAllOnFocus(true);
        input.setPadding(50, 40, 50, 40);
        builder.setView(input);

        builder.setPositiveButton("💾 Save", (dialog, which) -> {
            String newName = input.getText().toString().trim();
            if (!newName.isEmpty() && callback != null) {
                callback.onRename(newName);
            }
        });

        builder.setNegativeButton("Cancel", null);

        AlertDialog dialog = builder.create();
        dialog.show();

        // Focus on input and show keyboard
        input.requestFocus();
        android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.showSoftInput(input, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private static void showDeleteConfirmation(Context context, String segmentName, SegmentActionCallback callback) {
        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle("⚠️ Delete Segment?");
        builder.setMessage("Are you sure you want to delete:\n\n\"" + segmentName +
                "\"\n\nThis action cannot be undone.");

        builder.setPositiveButton("🗑️ Delete", (dialog, which) -> {
            if (callback != null) callback.onDelete();
        });

        builder.setNegativeButton("Cancel", null);
        builder.show();
    }
}