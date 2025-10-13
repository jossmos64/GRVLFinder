package be.kuleuven.gt.grvlfinder.segments.dialogs;

import android.app.Dialog;
import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.*;

import java.util.*;

import be.kuleuven.gt.grvlfinder.category.CategoryManager;
import be.kuleuven.gt.grvlfinder.R;
import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteCategory;
import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteSegment;
import be.kuleuven.gt.grvlfinder.segments.favorite.managers.FavoriteSegmentManager;

public class AllSegmentsVisibilityDialog {

    public interface VisibilityCallback {
        void onVisibilityChanged();
    }

    public static void show(Context context,
                            FavoriteSegmentManager segmentManager,
                            CategoryManager categoryManager,
                            VisibilityCallback callback) {

        List<FavoriteSegment> allSegments = segmentManager.getAllSegments();
        if (allSegments.isEmpty()) {
            Toast.makeText(context, "No favorites yet", Toast.LENGTH_SHORT).show();
            return;
        }

        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        View root = LayoutInflater.from(context).inflate(R.layout.dialog_all_segments, null);
        dialog.setContentView(root);

        EditText etSearch = root.findViewById(R.id.etSearch);
        ListView lvSegments = root.findViewById(R.id.lvSegments);
        Button btnHideAll = root.findViewById(R.id.btnHideAll);
        Button btnShowAll = root.findViewById(R.id.btnShowAll);
        Button btnClose = root.findViewById(R.id.btnClose);

        // Segmentlijst voorbereiden
        Map<String, List<FavoriteSegment>> grouped = new HashMap<>();
        for (FavoriteSegment seg : allSegments) {
            FavoriteCategory cat = categoryManager.getCategoryForSegment(seg.getId());
            String name = (cat != null) ? cat.getName() : "Uncategorized";
            grouped.computeIfAbsent(name, k -> new ArrayList<>()).add(seg);
        }

        List<SegmentItem> items = new ArrayList<>();
        for (Map.Entry<String, List<FavoriteSegment>> entry : grouped.entrySet()) {
            items.add(new SegmentItem(entry.getKey(), true));
            for (FavoriteSegment seg : entry.getValue()) {
                items.add(new SegmentItem(seg, false));
            }
        }

        SegmentAdapter adapter = new SegmentAdapter(context, items, segmentManager);
        lvSegments.setAdapter(adapter);

        // Search functionaliteit
        etSearch.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            public void onTextChanged(CharSequence s, int st, int b, int c) {
                adapter.filter(s.toString());
            }
            public void afterTextChanged(Editable s) {}
        });

        btnHideAll.setOnClickListener(v -> {
            segmentManager.setAllSegmentsVisibility(false);
            adapter.notifyDataSetChanged();
            if (callback != null) callback.onVisibilityChanged();
        });

        btnShowAll.setOnClickListener(v -> {
            segmentManager.setAllSegmentsVisibility(true);
            adapter.notifyDataSetChanged();
            if (callback != null) callback.onVisibilityChanged();
        });

        btnClose.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    // --- helpers ---

    private static class SegmentItem {
        FavoriteSegment segment;
        String categoryName;
        boolean isCategory;
        SegmentItem(FavoriteSegment s, boolean c) { segment = s; isCategory = c; }
        SegmentItem(String n, boolean c) { categoryName = n; isCategory = c; }
    }

    private static class SegmentAdapter extends BaseAdapter {
        private final Context ctx;
        private final FavoriteSegmentManager manager;
        private List<SegmentItem> items;
        private final List<SegmentItem> original;

        SegmentAdapter(Context c, List<SegmentItem> list, FavoriteSegmentManager m) {
            ctx = c; manager = m; items = new ArrayList<>(list); original = new ArrayList<>(list);
        }

        void filter(String q) {
            q = q.toLowerCase();
            items.clear();
            if (q.isEmpty()) {
                items.addAll(original);
            } else {
                String currentCategory = null;
                for (SegmentItem i : original) {
                    if (i.isCategory) currentCategory = i.categoryName;
                    else if (i.segment.getName().toLowerCase().contains(q)) {
                        if (items.isEmpty() || !items.get(items.size()-1).isCategory)
                            items.add(new SegmentItem(currentCategory, true));
                        items.add(i);
                    }
                }
            }
            notifyDataSetChanged();
        }

        public int getCount() { return items.size(); }
        public SegmentItem getItem(int i) { return items.get(i); }
        public long getItemId(int i) { return i; }

        public View getView(int pos, View v, ViewGroup parent) {
            SegmentItem item = getItem(pos);

            if (item.isCategory) {
                v = LayoutInflater.from(ctx).inflate(R.layout.item_category_header, parent, false);
                ((TextView) v.findViewById(R.id.tvCategoryName)).setText("📁 " + item.categoryName);
            } else {
                v = LayoutInflater.from(ctx).inflate(R.layout.item_segment, parent, false);
                boolean visible = manager.isSegmentVisible(item.segment.getId());

                TextView cb = v.findViewById(R.id.tvCheckbox);
                TextView name = v.findViewById(R.id.tvSegmentName);

                cb.setText(visible ? "☑" : "☐");
                cb.setTextColor(visible ? 0xFFD0B58A : 0xFF999999);
                name.setText((visible ? "👁️ " : "🔒 ") + item.segment.getName());
                name.setTextColor(visible ? 0xFF9370DB : 0xFF888888);

                v.setOnClickListener(_v -> {
                    manager.setSegmentVisibility(item.segment.getId(), !visible);
                    notifyDataSetChanged();
                });
            }
            return v;
        }
    }
}
