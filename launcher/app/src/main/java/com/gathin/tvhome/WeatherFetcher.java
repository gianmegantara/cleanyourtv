package com.gathin.tvhome;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Looper;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Fetches one Open-Meteo reading for the device's location (falling back to geocoding the fallback city when the
 * TV has no location fix) and stores it in SharedPreferences "weather". Shared by Home's weather worker and by
 * WeatherTicker, which keeps the clock/screensaver weather fresh while Home is paused behind it.
 */
final class WeatherFetcher {
    private WeatherFetcher() {
    }

    /**
     * One Open-Meteo reading for the device's location; returns {home line, today's forecast line} (the forecast
     * may be null), or null when location, network or parsing fails. Off the main thread.
     */
    static String[] fetch(Context context) {
        String city = WeatherPrefs.city(context);
        String label = city;
        double latitude;
        double longitude;
        double[] fix = locate(context);
        if (fix != null) {
            latitude = fix[0];
            longitude = fix[1];
            String place = reversePlace(context, latitude, longitude);
            if (place != null && !place.isEmpty()) label = place;
        } else {
            if (city == null || city.trim().isEmpty()) return null;
            Weather.Place place = Weather.geocode(httpGet(Weather.geocodeUrl(city)));
            if (place == null) return null;
            latitude = place.latitude;
            longitude = place.longitude;
            if (!place.name.isEmpty()) label = place.name;
        }
        String json = httpGet(Weather.url(latitude, longitude));
        if (json == null) return null;
        double[] reading = Weather.parse(json);
        if (reading == null) return null;
        int aqi = Weather.parseAqi(httpGet(Weather.aqiUrl(latitude, longitude)));
        boolean fahrenheit = WeatherPrefs.fahrenheit(context);
        boolean day = reading.length < 4 || reading[3] != 0;
        WeatherLabels labels = new WeatherLabels(context);
        String line = Weather.line(label, reading[0], (int) reading[1], fahrenheit, aqi,
                reading.length > 2 ? reading[2] : Double.NaN, day, labels);
        String forecast = null;
        double[] daily = Weather.parseDaily(json);
        if (daily != null) {
            int rain = Double.isNaN(daily[2]) ? -1 : (int) Math.round(daily[2]);
            forecast = Weather.forecast(daily[0], daily[1], fahrenheit, rain, labels);
        }
        return new String[] {line, forecast};
    }

    /**
     * Writes a fetch result to SharedPreferences "weather": on success the line, forecast, language, schema and
     * timestamp and offline=false; on failure only offline=true so the last reading stays on screen marked offline.
     * Returns true when a reading was stored.
     */
    static boolean store(SharedPreferences prefs, String[] fetched, String lang) {
        if (fetched == null || fetched[0] == null) {
            prefs.edit().putBoolean("offline", true).apply();
            return false;
        }
        SharedPreferences.Editor edit = prefs.edit().putString("line", fetched[0])
                .putString("lang", lang).putInt("schema", WeatherPrefs.SCHEMA)
                .putLong("fetched_at", System.currentTimeMillis()).putBoolean("offline", false);
        if (fetched[1] != null) edit.putString("forecast", fetched[1]);
        else edit.remove("forecast");
        edit.apply();
        return true;
    }

    /**
     * Device position for the weather line: the newest last-known fix from any enabled provider, or one
     * single update from fused, network then GPS (up to 6 s each). Returns {latitude, longitude} or null when
     * the location permission is not granted or no fix arrives. Runs on the weather thread.
     */
    private static double[] locate(Context context) {
        try {
            LocationManager lm = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
            if (lm == null) return null;
            boolean granted =
                    context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                            == PackageManager.PERMISSION_GRANTED
                    || context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                            == PackageManager.PERMISSION_GRANTED;
            if (!granted) return null;
            Location best = null;
            for (String provider : lm.getProviders(true)) {
                try {
                    Location l = lm.getLastKnownLocation(provider);
                    if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
                } catch (SecurityException | IllegalArgumentException ignored) {
                }
            }
            if (best == null) {
                final Location[] holder = new Location[1];
                final CountDownLatch latch = new CountDownLatch(1);
                LocationListener listener = new LocationListener() {
                    @Override public void onLocationChanged(Location location) {
                        holder[0] = location;
                        latch.countDown();
                    }
                    @Override public void onStatusChanged(String provider, int status, Bundle extras) {}
                    @Override public void onProviderEnabled(String provider) {}
                    @Override public void onProviderDisabled(String provider) {}
                };
                // Callbacks are delivered on the main looper: this thread waits on the latch, so a callback
                // posted to this thread's own looper would never run. "fused" (Google Play services) is tried
                // first, then network and GPS.
                for (String provider : new String[] {"fused", LocationManager.NETWORK_PROVIDER,
                        LocationManager.GPS_PROVIDER}) {
                    try {
                        if (!lm.getAllProviders().contains(provider) || !lm.isProviderEnabled(provider)) continue;
                        lm.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper());
                        latch.await(6, TimeUnit.SECONDS);
                        lm.removeUpdates(listener);
                        if (latch.getCount() == 0) break;
                    } catch (Exception ignored) {
                        try { lm.removeUpdates(listener); } catch (Exception ignored2) {}
                    }
                }
                best = holder[0];
            }
            if (best == null) return null;
            return new double[] {best.getLatitude(), best.getLongitude()};
        } catch (Exception e) {
            return null;
        }
    }

    /** City/locality name for coordinates via the platform Geocoder, or null when it is unavailable. */
    private static String reversePlace(Context context, double latitude, double longitude) {
        try {
            if (!Geocoder.isPresent()) return null;
            List<Address> found = new Geocoder(context, new Locale("id", "ID"))
                    .getFromLocation(latitude, longitude, 1);
            if (found == null || found.isEmpty()) return null;
            Address a = found.get(0);
            String name = a.getLocality();
            if (name == null || name.isEmpty()) name = a.getSubAdminArea();
            if (name == null || name.isEmpty()) name = a.getAdminArea();
            return name;
        } catch (Exception e) {
            return null;
        }
    }

    /** Plain HTTP GET of a URL body, or null on any error. Off the main thread. */
    private static String httpGet(String address) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(address).openConnection();
            connection.setConnectTimeout(8000);
            connection.setReadTimeout(8000);
            connection.setRequestProperty("Accept", "application/json");
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) return null;
            StringBuilder body = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(connection.getInputStream(), "UTF-8"))) {
                String text;
                while ((text = reader.readLine()) != null) body.append(text);
            }
            return body.toString();
        } catch (Exception e) {
            return null;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }
}
