package com.gathin.tvhome;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Current weather for the Home line, from Open-Meteo (no API key). Pure Java so it runs in JVM unit tests
 * without the Android framework.
 */
final class Weather {
    private static final Pattern TEMP =
            Pattern.compile("\"temperature_2m\"\\s*:\\s*(-?[0-9]+(?:\\.[0-9]+)?)");
    private static final Pattern FEELS =
            Pattern.compile("\"apparent_temperature\"\\s*:\\s*(-?[0-9]+(?:\\.[0-9]+)?)");
    private static final Pattern CODE =
            Pattern.compile("\"weather_code\"\\s*:\\s*([0-9]+)");
    private static final Pattern GEO_LAT =
            Pattern.compile("\"latitude\"\\s*:\\s*(-?[0-9]+(?:\\.[0-9]+)?)");
    private static final Pattern GEO_LON =
            Pattern.compile("\"longitude\"\\s*:\\s*(-?[0-9]+(?:\\.[0-9]+)?)");
    private static final Pattern GEO_NAME =
            Pattern.compile("\"name\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern AQI =
            Pattern.compile("\"us_aqi\"\\s*:\\s*([0-9]+)");

    private Weather() {}

    /** First result of an Open-Meteo geocoding response: coordinates and place name. */
    static final class Place {
        final double latitude;
        final double longitude;
        final String name;

        Place(double latitude, double longitude, String name) {
            this.latitude = latitude;
            this.longitude = longitude;
            this.name = name == null ? "" : name;
        }
    }

    /** True while the cached reading is fresh enough to show without fetching again. */
    static boolean isFresh(long fetchedAt, long now, long refreshMs) {
        return fetchedAt > 0 && now >= fetchedAt && now - fetchedAt < refreshMs;
    }

    /**
     * Reads the current temperature (°C), WMO weather code and apparent ("feels like") temperature (°C)
     * from an Open-Meteo forecast JSON. Only the "current" object is looked at, so the hourly arrays cannot
     * be mistaken for it. The apparent temperature falls back to the air temperature when it is absent.
     *
     * @return {temperatureC, weatherCode, apparentC}, or null when the JSON has no usable current reading
     */
    static double[] parse(String json) {
        if (json == null) return null;
        int key = json.indexOf("\"current\"");
        if (key < 0) return null;
        int open = json.indexOf('{', key);
        int close = open < 0 ? -1 : json.indexOf('}', open + 1);
        if (open < 0 || close < 0) return null;
        String current = json.substring(open, close + 1);
        Matcher t = TEMP.matcher(current);
        Matcher c = CODE.matcher(current);
        if (!t.find() || !c.find()) return null;
        try {
            double temp = Double.parseDouble(t.group(1));
            Matcher f = FEELS.matcher(current);
            double feels = f.find() ? Double.parseDouble(f.group(1)) : temp;
            return new double[] {temp, Integer.parseInt(c.group(1)), feels};
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Wording for the weather block, supplied by the launcher from resources so it follows the language. */
    interface Labels {
        /** Condition for a WMO weather code, e.g. "Cloudy". */
        String sky(int code);
        /** Category of a US AQI value, e.g. "Unhealthy"; empty when unknown. */
        String aqi(int aqi);
        /** Apparent temperature, e.g. "Feels like 33°C". */
        String feelsLike(long degrees, String unit);
    }

    /**
     * Index into the translated sky wording (R.array.weather_sky, the Weather add-on's own English labels)
     * for a WMO weather code as returned by Open-Meteo; the last entry is the generic "Weather".
     */
    static int skyGroup(int code) {
        switch (code) {
            case 0: return 0;                          // Clear
            case 1: return 1;                          // Mostly clear
            case 2: return 2;                          // Partly cloudy
            case 3: return 3;                          // Cloudy
            case 45:
            case 48: return 4;                         // Fog
            case 51:
            case 53:
            case 55: return 5;                         // Drizzle
            case 56:
            case 57: return 6;                         // Freezing drizzle
            case 61: return 7;                         // Light rain
            case 63: return 8;                         // Rain
            case 65: return 9;                         // Heavy rain
            case 66:
            case 67: return 10;                        // Freezing rain
            case 71:
            case 73:
            case 75: return 11;                        // Snow
            case 77: return 12;                        // Snow grains
            case 80:
            case 81:
            case 82: return 13;                        // Rain showers
            case 85:
            case 86: return 14;                        // Snow showers
            case 95: return 15;                        // Thunderstorm
            case 96:
            case 99: return 16;                        // Thunderstorm with hail
            default: return 17;                        // Weather (unknown code)
        }
    }

    /** Weather emoji for a WMO weather code, shown before the place on Home and on the screensaver. */
    static String icon(int code) {
        switch (code) {
            case 0: return "\u2600\uFE0F";                  // sun, clear
            case 1: return "\uD83C\uDF24\uFE0F";           // sun behind small cloud, mainly clear
            case 2: return "\u26C5";                        // sun behind cloud, partly cloudy
            case 3: return "\u2601\uFE0F";                  // cloud, overcast
            case 45:
            case 48: return "\uD83C\uDF2B\uFE0F";          // fog
            case 51:
            case 53:
            case 55:
            case 56:
            case 57: return "\uD83C\uDF26\uFE0F";          // sun behind rain cloud, drizzle
            case 61:
            case 63:
            case 65:
            case 66:
            case 67:
            case 80:
            case 81:
            case 82: return "\uD83C\uDF27\uFE0F";          // rain cloud
            case 71:
            case 73:
            case 75:
            case 77:
            case 85:
            case 86: return "\u2744\uFE0F";                // snowflake
            case 95:
            case 96:
            case 99: return "\u26C8\uFE0F";                // cloud with lightning and rain
            default: return "\uD83C\uDF24\uFE0F";          // unknown: mainly clear icon
        }
    }

    /** Open-Meteo air-quality URL for the US AQI at a position (the service the Weather add-on uses). */
    static String aqiUrl(double latitude, double longitude) {
        return String.format(Locale.US, "https://air-quality-api.open-meteo.com/v1/air-quality"
                + "?latitude=%.4f&longitude=%.4f&current=us_aqi", latitude, longitude);
    }

    /** US AQI from an Open-Meteo air-quality JSON, or -1 when the reading is absent (null, offline, bad JSON). */
    static int parseAqi(String json) {
        if (json == null) return -1;
        String body = json;
        int key = json.indexOf("\"current\"");
        if (key >= 0) {
            int open = json.indexOf('{', key);
            int close = open < 0 ? -1 : json.indexOf('}', open + 1);
            if (open >= 0 && close > open) body = json.substring(open, close + 1);
        }
        Matcher m = AQI.matcher(body);
        if (!m.find()) return -1;
        try {
            return Integer.parseInt(m.group(1));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * The Home line, one piece per line: place, emoji + temperature + condition, and the air quality when known:
     * "Cirebon\n☀️ 31°C · Clear\nAQI 42 · Good". Without a place name the first line is left out; aqi &lt; 0
     * omits the last line. When the apparent ("feels like") temperature is known the second line also carries it:
     * "☀️ 31°C · Feels like 33°C · Clear" (left out when feelsC is NaN). Units follow fahrenheit; aqi &lt; 0
     * omits the air-quality line. All wording comes from labels, so it follows the system language.
     */
    static String line(String city, double tempC, int code, boolean fahrenheit, int aqi, double feelsC,
                       Labels labels) {
        double value = fahrenheit ? tempC * 9 / 5 + 32 : tempC;
        String unit = fahrenheit ? "°F" : "°C";
        String place = city == null ? "" : city.trim();
        String reading = icon(code) + " " + Math.round(value) + unit;
        if (!Double.isNaN(feelsC)) {
            double feels = fahrenheit ? feelsC * 9 / 5 + 32 : feelsC;
            reading = reading + " · " + labels.feelsLike(Math.round(feels), unit);
        }
        reading = reading + " · " + labels.sky(code);
        String out = place.isEmpty() ? reading : place + "\n" + reading;
        if (aqi >= 0) {
            String category = labels.aqi(aqi);
            out = out + "\nAQI " + aqi + (category == null || category.isEmpty() ? "" : " · " + category);
        }
        return out;
    }

    /**
     * Index into the translated US AQI categories (R.array.weather_aqi, the same wording as the Weather add-on:
     * Good, Moderate, Unhealthy for sensitive groups, Unhealthy, Very unhealthy, Hazardous), or -1 when no
     * reading is available.
     */
    static int aqiGroup(int aqi) {
        if (aqi < 0) return -1;
        if (aqi <= 50) return 0;
        if (aqi <= 100) return 1;
        if (aqi <= 150) return 2;
        if (aqi <= 200) return 3;
        if (aqi <= 300) return 4;
        return 5;
    }

    /** Open-Meteo forecast URL for the current temperature, apparent temperature and weather code at a position. */
    static String url(double latitude, double longitude) {
        return String.format(Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f"
                        + "&current=temperature_2m,apparent_temperature,weather_code&timezone=auto",
                latitude, longitude);
    }

    /** Open-Meteo geocoding URL: city name to coordinates, used only when the device has no location fix. */
    static String geocodeUrl(String city) {
        String query;
        try {
            query = URLEncoder.encode(city == null ? "" : city.trim(), "UTF-8");
        } catch (UnsupportedEncodingException e) {
            query = "";
        }
        return "https://geocoding-api.open-meteo.com/v1/search?name=" + query
                + "&count=1&language=id&format=json";
    }

    /** First result of an Open-Meteo geocoding JSON response, or null when there is none. */
    static Place geocode(String json) {
        if (json == null) return null;
        int results = json.indexOf("\"results\"");
        if (results < 0) return null;
        String body = json.substring(results);
        Matcher lat = GEO_LAT.matcher(body);
        Matcher lon = GEO_LON.matcher(body);
        if (!lat.find() || !lon.find()) return null;
        String name = "";
        Matcher n = GEO_NAME.matcher(body);
        if (n.find()) {
            try {
                name = URLDecoder.decode(n.group(1).replace("\\\"", "\""), "UTF-8");
            } catch (Exception e) {
                name = n.group(1);
            }
        }
        try {
            return new Place(Double.parseDouble(lat.group(1)), Double.parseDouble(lon.group(1)), name);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
