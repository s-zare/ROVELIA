package com.smarttask.presentation.statistics;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.smarttask.R;
import com.smarttask.domain.model.ProductivityStats;
import com.smarttask.utils.JalaliCalendarUtils;

import java.util.Collections;
import java.util.List;

/**
 * Custom Canvas bar chart rendering completed vs. created task counts across daily,
 * weekly, or monthly productivity intervals.
 */
public class ProductivityBarChartView extends View {

    private final Paint completedBarPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint createdBarPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF barRect = new RectF();

    private List<ProductivityStats.BarPoint> points = Collections.emptyList();
    private boolean usePersianDigits = false;

    public ProductivityBarChartView(Context context) {
        super(context);
        init(context);
    }

    public ProductivityBarChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public ProductivityBarChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        completedBarPaint.setStyle(Paint.Style.FILL);
        completedBarPaint.setColor(ContextCompat.getColor(context, R.color.md_theme_primary));

        createdBarPaint.setStyle(Paint.Style.FILL);
        createdBarPaint.setColor(ContextCompat.getColor(context, R.color.md_theme_secondaryContainer));

        gridLinePaint.setStyle(Paint.Style.STROKE);
        gridLinePaint.setStrokeWidth(dpToPx(1f));
        gridLinePaint.setColor(ContextCompat.getColor(context, R.color.md_theme_outlineVariant));

        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTextSize(spToPx(11f));
        labelPaint.setColor(ContextCompat.getColor(context, R.color.md_theme_onSurfaceVariant));

        valuePaint.setTextAlign(Paint.Align.CENTER);
        valuePaint.setTextSize(spToPx(10f));
        valuePaint.setFakeBoldText(true);
        valuePaint.setColor(ContextCompat.getColor(context, R.color.md_theme_onSurface));
    }

    public void setData(List<ProductivityStats.BarPoint> newPoints, boolean persianDigits) {
        this.points = newPoints == null ? Collections.emptyList() : newPoints;
        this.usePersianDigits = persianDigits;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0 || points.isEmpty()) {
            return;
        }

        float topPad = dpToPx(20f);
        float bottomPad = dpToPx(28f);
        float sidePad = dpToPx(12f);
        float chartHeight = height - topPad - bottomPad;
        if (chartHeight <= 0) {
            return;
        }

        int maxVal = 1;
        for (ProductivityStats.BarPoint p : points) {
            maxVal = Math.max(maxVal, Math.max(p.getCompletedCount(), p.getCreatedCount()));
        }

        // Baseline
        float baseY = topPad + chartHeight;
        canvas.drawLine(sidePad, baseY, width - sidePad, baseY, gridLinePaint);

        int count = points.size();
        float slotWidth = (width - 2 * sidePad) / count;
        float barWidth = Math.min(dpToPx(14f), slotWidth * 0.32f);
        float cornerRadius = dpToPx(4f);

        for (int i = 0; i < count; i++) {
            ProductivityStats.BarPoint pt = points.get(i);
            float centerX = sidePad + (i + 0.5f) * slotWidth;

            // Created bar (left/start of pair)
            float createdH = (pt.getCreatedCount() / (float) maxVal) * chartHeight;
            if (pt.getCreatedCount() > 0 && createdH < dpToPx(4f)) {
                createdH = dpToPx(4f);
            }
            barRect.set(
                    centerX - barWidth - dpToPx(2f),
                    baseY - createdH,
                    centerX - dpToPx(2f),
                    baseY
            );
            canvas.drawRoundRect(barRect, cornerRadius, cornerRadius, createdBarPaint);

            // Completed bar (right/end of pair)
            float completedH = (pt.getCompletedCount() / (float) maxVal) * chartHeight;
            if (pt.getCompletedCount() > 0 && completedH < dpToPx(4f)) {
                completedH = dpToPx(4f);
            }
            barRect.set(
                    centerX + dpToPx(2f),
                    baseY - completedH,
                    centerX + barWidth + dpToPx(2f),
                    baseY
            );
            canvas.drawRoundRect(barRect, cornerRadius, cornerRadius, completedBarPaint);

            if (pt.getCompletedCount() > 0) {
                String valText = JalaliCalendarUtils.formatDigits(String.valueOf(pt.getCompletedCount()), usePersianDigits);
                canvas.drawText(valText, centerX + (barWidth / 2f), baseY - completedH - dpToPx(4f), valuePaint);
            }

            canvas.drawText(pt.getLabel(), centerX, baseY + dpToPx(18f), labelPaint);
        }
    }

    private float dpToPx(float dp) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics());
    }

    private float spToPx(float sp) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, getResources().getDisplayMetrics());
    }
}
