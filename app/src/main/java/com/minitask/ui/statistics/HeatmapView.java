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
import com.minitask.models.Statistics;

/**
 * GitHub-style grid of completions per day: one column per week, one row per weekday.
 * Darker cells mean more completions; the most recent week is on the right.
 */
public class HeatmapView extends View {
    private static final float[] LEVEL_ALPHA = {0f, 0.35f, 0.55f, 0.78f, 1f};

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF cell = new RectF();
    private final float gap;
    private final float maxCell;
    private final float corner;
    private final int emptyColor;
    private final int fillColor;

    @Nullable private Statistics.Consistency data;
    @Nullable private HeatmapLayout layout;
    private int maxCount;

    public HeatmapView(@NonNull Context context) {
        this(context, null);
    }

    public HeatmapView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        float density = getResources().getDisplayMetrics().density;
        gap = 3 * density;
        maxCell = 16 * density;
        corner = 3 * density;
        emptyColor = ContextCompat.getColor(context, R.color.separator);
        fillColor = ContextCompat.getColor(context, R.color.accent);
    }

    public void setData(@NonNull Statistics.Consistency consistency, int firstDayOfWeek) {
        data = consistency;
        layout = new HeatmapLayout(consistency.startDate, consistency.totalDays, firstDayOfWeek,
                HeatmapLayout.DEFAULT_MAX_WEEKS);
        maxCount = 0;
        for (int i = 0; i < consistency.totalDays; i++) {
            maxCount = Math.max(maxCount, consistency.completionsOnDay(i));
        }
        requestLayout();
        invalidate();
    }

    private float cellSize(int width) {
        int columns = layout == null ? 0 : layout.columnCount();
        if (columns == 0) return maxCell;
        float available = width - getPaddingLeft() - getPaddingRight() - gap * (columns - 1);
        return Math.max(1f, Math.min(maxCell, available / columns));
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        float size = cellSize(width);
        int height = (int) Math.ceil(size * 7 + gap * 6) + getPaddingTop() + getPaddingBottom();
        setMeasuredDimension(width, resolveSize(height, heightMeasureSpec));
    }

    /** Intensity level 0-4, scaled to the busiest day in the range. */
    private int levelOf(int count) {
        if (count <= 0 || maxCount == 0) return 0;
        return Math.max(1, (int) Math.ceil(count * 4.0 / maxCount));
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (data == null || layout == null || layout.columnCount() == 0) return;
        float size = cellSize(getWidth());
        float gridWidth = layout.columnCount() * size + (layout.columnCount() - 1) * gap;
        float left = getWidth() - getPaddingRight() - gridWidth;
        float top = getPaddingTop();
        for (int day = layout.firstVisibleDay(); day < data.totalDays; day++) {
            int column = layout.columnOf(day);
            int row = layout.rowOf(day);
            float x = left + column * (size + gap);
            float y = top + row * (size + gap);
            cell.set(x, y, x + size, y + size);
            int level = levelOf(data.completionsOnDay(day));
            if (level == 0) {
                paint.setColor(emptyColor);
            } else {
                paint.setColor(fillColor);
                paint.setAlpha(Math.round(255 * LEVEL_ALPHA[level]));
            }
            canvas.drawRoundRect(cell, corner, corner, paint);
        }
    }
}
