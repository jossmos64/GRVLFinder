package be.kuleuven.gt.grvlfinder;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.List;

public class FavoritesVisibilityDialog {

    private static final int BG_COLOR = Color.parseColor("#f2ead7");
    private static final int TEXT_COLOR = Color.parseColor("#475e41");
    private static final int ACCENT_COLOR = Color.parseColor("#d0b58a");
    private static final int CARD_BG = Color.WHITE;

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

        LinearLayout mainLayout = new LinearLayout(context);
        mainLayout.setOrientation(LinearLayout.VERTICAL);
        mainLayout.setBackgroundColor(BG_COLOR);

        // Header
        LinearLayout header = createHeader(context, "👁️ Show/Hide Favorites");
        mainLayout.addView(header);

        // List
        SegmentVisibilityAdapter adapter = new SegmentVisibilityAdapter(context, segments, manager);

        ListView listView = new ListView(context);
        listView.setAdapter(adapter);
        listView.setDividerHeight(dpToPx(context, 8));
        listView.setDivider(null);
        listView.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        listView.setOnItemClickListener((parent, view, position, id) -> {
            FavoriteSegment segment = segments.get(position);
            boolean currentVisibility = manager.isSegmentVisible(segment.getId());
            manager.setSegmentVisibility(segment.getId(), !currentVisibility);
            adapter.notifyDataSetChanged();
            if (callback != null) callback.onVisibilityChanged();
        });

        mainLayout.addView(listView);

        // Action buttons
        LinearLayout buttonLayout = new LinearLayout(context);
        buttonLayout.setOrientation(LinearLayout.HORIZONTAL);
        buttonLayout.setPadding(dpToPx(context, 16), 0, dpToPx(context, 16), dpToPx(context, 16));
        buttonLayout.setWeightSum(3f);

        Button hideAllBtn = createButton(context, "Hide All", false);
        hideAllBtn.setOnClickListener(v -> {
            manager.setAllSegmentsVisibility(false);
            adapter.notifyDataSetChanged();
            if (callback != null) callback.onVisibilityChanged();
        });

        Button showAllBtn = createButton(context, "Show All", true);
        showAllBtn.setOnClickListener(v -> {
            manager.setAllSegmentsVisibility(true);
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

    private static void showEmptyDialog(Context context) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(BG_COLOR);
        container.setPadding(dpToPx(context, 24), dpToPx(context, 24),
                dpToPx(context, 24), dpToPx(context, 24));

        TextView icon = new TextView(context);
        icon.setText("📍");
        icon.setTextSize(48f);
        icon.setGravity(Gravity.CENTER);
        container.addView(icon);

        TextView title = new TextView(context);
        title.setText("No Favorites Yet");
        title.setTextSize(20f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(TEXT_COLOR);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dpToPx(context, 8), 0, 0);
        container.addView(title);

        TextView message = new TextView(context);
        message.setText("You haven't saved any favorite segments yet.\n\n" +
                "Save some favorites first to manage their visibility!");
        message.setTextSize(14f);
        message.setTextColor(Color.parseColor("#666666"));
        message.setGravity(Gravity.CENTER);
        message.setPadding(dpToPx(context, 16), dpToPx(context, 12),
                dpToPx(context, 16), dpToPx(context, 12));
        container.addView(message);

        addSpacing(container, context, 24);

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
            LinearLayout card = createCard(context);
            FavoriteSegment segment = segments.get(position);

            LinearLayout content = new LinearLayout(context);
            content.setOrientation(LinearLayout.HORIZONTAL);
            content.setGravity(Gravity.CENTER_VERTICAL);
            content.setPadding(dpToPx(context, 16), dpToPx(context, 12),
                    dpToPx(context, 16), dpToPx(context, 12));

            boolean isVisible = manager.isSegmentVisible(segment.getId());

            // Checkbox indicator
            TextView checkbox = new TextView(context);
            checkbox.setText(isVisible ? "☑" : "☐");
            checkbox.setTextSize(20f);
            checkbox.setTextColor(isVisible ? ACCENT_COLOR : Color.parseColor("#999999"));

            // Segment name
            TextView nameView = new TextView(context);
            nameView.setText((isVisible ? "👁️ " : "🔒 ") + segment.getName());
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

    private static void addSpacing(LinearLayout parent, Context context, int dp) {
        View spacer = new View(context);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(context, dp));
        spacer.setLayoutParams(params);
        parent.addView(spacer);
    }

    private static int dpToPx(Context context, int dp) {
        float density = context.getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}