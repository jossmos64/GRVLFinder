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
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class CategoryManagerDialog {

    private static final int BG_COLOR = Color.parseColor("#f2ead7");
    private static final int TEXT_COLOR = Color.parseColor("#475e41");
    private static final int ACCENT_COLOR = Color.parseColor("#d0b58a");
    private static final int CARD_BG = Color.WHITE;

    public interface CategoryActionCallback {
        void onCategoryChanged();
    }

    public static void show(Context context, CategoryManager categoryManager,
                            FavoriteSegmentManager segmentManager, CategoryActionCallback callback) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout mainLayout = new LinearLayout(context);
        mainLayout.setOrientation(LinearLayout.VERTICAL);
        mainLayout.setBackgroundColor(BG_COLOR);

        // Header
        LinearLayout header = createHeader(context, "📁 Manage Categories");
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
        List<FavoriteCategory> categories = categoryManager.getAllCategories();
        CategoryAdapter adapter = new CategoryAdapter(context, categories);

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
                String query = s.toString().trim();
                if (query.isEmpty()) {
                    adapter.updateData(categoryManager.getAllCategories());
                } else {
                    adapter.updateData(categoryManager.searchCategories(query));
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        listView.setOnItemClickListener((parent, view, position, id) -> {
            FavoriteCategory category = adapter.getItem(position);
            showCategoryOptionsDialog(context, category, categoryManager, segmentManager, () -> {
                adapter.updateData(categoryManager.getAllCategories());
                if (callback != null) callback.onCategoryChanged();
            });
        });

        mainLayout.addView(listView);

        // Action buttons
        LinearLayout buttonLayout = new LinearLayout(context);
        buttonLayout.setOrientation(LinearLayout.HORIZONTAL);
        buttonLayout.setPadding(dpToPx(context, 16), 0, dpToPx(context, 16), dpToPx(context, 16));
        buttonLayout.setWeightSum(2f);

        Button closeBtn = createButton(context, "Close", false);
        closeBtn.setOnClickListener(v -> dialog.dismiss());

        Button newBtn = createButton(context, "➕ New Category", true);
        newBtn.setOnClickListener(v -> {
            CategorySelectionDialog.showCreateCategoryDialog(context, categoryManager, category -> {
                Toast.makeText(context, "Category created: " + category.getName(),
                        Toast.LENGTH_SHORT).show();
                adapter.updateData(categoryManager.getAllCategories());
                if (callback != null) callback.onCategoryChanged();
            });
        });

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        btnParams.setMargins(dpToPx(context, 4), 0, dpToPx(context, 4), 0);

        buttonLayout.addView(closeBtn, btnParams);
        buttonLayout.addView(newBtn, btnParams);
        mainLayout.addView(buttonLayout);

        dialog.setContentView(mainLayout);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
    }

    private static void showCategoryOptionsDialog(Context context, FavoriteCategory category,
                                                  CategoryManager categoryManager,
                                                  FavoriteSegmentManager segmentManager,
                                                  CategoryActionCallback callback) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        ScrollView scroll = new ScrollView(context);
        scroll.setBackgroundColor(BG_COLOR);

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dpToPx(context, 24), dpToPx(context, 24),
                dpToPx(context, 24), dpToPx(context, 24));

        // Header
        TextView icon = new TextView(context);
        icon.setText("📁");
        icon.setTextSize(48f);
        icon.setGravity(Gravity.CENTER);
        container.addView(icon);

        TextView title = new TextView(context);
        title.setText(category.getName());
        title.setTextSize(24f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(TEXT_COLOR);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dpToPx(context, 8), 0, 0);
        container.addView(title);

        // Info card
        LinearLayout infoCard = createCard(context);
        LinearLayout infoContent = new LinearLayout(context);
        infoContent.setOrientation(LinearLayout.VERTICAL);
        infoContent.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        addInfoRow(context, infoContent, "📊 Segments", String.valueOf(category.getSegmentCount()));
        addInfoRow(context, infoContent, "📅 Created",
                new SimpleDateFormat("MMM dd, yyyy", Locale.US).format(new Date(category.getTimestamp())));

        infoCard.addView(infoContent);

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.topMargin = dpToPx(context, 16);
        container.addView(infoCard, cardParams);

        // Action buttons
        addSpacing(container, context, 24);

        Button viewBtn = createButton(context, "📋 View Segments", false);
        viewBtn.setOnClickListener(v -> {
            dialog.dismiss();
            viewCategorySegments(context, category, categoryManager, segmentManager, callback);
        });
        addButtonWithMargin(container, context, viewBtn);

        Button renameBtn = createButton(context, "✏️ Rename Category", false);
        renameBtn.setOnClickListener(v -> {
            dialog.dismiss();
            showRenameCategoryDialog(context, category, categoryManager, callback);
        });
        addButtonWithMargin(container, context, renameBtn);

        Button visibilityBtn = createButton(context, "👁️ Toggle Visibility", false);
        visibilityBtn.setOnClickListener(v -> {
            dialog.dismiss();
            toggleCategoryVisibility(context, category, categoryManager, callback);
        });
        addButtonWithMargin(container, context, visibilityBtn);

        Button deleteBtn = createDangerButton(context, "🗑️ Delete Category");
        deleteBtn.setOnClickListener(v -> {
            dialog.dismiss();
            showDeleteCategoryDialog(context, category, categoryManager, segmentManager, callback);
        });
        addButtonWithMargin(container, context, deleteBtn);

        addSpacing(container, context, 16);

        Button closeBtn = createButton(context, "Close", false);
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        addButtonWithMargin(container, context, closeBtn);

        scroll.addView(container);
        dialog.setContentView(scroll);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
    }

    private static void viewCategorySegments(Context context, FavoriteCategory category,
                                             CategoryManager categoryManager,
                                             FavoriteSegmentManager segmentManager,
                                             CategoryActionCallback callback) {
        List<FavoriteSegment> allSegments = segmentManager.getAllSegments();
        List<FavoriteSegment> categorySegments = new java.util.ArrayList<>();

        for (String segmentId : category.getSegmentIds()) {
            for (FavoriteSegment segment : allSegments) {
                if (segment.getId().equals(segmentId)) {
                    categorySegments.add(segment);
                    break;
                }
            }
        }

        if (categorySegments.isEmpty()) {
            showSimpleDialog(context, "Empty Category",
                    "This category doesn't have any segments yet.", "📁");
            return;
        }

        CategorySegmentsDialog.show(context, category, categorySegments, categoryManager,
                segmentManager, callback);
    }

    private static void showRenameCategoryDialog(Context context, FavoriteCategory category,
                                                 CategoryManager categoryManager,
                                                 CategoryActionCallback callback) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(BG_COLOR);
        container.setPadding(dpToPx(context, 24), dpToPx(context, 24),
                dpToPx(context, 24), dpToPx(context, 24));

        TextView title = new TextView(context);
        title.setText("✏️ Rename Category");
        title.setTextSize(20f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(TEXT_COLOR);
        title.setGravity(Gravity.CENTER);
        container.addView(title);

        addSpacing(container, context, 16);

        final EditText input = createEditText(context);
        input.setText(category.getName());
        input.setSelectAllOnFocus(true);
        container.addView(input);

        addSpacing(container, context, 24);

        LinearLayout buttonLayout = new LinearLayout(context);
        buttonLayout.setOrientation(LinearLayout.HORIZONTAL);
        buttonLayout.setWeightSum(2f);

        Button cancelBtn = createButton(context, "Cancel", false);
        cancelBtn.setOnClickListener(v -> dialog.dismiss());

        Button saveBtn = createButton(context, "💾 Save", true);
        saveBtn.setOnClickListener(v -> {
            String newName = input.getText().toString().trim();
            if (!newName.isEmpty()) {
                categoryManager.renameCategory(category.getId(), newName);
                Toast.makeText(context, "Category renamed", Toast.LENGTH_SHORT).show();
                if (callback != null) callback.onCategoryChanged();
                dialog.dismiss();
            }
        });

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        btnParams.setMargins(dpToPx(context, 4), 0, dpToPx(context, 4), 0);

        buttonLayout.addView(cancelBtn, btnParams);
        buttonLayout.addView(saveBtn, btnParams);
        container.addView(buttonLayout);

        dialog.setContentView(container);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();

        input.requestFocus();
        android.view.inputmethod.InputMethodManager imm =
                (android.view.inputmethod.InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.showSoftInput(input, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private static void toggleCategoryVisibility(Context context, FavoriteCategory category,
                                                 CategoryManager categoryManager,
                                                 CategoryActionCallback callback) {
        boolean currentVisibility = categoryManager.isCategoryVisible(category.getId());
        categoryManager.setCategoryVisibility(category.getId(), !currentVisibility);

        String message = currentVisibility ? "Category hidden" : "Category shown";
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show();

        if (callback != null) callback.onCategoryChanged();
    }

    private static void showDeleteCategoryDialog(Context context, FavoriteCategory category,
                                                 CategoryManager categoryManager,
                                                 FavoriteSegmentManager segmentManager,
                                                 CategoryActionCallback callback) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(BG_COLOR);
        container.setPadding(dpToPx(context, 24), dpToPx(context, 24),
                dpToPx(context, 24), dpToPx(context, 24));

        TextView icon = new TextView(context);
        icon.setText("⚠️");
        icon.setTextSize(48f);
        icon.setGravity(Gravity.CENTER);
        container.addView(icon);

        TextView title = new TextView(context);
        title.setText("Delete Category?");
        title.setTextSize(20f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(TEXT_COLOR);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dpToPx(context, 8), 0, 0);
        container.addView(title);

        TextView message = new TextView(context);
        message.setText("What would you like to do with the " + category.getSegmentCount() +
                " segment(s) in this category?");
        message.setTextSize(14f);
        message.setTextColor(Color.parseColor("#666666"));
        message.setGravity(Gravity.CENTER);
        message.setPadding(dpToPx(context, 16), dpToPx(context, 12),
                dpToPx(context, 16), dpToPx(context, 12));
        container.addView(message);

        addSpacing(container, context, 24);

        Button keepBtn = createButton(context, "Keep Segments", true);
        keepBtn.setOnClickListener(v -> {
            categoryManager.deleteCategory(category.getId(), false, segmentManager);
            Toast.makeText(context, "Category deleted, segments moved to Uncategorized",
                    Toast.LENGTH_SHORT).show();
            if (callback != null) callback.onCategoryChanged();
            dialog.dismiss();
        });
        addButtonWithMargin(container, context, keepBtn);

        Button deleteAllBtn = createDangerButton(context, "Delete All");
        deleteAllBtn.setOnClickListener(v -> {
            dialog.dismiss();
            showFinalDeleteConfirmation(context, category, categoryManager, segmentManager, callback);
        });
        addButtonWithMargin(container, context, deleteAllBtn);

        Button cancelBtn = createButton(context, "Cancel", false);
        cancelBtn.setOnClickListener(v -> dialog.dismiss());
        addButtonWithMargin(container, context, cancelBtn);

        dialog.setContentView(container);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
    }

    private static void showFinalDeleteConfirmation(Context context, FavoriteCategory category,
                                                    CategoryManager categoryManager,
                                                    FavoriteSegmentManager segmentManager,
                                                    CategoryActionCallback callback) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(BG_COLOR);
        container.setPadding(dpToPx(context, 24), dpToPx(context, 24),
                dpToPx(context, 24), dpToPx(context, 24));

        TextView icon = new TextView(context);
        icon.setText("🚨");
        icon.setTextSize(64f);
        icon.setGravity(Gravity.CENTER);
        container.addView(icon);

        TextView title = new TextView(context);
        title.setText("Confirm Delete");
        title.setTextSize(22f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.parseColor("#DC143C"));
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dpToPx(context, 8), 0, 0);
        container.addView(title);

        TextView message = new TextView(context);
        message.setText("This will permanently delete the category AND all its segments.\n\nThis cannot be undone!");
        message.setTextSize(15f);
        message.setTextColor(TEXT_COLOR);
        message.setGravity(Gravity.CENTER);
        message.setPadding(dpToPx(context, 16), dpToPx(context, 12),
                dpToPx(context, 16), dpToPx(context, 12));
        container.addView(message);

        addSpacing(container, context, 24);

        Button deleteBtn = createDangerButton(context, "Delete Everything");
        deleteBtn.setOnClickListener(v -> {
            categoryManager.deleteCategory(category.getId(), true, segmentManager);
            Toast.makeText(context, "Category and segments deleted", Toast.LENGTH_SHORT).show();
            if (callback != null) callback.onCategoryChanged();
            dialog.dismiss();
        });
        addButtonWithMargin(container, context, deleteBtn);

        Button cancelBtn = createButton(context, "Cancel", false);
        cancelBtn.setOnClickListener(v -> dialog.dismiss());
        addButtonWithMargin(container, context, cancelBtn);

        dialog.setContentView(container);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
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
        searchBox.setHint("🔍 Search categories...");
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

    private static EditText createEditText(Context context) {
        EditText editText = new EditText(context);
        editText.setTextSize(16f);
        editText.setTextColor(TEXT_COLOR);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD_BG);
        bg.setCornerRadius(dpToPx(context, 8));
        bg.setStroke(dpToPx(context, 2), ACCENT_COLOR);
        editText.setBackground(bg);

        editText.setPadding(dpToPx(context, 16), dpToPx(context, 12),
                dpToPx(context, 16), dpToPx(context, 12));

        return editText;
    }

    private static LinearLayout createCard(Context context) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);

        GradientDrawable background = new GradientDrawable();
        background.setColor(CARD_BG);
        background.setCornerRadius(dpToPx(context, 16));
        background.setStroke(dpToPx(context, 1), Color.parseColor("#E0E0E0"));
        card.setBackground(background);

        return card;
    }

    private static void addInfoRow(Context context, LinearLayout parent, String label, String value) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dpToPx(context, 4), 0, dpToPx(context, 4));

        TextView labelView = new TextView(context);
        labelView.setText(label);
        labelView.setTextSize(14f);
        labelView.setTextColor(Color.parseColor("#666666"));
        labelView.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView valueView = new TextView(context);
        valueView.setText(value);
        valueView.setTextSize(14f);
        valueView.setTypeface(Typeface.DEFAULT_BOLD);
        valueView.setTextColor(TEXT_COLOR);
        valueView.setGravity(Gravity.END);

        row.addView(labelView);
        row.addView(valueView);
        parent.addView(row);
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

    private static Button createDangerButton(Context context, String text) {
        Button button = new Button(context);
        button.setText(text);
        button.setTextSize(15f);
        button.setTypeface(Typeface.DEFAULT_BOLD);
        button.setAllCaps(false);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#DC143C"));
        bg.setCornerRadius(dpToPx(context, 12));

        button.setBackground(bg);
        button.setTextColor(Color.WHITE);
        button.setPadding(dpToPx(context, 20), dpToPx(context, 14),
                dpToPx(context, 20), dpToPx(context, 14));

        return button;
    }

    private static void addButtonWithMargin(LinearLayout parent, Context context, Button button) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dpToPx(context, 8);
        parent.addView(button, params);
    }

    private static void addSpacing(LinearLayout parent, Context context, int dp) {
        View spacer = new View(context);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(context, dp));
        spacer.setLayoutParams(params);
        parent.addView(spacer);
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

    private static int dpToPx(Context context, int dp) {
        float density = context.getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }

    private static class CategoryAdapter extends ArrayAdapter<FavoriteCategory> {
        private Context context;
        private List<FavoriteCategory> categories;

        public CategoryAdapter(Context context, List<FavoriteCategory> categories) {
            super(context, 0, categories);
            this.context = context;
            this.categories = categories;
        }

        public void updateData(List<FavoriteCategory> newCategories) {
            this.categories = newCategories;
            clear();
            addAll(newCategories);
            notifyDataSetChanged();
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout card = (LinearLayout) convertView;
            if (card == null) {
                card = createCard(context);
            }

            card.removeAllViews();

            FavoriteCategory category = categories.get(position);

            LinearLayout content = new LinearLayout(context);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dpToPx(context, 16), dpToPx(context, 14),
                    dpToPx(context, 16), dpToPx(context, 14));

            TextView text1 = new TextView(context);
            text1.setText("📁 " + category.getName());
            text1.setTextSize(17);
            text1.setTypeface(null, Typeface.BOLD);
            text1.setTextColor(Color.parseColor("#4A90E2"));

            String dateStr = new SimpleDateFormat("MMM dd", Locale.US)
                    .format(new Date(category.getTimestamp()));

            TextView text2 = new TextView(context);
            text2.setText(String.format(Locale.US, "%d segments • %s",
                    category.getSegmentCount(), dateStr));
            text2.setTextSize(13);
            text2.setTextColor(Color.parseColor("#666666"));
            text2.setPadding(0, dpToPx(context, 4), 0, 0);

            content.addView(text1);
            content.addView(text2);
            card.addView(content);

            return card;
        }
    }
}