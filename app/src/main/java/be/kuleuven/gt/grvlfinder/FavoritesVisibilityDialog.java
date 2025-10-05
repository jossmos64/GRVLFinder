package be.kuleuven.gt.grvlfinder;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.CheckedTextView;
import android.widget.ListView;

import java.util.List;

public class FavoritesVisibilityDialog {

    public interface VisibilityCallback {
        void onVisibilityChanged();
    }

    /**
     * Show modern dialog to manage visibility of favorite segments
     */
    public static void show(Context context, FavoriteSegmentManager manager, VisibilityCallback callback) {
        List<FavoriteSegment> segments = manager.getAllSegments();

        if (segments == null || segments.isEmpty()) {
            new AlertDialog.Builder(context)
                    .setTitle("No Favorites Yet")
                    .setMessage("You haven't saved any favorite segments yet.\n\n" +
                            "Save some favorites first to manage their visibility!")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle("👁️ Show/Hide Favorites");

        // Create custom view with checkboxes
        View headerView = LayoutInflater.from(context).inflate(
                android.R.layout.simple_list_item_multiple_choice, null);
        CheckedTextView showAllCheckbox = headerView.findViewById(android.R.id.text1);
        showAllCheckbox.setText("Toggle All");
        showAllCheckbox.setTextSize(16);
        showAllCheckbox.setTypeface(null, Typeface.BOLD);
        showAllCheckbox.setPadding(40, 30, 40, 30);

        // Check if all are currently visible
        boolean allVisible = true;
        for (FavoriteSegment seg : segments) {
            if (!manager.isSegmentVisible(seg.getId())) {
                allVisible = false;
                break;
            }
        }
        showAllCheckbox.setChecked(allVisible);

        SegmentVisibilityAdapter adapter = new SegmentVisibilityAdapter(context, segments, manager);
        ListView listView = new ListView(context);
        listView.addHeaderView(headerView);
        listView.setAdapter(adapter);
        listView.setDividerHeight(1);

        // Handle "Toggle All" checkbox
        showAllCheckbox.setOnClickListener(v -> {
            boolean isChecked = !showAllCheckbox.isChecked();
            showAllCheckbox.setChecked(isChecked);
            manager.setAllSegmentsVisibility(isChecked);
            adapter.notifyDataSetChanged();
            if (callback != null) callback.onVisibilityChanged();
        });

        // Handle individual checkboxes
        listView.setOnItemClickListener((parent, view, position, id) -> {
            if (position == 0) return; // Skip header

            int segmentIndex = position - 1;
            FavoriteSegment segment = segments.get(segmentIndex);
            boolean currentVisibility = manager.isSegmentVisible(segment.getId());

            manager.setSegmentVisibility(segment.getId(), !currentVisibility);
            adapter.notifyDataSetChanged();

            // Update "Toggle All" checkbox
            boolean allNowVisible = true;
            for (FavoriteSegment seg : segments) {
                if (!manager.isSegmentVisible(seg.getId())) {
                    allNowVisible = false;
                    break;
                }
            }
            showAllCheckbox.setChecked(allNowVisible);

            if (callback != null) callback.onVisibilityChanged();
        });

        builder.setView(listView);
        builder.setPositiveButton("✓ Done", null);
        builder.show();
    }

    private static class SegmentVisibilityAdapter extends ArrayAdapter<FavoriteSegment> {
        private Context context;
        private List<FavoriteSegment> segments;
        private FavoriteSegmentManager manager;

        public SegmentVisibilityAdapter(Context context, List<FavoriteSegment> segments,
                                        FavoriteSegmentManager manager) {
            super(context, android.R.layout.simple_list_item_multiple_choice, segments);
            this.context = context;
            this.segments = segments;
            this.manager = manager;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(context).inflate(
                        android.R.layout.simple_list_item_multiple_choice, parent, false);
            }

            FavoriteSegment segment = segments.get(position);
            CheckedTextView checkedTextView = convertView.findViewById(android.R.id.text1);

            boolean isVisible = manager.isSegmentVisible(segment.getId());

            checkedTextView.setText((isVisible ? "👁️ " : "🔒 ") + segment.getName());
            checkedTextView.setChecked(isVisible);
            checkedTextView.setTextSize(16);
            checkedTextView.setPadding(40, 25, 40, 25);

            if (isVisible) {
                checkedTextView.setTextColor(Color.parseColor("#9370DB"));
            } else {
                checkedTextView.setTextColor(Color.GRAY);
            }

            return convertView;
        }
    }
}