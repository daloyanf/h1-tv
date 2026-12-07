package com.h1home;

import android.content.Context;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 「更多应用」里的小图标，tvOS 应用行风格：无框，聚焦时图标整体发亮 + 柔光 + 放大。 */
final class AppTile extends LinearLayout {
    interface Listener {
        void onAppClick(AppEntry entry);

        void onAppLongClick(AppEntry entry);

        void onAppFocus(AppEntry entry);

        void onAllApps();
    }

    private final AppEntry entry;
    private final LinearLayout content;
    private final View glow;
    private final ImageView icon;

    static AppTile allApps(Context context, Listener listener) {
        return new AppTile(context, null, true, listener);
    }

    AppTile(Context context, AppEntry entry, Listener listener) {
        this(context, entry, false, listener);
    }

    private AppTile(Context context, AppEntry entry, boolean allApps, final Listener listener) {
        super(context);
        this.entry = entry;
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER);
        setFocusable(true);
        setFocusableInTouchMode(true);
        setClickable(true);
        setLongClickable(!allApps);

        content = new LinearLayout(context);
        content.setOrientation(VERTICAL);
        content.setGravity(Gravity.CENTER);
        addView(content, new LayoutParams(LayoutParams.WRAP_CONTENT,
                LayoutParams.WRAP_CONTENT));

        FrameLayout iconBox = new FrameLayout(context);
        glow = new View(context);
        glow.setBackgroundDrawable(Ui.glow(context));
        glow.setAlpha(0f);
        FrameLayout.LayoutParams glowParams = new FrameLayout.LayoutParams(
                Ui.dp(context, 112), Ui.dp(context, 112));
        glowParams.gravity = Gravity.CENTER;
        iconBox.addView(glow, glowParams);

        icon = new ImageView(context);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setImageDrawable(allApps ? new GridIconDrawable() : entry.icon);
        icon.setAlpha(224);
        FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(
                Ui.dp(context, 58), Ui.dp(context, 58));
        iconParams.gravity = Gravity.CENTER;
        iconBox.addView(icon, iconParams);
        content.addView(iconBox, new LayoutParams(LayoutParams.WRAP_CONTENT,
                LayoutParams.WRAP_CONTENT));

        final TextView label = new TextView(context);
        label.setText(allApps ? "全部应用" : entry.label);
        label.setTextColor(Ui.TEXT_SECONDARY);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        label.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        label.setGravity(Gravity.CENTER);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setMaxWidth(Ui.dp(context, 130));
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        labelParams.topMargin = Ui.dp(context, 8);
        content.addView(label, labelParams);

        setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View view) {
                if (allApps) {
                    listener.onAllApps();
                } else {
                    listener.onAppClick(entry);
                }
            }
        });
        setOnFocusChangeListener(new OnFocusChangeListener() {
            @Override
            public void onFocusChange(View view, boolean focused) {
                if (focused) {
                    listener.onAppFocus(entry);
                }
                float scale = focused ? 1.12f : 1f;
                content.animate()
                        .scaleX(scale)
                        .scaleY(scale)
                        .translationY(focused ? -Ui.dp(getContext(), 3) : 0)
                        .setDuration(150)
                        .start();
                glow.setAlpha(focused ? 1f : 0f);
                icon.setAlpha(focused ? 255 : 224);
                label.setTextColor(focused ? Ui.TEXT_PRIMARY : Ui.TEXT_SECONDARY);
            }
        });
        if (!allApps) {
            setOnLongClickListener(new OnLongClickListener() {
                @Override
                public boolean onLongClick(View view) {
                    listener.onAppLongClick(entry);
                    return true;
                }
            });
        }
    }

    String getEntryPackage() {
        return entry == null ? null : entry.packageName;
    }
}