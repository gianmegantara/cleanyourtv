package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * On-TV weather choices from Launcher settings, stored in the launcher's "launcher_settings" preferences so
 * they override config.xml and survive theme pushes/resets like the other launcher choices.
 */
final class WeatherPrefs {
    static final String KEY_ENABLED = "weather_enabled";
    static final String KEY_CITY = "weather_city";
    static final String KEY_UNIT = "weather_unit";
    static final String KEY_REFRESH = "weather_refresh_minutes";
    static final String KEY_FORECAST = "weather_forecast";
    /** Cache layout version in SharedPreferences "weather"; bump to refetch lines written by older builds. */
    static final int SCHEMA = 3;
    /** Minutes offered for the refresh row; a tap cycles through them. */
    static final int[] REFRESH_CHOICES = {15, 30, 60, 120};

    private WeatherPrefs() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
    }

    static boolean enabled(Context c) {
        return prefs(c).getBoolean(KEY_ENABLED, c.getResources().getBoolean(R.bool.show_weather));
    }

    /** Today's short forecast line under the weather block on the screensaver; on by default in this fork. */
    static boolean forecastEnabled(Context c) {
        return prefs(c).getBoolean(KEY_FORECAST, c.getResources().getBoolean(R.bool.show_weather_forecast));
    }

    /** Fallback city used when the TV has no location fix; config.xml weather_city when not overridden. */
    static String city(Context c) {
        String value = prefs(c).getString(KEY_CITY, null);
        if (value != null && !value.trim().isEmpty()) return value.trim();
        return c.getString(R.string.weather_city);
    }

    /** "c" or "f". */
    static String unit(Context c) {
        return "f".equals(prefs(c).getString(KEY_UNIT, "c")) ? "f" : "c";
    }

    static boolean fahrenheit(Context c) {
        return "f".equals(unit(c));
    }

    static int refreshMinutes(Context c) {
        int minutes = prefs(c).getInt(KEY_REFRESH, 30);
        return minutes < 5 ? 30 : minutes;
    }

    static long refreshMs(Context c) {
        return refreshMinutes(c) * 60L * 1000L;
    }

    /** Drops the cached reading so the next Home resume fetches again with the new city/unit/settings. */
    static void clearCache(Context c) {
        c.getSharedPreferences("weather", Context.MODE_PRIVATE).edit()
                .remove("line").remove("lang").remove("fetched_at").apply();
    }
}
