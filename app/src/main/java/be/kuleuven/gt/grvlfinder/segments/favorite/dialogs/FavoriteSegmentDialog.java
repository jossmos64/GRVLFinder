package be.kuleuven.gt.grvlfinder.segments.favorite.dialogs;

import android.app.Dialog;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import be.kuleuven.gt.grvlfinder.R;
import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteSegment;
import be.kuleuven.gt.grvlfinder.segments.favorite.managers.FavoriteSegmentManager;

public class FavoriteSegmentDialog {

    public interface SegmentActionCallback {
        void onRename(String newName);
        void onDelete();
        void onExport();
        void onManageVisibility();
    }

    public static void show(Context context, FavoriteSegment segment, SegmentActionCallback callback) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        View view = LayoutInflater.from(context).inflate(R.layout.dialog_segment_details, null);

        // Set segment data
        TextView title = view.findViewById(R.id.title);
        title.setText(segment.getName());

        // Calculate and display metrics
        double totalDistance = calculateDistance(segment.getPoints());
        TextView valueDistance = view.findViewById(R.id.value_distance);
        valueDistance.setText(String.format(Locale.US, "%.2f km", totalDistance / 1000.0));

        TextView valuePoints = view.findViewById(R.id.value_points);
        valuePoints.setText(String.valueOf(segment.getPoints().size()));

        TextView valueSaved = view.findViewById(R.id.value_saved);
        valueSaved.setText(new SimpleDateFormat("MMM dd, yyyy", Locale.US)
                .format(new Date(segment.getTimestamp())));

        // Setup button listeners
        view.findViewById(R.id.btn_rename).setOnClickListener(v -> {
            dialog.dismiss();
            showRenameDialog(context, segment.getName(), callback);
        });

        view.findViewById(R.id.btn_export).setOnClickListener(v -> {
            dialog.dismiss();
            if (callback != null) callback.onExport();
        });

        view.findViewById(R.id.btn_visibility).setOnClickListener(v -> {
            dialog.dismiss();
            if (callback != null) callback.onManageVisibility();
        });

        view.findViewById(R.id.btn_delete).setOnClickListener(v -> {
            dialog.dismiss();
            showDeleteConfirmation(context, segment.getName(), callback);
        });

        view.findViewById(R.id.btn_close).setOnClickListener(v -> dialog.dismiss());

        dialog.setContentView(view);
        setupDialogWindow(dialog);
        dialog.show();
    }

    public static void showManageFavoritesDialog(Context context, FavoriteSegmentManager manager) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        View view = LayoutInflater.from(context).inflate(R.layout.dialog_manage_favorites, null);

        view.findViewById(R.id.btn_visibility).setOnClickListener(v -> {
            dialog.dismiss();
            FavoritesVisibilityDialog.show(context, manager, () -> {});
        });

        view.findViewById(R.id.btn_view_all).setOnClickListener(v -> {
            dialog.dismiss();
            List<FavoriteSegment> segments = manager.getAllSegments();
            FavoriteSegmentsListDialog.show(context, segments, segment -> {
                show(context, segment, createCallbackForSegment(context, manager, segment));
            });
        });

        view.findViewById(R.id.btn_refresh).setOnClickListener(v -> {
            manager.refreshSegments();
            Toast.makeText(context, "Favorites refreshed", Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        });

        view.findViewById(R.id.btn_close).setOnClickListener(v -> dialog.dismiss());

        dialog.setContentView(view);
        setupDialogWindow(dialog);
        dialog.show();
    }

    private static void showRenameDialog(Context context, String currentName, SegmentActionCallback callback) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        View view = LayoutInflater.from(context).inflate(R.layout.dialog_rename, null);

        EditText input = view.findViewById(R.id.input_name);
        input.setText(currentName);

        view.findViewById(R.id.btn_cancel).setOnClickListener(v -> dialog.dismiss());

        view.findViewById(R.id.btn_save).setOnClickListener(v -> {
            String newName = input.getText().toString().trim();
            if (!newName.isEmpty() && callback != null) {
                callback.onRename(newName);
                dialog.dismiss();
            }
        });

        dialog.setContentView(view);
        setupDialogWindow(dialog);
        dialog.show();

        // Show keyboard
        input.requestFocus();
        InputMethodManager imm = (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private static void showDeleteConfirmation(Context context, String segmentName, SegmentActionCallback callback) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        View view = LayoutInflater.from(context).inflate(R.layout.dialog_delete_confirmation, null);

        TextView message = view.findViewById(R.id.message);
        message.setText("Are you sure you want to delete:\n\n\"" + segmentName +
                "\"\n\nThis action cannot be undone.");

        view.findViewById(R.id.btn_delete).setOnClickListener(v -> {
            if (callback != null) callback.onDelete();
            dialog.dismiss();
        });

        view.findViewById(R.id.btn_cancel).setOnClickListener(v -> dialog.dismiss());

        dialog.setContentView(view);
        setupDialogWindow(dialog);
        dialog.show();
    }

    private static SegmentActionCallback createCallbackForSegment(Context context,
                                                                  FavoriteSegmentManager manager,
                                                                  FavoriteSegment segment) {
        return new SegmentActionCallback() {
            @Override
            public void onRename(String newName) {
                manager.renameSegment(segment.getId(), newName);
                Toast.makeText(context, "Segment renamed", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onDelete() {
                manager.deleteSegment(segment.getId(),
                        new FavoriteSegmentManager.DeleteCallback() {
                            @Override
                            public void onSuccess(String message) {
                                Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
                            }

                            @Override
                            public void onError(String error) {
                                Toast.makeText(context, error, Toast.LENGTH_SHORT).show();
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

    // Helper methods
    private static double calculateDistance(List<org.osmdroid.util.GeoPoint> points) {
        double totalDistance = 0;
        for (int i = 1; i < points.size(); i++) {
            totalDistance += points.get(i - 1).distanceToAsDouble(points.get(i));
        }
        return totalDistance;
    }

    private static void setupDialogWindow(Dialog dialog) {
        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }
    }
}