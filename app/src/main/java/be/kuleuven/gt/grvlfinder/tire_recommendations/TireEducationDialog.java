package be.kuleuven.gt.grvlfinder.tire_recommendations;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Educational dialog about tire selection based on Rene Herse research
 */
public class TireEducationDialog {

    /**
     * Show complete tire education dialog
     */
    public static void show(Context context) {
        Dialog dialog = new Dialog(context);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        ScrollView scrollView = new ScrollView(context);
        scrollView.setBackgroundColor(Color.parseColor("#f2ead7"));

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(Color.parseColor("#f2ead7"));
        container.setPadding(dpToPx(context, 24), dpToPx(context, 24),
                dpToPx(context, 24), dpToPx(context, 24));

        // Header
        TextView title = new TextView(context);
        title.setText("🚴 Tire Selection Guide");
        title.setTextSize(24f);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(Color.parseColor("#475e41"));
        title.setGravity(android.view.Gravity.CENTER);
        container.addView(title);

        addSpacing(context, container, 8);

        TextView subtitle = new TextView(context);
        subtitle.setText("Based on Scientific Research");
        subtitle.setTextSize(14f);
        subtitle.setTextColor(Color.parseColor("#666666"));
        subtitle.setGravity(android.view.Gravity.CENTER);
        container.addView(subtitle);

        addSpacing(context, container, 24);

        // Myth #1: Narrow tires are faster
        addMythSection(context, container,
                "❌ MYTH: Narrow tires are faster",
                "✅ REALITY: Width doesn't affect speed (up to 55mm tested)\n\n" +
                        "Real-world tests show 28mm and 44mm tires roll at exactly the same speed " +
                        "on smooth pavement. On rough surfaces, WIDER tires are actually FASTER " +
                        "because they lose less energy to vibration.\n\n" +
                        "Tests on cobblestones: 40mm tires saved 75 watts vs 28mm!\n" +
                        "Tests on rumble strips: Up to 290 watts saved with wider tires!"
        );

        addSpacing(context, container, 16);

        // Myth #2: High pressure = fast
        addMythSection(context, container,
                "❌ MYTH: High pressure makes you faster",
                "✅ REALITY: Lower pressure is often faster\n\n" +
                        "Your body acts as suspension. Every bump you don't absorb with your tires, " +
                        "you absorb with your body. This wastes energy.\n\n" +
                        "Lower pressure means:\n" +
                        "• Less vibration = less energy loss\n" +
                        "• More comfort = fresher legs\n" +
                        "• Better grip = confidence in corners\n" +
                        "• Fewer flats = soft tire deflects around sharp objects"
        );

        addSpacing(context, container, 16);

        // Myth #3: You need knobs for gravel
        addMythSection(context, container,
                "❌ MYTH: Gravel needs knobby tires",
                "✅ REALITY: Knobs only help in MUD/DIRT/SNOW\n\n" +
                        "On hardpack gravel, you're not sliding on the surface - the gravel is " +
                        "sliding on gravel beneath it. Knobs can't dig into loose gravel.\n\n" +
                        "What works on gravel:\n" +
                        "• Supple casing (conforms to surface)\n" +
                        "• Wide tire (more contact patch)\n" +
                        "• Lower pressure (better conformity)\n\n" +
                        "Use knobs only when conditions are muddy or very loose dirt."
        );

        addSpacing(context, container, 16);

        // Width recommendations
        addInfoSection(context, container,
                "📏 WIDTH GUIDE",
                "32mm - Minimum for comfort on pavement\n" +
                        "38mm - Ideal for smooth gravel and mixed surfaces\n" +
                        "42-48mm - Sweet spot for most gravel riding\n" +
                        "48-55mm - Best for rough gravel, mud, adventure\n\n" +
                        "💡 Going from 31mm to 38mm = 50% more air volume!\n" +
                        "Going from 31mm to 55mm = 3x the air volume!"
        );

        addSpacing(context, container, 16);

        // Casing importance
        addInfoSection(context, container,
                "🛡️ CASING MATTERS MORE THAN WIDTH",
                "Supple (high TPI) casings provide:\n" +
                        "• Lower rolling resistance\n" +
                        "• Better grip (conforms to surface)\n" +
                        "• More comfort\n" +
                        "• Superior feel\n\n" +
                        "A supple 38mm tire will be faster and grippier than a " +
                        "stiff 28mm tire, even on smooth roads.\n\n" +
                        "For racing: Endurance casing (reinforced but still supple)\n" +
                        "For adventure: Endurance Plus (maximum protection)"
        );

        addSpacing(context, container, 16);

        // Pressure guide
        addInfoSection(context, container,
                "💨 PRESSURE GUIDELINES",
                "Use a tire pressure calculator for your weight!\n\n" +
                        "General principles:\n" +
                        "• Start with 'soft' pressure for gravel\n" +
                        "• Use 'firm' if you feel bounce when sprinting\n" +
                        "• Lower than you think is usually better\n" +
                        "• Wider tires need less pressure\n\n" +
                        "Example (70kg rider):\n" +
                        "• 32mm: ~50 PSI (3.5 bar)\n" +
                        "• 42mm: ~35 PSI (2.4 bar)\n" +
                        "• 55mm: ~25 PSI (1.7 bar)\n\n" +
                        "💡 Pro racers often run lower pressure than you'd expect!"
        );

        addSpacing(context, container, 16);

        // Flat prevention
        addInfoSection(context, container,
                "🛡️ PREVENTING FLATS",
                "Counter-intuitive fact: WIDER tires at LOWER pressure get FEWER flats!\n\n" +
                        "Why?\n" +
                        "• Soft tire deflects around sharp objects\n" +
                        "• Hard tire acts like a nail → punctures\n" +
                        "• Think: stiletto heel vs running shoe on your toe\n\n" +
                        "Additional protection:\n" +
                        "• Use tubeless with sealant (seals small holes)\n" +
                        "• Choose reinforced casing for sharp rocks\n" +
                        "• Wider tires spread wear → last 2x longer"
        );

        addSpacing(context, container, 16);

        // Real-world proof
        addHighlightSection(context, container,
                "🏆 REAL-WORLD PROOF",
                "Lachlan Morton won 2024 Unbound 200 (200 miles) with:\n" +
                        "• Front: 2.1\" (53mm) tire\n" +
                        "• Rear: 44mm tire\n" +
                        "• Low pressure\n\n" +
                        "He beat everyone on narrower, harder tires.\n\n" +
                        "The gravel racing meta has shifted:\n" +
                        "2015: \"32mm is too much tire for gravel\"\n" +
                        "2020: \"42mm is the sweet spot\"\n" +
                        "2024: \"48-55mm winning races\"\n\n" +
                        "Science proven by results! 🎉"
        );

        addSpacing(context, container, 24);

        // Data attribution
        TextView attribution = new TextView(context);
        attribution.setText(
                "📚 SOURCES:\n\n" +
                        "• Rene Herse Cycles tire research (2006-2024)\n" +
                        "• Cal Poly Pomona engineering studies\n" +
                        "• Real-world roll-down testing\n" +
                        "• Professional gravel racing results\n\n" +
                        "This app uses these proven principles to recommend " +
                        "the optimal tire setup for your specific route conditions."
        );
        attribution.setTextSize(11f);
        attribution.setTextColor(Color.parseColor("#666666"));
        attribution.setLineSpacing(dpToPx(context, 2), 1.0f);
        container.addView(attribution);

        addSpacing(context, container, 24);

        // Close button
        Button closeBtn = createButton(context, "Got it!", true);
        closeBtn.setOnClickListener(v -> dialog.dismiss());
        container.addView(closeBtn);

        scrollView.addView(container);
        dialog.setContentView(scrollView);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            window.setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialog.show();
    }

