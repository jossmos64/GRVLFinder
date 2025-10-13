package be.kuleuven.gt.grvlfinder.category;

import android.app.Dialog;
import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

import be.kuleuven.gt.grvlfinder.R;
import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteCategory;
import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteSegment;
import be.kuleuven.gt.grvlfinder.segments.favorite.dialogs.FavoriteSegmentDialog;
import be.kuleuven.gt.grvlfinder.segments.favorite.managers.FavoriteSegmentManager;

public class CategorySegmentsDialog {

    public static void show(Context context,
                            FavoriteCategory category,
                            List<FavoriteSegment> segments,
                            CategoryManager categoryManager,
                            FavoriteSegmentManager segmentManager,
                            CategoryManagerDialog.CategoryActionCallback callback) {

        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_category_segments, null);
        dialog.setContentView(view);

        TextView titleView = view.findViewById(R.id.titleView);
        EditText searchBox = view.findViewById(R.id.searchBox);
        ListView listView = view.findViewById(R.id.segmentsList);
        Button closeBtn = view.findViewById(R.id.closeBtn);

        titleView.setText(category.getName() + " (" + segments.size() + ")");

        SegmentAdapter adapter = new SegmentAdapter(context, segments);
        listView.setAdapter(adapter);

        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void afterTextChanged(Editable s) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String q = s.toString().toLowerCase(Locale.US);
                List<FavoriteSegment> filtered = new ArrayList<>();
                for (FavoriteSegment seg : segments)
                    if (seg.getName().toLowerCase(Locale.US).contains(q))
                        filtered.add(seg);
                adapter.updateData(filtered.isEmpty() ? segments : filtered);
            }
        });

        listView.setOnItemClickListener((p, v, pos, id) -> {
            FavoriteSegment segment = adapter.getItem(pos);
            FavoriteSegmentDialog.show(context, segment, new FavoriteSegmentDialog.SegmentActionCallback() {
                @Override
                public void onRename(String newName) {
                    segmentManager.renameSegment(segment.getId(), newName);
                    adapter.notifyDataSetChanged();
                    Toast.makeText(context, "Segment renamed", Toast.LENGTH_SHORT).show();
                }

                @Override
                public void onDelete() {
                    segmentManager.deleteSegment(segment.getId(), new FavoriteSegmentManager.DeleteCallback() {
                        @Override
                        public void onSuccess(String msg) {
                            categoryManager.removeSegmentFromCategory(category.getId(), segment.getId());
                            segments.remove(segment);
                            adapter.updateData(segments);
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show();
                            if (callback != null) callback.onCategoryChanged();
                        }

                        @Override
                        public void onError(String err) {
                            Toast.makeText(context, err, Toast.LENGTH_SHORT).show();
                        }
                    });
                }

                @Override public void onExport() {}
                @Override public void onManageVisibility() {}
            });
        });

        closeBtn.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    // --- Adapter for ListView ---
    private static class SegmentAdapter extends ArrayAdapter<FavoriteSegment> {
        private final LayoutInflater inflater;
        private final List<FavoriteSegment> items;

        public SegmentAdapter(Context context, List<FavoriteSegment> segments) {
            super(context, 0, segments);
            inflater = LayoutInflater.from(context);
            items = new ArrayList<>(segments);
        }

        public void updateData(List<FavoriteSegment> newSegments) {
            clear();
            addAll(newSegments);
            notifyDataSetChanged();
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View v = convertView;
            if (v == null)
                v = inflater.inflate(android.R.layout.simple_list_item_2, parent, false);

            FavoriteSegment seg = getItem(position);
            TextView t1 = v.findViewById(android.R.id.text1);
            TextView t2 = v.findViewById(android.R.id.text2);

            t1.setText(seg.getName());
            t2.setText(formatSegmentInfo(seg));
            return v;
        }

        private String formatSegmentInfo(FavoriteSegment seg) {
            List<org.osmdroid.util.GeoPoint> pts = seg.getPoints();
            double dist = 0;
            for (int i = 1; i < pts.size(); i++)
                dist += pts.get(i - 1).distanceToAsDouble(pts.get(i));
            String date = new SimpleDateFormat("MMM dd", Locale.US)
                    .format(new Date(seg.getTimestamp()));
            return String.format(Locale.US, "📏 %.2f km • 📅 %s • 📍 %d pts",
                    dist / 1000.0, date, pts.size());
        }
    }
}
