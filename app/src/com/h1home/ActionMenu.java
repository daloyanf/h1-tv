package com.h1home;

import android.content.Context;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 长按应用弹出的操作菜单：右侧悬浮面板，纯 D-pad 导航。 */
final class ActionMenu {
    interface DismissListener {
        void onDismiss();
    }

    static final class Item {
        final String id;
        final String label;
        final boolean enabled;
        final Runnable action;

        Item(String id, String label, boolean enabled, Runnable action) {
            this.id = id;
            this.label = label;
            this.enabled = enabled;
            this.action = action;
        }
    }

    private final Context context;
    private final FrameLayout scrim;
    private final LinearLayout panel;
    private final LinearLayout itemList;
    private final ImageView icon;
    private final TextView title;
    private final TextView subtitle;
    private DismissListener dismissListener;
    private String lastFocusId;

    ActionMenu(Context context) {
        this.context = context;

        scrim = new FrameLayout(context);
        scrim.setBackgroundColor(0xA6000000);
        scrim.setClickable(true);
        scrim.setFocusable(false);
        scrim.setVisibility(View.GONE);
        scrim.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                requestDismiss();
            }
        });
        setFocusLayer(false);

        panel = new LinearLayout(context);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundDrawable(Ui.menuPanel(context));
        panel.setPadding(Ui.dp(context, 22), Ui.dp(context, 20),
                Ui.dp(context, 22), Ui.dp(context, 18));
        panel.setClickable(true);
        panel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                // 吞掉面板内的点击，避免穿透到遮罩把菜单关掉
            }
        });
        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(
                Ui.dp(context, 396), ViewGroup.LayoutParams.WRAP_CONTENT);
        panelParams.gravity = Gravity.RIGHT | Gravity.CENTER_VERTICAL;
        panelParams.rightMargin = Ui.dp(context, 56);
        scrim.addView(panel, panelParams);

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        icon = new ImageView(context);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        header.addView(icon, new LinearLayout.LayoutParams(Ui.dp(context, 46),
                Ui.dp(context, 46)));

        LinearLayout titles = new LinearLayout(context);
        titles.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titlesParams = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titlesParams.leftMargin = Ui.dp(context, 14);
        header.addView(titles, titlesParams);

        title = new TextView(context);
        title.setTextColor(Ui.TEXT_PRIMARY);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setSingleLine(true);
        titles.addView(title, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        subtitle = new TextView(context);
        subtitle.setText("长按菜单");
        subtitle.setTextColor(0x66FFFFFF);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams subtitleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subtitleParams.topMargin = Ui.dp(context, 2);
        titles.addView(subtitle, subtitleParams);

        panel.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        itemList = new LinearLayout(context);
        itemList.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams listParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        listParams.topMargin = Ui.dp(context, 16);
        panel.addView(itemList, listParams);

        TextView hint = new TextView(context);
        hint.setText("返回键关闭");
        hint.setTextColor(0x4DFFFFFF);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintParams.topMargin = Ui.dp(context, 12);
        panel.addView(hint, hintParams);
    }

    View getView() {
        return scrim;
    }

    void setOnDismissListener(DismissListener listener) {
        dismissListener = listener;
    }

    /** 遮罩被点击：交给宿主关闭，否则宿主的焦点栅栏会停在「全屏蔽」状态。 */
    private void requestDismiss() {
        if (dismissListener != null) {
            dismissListener.onDismiss();
        } else {
            hide();
        }
    }

    /** 只有菜单层可见时允许它自己拿焦点。 */
    void setFocusLayer(boolean active) {
        scrim.setDescendantFocusability(active
                ? ViewGroup.FOCUS_AFTER_DESCENDANTS
                : ViewGroup.FOCUS_BLOCK_DESCENDANTS);
    }

    /** 焦点被系统收走后再按键时，回到上次停留的那一项。 */
    boolean restoreFocus() {
        View target = null;
        for (int pass = 0; pass < 2 && target == null; pass++) {
            for (int i = 0; i < itemList.getChildCount(); i++) {
                View child = itemList.getChildAt(i);
                if (!child.isFocusable()) {
                    continue;
                }
                if (pass == 0
                        && (lastFocusId == null || !lastFocusId.equals(child.getTag()))) {
                    continue;
                }
                target = child;
                break;
            }
        }
        return target != null && target.requestFocus();
    }

    boolean isVisible() {
        return scrim.getVisibility() == View.VISIBLE;
    }

    void show(AppEntry entry, List<Item> items, String focusId) {
        scrim.setVisibility(View.VISIBLE);
        // 必须先放开本层的焦点栅栏：bind() 里会对菜单项 requestFocus()，
        // 此时若遮罩还是 FOCUS_BLOCK_DESCENDANTS，请求会被静默拒绝，焦点留在背后那层。
        setFocusLayer(true);
        scrim.setAlpha(0f);
        bind(entry, items, focusId);
        scrim.animate().alpha(1f).setDuration(120).start();
    }

    void update(AppEntry entry, List<Item> items, String focusId) {
        if (!isVisible()) {
            return;
        }
        bind(entry, items, focusId);
    }

    void hide() {
        scrim.setVisibility(View.GONE);
    }

    private void bind(AppEntry entry, List<Item> items, String focusId) {
        icon.setImageDrawable(entry == null ? null : entry.icon);
        title.setText(entry == null ? "" : entry.label);

        itemList.removeAllViews();
        List<TextView> views = new ArrayList<TextView>(items.size());
        int focusIndex = -1;
        TextView first = null;
        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            TextView view = buildItem(item);
            views.add(item.enabled ? view : null);
            itemList.addView(view, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            if (item.enabled && first == null) {
                first = view;
            }
            if (focusId != null && focusId.equals(item.id)) {
                focusIndex = i;
            }
        }

        TextView target = null;
        if (focusIndex >= 0) {
            // 原选项被禁用时（例如已置顶），就近选下一项，避免跳回「打开应用」误触
            for (int i = focusIndex; i < views.size() && target == null; i++) {
                target = views.get(i);
            }
            for (int i = focusIndex - 1; i >= 0 && target == null; i--) {
                target = views.get(i);
            }
        }
        if (target == null) {
            target = first;
        }
        if (target != null) {
            lastFocusId = (String) target.getTag();
            target.requestFocus();
        }
    }

    private TextView buildItem(final Item item) {
        final TextView view = new TextView(context);
        view.setText(item.label);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setPadding(Ui.dp(context, 16), Ui.dp(context, 12),
                Ui.dp(context, 16), Ui.dp(context, 12));
        view.setBackgroundDrawable(Ui.tabBackground(context));
        view.setTag(item.id);
        final int baseColor = item.enabled ? Ui.TEXT_SECONDARY : 0x33FFFFFF;
        view.setTextColor(baseColor);
        view.setEnabled(item.enabled);
        view.setFocusable(item.enabled);
        view.setClickable(item.enabled);
        if (item.enabled) {
            view.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View clicked) {
                    item.action.run();
                }
            });
            view.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override
                public void onFocusChange(View focused, boolean hasFocus) {
                    if (hasFocus) {
                        lastFocusId = item.id;
                    }
                    focused.animate()
                            .scaleX(hasFocus ? 1.03f : 1f)
                            .scaleY(hasFocus ? 1.03f : 1f)
                            .setDuration(130)
                            .start();
                    view.setTextColor(hasFocus ? 0xFFFFFFFF : baseColor);
                }
            });
        } else {
            view.setAlpha(0.45f);
        }
        return view;
    }
}