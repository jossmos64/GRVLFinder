package be.kuleuven.gt.grvlfinder.streetview.util;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.ImageView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Utility for loading images from URLs with caching support
 */
public class ImageLoader {
    private static final String TAG = "ImageLoader";
    private static final int CONNECT_TIMEOUT_MS = 10000;
    private static final int READ_TIMEOUT_MS = 15000;

    public interface ImageLoadCallback {
        void onImageLoaded(Bitmap bitmap);
        void onLoadFailed();
    }

    /**
     * Load an image from URL and display it in an ImageView
     * ALWAYS calls onComplete, even on failure
     */
    public static void loadImage(String imageUrl, ImageView imageView, Runnable onComplete) {
        if (imageUrl == null) {
            Log.w(TAG, "Image URL is null");
            if (onComplete != null) {
                onComplete.run();
            }
            return;
        }

        new Thread(() -> {
            Bitmap bitmap = null;
            boolean success = false;

            try {
                Log.d(TAG, "Starting image download: " + imageUrl);
                bitmap = downloadBitmap(imageUrl);
                success = (bitmap != null);

                if (success) {
                    Log.d(TAG, "Image downloaded successfully");
                } else {
                    Log.w(TAG, "Downloaded bitmap is null");
                }
            } catch (Exception e) {
                Log.e(TAG, "Error loading image: " + e.getMessage(), e);
                success = false;
            }

            final Bitmap finalBitmap = bitmap;
            final boolean finalSuccess = success;

            new Handler(Looper.getMainLooper()).post(() -> {
                if (finalSuccess && finalBitmap != null) {
                    imageView.setImageBitmap(finalBitmap);
                } else {
                    Log.w(TAG, "Failed to load image, keeping previous image");
                    // Keep the previous image displayed rather than clearing
                }

                // ALWAYS call onComplete, regardless of success/failure
                if (onComplete != null) {
                    onComplete.run();
                }
            });
        }).start();
    }

    /**
     * Load an image with callback - returns bitmap for more control
     */
    public static void loadImageWithCallback(String imageUrl, ImageLoadCallback callback) {
        if (imageUrl == null) {
            new Handler(Looper.getMainLooper()).post(callback::onLoadFailed);
            return;
        }

        new Thread(() -> {
            try {
                Bitmap bitmap = downloadBitmap(imageUrl);

                new Handler(Looper.getMainLooper()).post(() -> {
                    if (bitmap != null) {
                        callback.onImageLoaded(bitmap);
                    } else {
                        callback.onLoadFailed();
                    }
                });

            } catch (Exception e) {
                Log.e(TAG, "Error loading image", e);
                new Handler(Looper.getMainLooper()).post(callback::onLoadFailed);
            }
        }).start();
    }

    /**
     * Download bitmap from URL (blocking operation - call from background thread)
     */
    private static Bitmap downloadBitmap(String imageUrl) throws Exception {
        HttpURLConnection connection = null;
        InputStream input = null;

        try {
            URL url = new URL(imageUrl);
            connection = (HttpURLConnection) url.openConnection();
            connection.setDoInput(true);
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setRequestProperty("User-Agent", "GravelFinder/1.0");
            connection.connect();

            int responseCode = connection.getResponseCode();
            if (responseCode != HttpURLConnection.HTTP_OK) {
                throw new Exception("HTTP error code: " + responseCode);
            }

            input = connection.getInputStream();

            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inPreferredConfig = Bitmap.Config.ARGB_8888;
            options.inDither = false;
            options.inScaled = false;

            Bitmap bitmap = BitmapFactory.decodeStream(input, null, options);

            if (bitmap == null) {
                throw new Exception("BitmapFactory.decodeStream returned null");
            }

            return bitmap;

        } finally {
            if (input != null) {
                try {
                    input.close();
                } catch (Exception e) {
                    Log.w(TAG, "Error closing input stream", e);
                }
            }
            if (connection != null) {
                connection.disconnect();
            }
        }
    }
}