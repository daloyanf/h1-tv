package com.h1home;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;

final class Ui {
    static final int TEXT_PRIMARY = 0xFFF5F8FF;
    static final int TEXT_SECONDARY = 0x8CFFFFFF;
    static final int ACCENT = 0xFF5B9DFF;
    static final int ONLINE = 0xFF6EE7B7;
    static final int OFFLINE = 0xFFFF7B7B;

    private Ui() {
    }

    static int dp(Context context, float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                context.getResources().getDisplayMetrics()));
    }

    static float sp(Context context, float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value,
                context.getResources().getDisplayMetrics());
    }

    static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    /** tvOS 风格海报卡：用应用主色的暗渐变，聚焦时整卡提亮。 */
    static GradientDrawable cardBackdrop(Context context, int accent, boolean focused) {
        int top = withAlpha(accent, focused ? 0x8C : 0x4D);
        int bottom = focused ? 0xFF121A28 : 0xFF0A0F19;
        GradientDrawable drawable = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{top, bottom});
        drawable.setCornerRadius(dp(context, 18));
        return drawable;
    }

    static StateListDrawable tabBackground(Context context) {
        float radius = dp(context, 18);
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed},
                pill(0x2AFFFFFF, radius));
        states.addState(new int[]{android.R.attr.state_focused},
                pill(0x1FFFFFFF, radius));
        states.addState(new int[]{}, pill(0x00000000, radius));
        return states;
    }

    static GradientDrawable brandBackground(Context context) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(ACCENT);
        drawable.setCornerRadius(dp(context, 7));
        return drawable;
    }

    static GradientDrawable dot(int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(color);
        return drawable;
    }

    /** 选中项的柔光：白色圆心向外淡出，选中图标整体发亮。 */
    static GradientDrawable glow(Context context) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        drawable.setColors(new int[]{0x70FFFFFF, 0x24FFFFFF, 0x00FFFFFF});
        drawable.setGradientCenter(0.5f, 0.5f);
        drawable.setGradientRadius(dp(context, 62));
        return drawable;
    }

    static GradientDrawable menuPanel(Context context) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(0xF70C1220);
        drawable.setCornerRadius(dp(context, 22));
        drawable.setStroke(Math.max(1, dp(context, 1)), 0x1FFFFFFF);
        return drawable;
    }

    private static GradientDrawable pill(int color, float radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        return drawable;
    }
}
