// SegmentDiagnosticHelper.java - NEW DIAGNOSTIC CLASS
package be.kuleuven.gt.grvlfinder.segments.utils;

import android.content.Context;
import android.util.Log;
import android.widget.Toast;

import org.osmdroid.util.GeoPoint;

import java.io.File;
import java.util.List;

/**
 * Diagnostic helper to test and debug segment saving issues
 * Use this to identify where the problem occurs
 */
public class SegmentDiagnosticHelper {
    private static final String TAG = "SegmentDiagnostic";

    /**
     * Run comprehensive diagnostics on segment saving system
     */
    public static void runDiagnostics(Context context) {
        Log.d(TAG, "========== SEGMENT DIAGNOSTICS START ==========");

        // Test 1: Context
        testContext(context);

        // Test 2: Storage directory
        testStorageDirectory(context);

        // Test 3: File permissions
        testFilePermissions(context);

        // Test 4: Create test file
        testFileCreation(context);

        Log.d(TAG, "========== SEGMENT DIAGNOSTICS END ==========");
    }

    private static void testContext(Context context) {
        if (context == null) {
            Log.e(TAG, "FAIL: Context is null");
            return;
        }
        Log.d(TAG, "PASS: Context is valid");

        File filesDir = context.getFilesDir();
        if (filesDir == null) {
            Log.e(TAG, "FAIL: getFilesDir() returned null");
        } else {
            Log.d(TAG, "PASS: Files directory: " + filesDir.getAbsolutePath());
        }
    }

    private static void testStorageDirectory(Context context) {
        File storageDir = new File(context.getFilesDir(), "FavoriteSegments");

        Log.d(TAG, "Storage dir path: " + storageDir.getAbsolutePath());
        Log.d(TAG, "Storage dir exists: " + storageDir.exists());
        Log.d(TAG, "Storage dir is directory: " + storageDir.isDirectory());

        if (!storageDir.exists()) {
            boolean created = storageDir.mkdirs();
            Log.d(TAG, "Storage dir created: " + created);

            if (!created) {
                Log.e(TAG, "FAIL: Could not create storage directory");
                return;
            }
        }

        Log.d(TAG, "PASS: Storage directory exists");
    }

    private static void testFilePermissions(Context context) {
        File storageDir = new File(context.getFilesDir(), "FavoriteSegments");

        if (!storageDir.exists()) {
            storageDir.mkdirs();
        }

        boolean canRead = storageDir.canRead();
        boolean canWrite = storageDir.canWrite();
        boolean canExecute = storageDir.canExecute();

        Log.d(TAG, "Can read: " + canRead);
        Log.d(TAG, "Can write: " + canWrite);
        Log.d(TAG, "Can execute: " + canExecute);

        if (!canWrite) {
            Log.e(TAG, "FAIL: Cannot write to storage directory");
        } else {
            Log.d(TAG, "PASS: Storage directory is writable");
        }
    }

    private static void testFileCreation(Context context) {
        File storageDir = new File(context.getFilesDir(), "FavoriteSegments");
        if (!storageDir.exists()) {
            storageDir.mkdirs();
        }

        File testFile = new File(storageDir, "test_diagnostic.txt");

        try {
            boolean created = testFile.createNewFile();
            Log.d(TAG, "Test file created: " + created);

            if (created || testFile.exists()) {
                Log.d(TAG, "PASS: Can create files in storage directory");

                // Clean up
                boolean deleted = testFile.delete();
                Log.d(TAG, "Test file deleted: " + deleted);
            } else {
                Log.e(TAG, "FAIL: Could not create test file");
            }
        } catch (Exception e) {
            Log.e(TAG, "FAIL: Exception creating test file", e);
        }
    }

    /**
     * Test saving a simple segment
     */
    public static void testSimpleSegmentSave(Context context) {
        Log.d(TAG, "========== TESTING SIMPLE SEGMENT SAVE ==========");

        // Create test points
        List<GeoPoint> testPoints = createTestPoints();
        Log.d(TAG, "Created " + testPoints.size() + " test points");

        // Try to save
        // This would use your FavoriteSegmentManager
        Log.d(TAG, "Test segment ready for saving");
        Toast.makeText(context, "Test points created. Check logcat for details.", Toast.LENGTH_LONG).show();
    }

    private static List<GeoPoint> createTestPoints() {
        List<GeoPoint> points = new java.util.ArrayList<>();

        // Create a simple square path
        points.add(new GeoPoint(50.8503, 3.5260)); // Kortrijk area
        points.add(new GeoPoint(50.8513, 3.5260));
        points.add(new GeoPoint(50.8513, 3.5270));
        points.add(new GeoPoint(50.8503, 3.5270));
        points.add(new GeoPoint(50.8503, 3.5260));

        return points;
    }

    /**
     * Validate points before saving
     */
    public static String validatePoints(List<GeoPoint> points) {
        if (points == null) {
            return "ERROR: Points list is null";
        }

        if (points.isEmpty()) {
            return "ERROR: Points list is empty";
        }

        if (points.size() < 2) {
            return "ERROR: Need at least 2 points, have " + points.size();
        }

        for (int i = 0; i < points.size(); i++) {
            GeoPoint pt = points.get(i);
            if (pt == null) {
                return "ERROR: Point " + i + " is null";
            }

            double lat = pt.getLatitude();
            double lon = pt.getLongitude();

            if (lat < -90 || lat > 90) {
                return "ERROR: Invalid latitude at point " + i + ": " + lat;
            }

            if (lon < -180 || lon > 180) {
                return "ERROR: Invalid longitude at point " + i + ": " + lon;
            }
        }

        return "OK: All points valid";
    }

    /**
     * Log detailed information about a segment save attempt
     */
    public static void logSaveAttempt(String segmentName, List<GeoPoint> points, String categoryId) {
        Log.d(TAG, "========== SAVE ATTEMPT ==========");
        Log.d(TAG, "Segment name: " + segmentName);
        Log.d(TAG, "Points count: " + (points != null ? points.size() : "null"));
        Log.d(TAG, "Category ID: " + categoryId);
        Log.d(TAG, "Validation: " + validatePoints(points));
        Log.d(TAG, "=================================");
    }
}