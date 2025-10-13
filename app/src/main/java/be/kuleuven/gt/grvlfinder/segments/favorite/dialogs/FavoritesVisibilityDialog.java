package be.kuleuven.gt.grvlfinder.segments.favorite.dialogs;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import java.util.List;

import be.kuleuven.gt.grvlfinder.R;
import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteSegment;
import be.kuleuven.gt.grvlfinder.segments.favorite.managers.FavoriteSegmentManager;

public class FavoritesVisibilityDialog {

    private static final int ACCENT_COLOR = Color.parseColor("#d0b58a");

    public interface VisibilityCallback {
        void onVisibilityChanged();
    }

    public static void show(Context context, FavoriteSegmentManager manager, VisibilityCallback callback) {
        List<FavoriteSegment> segments = manager.getAllSegments();

        if (segments == null || segments.isEmpty()) {
            showEmptyDialog(context);
            return;
        }

        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        View view = LayoutInflater.from(context).inflate(R.layout.dialog_visibility_list, null);

        // Setup ListView
        ListView listView = view.findViewById(R.id.list_visibility);
        SegmentVisibilityAdapter adapter = new SegmentVisibilityAdapter(context, segments, manager);
        listView.setAdapter(adapter);

        listView.setOnItemClickListener((parent, itemView, position, id) -> {
            FavoriteSegment segment = segments.get(position);
            boolean currentVisibility = manager.isSegmentVisible(segment.getId());
            manager.setSegmentVisibility(segment.getId(), !currentVisibility);
            adapter.notifyDataSetChanged();
            if (callback != null) callback.onVisibilityChanged();
        });

        // Setup buttons
        view.findViewById(R.id.btn_hide_all).setOnClickListener(v -> {
            manager.setAllSegmentsVisibility(false);
            adapter.notifyDataSetChanged();
            if (callback != null) callback.onVisibilityChanged();
        });

        view.findViewById(R.id.btn_show_all).setOnClickListener(v -> {
            manager.setAllSegmentsVisibility(true);
            adapter.notifyDataSetChanged();
            if (callback != null) callback.onVisibilityChanged();
        });

        view.findViewById(R.id.btn_close).setOnClickListener(v -> dialog.dismiss());

        dialog.setContentView(view);
        setupDialogWindow(dialog, true);
        dialog.show();
    }

    private static void showEmptyDialog(Context context) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        View view = LayoutInflater.from(context).inflate(R.layout.dialog_empty_visibility, null);

        view.findViewById(R.id.btn_ok).setOnClickListener(v -> dialog.dismiss());

        dialog.setContentView(view);
        setupDialogWindow(dialog, false);
        dialog.show();
    }

    private static class SegmentVisibilityAdapter extends ArrayAdapter<FavoriteSegment> {
        private Context context;
        private List<FavoriteSegment> segments;
        private FavoriteSegmentManager manager;

        public SegmentVisibilityAdapter(Context context, List<FavoriteSegment> segments,
                                        FavoriteSegmentManager manager) {
            super(context, 0, segments);
            this.context = context;
            this.segments = segments;
            this.manager = manager;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(context)
                        .inflate(R.layout.list_item_visibility, parent, false);
            }

            FavoriteSegment segment = segments.get(position);
            boolean isVisible = manager.isSegmentVisible(segment.getId());

            TextView checkbox = convertView.findViewById(R.id.checkbox);
            TextView nameView = convertView.findViewById(R.id.segment_name);

            // Update checkbox
            checkbox.setText(isVisible ? "☑" : "☐");
            checkbox.setTextColor(isVisible ? ACCENT_COLOR : Color.parseColor("#999999"));

            // Update name
            nameView.setText((isVisible ? "👁️ " : "🔒 ") + segment.getName());
            nameView.setTextColor(isVisible ? Color.parseColor("#9370DB") : Color.GRAY);

            return convertView;
        }
    }

    // Helper method
    private static void setupDialogWindow(Dialog dialog, boolean fullScreen) {
        Window window = dialog.getWindow();
        if (window != null) {
            if (fullScreen) {
                window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT);
            } else {
                window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
            }
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }
    }
}