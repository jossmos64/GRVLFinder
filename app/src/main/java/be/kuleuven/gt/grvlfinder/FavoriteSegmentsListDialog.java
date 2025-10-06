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

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class FavoriteSegmentsListDialog {

    private static final int BG_COLOR = Color.parseColor("#f2ead7");
    private static final int TEXT_COLOR = Color.parseColor("#475e41");
    private static final int ACCENT_COLOR = Color.parseColor("#d0b58a");
    private static final int CARD_BG = Color.WHITE;

    public interface SelectCallback {
        void onSegmentSelected(FavoriteSegment segment);
    }

    public static void show(Context context, List<FavoriteSegment> segments,
                            SelectCallback callback) {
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
        LinearLayout header = createHeader(context,
                String.format("Favorite Segments (%d)", segments.size()));
        mainLayout.addView(header);

        // List
        SegmentAdapter adapter = new SegmentAdapter(context, segments);

        ListView listView = new ListView(context);
        listView.setAdapter(adapter);
        listView.setDividerHeight(dpToPx(context, 8));
        listView.setDivider(null);
        listView.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        listView.setOnItemClickListener((parent, view, position, id) -> {
            if (callback != null) {
                callback.onSegmentSelected(segments.get(position));
            }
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
                "Tap on roads or draw routes to save your favorites!\n\n" +
                "Tip: Use the favorites button to get started.");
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