package be.kuleuven.gt.grvlfinder.streetview.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.util.Log;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import be.kuleuven.gt.grvlfinder.streetview.model.MapillaryImage;
import be.kuleuven.gt.grvlfinder.streetview.model.MapillarySequence;
import be.kuleuven.gt.grvlfinder.streetview.playback.StreetViewAutoPlayer;
import be.kuleuven.gt.grvlfinder.streetview.util.ImageLoader;

/**
 * Full-screen viewer for Mapillary street view images
 */
public class StreetViewViewer {
    private static final String TAG = "StreetViewViewer";

    private final Context context;
    private final MapillarySequence sequence;

    private Dialog dialog;
    private ImageView mainImageView;
    private ProgressBar loadingProgress;
    private TextView positionText;
    private SeekBar positionSlider;
    private ImageButton playPauseButton;

    private StreetViewAutoPlayer autoPlayer;
    private boolean isLoadingImage = false;
    private int pendingImageIndex = -1;

    public StreetViewViewer(Context context, MapillarySequence sequence) {
        this.context = context;
        this.sequence = sequence;
        setupAutoPlayer();
    }

    /**
     * Show the viewer dialog
     */
    public void show() {
        createDialog();
        // Hide loading spinner immediately
        if (loadingProgress != null) {
            loadingProgress.setVisibility(android.view.View.GONE);
        }
        displayCurrentImage();
        dialog.show();
    }

    /**
     * Dismiss the viewer
     */
    public void dismiss() {
        if (autoPlayer != null) {
            autoPlayer.cleanup();
        }
        if (dialog != null && dialog.isShowing()) {
            dialog.dismiss();
        }
    }

    private void setupAutoPlayer() {
        autoPlayer = new StreetViewAutoPlayer(sequence, new StreetViewAutoPlayer.AutoPlayListener() {
            @Override
            public void onImageIndexChanged(int newIndex) {
                // Don't advance if we're still loading the current image
                if (isLoadingImage) {
                    Log.d(TAG, "Skipping frame " + newIndex + " - previous image still loading");
                    pendingImageIndex = newIndex;
                    return;
                }

                updateSlider();
                displayCurrentImage();
            }

            @Override
            public void onPlaybackComplete() {
                updatePlayPauseButton();
                Toast.makeText(context, "Reached end of road", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void createDialog() {
        dialog = new Dialog(context, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                    WindowManager.LayoutParams.FLAG_FULLSCREEN);
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT);
        }

        LinearLayout mainContainer = createMainContainer();
        dialog.setContentView(mainContainer);
        dialog.setOnDismissListener(d -> autoPlayer.stop());
    }

    private LinearLayout createMainContainer() {
        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(Color.BLACK);
        container.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        // Top bar
        positionText = new TextView(context);
        LinearLayout topBar = StreetViewControlsFactory.createTopBar(context, positionText);
        container.addView(topBar);

        // Image viewer
        FrameLayout imageContainer = createImageContainer();
        container.addView(imageContainer);

        // Control bar
        playPauseButton = new ImageButton(context);
        positionSlider = new SeekBar(context);
        LinearLayout controlBar = StreetViewControlsFactory.createControlBar(
                context, playPauseButton, positionSlider);
        setupControls();
        container.addView(controlBar);

        // Bottom bar
        Button closeButton = StreetViewControlsFactory.createStyledButton(context, "✕ Close");
        closeButton.setOnClickListener(v -> dismiss());
        LinearLayout bottomBar = StreetViewControlsFactory.createBottomBar(context, closeButton);
        container.addView(bottomBar);

        return container;
    }

    private FrameLayout createImageContainer() {
        FrameLayout imageContainer = new FrameLayout(context);
        LinearLayout.LayoutParams imageParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        );
        imageContainer.setLayoutParams(imageParams);
        imageContainer.setBackgroundColor(Color.BLACK);

        mainImageView = new ImageView(context);
        mainImageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        mainImageView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        imageContainer.addView(mainImageView);

        // No loading spinner - instant image transitions
        loadingProgress = null;

        return imageContainer;
    }

    private void setupControls() {
        playPauseButton.setOnClickListener(v -> togglePlayback());

        positionSlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    if (autoPlayer.isPlaying()) {
                        autoPlayer.stop();
                        updatePlayPauseButton();
                    }

                    // Wait for current image to finish loading before jumping
                    if (isLoadingImage) {
                        return;
                    }

                    sequence.setProgress(progress / 100.0);
                    displayCurrentImage();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                if (autoPlayer.isPlaying()) {
                    autoPlayer.stop();
                    updatePlayPauseButton();
                }
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    private void togglePlayback() {
        // Don't allow playback to start if image is loading
        if (isLoadingImage && !autoPlayer.isPlaying()) {
            Toast.makeText(context, "Please wait for image to load", Toast.LENGTH_SHORT).show();
            return;
        }

        autoPlayer.toggle();
        updatePlayPauseButton();

        if (autoPlayer.isPlaying()) {
            Toast.makeText(context, "🚗 Drive-through started", Toast.LENGTH_SHORT).show();
        }
    }

    private void updatePlayPauseButton() {
        if (playPauseButton != null) {
            int iconRes = autoPlayer.isPlaying() ?
                    android.R.drawable.ic_media_pause :
                    android.R.drawable.ic_media_play;
            playPauseButton.setImageResource(iconRes);
        }
    }

    private void updateSlider() {
        if (positionSlider != null) {
            positionSlider.setOnSeekBarChangeListener(null);
            positionSlider.setProgress((int) (sequence.getProgress() * 100));
            setupControls();
        }
    }

    private void displayCurrentImage() {
        MapillaryImage image = sequence.getCurrentImage();
        if (image == null) {
            return;
        }

        // If already loading, queue this request
        if (isLoadingImage) {
            Log.d(TAG, "Image already loading, queuing request for index " + sequence.getCurrentIndex());
            pendingImageIndex = sequence.getCurrentIndex();
            return;
        }

        updatePositionText();
        updateSlider();

        isLoadingImage = true;
        // Don't show loading spinner or dim the image during transitions
        // mainImageView.setAlpha(0.5f);

        String imageUrl = image.getBestQualityUrl();
        Log.d(TAG, "Loading image " + (sequence.getCurrentIndex() + 1) + "/" + sequence.size());

        ImageLoader.loadImage(imageUrl, mainImageView, () -> {
            // Image loaded successfully - no fade animation, just instant update
            isLoadingImage = false;

            // If there's a pending image request, process it now
            if (pendingImageIndex >= 0 && pendingImageIndex != sequence.getCurrentIndex()) {
                Log.d(TAG, "Processing pending image index: " + pendingImageIndex);
                sequence.setCurrentIndex(pendingImageIndex);
                pendingImageIndex = -1;
                displayCurrentImage();
            }

            Log.d(TAG, String.format("Image loaded: %d/%d",
                    sequence.getCurrentIndex() + 1, sequence.size()));
        });
    }

    private void updatePositionText() {
        if (positionText != null) {
            double progressPercent = sequence.getProgress() * 100.0;
            positionText.setText(String.format("Image %d/%d (%.0f%%)",
                    sequence.getCurrentIndex() + 1,
                    sequence.size(),
                    progressPercent));
        }
    }
}