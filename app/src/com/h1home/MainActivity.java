package com.h1home;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public final class MainActivity extends Activity implements AppCard.Listener, AppTile.Listener {
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    private static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private static final int TAB_HOME = 0;
    private static final int TAB_APPS = 1;
    private static final int TAB_SETTINGS = 2;

    private static final int MORE_APPS = 7;
    private static final int GRID_COLUMNS = 5;

    private final Handler handler = new Handler();
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("M月d日 EEEE", Locale.CHINA);

    private Prefs prefs;
    private AppRepository repository;
    private ActionMenu menu;
    private AuroraView aurora;
    private LinearLayout content;
    private LinearLayout appRow;
    private LinearLayout moreRow;
    private View commonTitle;
    private FrameLayout overlay;
    private GridView grid;
    private TextView clock;
    private TextView meta;
    private TextView dateView;
    private TextView overlayHint;
    private View statusDot;
    private List<AppEntry> allApps;
    private AppEntry menuEntry;
    private String menuFocusId;
    private boolean overlayVisible;
    private boolean appsLoaded;
    private boolean receiversRegistered;
    private boolean destroyed;
    private boolean userInteracted;
    private boolean initialFocusApplied;
    private int loadGeneration;
    private int gridSelection;
    private String gridSelectedPackage;
    private String lastPackage;
    private String statusLabel = "网络未连接";
    private String dateLabel = "";
    private View focusBeforeOverlay;

    private final Runnable secondTick = new Runnable() {
        @Override
        public void run() {
            updateClock();
            handler.postDelayed(this, delayToNextSecond());
        }
    };

    private final Runnable reloadApps = new Runnable() {
        @Override
        public void run() {
            loadAppsAsync();
        }
    };

    /** 布局完成后再对一遍选中态，避免 GridView 没触发 onItemSelected 时丢失高亮。 */
    private final Runnable syncGridStates = new Runnable() {
        @Override
        public void run() {
            refreshGridStates();
        }
    };

    private final BroadcastReceiver networkReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateStatus();
        }
    };

    private final BroadcastReceiver packageReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            handler.removeCallbacks(reloadApps);
            handler.postDelayed(reloadApps, 400);
        }
    };

    /** 系统校时或时区/日期变化时立即刷新时钟。 */
    private final BroadcastReceiver timeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateClock();
            handler.removeCallbacks(secondTick);
            handler.postDelayed(secondTick, delayToNextSecond());
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new Prefs(this);
        repository = new AppRepository(this, prefs);
        menu = new ActionMenu(this);
        menu.setOnDismissListener(new ActionMenu.DismissListener() {
            @Override
            public void onDismiss() {
                closeMenu();
            }
        });
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(buildUi());
        updateClock();
        updateStatus();
        loadAppsAsync();
        content.setAlpha(0f);
        content.animate().alpha(1f).setDuration(260).start();
    }

    private View buildUi() {
        FrameLayout root = new FrameLayout(this);
        aurora = new AuroraView(this);
        root.addView(aurora, new FrameLayout.LayoutParams(MATCH, MATCH));

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(Ui.dp(this, 38), Ui.dp(this, 30), Ui.dp(this, 38), Ui.dp(this, 22));
        root.addView(content, new FrameLayout.LayoutParams(MATCH, MATCH));

        content.addView(buildTopBar(), new LinearLayout.LayoutParams(MATCH, WRAP));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setGravity(Gravity.CENTER_VERTICAL);
        content.addView(body, new LinearLayout.LayoutParams(MATCH, 0, 1f));

        commonTitle = buildSectionTitle("精选应用");
        body.addView(commonTitle, new LinearLayout.LayoutParams(MATCH, WRAP));

        appRow = new LinearLayout(this);
        appRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams appRowParams = new LinearLayout.LayoutParams(MATCH,
                Ui.dp(this, 186));
        appRowParams.topMargin = Ui.dp(this, 8);
        body.addView(appRow, appRowParams);

        LinearLayout.LayoutParams moreTitleParams = new LinearLayout.LayoutParams(MATCH, WRAP);
        moreTitleParams.topMargin = Ui.dp(this, 28);
        body.addView(buildSectionTitle("更多应用"),
                moreTitleParams);

        moreRow = new LinearLayout(this);
        moreRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams moreRowParams = new LinearLayout.LayoutParams(MATCH,
                Ui.dp(this, 204));
        moreRowParams.topMargin = Ui.dp(this, 8);
        body.addView(moreRow, moreRowParams);

        overlay = buildOverlay();
        // 保持 INVISIBLE 而不是 GONE：网格预先完成布局，任何入口打开都能立刻看到选中框
        overlay.setVisibility(View.INVISIBLE);
        root.addView(overlay, new FrameLayout.LayoutParams(MATCH, MATCH));

        root.addView(menu.getView(), new FrameLayout.LayoutParams(MATCH, MATCH));
        applyFocusFences();
        return root;
    }

    private View buildTopBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout.LayoutParams firstTab = new LinearLayout.LayoutParams(WRAP, WRAP);
        bar.addView(buildTab("主页", true, TAB_HOME), firstTab);
        LinearLayout.LayoutParams tabParams = new LinearLayout.LayoutParams(WRAP, WRAP);
        tabParams.leftMargin = Ui.dp(this, 6);
        bar.addView(buildTab("应用", false, TAB_APPS), tabParams);
        LinearLayout.LayoutParams settingsParams = new LinearLayout.LayoutParams(WRAP, WRAP);
        settingsParams.leftMargin = Ui.dp(this, 6);
        bar.addView(buildTab("设置", false, TAB_SETTINGS), settingsParams);

        bar.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setGravity(Gravity.END);

        LinearLayout metaRow = new LinearLayout(this);
        metaRow.setOrientation(LinearLayout.HORIZONTAL);
        metaRow.setGravity(Gravity.CENTER_VERTICAL);

        statusDot = new View(this);
        statusDot.setBackgroundDrawable(Ui.dot(Ui.OFFLINE));
        metaRow.addView(statusDot, new LinearLayout.LayoutParams(Ui.dp(this, 6),
                Ui.dp(this, 6)));

        meta = new TextView(this);
        meta.setTextColor(0x73FFFFFF);
        meta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        meta.setGravity(Gravity.START);
        meta.setPadding(Ui.dp(this, 6), 0, 0, 0);
        metaRow.addView(meta, new LinearLayout.LayoutParams(WRAP, WRAP));
        right.addView(metaRow, new LinearLayout.LayoutParams(WRAP, WRAP));

        LinearLayout timeBlock = new LinearLayout(this);
        timeBlock.setOrientation(LinearLayout.VERTICAL);
        timeBlock.setGravity(Gravity.START);

        clock = new TextView(this);
        clock.setTextColor(Ui.TEXT_PRIMARY);
        clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        clock.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        clock.setGravity(Gravity.START);
        clock.setIncludeFontPadding(false);
        LinearLayout.LayoutParams clockParams = new LinearLayout.LayoutParams(WRAP, WRAP);
        clockParams.topMargin = Ui.dp(this, 2);
        timeBlock.addView(clock, clockParams);

        dateView = new TextView(this);
        dateView.setTextColor(0x99FFFFFF);
        dateView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        dateView.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        dateView.setGravity(Gravity.START);
        dateView.setIncludeFontPadding(false);
        LinearLayout.LayoutParams dateParams = new LinearLayout.LayoutParams(WRAP, WRAP);
        dateParams.topMargin = Ui.dp(this, 1);
        timeBlock.addView(dateView, dateParams);

        right.addView(timeBlock, new LinearLayout.LayoutParams(WRAP, WRAP));

        bar.addView(right, new LinearLayout.LayoutParams(WRAP, WRAP));
        return bar;
    }

    private TextView buildTab(String text, boolean active, final int action) {
        TextView tab = new TextView(this);
        tab.setText(text);
        tab.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        tab.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        final int baseColor = active ? 0xFFFFFFFF : 0x66FFFFFF;
        tab.setTextColor(baseColor);
        tab.setTag(baseColor);
        tab.setGravity(Gravity.CENTER);
        tab.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 8));
        tab.setBackgroundDrawable(Ui.tabBackground(this));
        tab.setFocusable(true);
        tab.setClickable(true);
        tab.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                onTab(action);
            }
        });
        tab.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View view, boolean focused) {
                view.animate()
                        .scaleX(focused ? 1.05f : 1f)
                        .scaleY(focused ? 1.05f : 1f)
                        .setDuration(140)
                        .start();
                ((TextView) view).setTextColor(focused ? 0xFFFFFFFF
                        : (Integer) view.getTag());
            }
        });
        return tab;
    }

    private View buildSectionTitle(String text) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 18), 0, 0, 0);

        TextView title = new TextView(this);
        title.setText(text);
        title.setTextColor(0xE6FFFFFF);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        row.addView(title, new LinearLayout.LayoutParams(WRAP, WRAP));
        return row;
    }

    private FrameLayout buildOverlay() {
        FrameLayout scrim = new FrameLayout(this);
        scrim.setBackgroundResource(R.drawable.overlay_bg);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(Ui.dp(this, 56), Ui.dp(this, 34), Ui.dp(this, 56), 0);
        scrim.addView(header, new FrameLayout.LayoutParams(MATCH, WRAP));

        TextView title = new TextView(this);
        title.setText("全部应用");
        title.setTextColor(Ui.TEXT_PRIMARY);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 34);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        header.addView(title, new LinearLayout.LayoutParams(0, WRAP, 1f));

        overlayHint = new TextView(this);
        overlayHint.setTextColor(0x73FFFFFF);
        overlayHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        header.addView(overlayHint, new LinearLayout.LayoutParams(WRAP, WRAP));

        grid = new GridView(this);
        grid.setNumColumns(GRID_COLUMNS);
        grid.setHorizontalSpacing(Ui.dp(this, 12));
        grid.setVerticalSpacing(Ui.dp(this, 8));
        grid.setPadding(Ui.dp(this, 56), Ui.dp(this, 32), Ui.dp(this, 56), Ui.dp(this, 40));
        grid.setClipToPadding(false);
        grid.setSelector(new ColorDrawable(0x00000000));
        grid.setDrawSelectorOnTop(false);
        grid.setVerticalScrollBarEnabled(false);
        grid.setFocusable(true);
        grid.setLongClickable(true);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (allApps == null || position < 0 || position >= allApps.size()) {
                    return;
                }
                AppEntry entry = allApps.get(position);
                hideAllApps();
                onAppClick(entry);
            }
        });
        grid.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position,
                                           long id) {
                if (allApps == null || position < 0 || position >= allApps.size()) {
                    return false;
                }
                AppEntry entry = allApps.get(position);
                gridSelection = position;
                gridSelectedPackage = entry.packageName;
                showAppMenu(entry);
                return true;
            }
        });
        grid.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                gridSelection = position;
                if (allApps != null && position >= 0 && position < allApps.size()) {
                    gridSelectedPackage = allApps.get(position).packageName;
                    lastPackage = gridSelectedPackage;
                }
                if (parent.getAdapter() instanceof AllAppsAdapter) {
                    ((AllAppsAdapter) parent.getAdapter()).setSelected(position);
                }
                refreshGridStates();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        FrameLayout.LayoutParams gridParams = new FrameLayout.LayoutParams(MATCH, MATCH);
        gridParams.topMargin = Ui.dp(this, 108);
        scrim.addView(grid, gridParams);
        return scrim;
    }

    private void refreshGridStates() {
        int selectedPosition = grid.getSelectedItemPosition();
        for (int i = 0; i < grid.getChildCount(); i++) {
            View child = grid.getChildAt(i);
            int position = grid.getPositionForView(child);
            AllAppsAdapter.applyState(child, position == selectedPosition);
        }
    }

    private void onTab(int action) {
        if (action == TAB_HOME) {
            restoreHomeFocus();
        } else if (action == TAB_APPS) {
            showAllApps();
        } else {
            openSettings();
        }
    }

    private void loadAppsAsync() {
        final int generation = ++loadGeneration;
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<AppEntry> all = repository.loadAll();
                final List<AppEntry> pinned = repository.pickPinned(all);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (destroyed || generation != loadGeneration) {
                            return;
                        }
                        applyApps(all, pinned);
                    }
                });
            }
        }, "app-loader").start();
    }

    private void applyApps(List<AppEntry> all, List<AppEntry> pinned) {
        allApps = all;
        appsLoaded = true;

        if (commonTitle != null) {
            commonTitle.setVisibility(pinned.isEmpty() ? View.GONE : View.VISIBLE);
        }
        appRow.setVisibility(pinned.isEmpty() ? View.GONE : View.VISIBLE);
        appRow.removeAllViews();
        for (int i = 0; i < pinned.size(); i++) {
            AppEntry entry = pinned.get(i);
            AppCard card = new AppCard(this, entry, this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, MATCH, 1f);
            params.setMargins(i == 0 ? Ui.dp(this, 18) : Ui.dp(this, 20), Ui.dp(this, 16),
                    i == pinned.size() - 1 ? Ui.dp(this, 18) : 0, Ui.dp(this, 16));
            appRow.addView(card, params);
        }

        moreRow.removeAllViews();
        List<AppEntry> more = new ArrayList<AppEntry>();
        for (AppEntry entry : all) {
            if (!repository.isPinned(entry.packageName) && more.size() < MORE_APPS) {
                more.add(entry);
            }
        }
        for (int i = 0; i < more.size(); i++) {
            AppEntry entry = more.get(i);
            AppTile tile = new AppTile(this, entry, this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, MATCH, 1f);
            params.setMargins(i == 0 ? Ui.dp(this, 18) : Ui.dp(this, 8), Ui.dp(this, 16),
                    0, Ui.dp(this, 16));
            moreRow.addView(tile, params);
        }
        LinearLayout.LayoutParams allParams = new LinearLayout.LayoutParams(0, MATCH, 1f);
        allParams.setMargins(more.isEmpty() ? Ui.dp(this, 18) : Ui.dp(this, 8), Ui.dp(this, 16),
                Ui.dp(this, 18), Ui.dp(this, 16));
        moreRow.addView(AppTile.allApps(this, this), allParams);

        int position = positionOf(gridSelectedPackage);
        if (position < 0) {
            position = gridSelection;
        }
        if (position < 0 || position >= allApps.size()) {
            position = allApps.isEmpty() ? 0 : Math.max(0, allApps.size() - 1);
        }
        gridSelection = position;
        gridSelectedPackage = allApps.isEmpty() ? null : allApps.get(position).packageName;
        AllAppsAdapter adapter = new AllAppsAdapter(this, allApps);
        adapter.setSelected(position);
        grid.setAdapter(adapter);
        updateOverlayHint();
        if (overlayVisible) {
            grid.setSelection(position);
            if (!menu.isVisible()) {
                grid.requestFocus();
            }
            grid.post(syncGridStates);
        }

        int initialAccent = Ui.ACCENT;
        if (!pinned.isEmpty()) {
            initialAccent = pinned.get(0).accent;
        } else if (!more.isEmpty()) {
            initialAccent = more.get(0).accent;
        }
        if (getCurrentFocus() == null) {
            aurora.setAccent(initialAccent);
        }

        if (menu.isVisible() && menuEntry != null) {
            menu.update(menuEntry, buildMenuItems(menuEntry), menuFocusId);
            return;
        }

        if (!initialFocusApplied) {
            initialFocusApplied = true;
            if (!userInteracted) {
                View first = appRow.getChildCount() > 0 && appRow.getVisibility() == View.VISIBLE
                        ? appRow.getChildAt(0)
                        : (moreRow.getChildCount() > 0 ? moreRow.getChildAt(0) : null);
                if (first != null) {
                    first.requestFocus();
                }
            } else if (isFocusLost()) {
                recoverFocus();
            }
        } else if (isFocusLost()) {
            recoverFocus();
        }
    }

    private void updateOverlayHint() {
        int count = allApps == null ? 0 : allApps.size();
        overlayHint.setText("共 " + count + " 个应用");
    }

    private void showAllApps() {
        if (!appsLoaded || allApps == null) {
            Toast.makeText(this, "应用列表正在载入…", Toast.LENGTH_SHORT).show();
            return;
        }
        focusBeforeOverlay = getCurrentFocus();
        overlayVisible = true;
        int position = positionOf(gridSelectedPackage);
        if (position < 0) {
            position = gridSelection;
        }
        if (position < 0 || position >= allApps.size()) {
            position = allApps.isEmpty() ? 0 : Math.max(0, allApps.size() - 1);
        }
        gridSelection = position;
        gridSelectedPackage = allApps.isEmpty() ? null : allApps.get(position).packageName;
        AllAppsAdapter adapter = new AllAppsAdapter(this, allApps);
        adapter.setSelected(position);
        grid.setAdapter(adapter);
        updateOverlayHint();
        overlay.setVisibility(View.VISIBLE);
        applyFocusFences();
        overlay.setAlpha(0f);
        overlay.animate().alpha(1f).setDuration(140).start();
        grid.setSelection(position);
        grid.requestFocus();
        grid.post(syncGridStates);
    }

    private void hideAllApps() {
        overlayVisible = false;
        overlay.setVisibility(View.INVISIBLE);
        applyFocusFences();
        View target = focusBeforeOverlay;
        focusBeforeOverlay = null;
        if (target != null && target.getParent() != null && target.isFocusable()) {
            target.requestFocus();
        } else {
            restoreHomeFocus();
        }
        if (isFocusLost()) {
            recoverFocus();
        }
    }

    private int positionOf(String packageName) {
        if (packageName == null || allApps == null) {
            return -1;
        }
        for (int i = 0; i < allApps.size(); i++) {
            if (packageName.equals(allApps.get(i).packageName)) {
                return i;
            }
        }
        return -1;
    }

    private AppEntry entryOf(String packageName) {
        int position = positionOf(packageName);
        return position < 0 ? null : allApps.get(position);
    }

    private void restoreHomeFocus() {
        if (overlayVisible || menu.isVisible()) {
            return;
        }
        View target = null;
        if (lastPackage != null && appRow.getVisibility() == View.VISIBLE) {
            for (int i = 0; i < appRow.getChildCount(); i++) {
                View child = appRow.getChildAt(i);
                if (child instanceof AppCard
                        && lastPackage.equals(((AppCard) child).getEntryPackage())) {
                    target = child;
                    break;
                }
            }
        }
        if (target == null && lastPackage != null) {
            for (int i = 0; i < moreRow.getChildCount(); i++) {
                View child = moreRow.getChildAt(i);
                if (child instanceof AppTile
                        && lastPackage.equals(((AppTile) child).getEntryPackage())) {
                    target = child;
                    break;
                }
            }
        }
        if (target == null && lastPackage != null && moreRow.getChildCount() > 0) {
            // 该应用已被移出常用区，退到「全部应用」入口最稳妥
            target = moreRow.getChildAt(moreRow.getChildCount() - 1);
        }
        if (target == null && appRow.getVisibility() == View.VISIBLE
                && appRow.getChildCount() > 0) {
            target = appRow.getChildAt(0);
        }
        if (target == null && moreRow.getChildCount() > 0) {
            target = moreRow.getChildAt(0);
        }
        if (target != null) {
            target.requestFocus();
        }
    }

    private void showAppMenu(AppEntry entry) {
        if (entry == null) {
            return;
        }
        menuEntry = entry;
        menuFocusId = null;
        lastPackage = entry.packageName;
        menu.show(entry, buildMenuItems(entry), null);
        applyFocusFences();
    }

    private void closeMenu() {
        if (!menu.isVisible()) {
            return;
        }
        menu.hide();
        menuEntry = null;
        menuFocusId = null;
        applyFocusFences();
        if (overlayVisible) {
            int position = positionOf(lastPackage);
            if (position >= 0) {
                gridSelection = position;
                gridSelectedPackage = lastPackage;
                grid.setSelection(position);
                grid.requestFocus();
                grid.post(syncGridStates);
                return;
            }
        }
        restoreHomeFocus();
        if (isFocusLost()) {
            recoverFocus();
        }
    }

    private void refreshMenu(String focusId) {
        menuFocusId = focusId;
        if (menu.isVisible() && menuEntry != null) {
            menu.update(menuEntry, buildMenuItems(menuEntry), focusId);
        }
    }

    /** 改动布局后重新加载列表，并让菜单停在同一项上，便于连续按键。 */
    private void applyLayoutChange(String focusId) {
        menuFocusId = focusId;
        loadAppsAsync();
    }

    private List<ActionMenu.Item> buildMenuItems(final AppEntry entry) {
        List<ActionMenu.Item> items = new ArrayList<ActionMenu.Item>();
        final String packageName = entry.packageName;

        items.add(new ActionMenu.Item("open", "打开应用", true, new Runnable() {
            @Override
            public void run() {
                menuFocusId = null;
                menu.hide();
                menuEntry = null;
                hideAllApps();
                onAppClick(entry);
            }
        }));

        if (repository.isPinned(packageName)) {
            final int index = repository.mainIndex(packageName);
            final int count = repository.mainCount();
            items.add(new ActionMenu.Item("left", "左移一位", index > 0, new Runnable() {
                @Override
                public void run() {
                    if (repository.movePinned(packageName, -1)) {
                        applyLayoutChange("left");
                    }
                }
            }));
            items.add(new ActionMenu.Item("right", "右移一位", index >= 0 && index < count - 1,
                    new Runnable() {
                        @Override
                        public void run() {
                            if (repository.movePinned(packageName, 1)) {
                                applyLayoutChange("right");
                            }
                        }
                    }));
            items.add(new ActionMenu.Item("unpin", "移出主屏卡片", true, new Runnable() {
                @Override
                public void run() {
                    repository.removePinned(packageName);
                    applyLayoutChange("pin");
                }
            }));
        } else {
            final boolean full = repository.mainCount() >= AppRepository.MAX_MAIN;
            items.add(new ActionMenu.Item("pin",
                    full ? "加入主屏卡片（已满 " + AppRepository.MAX_MAIN + " 个）" : "加入主屏卡片",
                    !full, new Runnable() {
                @Override
                public void run() {
                    if (repository.addPinned(packageName)) {
                        Toast.makeText(MainActivity.this, "已加入主屏卡片",
                                Toast.LENGTH_SHORT).show();
                        applyLayoutChange("unpin");
                    } else {
                        Toast.makeText(MainActivity.this,
                                "主屏卡片已满 " + AppRepository.MAX_MAIN + " 个，请先移出一个",
                                Toast.LENGTH_SHORT).show();
                        refreshMenu("pin");
                    }
                }
            }));
            items.add(new ActionMenu.Item("top", "置顶",
                    repository.canMoveToTop(packageName), new Runnable() {
                @Override
                public void run() {
                    if (repository.moveToTop(packageName)) {
                        applyLayoutChange("top");
                    }
                }
            }));
            items.add(new ActionMenu.Item("up", "上移一位",
                    repository.canMoveInOrder(packageName, -1), new Runnable() {
                @Override
                public void run() {
                    if (repository.moveInOrder(packageName, -1)) {
                        applyLayoutChange("up");
                    }
                }
            }));
            items.add(new ActionMenu.Item("down", "下移一位",
                    repository.canMoveInOrder(packageName, 1),
                    new Runnable() {
                        @Override
                        public void run() {
                            if (repository.moveInOrder(packageName, 1)) {
                                applyLayoutChange("down");
                            }
                        }
                    }));
        }

        items.add(new ActionMenu.Item("info", "应用信息", true, new Runnable() {
            @Override
            public void run() {
                menuFocusId = null;
                menu.hide();
                menuEntry = null;
                hideAllApps();
                try {
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + entry.packageName)));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "无法打开应用信息",
                            Toast.LENGTH_SHORT).show();
                }
            }
        }));

        items.add(new ActionMenu.Item("uninstall", "卸载应用", true, new Runnable() {
            @Override
            public void run() {
                menuFocusId = null;
                menu.hide();
                menuEntry = null;
                hideAllApps();
                try {
                    startActivity(new Intent(Intent.ACTION_DELETE,
                            Uri.parse("package:" + entry.packageName)));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "无法打开卸载界面",
                            Toast.LENGTH_SHORT).show();
                }
            }
        }));
        return items;
    }

    private void updateClock() {
        TimeZone zone = TimeZone.getDefault();
        timeFormat.setTimeZone(zone);
        dateFormat.setTimeZone(zone);
        Date now = new Date();
        clock.setText(timeFormat.format(now));
        dateLabel = dateFormat.format(now);
        updateMeta();
    }

    private void updateStatus() {
        ConnectivityManager manager =
                (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo info = manager == null ? null : manager.getActiveNetworkInfo();
        boolean connected = info != null && info.isConnected();
        statusLabel = connected ? "网络已连接" : "网络未连接";
        if (statusDot != null) {
            statusDot.setBackgroundDrawable(Ui.dot(connected ? Ui.ONLINE : Ui.OFFLINE));
        }
        updateMeta();
    }

    private void updateMeta() {
        if (meta != null) {
            meta.setText(statusLabel);
        }
        if (dateView != null) {
            dateView.setText(dateLabel);
        }
    }

    private long delayToNextSecond() {
        long now = System.currentTimeMillis();
        return 1000L - (now % 1000L) + 20L;
    }

    private void openSettings() {
        try {
            Intent intent = new Intent();
            intent.setComponent(new ComponentName("com.dangbei.leard.settings",
                    "com.dangbei.lerad.settings.ui.main.SettingsActivity"));
            startActivity(intent);
            return;
        } catch (Exception ignored) {
        }
        try {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        } catch (Exception e) {
            Toast.makeText(this, "无法打开设置", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onAppClick(AppEntry entry) {
        lastPackage = entry.packageName;
        if (!repository.launch(entry.packageName)) {
            Toast.makeText(this, "无法启动 " + entry.label, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onAppLongClick(AppEntry entry) {
        showAppMenu(entry);
    }

    @Override
    public void onAppFocus(AppEntry entry) {
        if (entry != null) {
            lastPackage = entry.packageName;
            aurora.setAccent(entry.accent);
        } else {
            aurora.setAccent(Ui.ACCENT);
        }
    }

    @Override
    public void onAllApps() {
        showAllApps();
    }

    private void registerReceivers() {
        if (receiversRegistered) {
            return;
        }
        registerReceiver(networkReceiver,
                new IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION));
        IntentFilter packages = new IntentFilter();
        packages.addAction(Intent.ACTION_PACKAGE_ADDED);
        packages.addAction(Intent.ACTION_PACKAGE_REMOVED);
        packages.addAction(Intent.ACTION_PACKAGE_CHANGED);
        packages.addAction(Intent.ACTION_PACKAGE_REPLACED);
        packages.addDataScheme("package");
        registerReceiver(packageReceiver, packages);
        IntentFilter time = new IntentFilter();
        time.addAction(Intent.ACTION_TIME_TICK);
        time.addAction(Intent.ACTION_TIME_CHANGED);
        time.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        time.addAction(Intent.ACTION_DATE_CHANGED);
        registerReceiver(timeReceiver, time);
        receiversRegistered = true;
    }

    private void unregisterReceivers() {
        if (!receiversRegistered) {
            return;
        }
        try {
            unregisterReceiver(networkReceiver);
        } catch (Exception ignored) {
        }
        try {
            unregisterReceiver(packageReceiver);
        } catch (Exception ignored) {
        }
        try {
            unregisterReceiver(timeReceiver);
        } catch (Exception ignored) {
        }
        receiversRegistered = false;
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateClock();
        updateStatus();
        registerReceivers();
        // 桌面退到后台时包广播接收器已注销，安装/卸载/更新的广播会错过；
        // 回到前台后主动重载一次应用列表，避免停留在旧列表。
        if (appsLoaded) {
            handler.removeCallbacks(reloadApps);
            handler.post(reloadApps);
        }
        handler.removeCallbacks(secondTick);
        handler.postDelayed(secondTick, delayToNextSecond());
        if (isFocusLost()) {
            recoverFocus();
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && !destroyed && isFocusLost()) {
            recoverFocus();
        }
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(secondTick);
        unregisterReceivers();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        loadGeneration++;
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (menu.isVisible()) {
            menu.hide();
            menuEntry = null;
            menuFocusId = null;
        }
        if (overlayVisible) {
            hideAllApps();
        }
        applyFocusFences();
        if (isFocusLost()) {
            recoverFocus();
        }
        updateClock();
        updateStatus();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            if (menu.isVisible()) {
                closeMenu();
                return true;
            }
            AppEntry entry = focusedAppEntry();
            if (entry != null) {
                showAppMenu(entry);
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    private AppEntry focusedAppEntry() {
        if (overlayVisible) {
            int position = grid.getSelectedItemPosition();
            if (allApps != null && position >= 0 && position < allApps.size()) {
                return allApps.get(position);
            }
            return null;
        }
        View focus = getCurrentFocus();
        if (focus instanceof AppCard) {
            return entryOf(((AppCard) focus).getEntryPackage());
        }
        if (focus instanceof AppTile) {
            return entryOf(((AppTile) focus).getEntryPackage());
        }
        return null;
    }

    /**
     * 三层焦点栅栏：主页 / 全部应用 / 菜单。
     *
     * 浮层背后的页签、卡片在 View 层仍然是 VISIBLE + focusable，GridView 走到边缘不处理方向键时，
     * ViewRootImpl 的兜底导航会在整棵树里找候选，把焦点交给背后看不见的控件。
     * 这里让任一时刻只有当前层可聚焦，其余层整体 FOCUS_BLOCK_DESCENDANTS。
     */
    private void applyFocusFences() {
        boolean menuUp = menu.isVisible();
        boolean gridUp = !menuUp && overlayVisible;
        content.setDescendantFocusability(menuUp || overlayVisible
                ? ViewGroup.FOCUS_BLOCK_DESCENDANTS
                : ViewGroup.FOCUS_AFTER_DESCENDANTS);
        overlay.setDescendantFocusability(gridUp
                ? ViewGroup.FOCUS_AFTER_DESCENDANTS
                : ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        menu.setFocusLayer(menuUp);
    }

    /** 焦点是否已经不在当前层（被系统收走，或落到了浮层背后看不见的控件上）。 */
    private boolean isFocusLost() {
        View focus = getCurrentFocus();
        if (menu.isVisible()) {
            return !isDescendantOf(focus, menu.getView());
        }
        if (overlayVisible) {
            return !isDescendantOf(focus, overlay);
        }
        return !isDescendantOf(focus, content);
    }

    private void recoverFocus() {
        if (menu.isVisible()) {
            menu.restoreFocus();
            return;
        }
        if (overlayVisible) {
            if (grid.requestFocus()) {
                grid.post(syncGridStates);
            }
            return;
        }
        restoreHomeFocus();
    }

    private static boolean isDescendantOf(View view, View ancestor) {
        if (view == null) {
            return false;
        }
        if (view == ancestor) {
            return true;
        }
        for (ViewParent parent = view.getParent(); parent != null; parent = parent.getParent()) {
            if (parent == ancestor) {
                return true;
            }
        }
        return false;
    }

    private static boolean isDpad(int keyCode) {
        return keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                || keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT;
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int keyCode = event.getKeyCode();
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            userInteracted = true;
            if (isFocusLost()) {
                recoverFocus();
            }
        }
        boolean handled = super.dispatchKeyEvent(event);
        if (!handled && overlayVisible && !menu.isVisible() && isDpad(keyCode)) {
            // 网格层已到边缘：方向键在本层消化，不交给 ViewRootImpl 的兜底导航。
            // 菜单层不能吞：菜单项之间的上下移动正是靠兜底导航完成的（焦点栅栏已保证焦点跑不出菜单）。
            return true;
        }
        return handled;
    }

    @Override
    public void onBackPressed() {
        if (menu.isVisible()) {
            closeMenu();
            return;
        }
        if (overlayVisible) {
            hideAllApps();
        }
    }
}