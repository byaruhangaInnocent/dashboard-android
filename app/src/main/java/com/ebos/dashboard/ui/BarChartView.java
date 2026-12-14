package com.ebos.dashboard.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.Nullable;

import com.ebos.dashboard.R;
import com.ebos.dashboard.dashboard.DashboardModel;

import java.util.Collections;
import java.util.List;

/** Small bar chart of daily sales. Days with no figure show a thin grey tick, never a zero-height lie. */
public class BarChartView extends View {

    public interface OnBarClick {
        void onBar(int index);
    }

    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint selectedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint emptyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private List<DashboardModel.Bar> bars = Collections.emptyList();
    private OnBarClick listener;

    public BarChartView(Context context) {
        this(context, null);
    }

    public BarChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        barPaint.setColor(context.getColor(R.color.ebos_blue));
        selectedPaint.setColor(context.getColor(R.color.ebos_navy));
        emptyPaint.setColor(0x33000000);
        labelPaint.setColor(context.getColor(R.color.ebos_on_surface));
        labelPaint.setAlpha(170);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 10,
                getResources().getDisplayMetrics()));
    }

    public void setBars(List<DashboardModel.Bar> newBars) {
        bars = newBars == null ? Collections.<DashboardModel.Bar>emptyList() : newBars;
        invalidate();
    }

    public void setOnBarClick(OnBarClick l) {
        listener = l;
    }

    private float dp(float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int n = bars.size();
        if (n == 0) {
            return;
        }
        float left = getPaddingLeft();
        float usableW = getWidth() - left - getPaddingRight();
        float labelH = labelPaint.getTextSize() + dp(6);
        float baseY = getHeight() - getPaddingBottom() - labelH;
        float chartH = baseY - getPaddingTop();
        if (usableW <= 0 || chartH <= 0) {
            return;
        }
        long max = 0;
        for (DashboardModel.Bar b : bars) {
            if (b.minor != null && b.minor > max) {
                max = b.minor;
            }
        }
        float slot = usableW / n;
        // With many bars, label only every few days (always including the last one) so the numbers do not overlap.
        int labelStep = Math.max(1, (int) Math.ceil(dp(22) / slot));
        float barW = slot * 0.62f;
        float radius = dp(3);
        float minH = dp(2);
        for (int i = 0; i < n; i++) {
            DashboardModel.Bar b = bars.get(i);
            float x = left + slot * i + (slot - barW) / 2f;
            if (b.minor == null) {
                rect.set(x, baseY - minH, x + barW, baseY);
                canvas.drawRect(rect, emptyPaint);
            } else {
                long v = Math.max(0, b.minor);
                float h = max == 0 ? minH : Math.max(minH, chartH * ((float) v / (float) max));
                rect.set(x, baseY - h, x + barW, baseY);
                canvas.drawRoundRect(rect, radius, radius, b.selected ? selectedPaint : barPaint);
            }
            if ((n - 1 - i) % labelStep == 0) {
                canvas.drawText(b.label, left + slot * i + slot / 2f, getHeight() - getPaddingBottom() - dp(2), labelPaint);
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (listener == null || bars.isEmpty()) {
            return super.onTouchEvent(e);
        }
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
            return true;
        }
        if (e.getAction() == MotionEvent.ACTION_UP) {
            float usable = getWidth() - getPaddingLeft() - getPaddingRight();
            int idx = (int) ((e.getX() - getPaddingLeft()) / (usable / bars.size()));
            if (idx >= 0 && idx < bars.size()) {
                listener.onBar(idx);
                performClick();
            }
            return true;
        }
        return super.onTouchEvent(e);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
