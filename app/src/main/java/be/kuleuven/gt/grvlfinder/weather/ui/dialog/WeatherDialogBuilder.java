package be.kuleuven.gt.grvlfinder.weather.ui.dialog;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;

import be.kuleuven.gt.grvlfinder.weather.model.WeatherCondition;

public class WeatherDialogBuilder {
    private final Context context;
    private final WeatherCondition condition;

    public WeatherDialogBuilder(Context context, WeatherCondition condition) {
        this.context = context;
        this.condition = condition;
    }

    public Dialog build() {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout mainLayout = new LinearLayout(context);
        mainLayout.setOrientation(LinearLayout.VERTICAL);
        mainLayout.setPadding(0, 0, 0, 0);
        mainLayout.setBackgroundColor(Color.parseColor("#F5F5F5"));

        // Header with gradient
        mainLayout.addView(createHeader());

        // Content
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(24, 24, 24, 24);

        content.addView(new SummaryCardBuilder(context, condition).build());
        content.addView(createSpacing(16));
        content.addView(new DailyBreakdownCardBuilder(context, condition).build());
        content.addView(createSpacing(16));
        content.addView(new ImpactCardBuilder(context, condition).build());
        content.addView(createSpacing(24));
        content.addView(createCloseButton(dialog));

        mainLayout.addView(content);
        dialog.setContentView(mainLayout);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        return dialog;
    }

    private LinearLayout createHeader() {
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(32, 40, 32, 40);
        header.setGravity(Gravity.CENTER);

        GradientDrawable gradient = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                condition.isMuddy() ?
                        new int[]{Color.parseColor("#FF6B35"), Color.parseColor("#F7931E")} :
                        new int[]{Color.parseColor("#4CAF50"), Color.parseColor("#8BC34A")}
        );
        header.setBackground(gradient);

        TextView icon = new TextView(context);
        icon.setText(condition.isMuddy() ? "🌧️" : "☀️");
        icon.setTextSize(64);
        icon.setGravity(Gravity.CENTER);
        header.addView(icon);

        TextView title = new TextView(context);
        title.setText(condition.isMuddy() ? "Muddy Conditions" : "Good Conditions");
        title.setTextSize(24);
        title.setTextColor(Color.WHITE);
        title.setTypeface(null, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 16, 0, 8);
        header.addView(title);

        TextView subtitle = new TextView(context);
        subtitle.setText(String.format("Based on %d days analysis", 7));
        subtitle.setTextSize(14);
        subtitle.setTextColor(Color.parseColor("#FFFFFF"));
        subtitle.setGravity(Gravity.CENTER);
        header.addView(subtitle);

        return header;
    }

    private TextView createCloseButton(Dialog dialog) {
        TextView button = new TextView(context);
        button.setText("Close");
        button.setTextSize(16);
        button.setTypeface(null, Typeface.BOLD);
        button.setTextColor(Color.WHITE);
        button.setGravity(Gravity.CENTER);
        button.setPadding(0, 16, 0, 16);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#2196F3"));
        bg.setCornerRadius(24);
        button.setBackground(bg);

        button.setOnClickListener(v -> dialog.dismiss());

        return button;
    }

    private View createSpacing(int dp) {
        View spacer = new View(context);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (int)(dp * context.getResources().getDisplayMetrics().density)
        );
        spacer.setLayoutParams(params);
        return spacer;
    }
}