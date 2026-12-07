package com.h1home;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/** 桌面布局偏好：主屏卡片清单、应用排序。包名以换行分隔保存。 */
final class Prefs {
    private static final String FILE = "home";
    private static final String KEY_MAIN = "main";
    private static final String KEY_ORDER = "order";
    private static final String SEP = "\n";

    private final SharedPreferences sp;

    Prefs(Context context) {
        sp = context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** null 表示用户从未调整过主屏卡片，此时沿用内置默认。 */
    List<String> main() {
        String raw = sp.getString(KEY_MAIN, null);
        return raw == null ? null : split(raw);
    }

    void saveMain(List<String> packages) {
        sp.edit().putString(KEY_MAIN, join(packages)).commit();
    }

    List<String> order() {
        return split(sp.getString(KEY_ORDER, ""));
    }

    void saveOrder(List<String> packages) {
        sp.edit().putString(KEY_ORDER, join(packages)).commit();
    }

    private static List<String> split(String raw) {
        List<String> out = new ArrayList<String>();
        if (raw == null) {
            return out;
        }
        for (String part : raw.split(SEP)) {
            if (part.length() > 0) {
                out.add(part);
            }
        }
        return out;
    }

    private static String join(List<String> packages) {
        StringBuilder builder = new StringBuilder();
        for (String packageName : packages) {
            if (builder.length() > 0) {
                builder.append(SEP);
            }
            builder.append(packageName);
        }
        return builder.toString();
    }
}