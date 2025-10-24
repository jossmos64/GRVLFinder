package be.kuleuven.gt.grvlfinder.strava.ui;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import be.kuleuven.gt.grvlfinder.strava.config.StravaConfig;

/**
 * Builder for creating privacy and terms dialogs.
 * Displays information about data usage, privacy policies, and terms of service.
 */
public class PrivacyDialogBuilder {
    private final Context context;

    public PrivacyDialogBuilder(Context context) {
        this.context = context;
    }

    /**
     * Create and show the fancy privacy dialog
     */
    public void showPrivacyDialog() {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout mainLayout = createMainLayout();
        addHeaderIcon(mainLayout);
        addTitle(mainLayout);
        addActionButtons(mainLayout, dialog);
        addInformationSection(mainLayout);
        addCloseButton(mainLayout, dialog);

        dialog.setContentView(mainLayout);
        configureDialogWindow(dialog);
        dialog.show();
    }

    private LinearLayout createMainLayout() {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackgroundColor(Color.parseColor("#f2ead7"));
        layout.setPadding(dpToPx(24), dpToPx(24), dpToPx(24), dpToPx(24));
        return layout;
    }

    private void addHeaderIcon(LinearLayout parent) {
        TextView icon = new TextView(context);
        icon.setText("🔒");
        icon.setTextSize(56f);
        icon.setGravity(android.view.Gravity.CENTER);
        parent.addView(icon);
    }

    private void addTitle(LinearLayout parent) {
        TextView title = new TextView(context);
        title.setText("Privacy & Terms");
        title.setTextSize(26f);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Color.parseColor("#475e41"));
        title.setGravity(android.view.Gravity.CENTER);
        title.setPadding(0, dpToPx(12), 0, dpToPx(24));
        parent.addView(title);
    }

    private void addActionButtons(LinearLayout parent, Dialog dialog) {
        LinearLayout buttonContainer = new LinearLayout(context);
        buttonContainer.setOrientation(LinearLayout.VERTICAL);

        // Strava Terms Button
        Button stravaTermsBtn = createFancyButton("Strava Terms of Service", "#FC4C02");
        stravaTermsBtn.setOnClickListener(v -> openUrl(StravaConfig.STRAVA_TERMS_URL));
        buttonContainer.addView(stravaTermsBtn);
        addSpacing(buttonContainer, dpToPx(12));

        // Strava Privacy Button
        Button stravaPrivacyBtn = createFancyButton("Strava Privacy Policy", "#FC4C02");
        stravaPrivacyBtn.setOnClickListener(v -> openUrl(StravaConfig.STRAVA_PRIVACY_URL));
        buttonContainer.addView(stravaPrivacyBtn);
        addSpacing(buttonContainer, dpToPx(12));

        // GRVLFinder Privacy Button
        Button grvlPrivacyBtn = createFancyButton("GRVLFinder Privacy Policy", "#d0b58a");
        grvlPrivacyBtn.setOnClickListener(v -> openUrl(StravaConfig.GRVLFINDER_PRIVACY_URL));
        buttonContainer.addView(grvlPrivacyBtn);
        addSpacing(buttonContainer, dpToPx(20));

        parent.addView(buttonContainer);
    }

    private void addInformationSection(LinearLayout parent) {
        LinearLayout infoContainer = new LinearLayout(context);
        infoContainer.setOrientation(LinearLayout.VERTICAL);
        infoContainer.setPadding(dpToPx(12), dpToPx(16), dpToPx(12), dpToPx(16));

        GradientDrawable infoBg = new GradientDrawable();
        infoBg.setColor(Color.parseColor("#E8F5E9"));
        infoBg.setCornerRadius(dpToPx(12));
        infoContainer.setBackground(infoBg);

        TextView infoTitle = new TextView(context);
        infoTitle.setText("ℹ️ How We Use Your Data");
        infoTitle.setTextSize(14f);
        infoTitle.setTypeface(null, Typeface.BOLD);
        infoTitle.setTextColor(Color.parseColor("#2E7D32"));
        infoTitle.setPadding(0, 0, 0, dpToPx(8));
        infoContainer.addView(infoTitle);

        TextView infoText = new TextView(context);
        infoText.setText(
                "• We only access routes you select\n" +
                        "• Data cached locally for up to 7 days\n" +
                        "• Analyze routes for gravel suitability\n" +
                        "• NEVER shared with third parties\n" +
                        "• NEVER sold or used for advertising\n" +
                        "• You can revoke access anytime\n\n" +
                        "This app adds value by analyzing route suitability for gravel cycling " +
                        "and complements, not competes with, Strava's services."
        );
        infoText.setTextSize(12f);
        infoText.setTextColor(Color.parseColor("#1B5E20"));
        infoText.setLineSpacing(dpToPx(4), 1.0f);
        infoContainer.addView(infoText);

        parent.addView(infoContainer);
        addSpacing(parent, dpToPx(20));
    }

    private void addCloseButton(LinearLayout parent, Dialog dialog) {
        Button closeBtn = createFancyButton("Close", "#666666");
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        parent.addView(closeBtn);
    }

    private Button createFancyButton(String text, String colorHex) {
        Button button = new Button(context);
        button.setText(text);
        button.setTextSize(15f);
        button.setTypeface(null, Typeface.BOLD);
        button.setTextColor(Color.WHITE);
        button.setAllCaps(false);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(colorHex));
        bg.setCornerRadius(dpToPx(12));
        button.setBackground(bg);

        button.setPadding(dpToPx(20), dpToPx(16), dpToPx(20), dpToPx(16));
        button.setElevation(dpToPx(4));

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        button.setLayoutParams(params);

        return button;
    }

    private void addSpacing(LinearLayout parent, int heightPx) {
        View spacer = new View(context);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, heightPx);
        spacer.setLayoutParams(params);
        parent.addView(spacer);
    }

    private void configureDialogWindow(Dialog dialog) {
        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }
    }

    private void openUrl(String url) {
        try {
            Intent browserIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            context.startActivity(browserIntent);
        } catch (Exception e) {
            Toast.makeText(context, "Cannot open browser", Toast.LENGTH_SHORT).show();
        }
    }

    private int dpToPx(int dp) {
        float density = context.getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}