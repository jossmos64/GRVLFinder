package be.kuleuven.gt.grvlfinder.streetview.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Represents a sequence of Mapillary images taken by a single photographer
 */
public class MapillarySequence {
    private final List<MapillaryImage> images;
    private int currentIndex;

    public MapillarySequence(List<MapillaryImage> images) {
        this.images = new ArrayList<>(images);
        this.currentIndex = 0;
    }

    public List<MapillaryImage> getImages() {
        return Collections.unmodifiableList(images);
    }

    public int size() {
        return images.size();
    }

    public boolean isEmpty() {
        return images.isEmpty();
    }

    public MapillaryImage getImageAt(int index) {
        if (index < 0 || index >= images.size()) {
            return null;
        }
        return images.get(index);
    }

    public MapillaryImage getCurrentImage() {
        return getImageAt(currentIndex);
    }

    public int getCurrentIndex() {
        return currentIndex;
    }

    public void setCurrentIndex(int index) {
        if (index >= 0 && index < images.size()) {
            this.currentIndex = index;
        }
    }

    public boolean hasNext() {
        return currentIndex < images.size() - 1;
    }

    public boolean hasPrevious() {
        return currentIndex > 0;
    }

    public MapillaryImage next() {
        if (hasNext()) {
            currentIndex++;
            return getCurrentImage();
        }
        return null;
    }

    public MapillaryImage previous() {
        if (hasPrevious()) {
            currentIndex--;
            return getCurrentImage();
        }
        return null;
    }

    public double getProgress() {
        if (images.isEmpty()) return 0.0;
        return (double) currentIndex / (images.size() - 1);
    }

    public void setProgress(double progress) {
        int index = (int) (progress * (images.size() - 1));
        setCurrentIndex(index);
    }
}