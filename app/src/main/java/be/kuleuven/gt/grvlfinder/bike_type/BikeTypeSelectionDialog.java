package be.kuleuven.gt.grvlfinder.bike_type;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import be.kuleuven.gt.grvlfinder.R;

public class BikeTypeSelectionDialog {

    public interface BikeTypeSelectionCallback {
        void onBikeTypeSelected(BikeType bikeType);
        void onCustomCriteriaRequested();
    }

    public static void show(Context context, BikeType currentType,
                            BikeTypeSelectionCallback callback) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        View root = LayoutInflater.from(context).inflate(R.layout.dialog_bike_type_selection, null);
        dialog.setContentView(root);

        LinearLayout bikeTypeContainer = root.findViewById(R.id.bike_type_container);

        LayoutInflater inflater = LayoutInflater.from(context);
        for (BikeType bikeType : BikeType.values()) {
            View card = inflater.inflate(R.layout.item_bike_type_card, bikeTypeContainer, false);
            TextView name = card.findViewById(R.id.bike_type_name);
            TextView desc = card.findViewById(R.id.bike_type_description);
            TextView badge = card.findViewById(R.id.bike_type_badge);
            View customButton = card.findViewById(R.id.custom_button);

            name.setText(bikeType.getFullDisplayName());
            desc.setText(bikeType.getDescription());

            switch (bikeType) {
                case RACE_ROAD:
                case GRAVEL_BIKE:
                    badge.setText("Elevation always enabled");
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
        dialog.show();
    }
}