package com.h1home;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** tvOS 风格氛围背景：深色底，主色大光晕随选中应用平滑变化。 */
final class AuroraView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int accent = Ui.ACCENT;
    private int currentAccent = accent;
    private int width;
    private int height;
    private Shader background;
    private Shader glow;
    private Shader glow2;
    private Shader vignette;
    private ValueAnimator animator;

    AuroraView(Context context) {
        super(context);
    }

    void setAccent(int color) {
        if (color == accent) {
            return;
        }
        accent = color;
        if (animator != null) {
            animator.cancel();
        }
        final int from = currentAccent;
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(420);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                currentAccent = blend(from, accent, (Float) animation.getAnimatedValue());
                buildShaders();
                invalidate();
            }
        });
        animator.start();
    }

    private static int blend(int from, int to, float fraction) {
        int r = (int) (Color.red(from) + (Color.red(to) - Color.red(from)) * fraction);
        int g = (int) (Color.green(from) + (Color.green(to) - Color.green(from)) * fraction);
        int b = (int) (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * fraction);
        return Color.argb(255, r, g, b);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        width = w;
        height = h;
        buildShaders();
    }

    private void buildShaders() {
        if (width == 0 || height == 0) {
            return;
        }
        background = new LinearGradient(0, 0, 0, height,
                new int[]{0xFF05070C, 0xFF080D18, 0xFF05070C}, null, Shader.TileMode.CLAMP);
        float max = Math.max(width, height);
        int center = Ui.withAlpha(currentAccent, 0x3E);
        int edge = Ui.withAlpha(currentAccent, 0);
        glow = new RadialGradient(width * 0.64f, height * 0.32f, max * 0.82f,
                new int[]{center, edge}, null, Shader.TileMode.CLAMP);
        glow2 = new RadialGradient(width * 0.08f, height * 0.92f, max * 0.58f,
                new int[]{0x184B2BD6, 0x004B2BD6}, null, Shader.TileMode.CLAMP);
        vignette = new LinearGradient(0, height * 0.62f, 0, height,
                0x00000000, 0x70000000, Shader.TileMode.CLAMP);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (background == null) {
            return;
        }
        paint.setShader(background);
        canvas.drawRect(0, 0, width, height, paint);
        float max = Math.max(width, height);
        paint.setShader(glow);
        canvas.drawCircle(width * 0.64f, height * 0.32f, max * 0.82f, paint);
        paint.setShader(glow2);
        canvas.drawCircle(width * 0.08f, height * 0.92f, max * 0.58f, paint);
        paint.setShader(vignette);
        canvas.drawRect(0, height * 0.62f, width, height, paint);
        paint.setShader(null);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        super.onDetachedFromWindow();
    }
}
