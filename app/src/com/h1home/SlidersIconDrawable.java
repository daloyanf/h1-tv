package com.h1home;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/** 三条滑杆，用作「设置」图标。 */
final class SlidersIconDrawable extends Drawable {
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knob = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final float[] KNOBS = {0.63f, 0.37f, 0.55f};

    SlidersIconDrawable() {
        track.setColor(0x8CFFFFFF);
        track.setStyle(Paint.Style.STROKE);
        track.setStrokeCap(Paint.Cap.ROUND);
        knob.setColor(0xF2FFFFFF);
        knob.setStyle(Paint.Style.FILL);
    }

    @Override
    public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        float width = bounds.width();
        float height = bounds.height();
        float size = Math.min(width, height);
        float left = bounds.left + width * 0.12f;
        float right = bounds.left + width * 0.88f;
        float stroke = Math.max(1f, size * 0.07f);
        track.setStrokeWidth(stroke);
        for (int i = 0; i < 3; i++) {
            float y = bounds.top + height * (0.25f + i * 0.25f);
            canvas.drawLine(left, y, right, y, track);
            float x = bounds.left + width * KNOBS[i];
            canvas.drawCircle(x, y, Math.max(size * 0.11f, stroke * 1.4f), knob);
        }
    }

    @Override
    public void setAlpha(int alpha) {
        track.setAlpha((int) (alpha * 0.55f));
        knob.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        track.setColorFilter(colorFilter);
        knob.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
