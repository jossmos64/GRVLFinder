package be.kuleuven.gt.grvlfinder.tire_recommendations;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

/**
 * Visual representation of tire recommendations
 * Shows tire width comparison and tread patterns
 */
public class TireVisualizer extends View {

    private Paint tirePaint;
    private Paint treadPaint;
    private Paint textPaint;
    private Paint backgroundPaint;

    private int tireWidthMm = 42; // Default 42mm
    private boolean hasKnobs = false;
    private String widthLabel = "42mm";

    public TireVisualizer(Context context) {
        super(context);
        init();
    }

    public TireVisualizer(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        tirePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        tirePaint.setColor(Color.parseColor("#2C2C2C")); // Tire black
        tirePaint.setStyle(Paint.Style.FILL);

        treadPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        treadPaint.setColor(Color.parseColor("#1A1A1A")); // Darker for tread
        treadPaint.setStyle(Paint.Style.FILL);

        textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setColor(Color.parseColor("#666666"));
        textPaint.setTextSize(dpToPx(12));
        textPaint.setTextAlign(Paint.Align.CENTER);

        backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        backgroundPaint.setColor(Color.parseColor("#F5F5F5"));
        backgroundPaint.setStyle(Paint.Style.FILL);
    }

    public void setTireSpec(int widthMm, boolean hasKnobs) {
        this.tireWidthMm = widthMm;
        this.hasKnobs = hasKnobs;
        this.widthLabel = widthMm + "mm";
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int width = getWidth();
        int height = getHeight();

        // Draw background
        canvas.drawRect(0, 0, width, height, backgroundPaint);

        // Calculate tire dimensions (scale to fit view)
        float scale = Math.min(width / 200f, height / 100f);
        float tireWidth = tireWidthMm * scale;
        float tireHeight = 60 * scale; // Approximate tire diameter representation

        float centerX = width / 2f;
        float centerY = height / 2f;

        // Draw tire cross-section
        float left = centerX - tireWidth / 2;
        float top = centerY - tireHeight / 2;
        float right = centerX + tireWidth / 2;
        float bottom = centerY + tireHeight / 2;

        // Draw tire body (rounded rectangle)
        canvas.drawRoundRect(left, top, right, bottom, tireWidth / 4, tireWidth / 4, tirePaint);

        // Draw tread pattern
        if (hasKnobs) {
            drawKnobbyTread(canvas, left, top, right, bottom, scale);
        } else {
            drawSlickTread(canvas, left, top, right, bottom, scale);
        }

        // Draw width indicator
        float arrowY = bottom + 15 * scale;
        canvas.drawLine(left, arrowY, right, arrowY, textPaint);
        canvas.drawLine(left, arrowY - 5 * scale, left, arrowY + 5 * scale, textPaint);
        canvas.drawLine(right, arrowY - 5 * scale, right, arrowY + 5 * scale, textPaint);

        // Draw label
        canvas.drawText(widthLabel, centerX, arrowY + 20 * scale, textPaint);

        // Draw tread type label
        String treadLabel = hasKnobs ? "Knobby Tread" : "Slick/Semi-Slick";
        canvas.drawText(treadLabel, centerX, top - 10 * scale, textPaint);
    }

    private void drawSlickTread(Canvas canvas, float left, float top, float right, float bottom, float scale) {
        // Draw fine ribs (slick tread pattern)
        int numRibs = 8;
        float ribSpacing = (right - left) / (numRibs + 1);

        treadPaint.setStrokeWidth(1 * scale);

        for (int i = 1; i <= numRibs; i++) {
            float x = left + i * ribSpacing;
            canvas.drawLine(x, top + 10 * scale, x, bottom - 10 * scale, treadPaint);
        }
    }

