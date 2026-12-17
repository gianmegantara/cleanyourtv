package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.TextView;

/**
 * Shows the cached Open-Meteo reading and today's short forecast (SharedPreferences "weather", written by
 * MainActivity's weather worker) on the clock/screensaver TextViews. Hidden when show_weather is off or no
 * reading has been cached yet; the screensaver itself does no network request.
 */
final class WeatherViews {
    private WeatherViews() {}

    static void bind(TextView weather, TextView forecast, Context context) {
        SharedPreferences prefs = context.getSharedPreferences("weather", Context.MODE_PRIVATE);
        boolean weatherOn = WeatherPrefs.enabled(context);
        bindLine(weather, prefs.getString("line", null), weatherOn);
        bindLine(forecast, WeatherPrefs.forecastEnabled(context) ? prefs.getString("forecast", null) : null,
                weatherOn);
    }

    private static void bindLine(TextView view, String text, boolean allowed) {
        if (view == null) return;
        if (!allowed || text == null || text.isEmpty()) {
            view.setVisibility(View.GONE);
            return;
        }
        view.setText(text);
        view.setVisibility(View.VISIBLE);
    }
}
