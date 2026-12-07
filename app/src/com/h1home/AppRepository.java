package com.h1home;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class AppRepository {
    /** 主屏大卡片上限，布局按 4 份等宽设计。 */
    static final int MAX_MAIN = 4;

    private static final String[] DEFAULT_MAIN = {
            "com.netease.filmlytv",
            "com.quark.yun.tv",
            "com.mgtv.tv",
            "com.ktcp.video"
    };

    private static final String[] HIDDEN = {
            "com.dangbei.tvlauncher",
            "com.dangbei.leard.leradlauncher",
            "com.example.hidisplaytest",
            "com.dangs.factorytest",
            "com.dangs.rcautopair",
            "com.dangbei.lerad.ota3435"
    };

    private final Context context;
    private final PackageManager packageManager;
    private final Prefs prefs;
    private List<AppEntry> lastAll = new ArrayList<AppEntry>();
    private List<AppEntry> lastPinned = new ArrayList<AppEntry>();

    AppRepository(Context context, Prefs prefs) {
        this.context = context.getApplicationContext();
        this.packageManager = context.getPackageManager();
        this.prefs = prefs;
    }

    List<AppEntry> loadAll() {
        Map<String, AppEntry> map = loadAllMap();
        List<AppEntry> ordered = new ArrayList<AppEntry>();
        Set<String> used = new HashSet<String>();
        for (String packageName : prefs.order()) {
            AppEntry entry = map.get(packageName);
            if (entry != null && used.add(packageName)) {
                ordered.add(entry);
            }
        }
        List<AppEntry> rest = new ArrayList<AppEntry>();
        for (Map.Entry<String, AppEntry> item : map.entrySet()) {
            if (!used.contains(item.getKey())) {
                rest.add(item.getValue());
            }
        }
        final Collator collator = Collator.getInstance(Locale.CHINA);
        Collections.sort(rest, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry left, AppEntry right) {
                return collator.compare(left.label, right.label);
            }
        });
        ordered.addAll(rest);
        lastAll = ordered;
        return ordered;
    }

    List<AppEntry> pickPinned(List<AppEntry> all) {
        List<String> main = effectiveMain();
        List<AppEntry> pinned = new ArrayList<AppEntry>();
        for (String packageName : main) {
            for (AppEntry entry : all) {
                if (packageName.equals(entry.packageName)) {
                    pinned.add(entry);
                    break;
                }
            }
        }
        if (prefs.main() != null && pinned.size() != main.size()) {
            prefs.saveMain(packagesOf(pinned));
        }
        lastPinned = pinned;
        return pinned;
    }

    boolean isPinned(String packageName) {
        return effectiveMain().contains(packageName);
    }

    int mainCount() {
        return lastPinned.size();
    }

    int mainIndex(String packageName) {
        for (int i = 0; i < lastPinned.size(); i++) {
            if (lastPinned.get(i).packageName.equals(packageName)) {
                return i;
            }
        }
        return -1;
    }

    boolean addPinned(String packageName) {
        List<String> main = new ArrayList<String>(pinnedPackages());
        if (main.contains(packageName) || main.size() >= MAX_MAIN) {
            return false;
        }
        main.add(packageName);
        prefs.saveMain(main);
        return true;
    }

    void removePinned(String packageName) {
        List<String> main = new ArrayList<String>(pinnedPackages());
        if (main.remove(packageName)) {
            prefs.saveMain(main);
        }
    }

    boolean movePinned(String packageName, int delta) {
        List<String> main = new ArrayList<String>(pinnedPackages());
        int index = main.indexOf(packageName);
        int target = index + delta;
        if (index < 0 || target < 0 || target >= main.size()) {
            return false;
        }
        Collections.swap(main, index, target);
        prefs.saveMain(main);
        return true;
    }

    boolean moveInOrder(String packageName, int delta) {
        List<String> order = packagesOf(lastAll);
        int index = order.indexOf(packageName);
        if (index < 0) {
            return false;
        }
        int step = delta > 0 ? 1 : -1;
        for (int i = index + step; i >= 0 && i < order.size(); i += step) {
            if (!isPinned(order.get(i))) {
                Collections.swap(order, index, i);
                prefs.saveOrder(order);
                return true;
            }
        }
        return false;
    }

    /** 跳过主屏卡片，按「更多应用」里看到的邻居判断能否移动。 */
    boolean canMoveInOrder(String packageName, int delta) {
        List<String> order = packagesOf(lastAll);
        int index = order.indexOf(packageName);
        if (index < 0) {
            return false;
        }
        int step = delta > 0 ? 1 : -1;
        for (int i = index + step; i >= 0 && i < order.size(); i += step) {
            if (!isPinned(order.get(i))) {
                return true;
            }
        }
        return false;
    }

    boolean moveToTop(String packageName) {
        List<String> order = packagesOf(lastAll);
        if (!order.remove(packageName)) {
            return false;
        }
        order.add(firstSlaveIndex(order), packageName);
        prefs.saveOrder(order);
        return true;
    }

    private int firstSlaveIndex(List<String> order) {
        int index = 0;
        for (int i = 0; i < order.size(); i++) {
            if (!isPinned(order.get(i))) {
                return i;
            }
            index = i + 1;
        }
        return index;
    }

    boolean canMoveToTop(String packageName) {
        List<String> order = packagesOf(lastAll);
        int index = order.indexOf(packageName);
        if (index <= 0) {
            return false;
        }
        for (int i = 0; i < index; i++) {
            if (!isPinned(order.get(i))) {
                return true;
            }
        }
        return false;
    }

    private List<String> effectiveMain() {
        List<String> saved = prefs.main();
        return saved == null ? Arrays.asList(DEFAULT_MAIN) : saved;
    }

    /** 主屏清单按「当前显示顺序」，未保存过时取默认清单在装项。 */
    private List<String> pinnedPackages() {
        return packagesOf(lastPinned);
    }

    private static List<String> packagesOf(List<AppEntry> entries) {
        List<String> packages = new ArrayList<String>(entries.size());
        for (AppEntry entry : entries) {
            packages.add(entry.packageName);
        }
        return packages;
    }

    private Map<String, AppEntry> loadAllMap() {
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> resolved = packageManager.queryIntentActivities(intent, 0);
        Map<String, AppEntry> apps = new LinkedHashMap<String, AppEntry>();
        String self = context.getPackageName();
        for (ResolveInfo info : resolved) {
            String packageName = info.activityInfo.packageName;
            if (self.equals(packageName) || apps.containsKey(packageName)
                    || isHidden(packageName)) {
                continue;
            }
            CharSequence label = info.loadLabel(packageManager);
            String text = label == null ? packageName : label.toString();
            if ("com.android.settings".equals(packageName)) {
                text = "系统设置";
            } else if ("com.dangbei.leard.settings".equals(packageName)) {
                text = "设置";
            }
            Drawable icon = info.loadIcon(packageManager);
            apps.put(packageName, new AppEntry(packageName, text, icon,
                    accentFor(packageName)));
        }
        return apps;
    }

    static int accentFor(String packageName) {
        if ("com.netease.filmlytv".equals(packageName)) {
            return 0xFFFF7A45;
        }
        if ("com.quark.yun.tv".equals(packageName)) {
            return 0xFF5B9DFF;
        }
        if ("com.mgtv.tv".equals(packageName)) {
            return 0xFFFF8A2B;
        }
        if ("com.ktcp.video".equals(packageName)) {
            return 0xFF2FD8C4;
        }
        if ("com.dangbei.leard.settings".equals(packageName)) {
            return 0xFF7C9CBF;
        }
        if ("com.dangbei.screencast".equals(packageName)) {
            return 0xFF3FC6FF;
        }
        if ("com.tv.filemanager.os".equals(packageName)) {
            return 0xFF5FD08A;
        }
        if ("com.android.settings".equals(packageName)) {
            return 0xFF8FA3BF;
        }
        if ("com.cibn.tv".equals(packageName) || "com.cctv.tv".equals(packageName)) {
            return 0xFFE84A4A;
        }
        if ("com.newtv.cboxtv".equals(packageName)) {
            return 0xFF3FD0C9;
        }
        if ("org.videolan.vlc".equals(packageName)
                || "com.mgtv.tv".equals(packageName)) {
            return 0xFFFF8A2B;
        }
        if ("com.dangbei.oslive".equals(packageName)
                || "com.dangbei.zhushou.os".equals(packageName)) {
            return 0xFF3D7BFF;
        }
        if ("com.dangbei.lerad.mediaplayer".equals(packageName)) {
            return 0xFF8B7BFF;
        }
        return 0xFF5B9DFF;
    }

    private boolean isHidden(String packageName) {
        for (String hidden : HIDDEN) {
            if (hidden.equals(packageName)) {
                return true;
            }
        }
        return false;
    }

    boolean launch(String packageName) {
        Intent intent = packageManager.getLaunchIntentForPackage(packageName);
        if (intent == null) {
            return false;
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(intent);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}