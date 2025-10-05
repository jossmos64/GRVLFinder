package be.kuleuven.gt.grvlfinder;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class FavoriteSegmentsListDialog {

    public interface SelectCallback {
        void onSegmentSelected(FavoriteSegment segment);
    }

    /**
     * Show modern list of all favorite segments
     */
    public static void show(Context context, List<FavoriteSegment> segments,
                            SelectCallback callback) {
        if (segments == null || segments.isEmpty()) {
            new AlertDialog.Builder(context)
                    .setTitle("No Favorites Yet")
                    .setMessage("You haven't saved any favorite segments yet.\n\n" +
                            "Tap on roads or draw routes to save your favorites!\n\n" +
                            "Tip: Use the favorites button to get started.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(context);
        builder.setTitle(String.format("Favorite Segments (%d)", segments.size()));

        // Create custom adapter for the list
        SegmentAdapter adapter = new SegmentAdapter(context, segments);

        ListView listView = new ListView(context);
        listView.setAdapter(adapter);
        listView.setDividerHeight(2);
        listView.setPadding(0, 20, 0, 20);

        listView.setOnItemClickListener((parent, view, position, id) -> {
            if (callback != null) {
                callback.onSegmentSelected(segments.get(position));
            }
        });

        builder.setView(listView);
        builder.setNegativeButton("Close", null);
        builder.show();
    }

    private static class SegmentAdapter extends ArrayAdapter<FavoriteSegment> {
        private Context context;
        private List<FavoriteSegment> segments;

        public SegmentAdapter(Context context, List<FavoriteSegment> segments) {
            super(context, android.R.layout.simple_list_item_2, segments);
            this.context = context;
            this.segments = segments;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(context).inflate(
                        android.R.layout.simple_list_item_2, parent, false);
            }

            FavoriteSegment segment = segments.get(position);

            TextView text1 = convertView.findViewById(android.R.id.text1);
            TextView text2 = convertView.findViewById(android.R.id.text2);

            // Style the name
            text1.setText(segment.getName());
            text1.setTextSize(18);
            text1.setTypeface(null, Typeface.BOLD);
            text1.setTextColor(Color.parseColor("#9370DB"));

            // Calculate distance
            double totalDistance = 0;
            List<org.osmdroid.util.GeoPoint> points = segment.getPoints();
            for (int i = 1; i < points.size(); i++) {
                totalDistance += points.get(i-1).distanceToAsDouble(points.get(i));
            }

            String dateStr = new SimpleDateFormat("MMM dd", Locale.US)
                    .format(new Date(segment.getTimestamp()));

            // Style the details
            text2.setText(String.format(Locale.US, "📏 %.2f km  •  📅 %s  •  📍 %d points",
                    totalDistance / 1000.0, dateStr, points.size()));
            text2.setTextSize(14);
            text2.setTextColor(Color.GRAY);

            // Add some padding
            convertView.setPadding(20, 15, 20, 15);

            return convertView;
        }
    }
}