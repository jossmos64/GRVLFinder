package be.kuleuven.gt.grvlfinder;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckedTextView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AllSegmentsVisibilityDialog {

    private static final int BG_COLOR = Color.parseColor("#f2ead7");
    private static final int TEXT_COLOR = Color.parseColor("#475e41");
    private static final int ACCENT_COLOR = Color.parseColor("#d0b58a");
    private static final int CARD_BG = Color.WHITE;

    public interface VisibilityCallback {
        void onVisibilityChanged();
    }

    public static void show(Context context, FavoriteSegmentManager segmentManager,
                            CategoryManager categoryManager, VisibilityCallback callback) {
        List<FavoriteSegment> allSegments = segmentManager.getAllSegments();

        if (allSegments.isEmpty()) {
            showSimpleDialog(context, "No Favorites Yet",
                    "You haven't saved any favorite segments yet.", "📍");
            return;
        }

        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout mainLayout = new LinearLayout(context);
        mainLayout.setOrientation(LinearLayout.VERTICAL);
        mainLayout.setBackgroundColor(BG_COLOR);

        // Header
        LinearLayout header = createHeader(context, "👁️ Show/Hide All Segments");
        mainLayout.addView(header);

        // Search box
        EditText searchBox = createSearchBox(context);
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        searchParams.setMargins(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 8));
        mainLayout.addView(searchBox, searchParams);

        // Group segments by category
        Map<String, List<FavoriteSegment>> segmentsByCategory = new HashMap<>();

        for (FavoriteSegment segment : allSegments) {
            FavoriteCategory category = categoryManager.getCategoryForSegment(segment.getId());
            String categoryName = category != null ? category.getName() : "Uncategorized";

            if (!segmentsByCategory.containsKey(categoryName)) {
                segmentsByCategory.put(categoryName, new ArrayList<>());
            }
            segmentsByCategory.get(categoryName).add(segment);
        }

        // Create flat list with category headers
        List<SegmentItem> items = new ArrayList<>();
        for (Map.Entry<String, List<FavoriteSegment>> entry : segmentsByCategory.entrySet()) {
            items.add(new SegmentItem(entry.getKey(), true));
            for (FavoriteSegment segment : entry.getValue()) {
                items.add(new SegmentItem(segment, false));
            }
        }

        SegmentVisibilityAdapter adapter = new SegmentVisibilityAdapter(context, items,
                segmentManager, categoryManager);

        ListView listView = new ListView(context);
        listView.setAdapter(adapter);
        listView.setDividerHeight(dpToPx(context, 4));
        listView.setDivider(null);
        listView.setPadding(dpToPx(context, 16), 0, dpToPx(context, 16), dpToPx(context, 16));

        searchBox.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String query = s.toString().trim().toLowerCase();
                if (query.isEmpty()) {
                    adapter.updateData(items);
                } else {
                    List<SegmentItem> filtered = new ArrayList<>();
                    String currentCategory = null;

                    for (SegmentItem item : items) {
                        if (item.isCategory) {
                            currentCategory = item.categoryName;
                        } else if (item.segment != null &&
                                item.segment.getName().toLowerCase().contains(query)) {
                            if (filtered.isEmpty() || !filtered.get(filtered.size() - 1).isCategory) {
                                filtered.add(new SegmentItem(currentCategory, true));
                            }
                            filtered.add(item);
                        }
                    }
                    adapter.updateData(filtered);
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        listView.setOnItemClickListener((parent, view, position, id) -> {
            SegmentItem item = adapter.getItem(position);

            if (item.isCategory) {
                List<FavoriteSegment> categorySegments = segmentsByCategory.get(item.categoryName);
                if (categorySegments != null && !categorySegments.isEmpty()) {
                    boolean allVisible = true;
                    for (FavoriteSegment seg : categorySegments) {
                        if (!segmentManager.isSegmentVisible(seg.getId())) {
                            allVisible = false;
                            break;
                        }
                    }

                    for (FavoriteSegment seg : categorySegments) {
                        segmentManager.setSegmentVisibility(seg.getId(), !allVisible);
                    }

                    adapter.notifyDataSetChanged();
                    if (callback != null) callback.onVisibilityChanged();
                }
            } else if (item.segment != null) {
                boolean currentVisibility = segmentManager.isSegmentVisible(item.segment.getId());
                segmentManager.setSegmentVisibility(item.segment.getId(), !currentVisibility);
                adapter.notifyDataSetChanged();
                if (callback != null) callback.onVisibilityChanged();
            }
        });

        mainLayout.addView(listView);

        // Action buttons
        LinearLayout buttonLayout = new LinearLayout(context);
        buttonLayout.setOrientation(LinearLayout.HORIZONTAL);
        buttonLayout.setPadding(dpToPx(context, 16), 0, dpToPx(context, 16), dpToPx(context, 16));
        buttonLayout.setWeightSum(3f);

        Button hideAllBtn = createButton(context, "Hide All", false);
        hideAllBtn.setOnClickListener(v -> {
            segmentManager.setAllSegmentsVisibility(false);
            adapter.notifyDataSetChanged();
            if (callback != null) callback.onVisibilityChanged();
        });

        Button showAllBtn = createButton(context, "Show All", true);
        showAllBtn.setOnClickListener(v -> {
            segmentManager.setAllSegmentsVisibility(true);
            adapter.notifyDataSetChanged();
            if (callback != null) callback.onVisibilityChanged();
        });

        Button closeBtn = createButton(context, "Close", false);
        closeBtn.setOnClickListener(v -> dialog.dismiss());

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        btnParams.setMargins(dpToPx(context, 4), 0, dpToPx(context, 4), 0);

        buttonLayout.addView(hideAllBtn, btnParams);
        buttonLayout.addView(showAllBtn, btnParams);
        buttonLayout.addView(closeBtn, btnParams);
        mainLayout.addView(buttonLayout);

        dialog.setContentView(mainLayout);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
    }

    private static class SegmentItem {
        FavoriteSegment segment;
        String categoryName;
        boolean isCategory;

        SegmentItem(FavoriteSegment segment, boolean isCategory) {
            this.segment = segment;
            this.isCategory = isCategory;
        }

        SegmentItem(String categoryName, boolean isCategory) {
            this.categoryName = categoryName;
            this.isCategory = isCategory;
        }
    }

    private static class SegmentVisibilityAdapter extends ArrayAdapter<SegmentItem> {
        private Context context;
        private List<SegmentItem> items;
        private FavoriteSegmentManager segmentManager;
        private CategoryManager categoryManager;

        public SegmentVisibilityAdapter(Context context, List<SegmentItem> items,
                                        FavoriteSegmentManager segmentManager,
                                        CategoryManager categoryManager) {
            super(context, 0, items);
            this.context = context;
            this.items = items;
            this.segmentManager = segmentManager;
            this.categoryManager = categoryManager;
        }

        public void updateData(List<SegmentItem> newItems) {
            this.items = newItems;
            clear();
            addAll(newItems);
            notifyDataSetChanged();
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            SegmentItem item = items.get(position);

            if (item.isCategory) {
                // Category header card
                LinearLayout card = createCard(context);

                GradientDrawable bg = new GradientDrawable();
                bg.setColor(Color.parseColor("#E8DCC8"));
                bg.setCornerRadius(dpToPx(context, 12));
                card.setBackground(bg);

                TextView text = new TextView(context);
                text.setText("📁 " + item.categoryName);
                text.setTextSize(16);
                text.setTypeface(null, Typeface.BOLD);
                text.setTextColor(TEXT_COLOR);
                text.setPadding(dpToPx(context, 16), dpToPx(context, 12),
                        dpToPx(context, 16), dpToPx(context, 12));

                card.addView(text);
                return card;
            } else {
                // Segment item card
                LinearLayout card = createCard(context);
                LinearLayout content = new LinearLayout(context);
                content.setOrientation(LinearLayout.HORIZONTAL);
                content.setGravity(Gravity.CENTER_VERTICAL);
                content.setPadding(dpToPx(context, 16), dpToPx(context, 12),
                        dpToPx(context, 16), dpToPx(context, 12));

                boolean isVisible = segmentManager.isSegmentVisible(item.segment.getId());

                // Checkbox indicator
                TextView checkbox = new TextView(context);
                checkbox.setText(isVisible ? "☑" : "☐");
                checkbox.setTextSize(20f);
                checkbox.setTextColor(isVisible ? ACCENT_COLOR : Color.parseColor("#999999"));

                // Segment name
                TextView nameView = new TextView(context);
                nameView.setText((isVisible ? "👁️ " : "🔒 ") + item.segment.getName());
                nameView.setTextSize(15);
                nameView.setTextColor(isVisible ? Color.parseColor("#9370DB") : Color.GRAY);
                nameView.setPadding(dpToPx(context, 12), 0, 0, 0);
                nameView.setLayoutParams(new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                content.addView(checkbox);
                content.addView(nameView);
                card.addView(content);

                return card;
            }
        }
    }

    // Helper methods
    private static LinearLayout createHeader(Context context, String title) {
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(Gravity.CENTER);
        header.setPadding(0, dpToPx(context, 24), 0, dpToPx(context, 16));

        TextView titleView = new TextView(context);
        titleView.setText(title);
        titleView.setTextSize(24f);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setTextColor(TEXT_COLOR);
        titleView.setGravity(Gravity.CENTER);
        header.addView(titleView);

        return header;
    }

    private static EditText createSearchBox(Context context) {
        EditText searchBox = new EditText(context);
        searchBox.setHint("🔍 Search segments...");
        searchBox.setTextSize(15f);
        searchBox.setTextColor(TEXT_COLOR);
        searchBox.setHintTextColor(Color.parseColor("#999999"));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD_BG);
        bg.setCornerRadius(dpToPx(context, 12));
        bg.setStroke(dpToPx(context, 2), ACCENT_COLOR);
        searchBox.setBackground(bg);

        searchBox.setPadding(dpToPx(context, 16), dpToPx(context, 12),
                dpToPx(context, 16), dpToPx(context, 12));

        return searchBox;
    }

    private static LinearLayout createCard(Context context) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);

        GradientDrawable background = new GradientDrawable();
        background.setColor(CARD_BG);
        background.setCornerRadius(dpToPx(context, 12));
        background.setStroke(dpToPx(context, 1), Color.parseColor("#E0E0E0"));
        card.setBackground(background);

        return card;
    }

    private static Button createButton(Context context, String text, boolean isPrimary) {
        Button button = new Button(context);
        button.setText(text);
        button.setTextSize(14f);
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
        button.setPadding(dpToPx(context, 16), dpToPx(context, 12),
                dpToPx(context, 16), dpToPx(context, 12));

        return button;
    }

    private static void showSimpleDialog(Context context, String title, String message, String emoji) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(BG_COLOR);
        container.setPadding(dpToPx(context, 24), dpToPx(context, 24),
                dpToPx(context, 24), dpToPx(context, 24));

        TextView icon = new TextView(context);
        icon.setText(emoji);
        icon.setTextSize(48f);
        icon.setGravity(Gravity.CENTER);
        container.addView(icon);

        TextView titleView = new TextView(context);
        titleView.setText(title);
        titleView.setTextSize(20f);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setTextColor(TEXT_COLOR);
        titleView.setGravity(Gravity.CENTER);
        titleView.setPadding(0, dpToPx(context, 8), 0, 0);
        container.addView(titleView);

        TextView messageView = new TextView(context);
        messageView.setText(message);
        messageView.setTextSize(14f);
        messageView.setTextColor(Color.parseColor("#666666"));
        messageView.setGravity(Gravity.CENTER);
        messageView.setPadding(dpToPx(context, 16), dpToPx(context, 12),
                dpToPx(context, 16), dpToPx(context, 12));
        container.addView(messageView);

        View spacer = new View(context);
        LinearLayout.LayoutParams spacerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(context, 24));
        spacer.setLayoutParams(spacerParams);
        container.addView(spacer);

        Button okBtn = createButton(context, "OK", true);
        okBtn.setOnClickListener(v -> dialog.dismiss());
        container.addView(okBtn);

        dialog.setContentView(container);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
    }

    private static int dpToPx(Context context, int dp) {
        float density = context.getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}