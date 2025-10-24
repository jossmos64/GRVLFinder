package be.kuleuven.gt.grvlfinder.streetview.playback;

import android.os.Handler;
import android.os.Looper;

import be.kuleuven.gt.grvlfinder.streetview.model.MapillarySequence;

/**
 * Handles automatic playback through a Mapillary sequence
 */
public class StreetViewAutoPlayer {
    private static final long AUTOPLAY_INTERVAL_MS = 200;

    private final MapillarySequence sequence;
    private final AutoPlayListener listener;
    private final Handler handler;

    private boolean isPlaying;
    private Runnable playbackRunnable;

    public interface AutoPlayListener {
        void onImageIndexChanged(int newIndex);
        void onPlaybackComplete();
    }

    public StreetViewAutoPlayer(MapillarySequence sequence, AutoPlayListener listener) {
        this.sequence = sequence;
        this.listener = listener;
        this.handler = new Handler(Looper.getMainLooper());
        this.isPlaying = false;
    }

    /**
     * Start automatic playback
     */
    public void start() {
        if (isPlaying || sequence.isEmpty()) {
            return;
        }

        isPlaying = true;

        playbackRunnable = new Runnable() {
            @Override
            public void run() {
                if (!isPlaying) return;

                if (sequence.hasNext()) {
                    sequence.next();
                    listener.onImageIndexChanged(sequence.getCurrentIndex());
                    handler.postDelayed(this, AUTOPLAY_INTERVAL_MS);
                } else {
                    stop();
                    listener.onPlaybackComplete();
                }
            }
        };

        handler.postDelayed(playbackRunnable, AUTOPLAY_INTERVAL_MS);
    }

    /**
     * Stop automatic playback
     */
    public void stop() {
        isPlaying = false;
        if (handler != null && playbackRunnable != null) {
            handler.removeCallbacks(playbackRunnable);
        }
    }

    /**
     * Toggle playback state
     */
    public void toggle() {
        if (isPlaying) {
            stop();
        } else {
            start();
        }
    }

    public boolean isPlaying() {
        return isPlaying;
    }

    /**
     * Clean up resources
     */
    public void cleanup() {
        stop();
    }
}