package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.View;
import android.widget.TextView;

import java.util.Date;

/**
 * Shows the cached Open-Meteo reading, today's short forecast and when it was updated (SharedPreferences
 * "weather", written by MainActivity's weather worker) on the clock/screensaver TextViews. Hidden when
 * show_weather is off or no reading has been cached yet; the screensaver itself does no network request.
 */
final class WeatherViews {
    private WeatherViews() {}

    static void bind(TextView weather, TextView forecast, TextView updated, Context context) {
        SharedPreferences prefs = context.getSharedPreferences("weather", Context.MODE_PRIVATE);
        boolean weatherOn = WeatherPrefs.enabled(context);
        String line = prefs.getString("line", null);
        bindLine(weather, line, weatherOn);
        bindLine(forecast, WeatherPrefs.forecastEnabled(context) ? prefs.getString("forecast", null) : null,
                weatherOn);
        if (updated == null) return;
        long fetchedAt = prefs.getLong("fetched_at", 0);
        if (!weatherOn || line == null || line.isEmpty() || fetchedAt <= 0) {
            updated.setVisibility(View.GONE);
            return;
        }
        String time = DateFormat.getTimeFormat(context).format(new Date(fetchedAt));
        boolean offline = prefs.getBoolean("offline", false);
        String stamp = context.getString(offline ? R.string.weather_updated_offline : R.string.weather_updated,
                time);
        if (!TextUtils.equals(updated.getText(), stamp)) updated.setText(stamp);
        updated.setVisibility(View.VISIBLE);
    }

    private static void bindLine(TextView view, String text, boolean allowed) {
        if (view == null) return;
        if (!allowed || text == null || text.isEmpty()) {
            view.setVisibility(View.GONE);
            return;
        }
        if (!TextUtils.equals(view.getText(), text)) view.setText(text);
        view.setVisibility(View.VISIBLE);
    }
}
