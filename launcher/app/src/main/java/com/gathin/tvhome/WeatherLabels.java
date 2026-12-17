package com.gathin.tvhome;

import android.content.Context;
import android.content.res.Resources;

/**
 * Weather wording from the launcher's resources, so "Feels like", the condition and the AQI category follow the
 * TV's language (or the launcher's locale override) exactly like the rest of the UI and the Weather add-on.
 */
final class WeatherLabels implements Weather.Labels {
    private final Context context;
    private final String[] sky;
    private final String[] aqi;

    WeatherLabels(Context context) {
        this.context = context.getApplicationContext();
        Resources res = context.getResources();
        sky = res.getStringArray(R.array.weather_sky);
        aqi = res.getStringArray(R.array.weather_aqi);
    }

    @Override
    public String sky(int code) {
        int group = Weather.skyGroup(code);
        return group >= 0 && group < sky.length ? sky[group] : sky[sky.length - 1];
    }

    @Override
    public String aqi(int value) {
        int group = Weather.aqiGroup(value);
        return group >= 0 && group < aqi.length ? aqi[group] : "";
    }

    @Override
    public String feelsLike(long degrees, String unit) {
        return context.getString(R.string.weather_feels_like, degrees, unit);
    }
}
