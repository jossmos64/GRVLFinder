package be.kuleuven.gt.grvlfinder;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class CategorySegmentsDialog {

    private static final int BG_COLOR = Color.parseColor("#f2ead7");
    private static final int TEXT_COLOR = Color.parseColor("#475e41");
    private static final int ACCENT_COLOR = Color.parseColor("#d0b58a");
    private static final int CARD_BG = Color.WHITE;

    public static void show(Context context, FavoriteCategory category,
                            List<FavoriteSegment> segments, CategoryManager categoryManager,
                            FavoriteSegmentManager segmentManager,
                            CategoryManagerDialog.CategoryActionCallback callback) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout mainLayout = new LinearLayout(context);
        mainLayout.setOrientation(LinearLayout.VERTICAL);
        mainLayout.setBackgroundColor(BG_COLOR);

        // Header
        LinearLayout header = createHeader(context, category.getName() + " (" + segments.size() + ")");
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

        // List
        SegmentAdapter adapter = new SegmentAdapter(context, segments);

        ListView listView = new ListView(context);
        listView.setAdapter(adapter);
        listView.setDividerHeight(dpToPx(context, 8));
        listView.setDivider(null);
        listView.setPadding(dpToPx(context, 16), 0, dpToPx(context, 16), dpToPx(context, 16));

        searchBox.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String query = s.toString().trim().toLowerCase();
                if (query.isEmpty()) {
                    adapter.updateData(segments);
                } else {
                    List<FavoriteSegment> filtered = new java.util.ArrayList<>();
                    for (FavoriteSegment seg : segments) {
                        if (seg.getName().toLowerCase().contains(query)) {
                            filtered.add(seg);
                        }
                    }
                    adapter.updateData(filtered);
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        listView.setOnItemClickListener((parent, view, position, id) -> {
            FavoriteSegment segment = adapter.getItem(position);

            FavoriteSegmentDialog.show(context, segment, new FavoriteSegmentDialog.SegmentActionCallback() {
                @Override
                public void onRename(String newName) {
                    segmentManager.renameSegment(segment.getId(), newName);
                    adapter.updateData(segments);
                    Toast.makeText(context, "Segment renamed", Toast.LENGTH_SHORT).show();
                }

                @Override
                public void onDelete() {
                    segmentManager.deleteSegment(segment.getId(),
                            new FavoriteSegmentManager.DeleteCallback() {
                                @Override
                                public void onSuccess(String message) {
                                    categoryManager.removeSegmentFromCategory(category.getId(), segment.getId());
                                    segments.remove(segment);
                                    adapter.updateData(segments);
                                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show();
                                    if (callback != null) callback.onCategoryChanged();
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
                    showMoveSegmentDialog(context, segment, category, categoryManager,
                            segmentManager, callback);
                }
            });
        });

        mainLayout.addView(listView);

        // Close button
        Button closeBtn = createButton(context, "Close", false);
        closeBtn.setOnClickListener(v -> dialog.dismiss());

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnParams.setMargins(dpToPx(context, 16), 0, dpToPx(context, 16), dpToPx(context, 16));
        mainLayout.addView(closeBtn, btnParams);

        dialog.setContentView(mainLayout);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
    }

    private static void showMoveSegmentDialog(Context context, FavoriteSegment segment,
                                              FavoriteCategory currentCategory,
                                              CategoryManager categoryManager,
                                              FavoriteSegmentManager segmentManager,
                                              CategoryManagerDialog.CategoryActionCallback callback) {
        CategorySelectionDialog.show(context, categoryManager,
                new CategorySelectionDialog.CategorySelectionCallback() {
                    @Override
                    public void onCategorySelected(FavoriteCategory newCategory) {
                        if (!newCategory.getId().equals(currentCategory.getId())) {
                            categoryManager.moveSegment(segment.getId(),
                                    currentCategory.getId(), newCategory.getId());
                            Toast.makeText(context,
                                    "Moved to " + newCategory.getName(),
                                    Toast.LENGTH_SHORT).show();
                            if (callback != null) callback.onCategoryChanged();
                        }
                    }

                    @Override
                    public void onCreateNewCategory() {
                        CategorySelectionDialog.showCreateCategoryDialog(context, categoryManager,
                                newCategory -> {
                                    categoryManager.moveSegment(segment.getId(),
                                            currentCategory.getId(), newCategory.getId());
                                    Toast.makeText(context,
                                            "Created " + newCategory.getName() + " and moved segment",
                                            Toast.LENGTH_SHORT).show();
                                    if (callback != null) callback.onCategoryChanged();
                                });
                    }
                }, segment.getName());
    }

    private static class SegmentAdapter extends ArrayAdapter<FavoriteSegment> {
        private Context context;
        private List<FavoriteSegment> segments;

        public SegmentAdapter(Context context, List<FavoriteSegment> segments) {
            super(context, 0, segments);
            this.context = context;
            this.segments = segments;
        }

        public void updateData(List<FavoriteSegment> newSegments) {
            this.segments = newSegments;
            clear();
            addAll(newSegments);
            notifyDataSetChanged();
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout card = createCard(context);
            FavoriteSegment segment = segments.get(position);

            LinearLayout content = new LinearLayout(context);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dpToPx(context, 16), dpToPx(context, 14),
                    dpToPx(context, 16), dpToPx(context, 14));

            TextView text1 = new TextView(context);
            text1.setText(segment.getName());
            text1.setTextSize(17);
            text1.setTypeface(null, Typeface.BOLD);
            text1.setTextColor(Color.parseColor("#9370DB"));

            double totalDistance = 0;
            List<org.osmdroid.util.GeoPoint> points = segment.getPoints();
            for (int i = 1; i < points.size(); i++) {
                totalDistance += points.get(i-1).distanceToAsDouble(points.get(i));
            }

            String dateStr = new SimpleDateFormat("MMM dd", Locale.US)
                    .format(new Date(segment.getTimestamp()));

            TextView text2 = new TextView(context);
            text2.setText(String.format(Locale.US, "📏 %.2f km  •  📅 %s  •  📍 %d points",
                    totalDistance / 1000.0, dateStr, points.size()));
            text2.setTextSize(13);
            text2.setTextColor(Color.parseColor("#666666"));
            text2.setPadding(0, dpToPx(context, 4), 0, 0);

            content.addView(text1);
            content.addView(text2);
            card.addView(content);

            return card;
        }
    }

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
        button.setTextSize(15f);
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
        button.setPadding(dpToPx(context, 20), dpToPx(context, 14),
                dpToPx(context, 20), dpToPx(context, 14));

        return button;
    }

    private static int dpToPx(Context context, int dp) {
        float density = context.getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}