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

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class CategorySelectionDialog {

    private static final int BG_COLOR = Color.parseColor("#f2ead7");
    private static final int TEXT_COLOR = Color.parseColor("#475e41");
    private static final int ACCENT_COLOR = Color.parseColor("#d0b58a");
    private static final int CARD_BG = Color.WHITE;

    public interface CategorySelectionCallback {
        void onCategorySelected(FavoriteCategory category);
        void onCreateNewCategory();
    }

    public static void show(Context context, CategoryManager categoryManager,
                            CategorySelectionCallback callback) {
        show(context, categoryManager, callback, null);
    }

    public static void show(Context context, CategoryManager categoryManager,
                            CategorySelectionCallback callback, String segmentName) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout mainLayout = new LinearLayout(context);
        mainLayout.setOrientation(LinearLayout.VERTICAL);
        mainLayout.setBackgroundColor(BG_COLOR);

        // Header
        String title = segmentName != null ?
                "Select Category for \"" + segmentName + "\"" :
                "Select Category";
        LinearLayout header = createHeader(context, title);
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
            if (callback != null) {
                callback.onCategorySelected(category);
            }
            dialog.dismiss();
        });

        mainLayout.addView(listView);

        // Action buttons
        LinearLayout buttonLayout = new LinearLayout(context);
        buttonLayout.setOrientation(LinearLayout.HORIZONTAL);
        buttonLayout.setPadding(dpToPx(context, 16), 0, dpToPx(context, 16), dpToPx(context, 16));
        buttonLayout.setWeightSum(2f);

        Button cancelBtn = createButton(context, "Cancel", false);
        cancelBtn.setOnClickListener(v -> dialog.dismiss());

        Button newBtn = createButton(context, "➕ New Category", true);
        newBtn.setOnClickListener(v -> {
            dialog.dismiss();
            if (callback != null) {
                callback.onCreateNewCategory();
            }
        });

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        btnParams.setMargins(dpToPx(context, 4), 0, dpToPx(context, 4), 0);

        buttonLayout.addView(cancelBtn, btnParams);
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

    public static void showCreateCategoryDialog(Context context, CategoryManager categoryManager,
                                                CategoryCreationCallback callback) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(BG_COLOR);
        container.setPadding(dpToPx(context, 24), dpToPx(context, 24),
                dpToPx(context, 24), dpToPx(context, 24));

        TextView title = new TextView(context);
        title.setText("Create New Category");
        title.setTextSize(20f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(TEXT_COLOR);
        title.setGravity(Gravity.CENTER);
        container.addView(title);

        addSpacing(container, context, 16);

        final EditText input = createEditText(context);
        input.setHint("Category name");
        container.addView(input);

        addSpacing(container, context, 24);

        LinearLayout buttonLayout = new LinearLayout(context);
        buttonLayout.setOrientation(LinearLayout.HORIZONTAL);
        buttonLayout.setWeightSum(2f);

        Button cancelBtn = createButton(context, "Cancel", false);
        cancelBtn.setOnClickListener(v -> dialog.dismiss());

        Button createBtn = createButton(context, "Create", true);
        createBtn.setOnClickListener(v -> {
            String name = input.getText().toString().trim();
            if (!name.isEmpty()) {
                FavoriteCategory category = categoryManager.createCategory(name);
                if (callback != null) {
                    callback.onCategoryCreated(category);
                }
                dialog.dismiss();
            }
        });

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        btnParams.setMargins(dpToPx(context, 4), 0, dpToPx(context, 4), 0);

        buttonLayout.addView(cancelBtn, btnParams);
        buttonLayout.addView(createBtn, btnParams);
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

    public interface CategoryCreationCallback {
        void onCategoryCreated(FavoriteCategory category);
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
            LinearLayout card = createCard(context);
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

            String dateStr = new SimpleDateFormat("MMM dd, yyyy", Locale.US)
                    .format(new Date(category.getTimestamp()));

            TextView text2 = new TextView(context);
            text2.setText(String.format(Locale.US, "%d segments • Created %s",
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