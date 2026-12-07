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

/** tvOS 风格大卡片：应用主色渐变、图标左上、标题左下，聚焦时整卡放大。 */
final class AppCard extends FrameLayout {
    interface Listener {
        void onAppClick(AppEntry entry);

        void onAppLongClick(AppEntry entry);

        void onAppFocus(AppEntry entry);
    }

    private final AppEntry entry;

    AppCard(Context context, AppEntry entry, final Listener listener) {
        super(context);
        this.entry = entry;

        setFocusable(true);
        setFocusableInTouchMode(true);
        setClickable(true);
        setBackgroundDrawable(Ui.cardBackdrop(context, entry.accent, false));

        ImageView icon = new ImageView(context);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setImageDrawable(entry.icon);
        LayoutParams iconParams = new LayoutParams(Ui.dp(context, 58), Ui.dp(context, 58));
        iconParams.gravity = Gravity.TOP | Gravity.LEFT;
        iconParams.leftMargin = Ui.dp(context, 22);
        iconParams.topMargin = Ui.dp(context, 20);
        addView(icon, iconParams);

        LinearLayout text = new LinearLayout(context);
        text.setOrientation(LinearLayout.VERTICAL);

        final TextView name = new TextView(context);
        name.setText(entry.label);
        name.setTextColor(0xF2FFFFFF);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        text.addView(name, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT));

        final TextView subtitle = new TextView(context);
        subtitle.setText("按 OK 打开");
        subtitle.setTextColor(0x66FFFFFF);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        subtitleParams.topMargin = Ui.dp(context, 3);
        text.addView(subtitle, subtitleParams);

        LayoutParams textParams = new LayoutParams(LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT);
        textParams.gravity = Gravity.BOTTOM | Gravity.LEFT;
        textParams.leftMargin = Ui.dp(context, 22);
        textParams.rightMargin = Ui.dp(context, 22);
        textParams.bottomMargin = Ui.dp(context, 16);
        addView(text, textParams);

        setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View view) {
                listener.onAppClick(entry);
            }
        });
        setOnLongClickListener(new OnLongClickListener() {
            @Override
            public boolean onLongClick(View view) {
                listener.onAppLongClick(entry);
                return true;
            }
        });
        setOnFocusChangeListener(new OnFocusChangeListener() {
            @Override
            public void onFocusChange(View view, boolean focused) {
                if (focused) {
                    listener.onAppFocus(entry);
                }
                view.animate()
                        .scaleX(focused ? 1.10f : 1f)
                        .scaleY(focused ? 1.10f : 1f)
                        .translationY(focused ? -Ui.dp(getContext(), 6) : 0)
                        .setDuration(180)
                        .start();
                setBackgroundDrawable(Ui.cardBackdrop(getContext(), entry.accent, focused));
                name.setTextColor(focused ? 0xFFFFFFFF : 0xF2FFFFFF);
                subtitle.setTextColor(focused ? 0xB3FFFFFF : 0x66FFFFFF);
            }
        });
    }

    String getEntryPackage() {
        return entry.packageName;
    }
}
