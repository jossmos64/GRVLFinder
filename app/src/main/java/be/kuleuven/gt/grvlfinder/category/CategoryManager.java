package be.kuleuven.gt.grvlfinder.category;

import android.content.Context;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import be.kuleuven.gt.grvlfinder.segments.favorite.FavoriteCategory;
import be.kuleuven.gt.grvlfinder.segments.favorite.managers.FavoriteSegmentManager;

public class CategoryManager {
    private static final String TAG = "CategoryManager";
    private static final String CATEGORIES_FILE = "categories.json";
    private static final String DEFAULT_CATEGORY_ID = "default";
    private static final String DEFAULT_CATEGORY_NAME = "Uncategorized";

    private Context context;
    private List<FavoriteCategory> categories = new ArrayList<>();
    private Map<String, Boolean> categoryVisibility = new HashMap<>();
    private File storageFile;

    public CategoryManager(Context context) {
        this.context = context;
        this.storageFile = new File(context.getFilesDir(), CATEGORIES_FILE);
        loadCategories();
    }

    private void loadCategories() {
        if (!storageFile.exists()) {
            // Create default category
            FavoriteCategory defaultCat = new FavoriteCategory(DEFAULT_CATEGORY_NAME);
            categories.add(defaultCat);
            categoryVisibility.put(defaultCat.getId(), true);
            saveCategories();
            return;
        }

        try {
            FileInputStream fis = new FileInputStream(storageFile);
            byte[] data = new byte[(int) storageFile.length()];
            fis.read(data);
            fis.close();

            String json = new String(data, StandardCharsets.UTF_8);
            JSONObject root = new JSONObject(json);
            JSONArray categoriesArray = root.getJSONArray("categories");

            for (int i = 0; i < categoriesArray.length(); i++) {
                JSONObject catObj = categoriesArray.getJSONObject(i);
                String id = catObj.getString("id");
                String name = catObj.getString("name");
                long timestamp = catObj.getLong("timestamp");

                List<String> segmentIds = new ArrayList<>();
                JSONArray segmentsArray = catObj.getJSONArray("segments");
                for (int j = 0; j < segmentsArray.length(); j++) {
                    segmentIds.add(segmentsArray.getString(j));
                }

                FavoriteCategory category = new FavoriteCategory(id, name, segmentIds, timestamp);
                categories.add(category);

                boolean visible = catObj.optBoolean("visible", true);
                categoryVisibility.put(id, visible);
            }

            Log.d(TAG, "Loaded " + categories.size() + " categories");
        } catch (Exception e) {
            Log.e(TAG, "Error loading categories", e);
            // Create default category on error
            FavoriteCategory defaultCat = new FavoriteCategory(DEFAULT_CATEGORY_NAME);
            categories.add(defaultCat);
            categoryVisibility.put(defaultCat.getId(), true);
        }
    }

    private void saveCategories() {
        try {
            JSONObject root = new JSONObject();
            JSONArray categoriesArray = new JSONArray();

            for (FavoriteCategory cat : categories) {
                JSONObject catObj = new JSONObject();
                catObj.put("id", cat.getId());
                catObj.put("name", cat.getName());
                catObj.put("timestamp", cat.getTimestamp());
                catObj.put("visible", categoryVisibility.getOrDefault(cat.getId(), true));

                JSONArray segmentsArray = new JSONArray();
                for (String segId : cat.getSegmentIds()) {
                    segmentsArray.put(segId);
                }
                catObj.put("segments", segmentsArray);

                categoriesArray.put(catObj);
            }

            root.put("categories", categoriesArray);

            String json = root.toString(2);
            FileOutputStream fos = new FileOutputStream(storageFile);
            fos.write(json.getBytes(StandardCharsets.UTF_8));
            fos.close();

            Log.d(TAG, "Saved " + categories.size() + " categories");
        } catch (Exception e) {
            Log.e(TAG, "Error saving categories", e);
        }
    }

