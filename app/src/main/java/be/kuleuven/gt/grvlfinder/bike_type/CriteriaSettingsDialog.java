package be.kuleuven.gt.grvlfinder.bike_type;

import android.content.Context;
import android.content.SharedPreferences;
import android.preference.PreferenceManager;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import java.util.Map;

import be.kuleuven.gt.grvlfinder.R;

public class CriteriaSettingsDialog {

    private static final CriteriaItem[] CRITERIA = {
            new CriteriaItem("surface", "Surface Type",
                    "Gravel roads score higher, asphalt roads score lower", "🛣️"),
            new CriteriaItem("smoothness", "Surface Smoothness",
                    "Rewards smoother surfaces, penalizes rough surfaces", "✨"),
            new CriteriaItem("tracktype", "Track Grade",
                    "Grade 2-3 tracks score higher, Grade 1 scores lower", "🏞️"),
            new CriteriaItem("bicycle", "Bicycle Access",
                    "Rewards explicit bicycle access, penalizes restrictions", "🚴"),
            new CriteriaItem("width", "Path Width",
                    "Wider paths score higher, very narrow paths score lower", "↔️"),
            new CriteriaItem("length", "Segment Length",
                    "Longer segments score higher, very short segments score lower", "📏"),
            new CriteriaItem("slope", "Slope Penalty",
                    "Penalizes steep slopes (12%+). Set to 0 to ignore slopes", "📈")
    };

    public static void show(Context context, Map<String, Integer> weights) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);

        View view = LayoutInflater.from(context).inflate(R.layout.dialog_criteria_settings, null);
        LinearLayout container = view.findViewById(R.id.sliders_container);

        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);

        for (CriteriaItem item : CRITERIA) {
            addSliderCard(container, item, weights, prefs);
        }

        dialog.setContentView(view);
        dialog.show();
    }

    private static void addSliderCard(LinearLayout parent, CriteriaItem item,
                                      Map<String, Integer> weights, SharedPreferences prefs) {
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
        seekBar.setProgress(Math.max(0, Math.min(10, currentVal)));

        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser) {
                    weights.put(item.key, progress);
                    valueView.setText(String.valueOf(progress));
                    prefs.edit().putInt("weight_" + item.key, progress).apply();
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