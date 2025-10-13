package be.kuleuven.gt.grvlfinder.bike_type;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import java.util.Map;

import be.kuleuven.gt.grvlfinder.R;

public class CustomCriteriaDialog {

    private static final CriteriaItem[] CRITERIA = {
            new CriteriaItem("surface", "Surface Type",
                    "Gravel roads score higher, asphalt roads score lower", "🛣️"),
            new CriteriaItem("smoothness", "Surface Smoothness",
                    "Rewards smoother surfaces, penalizes rough surfaces", "✨"),
            new CriteriaItem("tracktype", "Track Grade",
                    "Grade 2-3 tracks score higher, Grade 1 (best) scores lower", "🏞️"),
            new CriteriaItem("bicycle", "Bicycle Access",
                    "Rewards explicit bicycle access, penalizes restrictions", "🚴"),
            new CriteriaItem("width", "Path Width",
                    "Wider paths score higher, very narrow paths score lower", "↔️"),
            new CriteriaItem("length", "Segment Length",
                    "Longer segments score higher, very short segments score lower", "📏"),
            new CriteriaItem("slope", "Slope Penalty",
                    "Penalizes steep slopes (12%+). Set to 0 to ignore slopes", "📐")
    };

    public interface CustomCriteriaCallback {
        void onCriteriaSaved(Map<String, Integer> weights);
    }

    public static void show(Context context, Map<String, Integer> currentWeights,
                            CustomCriteriaCallback callback) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);

        View view = LayoutInflater.from(context).inflate(R.layout.dialog_custom_criteria, null);
        LinearLayout container = view.findViewById(R.id.sliders_container);
        Button cancelBtn = view.findViewById(R.id.btn_cancel);
        Button saveBtn = view.findViewById(R.id.btn_save);

        // Create a copy of weights to modify
        Map<String, Integer> tempWeights = new java.util.HashMap<>(currentWeights);

        for (CriteriaItem item : CRITERIA) {
            addSliderCard(container, item, tempWeights);
        }

        cancelBtn.setOnClickListener(v -> dialog.dismiss());

        saveBtn.setOnClickListener(v -> {
            if (callback != null) {
                callback.onCriteriaSaved(tempWeights);
            }
            dialog.dismiss();
        });

        dialog.setContentView(view);
        dialog.show();
    }

    private static void addSliderCard(LinearLayout parent, CriteriaItem item,
                                      Map<String, Integer> weights) {
        Context context = parent.getContext();
        View card = LayoutInflater.from(context).inflate(R.layout.item_criteria_slider, parent, false);

        TextView emojiView = card.findViewById(R.id.criteria_emoji);
        TextView labelView = card.findViewById(R.id.criteria_label);
        TextView valueView = card.findViewById(R.id.criteria_value);
        TextView descView = card.findViewById(R.id.criteria_description);
        SeekBar seekBar = card.findViewById(R.id.criteria_seekbar);

        int currentVal = weights.getOrDefault(item.key, 0);

        emojiView.setText(item.emoji + " ");
        labelView.setText(item.displayName);
        valueView.setText(String.valueOf(currentVal));
        descView.setText(item.description);
        seekBar.setProgress(Math.max(0, Math.min(15, currentVal)));

        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser) {
                    weights.put(item.key, progress);
                    valueView.setText(String.valueOf(progress));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        parent.addView(card);
    }

    private static class CriteriaItem {
        final String key;
        final String displayName;
        final String description;
        final String emoji;

        CriteriaItem(String key, String displayName, String description, String emoji) {
            this.key = key;
            this.displayName = displayName;
            this.description = description;
            this.emoji = emoji;
        }
    }
}