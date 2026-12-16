package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.TextView;

/**
 * Shows the cached Open-Meteo reading (SharedPreferences "weather", written by MainActivity's weather
 * worker) on a clock/screensaver TextView. Hidden when show_weather is off or no reading has been cached
 * yet; the screensaver itself does no network request.
 */
final class WeatherViews {
    private WeatherViews() {}

    static void bind(TextView view, Context context) {
        if (view == null) return;
        if (!WeatherPrefs.enabled(context)) {
            view.setVisibility(View.GONE);
            return;
        }
        SharedPreferences prefs = context.getSharedPreferences("weather", Context.MODE_PRIVATE);
        String line = prefs.getString("line", null);
        if (line == null || line.isEmpty()) {
            view.setVisibility(View.GONE);
            return;
        }
        view.setText(line);
        view.setVisibility(View.VISIBLE);
    }
}
