package be.kuleuven.gt.grvlfinder.segments.favorite.dialogs;

import android.app.Dialog;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import be.kuleuven.gt.grvlfinder.R;
import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteSegment;

public class FavoriteSegmentsListDialog {

    public interface SelectCallback {
        void onSegmentSelected(FavoriteSegment segment);
    }

    public static void show(Context context, List<FavoriteSegment> segments, SelectCallback callback) {
        if (segments == null || segments.isEmpty()) {
            showEmptyDialog(context);
            return;
        }

        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        View view = LayoutInflater.from(context).inflate(R.layout.dialog_segments_list, null);

        // Set header title
        TextView headerTitle = view.findViewById(R.id.header_title);
        headerTitle.setText(String.format("Favorite Segments (%d)", segments.size()));

        // Setup ListView
        ListView listView = view.findViewById(R.id.list_segments);
        SegmentAdapter adapter = new SegmentAdapter(context, segments);
        listView.setAdapter(adapter);

        listView.setOnItemClickListener((parent, itemView, position, id) -> {
            if (callback != null) {
                callback.onSegmentSelected(segments.get(position));
            }
        });

        // Setup close button
        view.findViewById(R.id.btn_close).setOnClickListener(v -> dialog.dismiss());

        dialog.setContentView(view);
        setupDialogWindow(dialog, true);
        dialog.show();
    }

    private static void showEmptyDialog(Context context) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        View view = LayoutInflater.from(context).inflate(R.layout.dialog_empty_favorites, null);

        view.findViewById(R.id.btn_ok).setOnClickListener(v -> dialog.dismiss());

        dialog.setContentView(view);
        setupDialogWindow(dialog, false);
        dialog.show();
    }

    private static class SegmentAdapter extends ArrayAdapter<FavoriteSegment> {
        private Context context;
        private List<FavoriteSegment> segments;

        public SegmentAdapter(Context context, List<FavoriteSegment> segments) {
            super(context, 0, segments);
            this.context = context;
            this.segments = segments;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(context)
                        .inflate(R.layout.list_item_segment, parent, false);
            }

            FavoriteSegment segment = segments.get(position);

            TextView nameView = convertView.findViewById(R.id.segment_name);
            TextView infoView = convertView.findViewById(R.id.segment_info);

            nameView.setText(segment.getName());

            // Calculate distance
            double totalDistance = calculateDistance(segment.getPoints());

            // Format date
            String dateStr = new SimpleDateFormat("MMM dd", Locale.US)
                    .format(new Date(segment.getTimestamp()));

            // Set info text
            infoView.setText(String.format(Locale.US,
                    "📏 %.2f km  •  📅 %s  •  📍 %d points",
                    totalDistance / 1000.0, dateStr, segment.getPoints().size()));

            return convertView;
        }
    }

    // Helper methods
    private static double calculateDistance(List<org.osmdroid.util.GeoPoint> points) {
        double totalDistance = 0;
        for (int i = 1; i < points.size(); i++) {
            totalDistance += points.get(i - 1).distanceToAsDouble(points.get(i));
        }
        return totalDistance;
    }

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