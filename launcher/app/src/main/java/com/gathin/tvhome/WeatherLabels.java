package com.gathin.tvhome;

import android.content.Context;
import android.content.res.Resources;

/**
 * Weather wording from the launcher's resources, so "Feels like", the condition and the AQI category follow the
 * TV's language (or the launcher's locale override) exactly like the rest of the UI and the Weather add-on.
 */
final class WeatherLabels implements Weather.Labels {
    private final Resources res;
    private final String[] sky;
    private final String[] aqi;

    WeatherLabels(Context context) {
        // The activity's (locale-wrapped) resources, not the application's: the on-TV language pick lives there.
        res = context.getResources();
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
        return res.getString(R.string.weather_feels_like, degrees, unit);
    }

    @Override
    public String forecast(long low, long high, String unit, int rainPercent) {
        if (rainPercent < 0) return res.getString(R.string.weather_forecast_today, low, high, unit);
        return res.getString(R.string.weather_forecast_today_rain, low, high, unit, rainPercent);
    }
}
