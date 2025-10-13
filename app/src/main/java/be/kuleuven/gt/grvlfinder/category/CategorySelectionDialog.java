package be.kuleuven.gt.grvlfinder.category;

import android.app.Dialog;
import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import be.kuleuven.gt.grvlfinder.R;
import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteCategory;

public class CategorySelectionDialog {

    public interface CategorySelectionCallback {
        void onCategorySelected(FavoriteCategory category);
        void onCreateNewCategory();
    }

    public interface CategoryCreationCallback {
        void onCategoryCreated(FavoriteCategory category);
    }

    public static void show(Context context, CategoryManager categoryManager,
                            CategorySelectionCallback callback) {
        show(context, categoryManager, callback, null);
    }

    public static void show(Context context, CategoryManager categoryManager,
                            CategorySelectionCallback callback, String segmentName) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        View view = LayoutInflater.from(context).inflate(R.layout.dialog_category_selection, null);

        TextView title = view.findViewById(R.id.dialog_title);
        if (segmentName != null) {
            title.setText("Select Category for \"" + segmentName + "\"");
        }

        EditText searchBox = view.findViewById(R.id.search_box);
        ListView listView = view.findViewById(R.id.category_list);
        Button cancelBtn = view.findViewById(R.id.btn_cancel);
        Button newBtn = view.findViewById(R.id.btn_new_category);

        List<FavoriteCategory> categories = categoryManager.getAllCategories();
        CategoryAdapter adapter = new CategoryAdapter(context, categories);
        listView.setAdapter(adapter);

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

        listView.setOnItemClickListener((parent, itemView, position, id) -> {
            FavoriteCategory category = adapter.getItem(position);
            if (callback != null) {
                callback.onCategorySelected(category);
            }
            dialog.dismiss();
        });

        cancelBtn.setOnClickListener(v -> dialog.dismiss());

        newBtn.setOnClickListener(v -> {
            dialog.dismiss();
            if (callback != null) {
                callback.onCreateNewCategory();
            }
        });

        dialog.setContentView(view);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
    }

    public static void showCreateCategoryDialog(Context context, CategoryManager categoryManager,
                                                CategoryCreationCallback callback) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        View view = LayoutInflater.from(context).inflate(R.layout.dialog_create_category, null);

        EditText input = view.findViewById(R.id.category_name_input);
        Button cancelBtn = view.findViewById(R.id.btn_cancel);
        Button createBtn = view.findViewById(R.id.btn_create);

        cancelBtn.setOnClickListener(v -> dialog.dismiss());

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

        dialog.setContentView(view);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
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

    private static class CategoryAdapter extends ArrayAdapter<FavoriteCategory> {
        private List<FavoriteCategory> categories;

        public CategoryAdapter(Context context, List<FavoriteCategory> categories) {
            super(context, 0, categories);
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
            if (convertView == null) {
                convertView = LayoutInflater.from(getContext())
                        .inflate(R.layout.list_item_category, parent, false);
            }

            FavoriteCategory category = categories.get(position);

            TextView nameView = convertView.findViewById(R.id.category_name);
            TextView infoView = convertView.findViewById(R.id.category_info);

            nameView.setText("📁 " + category.getName());

            String dateStr = new SimpleDateFormat("MMM dd, yyyy", Locale.US)
                    .format(new Date(category.getTimestamp()));

            infoView.setText(String.format(Locale.US, "%d segments • Created %s",
                    category.getSegmentCount(), dateStr));

            return convertView;
        }
    }
}