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
import be.kuleuven.gt.grvlfinder.segments.favorite.managers.FavoriteSegmentManager;

public class CategoryManagerDialog {

    public interface CategoryActionCallback {
        void onCategoryChanged();
    }

    public static void show(Context context, CategoryManager categoryManager,
                            FavoriteSegmentManager segmentManager, CategoryActionCallback callback) {

        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        View view = LayoutInflater.from(context)
                .inflate(R.layout.dialog_category_manager, null, false);

        EditText etSearch = view.findViewById(R.id.etSearch);
        ListView lvCategories = view.findViewById(R.id.lvCategories);
        Button btnClose = view.findViewById(R.id.btnClose);
        Button btnNewCategory = view.findViewById(R.id.btnNewCategory);

        List<FavoriteCategory> categories = categoryManager.getAllCategories();
        CategoryAdapter adapter = new CategoryAdapter(context, categories);
        lvCategories.setAdapter(adapter);

        // Zoekfunctionaliteit
        etSearch.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void afterTextChanged(Editable s) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String query = s.toString().trim();
                List<FavoriteCategory> filtered = query.isEmpty() ?
                        categoryManager.getAllCategories() :
                        categoryManager.searchCategories(query);
                adapter.updateData(filtered);
            }
        });

        btnClose.setOnClickListener(v -> dialog.dismiss());
        btnNewCategory.setOnClickListener(v -> {
            CategorySelectionDialog.showCreateCategoryDialog(context, categoryManager, category -> {
                Toast.makeText(context, "Category created: " + category.getName(), Toast.LENGTH_SHORT).show();
                adapter.updateData(categoryManager.getAllCategories());
                if (callback != null) callback.onCategoryChanged();
            });
        });

        dialog.setContentView(view);
        dialog.show();
    }

    private static class CategoryAdapter extends ArrayAdapter<FavoriteCategory> {
        private final Context context;
        private List<FavoriteCategory> categories;

        public CategoryAdapter(Context ctx, List<FavoriteCategory> cats) {
            super(ctx, 0, cats);
            this.context = ctx;
            this.categories = cats;
        }

        public void updateData(List<FavoriteCategory> newList) {
            categories = newList;
            clear();
            addAll(newList);
            notifyDataSetChanged();
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null)
                convertView = LayoutInflater.from(context)
                        .inflate(R.layout.item_category, parent, false);

            FavoriteCategory category = categories.get(position);
            TextView name = convertView.findViewById(R.id.tvCategoryName);
            TextView info = convertView.findViewById(R.id.tvCategoryInfo);

            name.setText("📁 " + category.getName());
            String dateStr = new SimpleDateFormat("MMM dd", Locale.US)
                    .format(new Date(category.getTimestamp()));
            info.setText(category.getSegmentCount() + " segments • " + dateStr);

            return convertView;
        }
    }
}