    private static void addMythSection(Context context, LinearLayout parent,
                                       String myth, String reality) {
        LinearLayout section = new LinearLayout(context);
        section.setOrientation(LinearLayout.VERTICAL);
        section.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        android.graphics.drawable.GradientDrawable bg =
                new android.graphics.drawable.GradientDrawable();
        bg.setColor(Color.parseColor("#FFEBEE")); // Light red
        bg.setCornerRadius(dpToPx(context, 12));
        bg.setStroke(dpToPx(context, 2), Color.parseColor("#F44336"));
        section.setBackground(bg);

        TextView mythText = new TextView(context);
        mythText.setText(myth);
        mythText.setTextSize(14f);
        mythText.setTypeface(null, Typeface.BOLD);
        mythText.setTextColor(Color.parseColor("#C62828"));
        section.addView(mythText);

        addSpacing(context, section, 8);

        TextView realityText = new TextView(context);
        realityText.setText(reality);
        realityText.setTextSize(13f);
        realityText.setTextColor(Color.parseColor("#333333"));
        realityText.setLineSpacing(dpToPx(context, 4), 1.0f);
        section.addView(realityText);

        parent.addView(section);
    }

    private static void addInfoSection(Context context, LinearLayout parent,
                                       String title, String content) {
        LinearLayout section = new LinearLayout(context);
        section.setOrientation(LinearLayout.VERTICAL);
        section.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        android.graphics.drawable.GradientDrawable bg =
                new android.graphics.drawable.GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(dpToPx(context, 12));
        bg.setStroke(dpToPx(context, 2), Color.parseColor("#2196F3"));
        section.setBackground(bg);

        TextView titleText = new TextView(context);
        titleText.setText(title);
        titleText.setTextSize(14f);
        titleText.setTypeface(null, Typeface.BOLD);
        titleText.setTextColor(Color.parseColor("#1976D2"));
        section.addView(titleText);

        addSpacing(context, section, 8);

        TextView contentText = new TextView(context);
        contentText.setText(content);
        contentText.setTextSize(13f);
        contentText.setTextColor(Color.parseColor("#333333"));
        contentText.setLineSpacing(dpToPx(context, 4), 1.0f);
        section.addView(contentText);

        parent.addView(section);
    }

