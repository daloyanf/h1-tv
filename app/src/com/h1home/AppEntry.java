package com.h1home;

import android.graphics.drawable.Drawable;

final class AppEntry {
    final String packageName;
    final String label;
    final Drawable icon;
    final int accent;

    AppEntry(String packageName, String label, Drawable icon, int accent) {
        this.packageName = packageName;
        this.label = label;
        this.icon = icon;
        this.accent = accent;
    }
}
