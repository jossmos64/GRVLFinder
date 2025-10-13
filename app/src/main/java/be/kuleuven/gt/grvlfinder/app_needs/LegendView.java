package be.kuleuven.gt.grvlfinder.app_needs;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import be.kuleuven.gt.grvlfinder.R;
import be.kuleuven.gt.grvlfinder.bike_type.BikeType;

public class LegendView {
    public static View create(Context context) {
        return LayoutInflater.from(context).inflate(R.layout.view_legend, null, false);
    }

    public static void updateForBikeType(View legendView, BikeType bikeType) {
        if (legendView == null) return;

        TextView legendTitle = legendView.findViewById(R.id.legendTitle);
        TextView greenLabel = legendView.findViewById(R.id.greenLabel);
        TextView yellowLabel = legendView.findViewById(R.id.yellowLabel);
        TextView redLabel = legendView.findViewById(R.id.redLabel);

        if (legendTitle == null || greenLabel == null || yellowLabel == null || redLabel == null) {
            return;
        }

        switch (bikeType) {
            case RACE_ROAD:
                legendTitle.setText("🚴‍♂️ Race Roads");
                greenLabel.setText("  Excellent Roads");
                yellowLabel.setText("  Acceptable Roads");
                redLabel.setText("  Avoid");
                break;

            case GRAVEL_BIKE:
                legendTitle.setText("🚵‍♂️ Gravel Paths");
                greenLabel.setText("  Prime Gravel");
                yellowLabel.setText("  Unsure Gravel");
                redLabel.setText("  wrong bike");
                break;

            case RACE_BIKEPACKING:
                legendTitle.setText("🎒🚴‍♂️ Touring");
                greenLabel.setText("  Easy Touring");
                yellowLabel.setText("  Manageable");
                redLabel.setText("  Too Steep/Rough");
                break;

            case GRAVEL_BIKEPACKING:
                legendTitle.setText("🎒🚵‍♂️ Adventure");
                greenLabel.setText("  Great Adventure");
                yellowLabel.setText("  Challenging");
                redLabel.setText("  Extreme");
                break;

            case CUSTOM:
                legendTitle.setText("⚙️ Custom Criteria");
                greenLabel.setText("  High Score");
                yellowLabel.setText("  Medium Score");
                redLabel.setText("  Low Score");
                break;

            default:
                legendTitle.setText("Gravel Legend");
                greenLabel.setText("  Good Gravel");
                yellowLabel.setText("  OK");
                redLabel.setText("  No Go Zone");
                break;
        }
    }
}