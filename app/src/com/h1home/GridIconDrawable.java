package com.h1home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

final class GridIconDrawable extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    GridIconDrawable() {
        paint.setColor(0xF2FFFFFF);
    }

    @Override
    public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        float size = Math.min(bounds.width(), bounds.height());
        float cell = size / 4.6f;
        float gap = cell * 0.5f;
        float total = cell * 3 + gap * 2;
        float startX = bounds.left + (bounds.width() - total) / 2f;
        float startY = bounds.top + (bounds.height() - total) / 2f;
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                float left = startX + column * (cell + gap);
                float top = startY + row * (cell + gap);
                canvas.drawRoundRect(new RectF(left, top, left + cell, top + cell),
                        cell * 0.32f, cell * 0.32f, paint);
            }
        }
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
