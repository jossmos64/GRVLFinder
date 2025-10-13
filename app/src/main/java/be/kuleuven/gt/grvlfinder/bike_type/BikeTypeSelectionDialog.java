package be.kuleuven.gt.grvlfinder.bike_type;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import be.kuleuven.gt.grvlfinder.R;

public class BikeTypeSelectionDialog {

    public interface BikeTypeSelectionCallback {
        void onBikeTypeSelected(BikeType bikeType);
        void onCustomCriteriaRequested();
        void onElevationSettingChanged(boolean enabled);
    }

    public static void show(Context context, BikeType currentType, boolean elevationEnabled,
                            BikeTypeSelectionCallback callback) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        View root = LayoutInflater.from(context).inflate(R.layout.dialog_bike_type_selection, null);
        dialog.setContentView(root);

        LinearLayout bikeTypeContainer = root.findViewById(R.id.bike_type_container);
        CheckBox elevationCheckbox = root.findViewById(R.id.elevation_checkbox);
        View elevationCard = root.findViewById(R.id.elevation_card);

        // Elevation checkbox
        elevationCheckbox.setChecked(elevationEnabled);
        elevationCheckbox.setOnCheckedChangeListener((v, isChecked) -> {
            if (callback != null) callback.onElevationSettingChanged(isChecked);
        });

        // Dynamisch de bike type cards toevoegen
        LayoutInflater inflater = LayoutInflater.from(context);
        for (BikeType bikeType : BikeType.values()) {
            View card = inflater.inflate(R.layout.item_bike_type_card, bikeTypeContainer, false);
            TextView name = card.findViewById(R.id.bike_type_name);
            TextView desc = card.findViewById(R.id.bike_type_description);
            TextView badge = card.findViewById(R.id.bike_type_badge);
            View customButton = card.findViewById(R.id.custom_button);

            name.setText(bikeType.getFullDisplayName());
            desc.setText(bikeType.getDescription());

            // Toon badge afhankelijk van type
            switch (bikeType) {
                case RACE_ROAD:
                case GRAVEL_BIKE:
                    badge.setText("Elevation optional");
                    break;
                case RACE_BIKEPACKING:
                case GRAVEL_BIKEPACKING:
                    badge.setText("Elevation always enabled");
                    break;
                case CUSTOM:
                    badge.setText("Configurable");
                    customButton.setVisibility(View.VISIBLE);
                    customButton.setOnClickListener(v -> {
                        if (callback != null) callback.onCustomCriteriaRequested();
                    });
                    break;
            }
            card.setSelected(bikeType == currentType);

            card.setOnClickListener(v -> {
                if (callback != null) callback.onBikeTypeSelected(bikeType);
                dialog.dismiss();
            });

            bikeTypeContainer.addView(card);
        }

        updateElevationVisibility(elevationCard, currentType);
        dialog.show();
    }

    private static void updateElevationVisibility(View elevationCard, BikeType bikeType) {
        if (bikeType == BikeType.RACE_BIKEPACKING || bikeType == BikeType.GRAVEL_BIKEPACKING)
            elevationCard.setVisibility(View.GONE);
        else
            elevationCard.setVisibility(View.VISIBLE);
    }
}
