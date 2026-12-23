package com.minitask.ui.statistics;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.minitask.R;

/**
 * A small bar chart with one or two series per group and a label under each group.
 * The primary series uses the accent color; an optional secondary series is drawn to its left.
 * Labels that would overlap are thinned out evenly.
 */
public class BarChartView extends View {
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axisPaint = new Paint();
    private final RectF bar = new RectF();
    private final float density;
    private final int primaryColor;
    private final int secondaryColor;

    @NonNull private String[] labels = new String[0];
    @NonNull private int[] primary = new int[0];
    @Nullable private int[] secondary;
    private int highlight = -1;

    public BarChartView(@NonNull Context context) {
        this(context, null);
    }

    public BarChartView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        primaryColor = ContextCompat.getColor(context, R.color.accent);
        secondaryColor = ContextCompat.getColor(context, R.color.secondary_text);
        textPaint.setColor(secondaryColor);
        textPaint.setTextSize(11 * getResources().getDisplayMetrics().scaledDensity);
        textPaint.setTextAlign(Paint.Align.CENTER);
        axisPaint.setColor(ContextCompat.getColor(context, R.color.separator));
        axisPaint.setStrokeWidth(Math.max(1f, density));
    }

    /**
     * @param secondary optional second series drawn beside {@code primary}; same length
     * @param highlight index of a group to emphasise by dimming the others, or -1
     */
    public void setData(@NonNull String[] labels, @NonNull int[] primary,
                        @Nullable int[] secondary, int highlight) {
        if (labels.length != primary.length
                || (secondary != null && secondary.length != primary.length)) {
            throw new IllegalArgumentException("Series lengths differ");
        }
        this.labels = labels.clone();
        this.primary = primary.clone();
        this.secondary = secondary == null ? null : secondary.clone();
        this.highlight = highlight;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = Math.round(140 * density) + getPaddingTop() + getPaddingBottom();
        setMeasuredDimension(width, resolveSize(height, heightMeasureSpec));
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        int groups = primary.length;
        if (groups == 0) return;

        int max = 1;
        for (int i = 0; i < groups; i++) {
            max = Math.max(max, primary[i]);
            if (secondary != null) max = Math.max(max, secondary[i]);
        }

        Paint.FontMetrics metrics = textPaint.getFontMetrics();
        float textHeight = metrics.descent - metrics.ascent;
        float left = getPaddingLeft();
        float right = getWidth() - getPaddingRight();
        float valueTop = getPaddingTop() + textHeight;
        float baseline = getHeight() - getPaddingBottom() - textHeight - 4 * density;
        float groupWidth = (right - left) / groups;
        int series = secondary == null ? 1 : 2;
        float barWidth = Math.min(28 * density, groupWidth * 0.7f / series);
        float corner = Math.min(4 * density, barWidth / 2);
        boolean showValues = groups <= 14;

        // Thin out labels so neighbours never overlap.
        float widestLabel = 0;
        for (String label : labels) widestLabel = Math.max(widestLabel, textPaint.measureText(label));
        int labelStep = Math.max(1, (int) Math.ceil((widestLabel + 6 * density) / groupWidth));

        canvas.drawLine(left, baseline, right, baseline, axisPaint);
        for (int i = 0; i < groups; i++) {
            float center = left + groupWidth * (i + 0.5f);
            float x = center - barWidth * series / 2f;
            boolean dimmed = highlight >= 0 && i != highlight;
            if (secondary != null) {
                drawBar(canvas, x, barWidth, baseline, valueTop, secondary[i], max, corner,
                        secondaryColor, dimmed, showValues);
                x += barWidth;
            }
            drawBar(canvas, x, barWidth, baseline, valueTop, primary[i], max, corner,
                    primaryColor, dimmed, showValues);
            if (i % labelStep == 0) {
                canvas.drawText(labels[i], center, getHeight() - getPaddingBottom() - metrics.descent,
                        textPaint);
            }
        }
    }

    private void drawBar(@NonNull Canvas canvas, float x, float width, float baseline,
                         float top, int value, int max, float corner, int color,
                         boolean dimmed, boolean showValue) {
        float height = (baseline - top) * value / max;
        if (value > 0) {
            barPaint.setColor(color);
            if (dimmed) barPaint.setAlpha(110);
            float inset = width * 0.08f;
            bar.set(x + inset, baseline - height, x + width - inset, baseline);
            canvas.drawRoundRect(bar, corner, corner, barPaint);
            // Square off the bottom corners so bars sit flat on the axis.
            bar.set(x + inset, baseline - Math.min(height, corner), x + width - inset, baseline);
            canvas.drawRect(bar, barPaint);
        }
        if (showValue && value > 0) {
            canvas.drawText(String.valueOf(value), x + width / 2, baseline - height - 3 * density,
                    textPaint);
        }
    }
}
