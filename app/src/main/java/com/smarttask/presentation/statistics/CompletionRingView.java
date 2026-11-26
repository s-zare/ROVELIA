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
import com.smarttask.utils.JalaliCalendarUtils;
import com.smarttask.utils.SettingsPreferences;

import java.util.Locale;

/**
 * Custom Canvas view rendering a smooth circular task completion progress gauge
 * with localized percentage text in the center.
 */
public class CompletionRingView extends View {

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcBounds = new RectF();

    private float percentage = 0f;
    private boolean usePersianDigits = false;

    public CompletionRingView(Context context) {
        super(context);
        init(context);
    }

    public CompletionRingView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public CompletionRingView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        float strokePx = dpToPx(10f);
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(strokePx);
        trackPaint.setColor(ContextCompat.getColor(context, R.color.md_theme_surfaceVariant));

        progressPaint.setStyle(Paint.Style.STROKE);
        progressPaint.setStrokeWidth(strokePx);
        progressPaint.setStrokeCap(Paint.Cap.ROUND);
        progressPaint.setColor(ContextCompat.getColor(context, R.color.md_theme_primary));

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(true);
        textPaint.setTextSize(spToPx(18f));
        textPaint.setColor(ContextCompat.getColor(context, R.color.md_theme_onSurface));

        usePersianDigits = new SettingsPreferences(context).isPersianLanguage();
    }

    public void setCompletionPercentage(float value, boolean persianDigits) {
        this.percentage = Math.max(0f, Math.min(100f, value));
        this.usePersianDigits = persianDigits;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }

        float stroke = progressPaint.getStrokeWidth();
        float size = Math.min(w, h) - stroke * 1.5f;
        float left = (w - size) / 2f;
        float top = (h - size) / 2f;
        arcBounds.set(left, top, left + size, top + size);

        canvas.drawOval(arcBounds, trackPaint);

        float sweepAngle = (percentage / 100f) * 360f;
        canvas.drawArc(arcBounds, -90f, sweepAngle, false, progressPaint);

        String rawPct = String.format(Locale.US, "%d%%", Math.round(percentage));
        String label = JalaliCalendarUtils.formatDigits(rawPct, usePersianDigits);
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float textY = (h / 2f) - ((fm.ascent + fm.descent) / 2f);
        canvas.drawText(label, w / 2f, textY, textPaint);
    }

    private float dpToPx(float dp) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics());
    }

    private float spToPx(float sp) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, getResources().getDisplayMetrics());
    }
}
