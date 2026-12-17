package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/**
 * Apps opened from Home, newest first, for the launcher's own Recent apps list. The Android TV overview is
 * part of the stock Google TV launcher, so it is gone once launcherx is disabled; Home keeps this list itself
 * from the launches it performs (no usage-stats permission). Pure list helpers are unit-testable on the JVM.
 */
final class RecentApps {
    static final int MAX = 8;
    private static final String PREFS = "recent_apps";
    private static final String KEY = "packages";

    private RecentApps() {}

    /** Moves pkg to the front of the list and keeps at most MAX entries. */
    static List<String> add(List<String> current, String pkg, int max) {
        List<String> out = new ArrayList<>();
        if (pkg == null || pkg.isEmpty()) return out;
        out.add(pkg);
        if (current != null) {
            for (String p : current) {
                if (p != null && !p.isEmpty() && !p.equals(pkg) && !out.contains(p)) out.add(p);
            }
        }
        if (out.size() > max) out = new ArrayList<>(out.subList(0, max));
        return out;
    }

    /** Parses the stored newline-separated list, newest first. */
    static List<String> parse(String stored) {
        List<String> out = new ArrayList<>();
        if (stored == null || stored.isEmpty()) return out;
        for (String part : stored.split("\n")) {
            String pkg = part.trim();
            if (!pkg.isEmpty() && !out.contains(pkg)) out.add(pkg);
        }
        return out;
    }

    static void record(Context ctx, String pkg) {
        if (ctx == null || pkg == null || pkg.isEmpty()) return;
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        List<String> next = add(parse(prefs.getString(KEY, "")), pkg, MAX);
        prefs.edit().putString(KEY, String.join("\n", next)).apply();
    }

    static List<String> list(Context ctx) {
        if (ctx == null) return new ArrayList<>();
        return parse(ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, ""));
    }

    /** Replaces the stored list (after pruning apps that were uninstalled or disabled). */
    static void save(Context ctx, List<String> packages) {
        if (ctx == null) return;
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (packages == null || packages.isEmpty()) prefs.edit().remove(KEY).apply();
        else prefs.edit().putString(KEY, String.join("\n", packages)).apply();
    }

    /** Drops one package from the stored list (after closing it or removing it from the list). */
    static void remove(Context ctx, String pkg) {
        if (ctx == null || pkg == null) return;
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        List<String> next = new ArrayList<>(parse(prefs.getString(KEY, "")));
        next.remove(pkg);
        prefs.edit().putString(KEY, String.join("\n", next)).apply();
    }

    /** Empties the list ("Close all"). */
    static void clear(Context ctx) {
        if (ctx == null) return;
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply();
    }
}
