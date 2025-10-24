package be.kuleuven.gt.grvlfinder.streetview.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/**
 * Builder for creating street view related dialogs
 */
public class StreetViewDialogBuilder {

    /**
     * Create a loading dialog
     */
    public static Dialog createLoadingDialog(Context context) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(Color.parseColor("#f2ead7"));
        container.setPadding(dpToPx(context, 32), dpToPx(context, 32),
                dpToPx(context, 32), dpToPx(context, 32));
        container.setGravity(Gravity.CENTER);

        TextView icon = new TextView(context);
        icon.setText("📸");
        icon.setTextSize(56f);
        icon.setGravity(Gravity.CENTER);
        container.addView(icon);

        TextView title = new TextView(context);
        title.setText("Finding Street View");
        title.setTextSize(20f);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.parseColor("#475e41"));
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dpToPx(context, 16), 0, 0);
        container.addView(title);

        ProgressBar progress = new ProgressBar(context);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        progressParams.setMargins(0, dpToPx(context, 24), 0, 0);
        container.addView(progress, progressParams);

        dialog.setContentView(container);
        dialog.setCancelable(true);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        return dialog;
    }

    /**
     * Convert dp to pixels
     */
    public static int dpToPx(Context context, int dp) {
        float density = context.getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}