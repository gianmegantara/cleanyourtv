package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

/**
 * Keeps the weather block on a clock/screensaver screen current while it stays on. Home stops its weather worker
 * in onPause, so once the clock or screensaver covers Home nothing fetched new readings and the text stayed at
 * whatever was cached when it opened. Every minute this rebinds the cached text (a no-op when unchanged) and,
 * when the cache is older than the refresh interval, missing for this language or from an older schema, fetches
 * once on a short-lived background thread and rebinds as soon as the new reading is stored. Tiny on memory: one
 * Handler plus a thread only during a fetch.
 */
final class WeatherTicker {
    private static final long TICK_MS = 60_000L;
    private final Context context;
    private final Runnable onBind;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean running;
    private boolean fetching;
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            onBind.run();
            refreshIfStale();
            handler.postDelayed(this, TICK_MS);
        }
    };

    WeatherTicker(Context context, Runnable onBind) {
        this.context = context;
        this.onBind = onBind;
    }

    void start() {
        if (running) return;
        running = true;
        handler.post(tick);
    }

    void stop() {
        running = false;
        handler.removeCallbacks(tick);
    }

    private void refreshIfStale() {
        if (fetching || !WeatherPrefs.enabled(context)) return;
        SharedPreferences prefs = context.getSharedPreferences("weather", Context.MODE_PRIVATE);
        String lang = context.getResources().getConfiguration().getLocales().get(0).toLanguageTag();
        long last = prefs.getLong("fetched_at", 0);
        if (Weather.isFresh(last, System.currentTimeMillis(), WeatherPrefs.refreshMs(context))
                && lang.equals(prefs.getString("lang", null))
                && prefs.getInt("schema", 0) == WeatherPrefs.SCHEMA) return;
        fetching = true;
        new Thread(() -> {
            String[] fetched = WeatherFetcher.fetch(context);
            WeatherFetcher.store(prefs, fetched, lang);
            handler.post(() -> {
                fetching = false;
                if (running) onBind.run();
            });
        }, "weather-ticker").start();
    }
}
