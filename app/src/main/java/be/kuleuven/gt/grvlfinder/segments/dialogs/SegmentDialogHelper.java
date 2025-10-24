package be.kuleuven.gt.grvlfinder.segments.dialogs;

import android.content.Context;
import android.widget.Toast;

import be.kuleuven.gt.grvlfinder.category.CategoryManager;
import be.kuleuven.gt.grvlfinder.data_utils.GpxExporter;
import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteSegment;
import be.kuleuven.gt.grvlfinder.segments.favorite.dialogs.FavoriteSegmentDialog;
import be.kuleuven.gt.grvlfinder.segments.favorite.managers.FavoriteSegmentManager;

/**
 * Helper class to coordinate dialog interactions for segments.
 * Centralizes segment action handling and dialog creation.
 */
public class SegmentDialogHelper {
    private final Context context;
    private final FavoriteSegmentManager segmentManager;
    private final CategoryManager categoryManager;

    public SegmentDialogHelper(Context context,
                               FavoriteSegmentManager segmentManager,
                               CategoryManager categoryManager) {
        this.context = context;
        this.segmentManager = segmentManager;
        this.categoryManager = categoryManager;
    }

    /**
     * Show options dialog for a segment
     */
    public void showSegmentOptions(FavoriteSegment segment) {
        FavoriteSegmentDialog.show(context, segment, createSegmentCallback(segment));
    }

    /**
     * Show the manage favorites dialog
     */
    public void showManageFavoritesDialog() {
        FavoriteSegmentDialog.showManageFavoritesDialog(context, segmentManager);
    }

    /**
     * Create callback for segment actions
     */
    private FavoriteSegmentDialog.SegmentActionCallback createSegmentCallback(FavoriteSegment segment) {
        return new FavoriteSegmentDialog.SegmentActionCallback() {
            @Override
            public void onRename(String newName) {
                handleRename(segment, newName);
            }

            @Override
            public void onDelete() {
                handleDelete(segment);
            }

            @Override
            public void onExport() {
                handleExport(segment);
            }

            @Override
            public void onManageVisibility() {
                showManageFavoritesDialog();
            }
        };
    }

    /**
     * Handle segment rename
     */
    private void handleRename(FavoriteSegment segment, String newName) {
        segmentManager.renameSegment(segment.getId(), newName);
        Toast.makeText(context, "Segment renamed", Toast.LENGTH_SHORT).show();
    }

    /**
     * Handle segment deletion
     */
    private void handleDelete(FavoriteSegment segment) {
        segmentManager.deleteSegment(segment.getId(),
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

    /**
     * Handle segment export to GPX
     */
    private void handleExport(FavoriteSegment segment) {
        String filename = segment.getName()
                .replaceAll("[^a-zA-Z0-9_\\-]", "_") + ".gpx";

        GpxExporter.exportRouteWithElevation(
                context,
                segment.getPoints(),
                filename,
                new GpxExporter.ExportCallback() {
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
}