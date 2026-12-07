package com.h1home;

import android.content.Context;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** tvOS 应用网格：暗格子兜底，选中项亮框 + 放大 + 柔光。 */
final class AllAppsAdapter extends BaseAdapter {
    private static final class Holder {
        final View glow;
        final LinearLayout content;
        final ImageView icon;
        final TextView label;

        Holder(View glow, LinearLayout content, ImageView icon, TextView label) {
            this.glow = glow;
            this.content = content;
            this.icon = icon;
            this.label = label;
        }
    }

    private final Context context;
    private final List<AppEntry> apps;
    private int selected = -1;

    AllAppsAdapter(Context context, List<AppEntry> apps) {
        this.context = context;
        this.apps = apps;
    }

    void setSelected(int position) {
        selected = position;
    }

    /** 切换选中态：无框风格——选中图标整体发亮 + 柔光放大，未选中略暗。 */
    static void applyState(View item, boolean focused) {
        Object tag = item.getTag();
        if (!(tag instanceof Holder)) {
            return;
        }
        Holder holder = (Holder) tag;
        item.setSelected(focused);
        holder.glow.setAlpha(focused ? 1f : 0f);
        holder.icon.setAlpha(focused ? 255 : 168);
        holder.content.setScaleX(focused ? 1.14f : 1f);
        holder.content.setScaleY(focused ? 1.14f : 1f);
        holder.label.setTextColor(focused ? Ui.TEXT_PRIMARY : Ui.TEXT_SECONDARY);
    }

    @Override
    public int getCount() {
        return apps.size();
    }

    @Override
    public AppEntry getItem(int position) {
        return apps.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        FrameLayout item;
        Holder holder;
        if (convertView == null) {
            item = new FrameLayout(context);

            View glow = new View(context);
            glow.setBackgroundDrawable(Ui.glow(context));
            glow.setAlpha(0f);
            FrameLayout.LayoutParams glowParams = new FrameLayout.LayoutParams(
                    Ui.dp(context, 140), Ui.dp(context, 140));
            glowParams.gravity = Gravity.CENTER;
            item.addView(glow, glowParams);

            LinearLayout content = new LinearLayout(context);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setGravity(Gravity.CENTER);

            ImageView icon = new ImageView(context);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            content.addView(icon, new LinearLayout.LayoutParams(Ui.dp(context, 76),
                    Ui.dp(context, 76)));

            TextView label = new TextView(context);
            label.setTextColor(Ui.TEXT_SECONDARY);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            label.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            label.setGravity(Gravity.CENTER);
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
            label.setMaxWidth(Ui.dp(context, 150));
            LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            labelParams.topMargin = Ui.dp(context, 10);
            content.addView(label, labelParams);

            FrameLayout.LayoutParams contentParams = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT,
                    FrameLayout.LayoutParams.WRAP_CONTENT);
            contentParams.gravity = Gravity.CENTER;
            item.addView(content, contentParams);

            holder = new Holder(glow, content, icon, label);
            item.setTag(holder);
        } else {
            item = (FrameLayout) convertView;
            holder = (Holder) item.getTag();
        }

        AppEntry entry = apps.get(position);
        holder.icon.setImageDrawable(entry.icon);
        holder.label.setText(entry.label);
        applyState(item, position == selected);
        return item;
    }
}