    public FavoriteCategory createCategory(String name) {
        FavoriteCategory category = new FavoriteCategory(name);
        categories.add(category);
        categoryVisibility.put(category.getId(), true);
        saveCategories();
        return category;
    }

    public void deleteCategory(String categoryId, boolean deleteSegments,
                               FavoriteSegmentManager segmentManager) {
        FavoriteCategory toRemove = null;
        for (FavoriteCategory cat : categories) {
            if (cat.getId().equals(categoryId)) {
                toRemove = cat;
                break;
            }
        }

        if (toRemove == null) return;

        if (deleteSegments) {
            // Delete all segments in this category
            for (String segId : toRemove.getSegmentIds()) {
                segmentManager.deleteSegment(segId, null);
            }
        } else {
            // Move segments to default category
            FavoriteCategory defaultCat = getOrCreateDefaultCategory();
            for (String segId : toRemove.getSegmentIds()) {
                defaultCat.addSegment(segId);
            }
        }

        categories.remove(toRemove);
        categoryVisibility.remove(categoryId);
        saveCategories();
    }

    public void renameCategory(String categoryId, String newName) {
        for (FavoriteCategory cat : categories) {
            if (cat.getId().equals(categoryId)) {
                cat.setName(newName);
                saveCategories();
                break;
            }
        }
    }

    public void addSegmentToCategory(String categoryId, String segmentId) {
        FavoriteCategory category = getCategoryById(categoryId);
        if (category != null) {
            category.addSegment(segmentId);
            saveCategories();
        }
    }

    public void removeSegmentFromCategory(String categoryId, String segmentId) {
        FavoriteCategory category = getCategoryById(categoryId);
        if (category != null) {
            category.removeSegment(segmentId);
            saveCategories();
        }
    }

    public void moveSegment(String segmentId, String fromCategoryId, String toCategoryId) {
        removeSegmentFromCategory(fromCategoryId, segmentId);
        addSegmentToCategory(toCategoryId, segmentId);
    }

    public FavoriteCategory getCategoryById(String categoryId) {
        for (FavoriteCategory cat : categories) {
            if (cat.getId().equals(categoryId)) {
                return cat;
            }
        }
        return null;
    }

    public FavoriteCategory getCategoryForSegment(String segmentId) {
        for (FavoriteCategory cat : categories) {
            if (cat.containsSegment(segmentId)) {
                return cat;
            }
        }
        return null;
    }

    public List<FavoriteCategory> getAllCategories() {
        return new ArrayList<>(categories);
    }

    public List<FavoriteCategory> searchCategories(String query) {
        List<FavoriteCategory> results = new ArrayList<>();
        String lowerQuery = query.toLowerCase();

        for (FavoriteCategory cat : categories) {
            if (cat.getName().toLowerCase().contains(lowerQuery)) {
                results.add(cat);
            }
        }

        return results;
    }

    public void setCategoryVisibility(String categoryId, boolean visible) {
        categoryVisibility.put(categoryId, visible);
        saveCategories();
    }

    public boolean isCategoryVisible(String categoryId) {
        return categoryVisibility.getOrDefault(categoryId, true);
    }

    public void setAllCategoriesVisibility(boolean visible) {
        for (String id : categoryVisibility.keySet()) {
            categoryVisibility.put(id, visible);
        }
        saveCategories();
    }

    private FavoriteCategory getOrCreateDefaultCategory() {
        for (FavoriteCategory cat : categories) {
            if (cat.getName().equals(DEFAULT_CATEGORY_NAME)) {
                return cat;
            }
        }

        FavoriteCategory defaultCat = new FavoriteCategory(DEFAULT_CATEGORY_NAME);
        categories.add(defaultCat);
        categoryVisibility.put(defaultCat.getId(), true);
        saveCategories();
        return defaultCat;
    }

    public FavoriteCategory getDefaultCategory() {
        return getOrCreateDefaultCategory();
    }
}