    private static void addHighlightSection(Context context, LinearLayout parent,
                                            String title, String content) {
        LinearLayout section = new LinearLayout(context);
        section.setOrientation(LinearLayout.VERTICAL);
        section.setPadding(dpToPx(context, 16), dpToPx(context, 16),
                dpToPx(context, 16), dpToPx(context, 16));

        android.graphics.drawable.GradientDrawable bg =
                new android.graphics.drawable.GradientDrawable();
        bg.setColor(Color.parseColor("#FFF9C4")); // Light yellow
        bg.setCornerRadius(dpToPx(context, 12));
        bg.setStroke(dpToPx(context, 2), Color.parseColor("#FBC02D"));
        section.setBackground(bg);

        TextView titleText = new TextView(context);
        titleText.setText(title);
        titleText.setTextSize(14f);
        titleText.setTypeface(null, Typeface.BOLD);
        titleText.setTextColor(Color.parseColor("#F57F17"));
        section.addView(titleText);

        addSpacing(context, section, 8);

        TextView contentText = new TextView(context);
        contentText.setText(content);
        contentText.setTextSize(13f);
        contentText.setTextColor(Color.parseColor("#333333"));
        contentText.setLineSpacing(dpToPx(context, 4), 1.0f);
        section.addView(contentText);

        parent.addView(section);
    }

    private static Button createButton(Context context, String text, boolean isPrimary) {
        Button button = new Button(context);
        button.setText(text);
        button.setTextSize(15f);
        button.setTypeface(null, Typeface.BOLD);
        button.setAllCaps(false);

        android.graphics.drawable.GradientDrawable bg =
                new android.graphics.drawable.GradientDrawable();
        bg.setCornerRadius(dpToPx(context, 12));

        if (isPrimary) {
            bg.setColor(Color.parseColor("#d0b58a"));
            button.setTextColor(Color.WHITE);
        } else {
            bg.setColor(Color.WHITE);
            bg.setStroke(dpToPx(context, 2), Color.parseColor("#d0b58a"));
            button.setTextColor(Color.parseColor("#d0b58a"));
        }

        button.setBackground(bg);
        button.setPadding(dpToPx(context, 20), dpToPx(context, 14),
                dpToPx(context, 20), dpToPx(context, 14));

        return button;
    }

    private static void addSpacing(Context context, LinearLayout parent, int dp) {
        android.view.View spacer = new android.view.View(context);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(context, dp));
        spacer.setLayoutParams(params);
        parent.addView(spacer);
    }

    private static int dpToPx(Context context, int dp) {
        float density = context.getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}