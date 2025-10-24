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
     */
    public static void loadImage(String imageUrl, ImageView imageView, Runnable onComplete) {
        if (imageUrl == null) {
            if (onComplete != null) {
                onComplete.run();
            }
            return;
        }

        new Thread(() -> {
            try {
                Bitmap bitmap = downloadBitmap(imageUrl);

                new Handler(Looper.getMainLooper()).post(() -> {
                    if (bitmap != null) {
                        imageView.setImageBitmap(bitmap);
                    }
                    if (onComplete != null) {
                        onComplete.run();
                    }
                });

            } catch (Exception e) {
                Log.e(TAG, "Error loading image", e);
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (onComplete != null) {
                        onComplete.run();
                    }
                });
            }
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
        URL url = new URL(imageUrl);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setDoInput(true);
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(READ_TIMEOUT_MS);
        connection.connect();

        InputStream input = connection.getInputStream();

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        options.inDither = false;
        options.inScaled = false;

        return BitmapFactory.decodeStream(input, null, options);
    }
}