    private void drawKnobbyTread(Canvas canvas, float left, float top, float right, float bottom, float scale) {
        // Draw knobs (simplified)
        float knobWidth = 6 * scale;
        float knobHeight = 8 * scale;
        int knobePerRow = 4;

        // Center knobs
        float centerY = (top + bottom) / 2;
        float knobSpacing = (right - left) / (knobePerRow + 1);

        for (int i = 1; i <= knobePerRow; i++) {
            float x = left + i * knobSpacing;
            canvas.drawRect(x - knobWidth / 2, centerY - knobHeight / 2,
                    x + knobWidth / 2, centerY + knobHeight / 2, treadPaint);
        }

        // Side knobs
        float sideKnobY1 = top + 15 * scale;
        float sideKnobY2 = bottom - 15 * scale;

        for (int i = 1; i <= knobePerRow; i++) {
            float x = left + i * knobSpacing;

            // Top side knobs
            canvas.drawRect(x - knobWidth / 2, sideKnobY1 - knobHeight / 2,
                    x + knobWidth / 2, sideKnobY1 + knobHeight / 2, treadPaint);

            // Bottom side knobs
            canvas.drawRect(x - knobWidth / 2, sideKnobY2 - knobHeight / 2,
                    x + knobWidth / 2, sideKnobY2 + knobHeight / 2, treadPaint);
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int desiredWidth = dpToPx(200);
        int desiredHeight = dpToPx(120);

        int widthMode = MeasureSpec.getMode(widthMeasureSpec);
        int widthSize = MeasureSpec.getSize(widthMeasureSpec);
        int heightMode = MeasureSpec.getMode(heightMeasureSpec);
        int heightSize = MeasureSpec.getSize(heightMeasureSpec);

        int width = (widthMode == MeasureSpec.EXACTLY) ? widthSize : desiredWidth;
        int height = (heightMode == MeasureSpec.EXACTLY) ? heightSize : desiredHeight;

        setMeasuredDimension(width, height);
    }

    private int dpToPx(int dp) {
        float density = getContext().getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}

/**
 * Helper class to create tire comparison views
 */
class TireComparisonHelper {

    /**
     * Create a horizontal comparison of different tire widths
     */
    public static android.widget.LinearLayout createWidthComparison(Context context,
                                                                    int[] widths,
                                                                    boolean hasKnobs) {
        android.widget.LinearLayout container = new android.widget.LinearLayout(context);
        container.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        container.setGravity(android.view.Gravity.CENTER);

        for (int width : widths) {
            TireVisualizer visualizer = new TireVisualizer(context);
            visualizer.setTireSpec(width, hasKnobs);

            android.widget.LinearLayout.LayoutParams params =
                    new android.widget.LinearLayout.LayoutParams(
                            0,
                            dpToPx(context, 120),
                            1.0f
                    );
            params.setMargins(dpToPx(context, 4), 0, dpToPx(context, 4), 0);
            visualizer.setLayoutParams(params);

            container.addView(visualizer);
        }

        return container;
    }

    /**
     * Create a tread pattern comparison (slick vs knobby)
     */
    public static android.widget.LinearLayout createTreadComparison(Context context, int width) {
        android.widget.LinearLayout container = new android.widget.LinearLayout(context);
        container.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        container.setGravity(android.view.Gravity.CENTER);

        // Slick
        TireVisualizer slick = new TireVisualizer(context);
        slick.setTireSpec(width, false);
        android.widget.LinearLayout.LayoutParams slickParams =
                new android.widget.LinearLayout.LayoutParams(
                        0, dpToPx(context, 120), 1.0f);
        slickParams.setMargins(dpToPx(context, 4), 0, dpToPx(context, 4), 0);
        slick.setLayoutParams(slickParams);

        // Knobby
        TireVisualizer knobby = new TireVisualizer(context);
        knobby.setTireSpec(width, true);
        android.widget.LinearLayout.LayoutParams knobbyParams =
                new android.widget.LinearLayout.LayoutParams(
                        0, dpToPx(context, 120), 1.0f);
        knobbyParams.setMargins(dpToPx(context, 4), 0, dpToPx(context, 4), 0);
        knobby.setLayoutParams(knobbyParams);

        container.addView(slick);
        container.addView(knobby);

        return container;
    }

    private static int dpToPx(Context context, int dp) {
        float density = context.getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }
}