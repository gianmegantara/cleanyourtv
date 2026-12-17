package com.gathin.tvhome;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class WeatherTest {
    // Shape of an Open-Meteo forecast response: current_units has the same keys with string values,
    // hourly arrays come after "current" and must not be mistaken for it.
    private static final String SAMPLE = "{"
            + "\"latitude\":-6.75,\"longitude\":108.55,"
            + "\"current_units\":{\"time\":\"iso8601\",\"interval\":\"seconds\","
            + "\"temperature_2m\":\"°C\",\"weather_code\":\"wmo code\"},"
            + "\"current\":{\"time\":\"2026-12-16T10:00\",\"interval\":900,"
            + "\"temperature_2m\":30.6,\"apparent_temperature\":33.2,\"weather_code\":3},"
            + "\"hourly\":{\"time\":[\"2026-12-16T10:00\"],"
            + "\"temperature_2m\":[99.9],\"weather_code\":[0]}}";

    private static final String GEOCODE = "{\"results\":[{"
            + "\"id\":1648472,\"name\":\"Cirebon\",\"latitude\":-6.7063,\"longitude\":108.557,"
            + "\"elevation\":5.0,\"feature_code\":\"PPL\",\"country_code\":\"ID\","
            + "\"admin1_id\":1749534,\"timezone\":\"Asia/Jakarta\"}],\"generationtime_ms\":0.4}";

    // The same wording as res/values/strings.xml weather_sky / weather_aqi / weather_feels_like.
    private static final String[] SKY = {"Clear", "Mostly clear", "Partly cloudy", "Cloudy", "Fog", "Drizzle",
            "Freezing drizzle", "Light rain", "Rain", "Heavy rain", "Freezing rain", "Snow", "Snow grains",
            "Rain showers", "Snow showers", "Thunderstorm", "Thunderstorm with hail", "Weather"};
    private static final String[] AQI = {"Good", "Moderate", "Unhealthy for sensitive groups", "Unhealthy",
            "Very unhealthy", "Hazardous"};

    private static final Weather.Labels ENGLISH = new Weather.Labels() {
        @Override public String sky(int code) { return SKY[Weather.skyGroup(code)]; }
        @Override public String aqi(int aqi) { return AQI[Weather.aqiGroup(aqi)]; }
        @Override public String feelsLike(long degrees, String unit) { return "Feels like " + degrees + unit; }
        @Override public String forecast(long low, long high, String unit, int rainPercent) {
            return "Today " + low + "–" + high + unit
                    + (rainPercent < 0 ? "" : " · Rain " + rainPercent + "%");
        }
    };

    // The wording of res/values-in/strings.xml, to prove the block follows the language it is given.
    private static final Weather.Labels INDONESIAN = new Weather.Labels() {
        @Override public String sky(int code) {
            return new String[] {"Cerah", "Sebagian cerah", "Berawan", "Mendung", "Berkabut", "Gerimis",
                    "Gerimis beku", "Hujan ringan", "Hujan", "Hujan lebat", "Hujan beku", "Salju",
                    "Butiran salju", "Hujan lokal", "Hujan salju", "Badai petir",
                    "Badai petir disertai hujan es", "Cuaca"}[Weather.skyGroup(code)];
        }
        @Override public String aqi(int aqi) {
            return new String[] {"Baik", "Sedang", "Tidak sehat bagi kelompok sensitif", "Tidak sehat",
                    "Sangat tidak sehat", "Berbahaya"}[Weather.aqiGroup(aqi)];
        }
        @Override public String feelsLike(long degrees, String unit) { return "Terasa seperti " + degrees + unit; }
        @Override public String forecast(long low, long high, String unit, int rainPercent) {
            return "Hari ini " + low + "–" + high + unit
                    + (rainPercent < 0 ? "" : " · Hujan " + rainPercent + "%");
        }
    };

    @Test
    public void parsesCurrentTemperatureAndCode() {
        double[] reading = Weather.parse(SAMPLE);
        assertNotNull(reading);
        assertEquals(30.6, reading[0], 0.0001);
        assertEquals(3, (int) reading[1]);
        assertEquals(33.2, reading[2], 0.0001);
    }

    @Test
    public void parsesNegativeTemperature() {
        String json = "{\"current\":{\"temperature_2m\":-2.4,\"weather_code\":71}}";
        double[] reading = Weather.parse(json);
        assertNotNull(reading);
        assertEquals(-2.4, reading[0], 0.0001);
        assertEquals(71, (int) reading[1]);
        // No apparent_temperature in the reply: falls back to the air temperature.
        assertEquals(-2.4, reading[2], 0.0001);
    }

    @Test
    public void formatsFeelsLikeLine() {
        assertEquals("Cirebon\n\u2601\uFE0F 31°C · Feels like 33°C · Cloudy\nAQI 152 · Unhealthy",
                Weather.line("Cirebon", 30.6, 3, false, 152, 33.2, ENGLISH));
        assertEquals("Cirebon\n\u2601\uFE0F 87°F · Feels like 92°F · Cloudy\nAQI 152 · Unhealthy",
                Weather.line("Cirebon", 30.6, 3, true, 152, 33.2, ENGLISH));
        assertEquals("Cirebon\n\u2601\uFE0F 31°C · Feels like 33°C · Cloudy",
                Weather.line("Cirebon", 30.6, 3, false, -1, 33.2, ENGLISH));
    }

    @Test
    public void usesIndonesianWordingWhenLabelsAreIndonesian() {
        assertEquals("Cirebon\n\u2601\uFE0F 31°C · Terasa seperti 33°C · Mendung\nAQI 152 · Tidak sehat",
                Weather.line("Cirebon", 30.6, 3, false, 152, 33.2, INDONESIAN));
        assertEquals("Cirebon\n\u2600\uFE0F 30°C · Cerah\nAQI 42 · Baik",
                Weather.line("Cirebon", 30.4, 0, false, 42, Double.NaN, INDONESIAN));
    }

    @Test
    public void rejectsMissingOrGarbageJson() {
        assertNull(Weather.parse(null));
        assertNull(Weather.parse(""));
        assertNull(Weather.parse("{}"));
        assertNull(Weather.parse("{\"current\":{\"temperature_2m\":\"°C\"}}"));
        assertNull(Weather.parse("not json"));
    }

    @Test
    public void mapsWmoCodesToTranslatedSkyWording() {
        assertEquals("Clear", ENGLISH.sky(0));
        assertEquals("Mostly clear", ENGLISH.sky(1));
        assertEquals("Partly cloudy", ENGLISH.sky(2));
        assertEquals("Cloudy", ENGLISH.sky(3));
        assertEquals("Fog", ENGLISH.sky(45));
        assertEquals("Fog", ENGLISH.sky(48));
        assertEquals("Drizzle", ENGLISH.sky(53));
        assertEquals("Freezing drizzle", ENGLISH.sky(57));
        assertEquals("Light rain", ENGLISH.sky(61));
        assertEquals("Rain", ENGLISH.sky(63));
        assertEquals("Heavy rain", ENGLISH.sky(65));
        assertEquals("Freezing rain", ENGLISH.sky(67));
        assertEquals("Snow", ENGLISH.sky(73));
        assertEquals("Snow grains", ENGLISH.sky(77));
        assertEquals("Rain showers", ENGLISH.sky(81));
        assertEquals("Snow showers", ENGLISH.sky(86));
        assertEquals("Thunderstorm", ENGLISH.sky(95));
        assertEquals("Thunderstorm with hail", ENGLISH.sky(99));
        assertEquals("Weather", ENGLISH.sky(1234));
        assertEquals("Mendung", INDONESIAN.sky(3));
        assertEquals("Berkabut", INDONESIAN.sky(48));
        assertEquals("Gerimis", INDONESIAN.sky(55));
        assertEquals("Hujan ringan", INDONESIAN.sky(61));
        assertEquals("Hujan lebat", INDONESIAN.sky(65));
        assertEquals("Hujan lokal", INDONESIAN.sky(82));
        assertEquals("Badai petir", INDONESIAN.sky(95));
    }

    @Test
    public void mapsWmoCodesToEmoji() {
        assertEquals("\u2600\uFE0F", Weather.icon(0));
        assertEquals("\uD83C\uDF24\uFE0F", Weather.icon(1));
        assertEquals("\u26C5", Weather.icon(2));
        assertEquals("\u2601\uFE0F", Weather.icon(3));
        assertEquals("\uD83C\uDF2B\uFE0F", Weather.icon(48));
        assertEquals("\uD83C\uDF26\uFE0F", Weather.icon(55));
        assertEquals("\uD83C\uDF27\uFE0F", Weather.icon(63));
        assertEquals("\uD83C\uDF27\uFE0F", Weather.icon(81));
        assertEquals("\u2744\uFE0F", Weather.icon(73));
        assertEquals("\u26C8\uFE0F", Weather.icon(95));
        assertEquals("\uD83C\uDF24\uFE0F", Weather.icon(1234));
    }

    @Test
    public void formatsHomeLine() {
        assertEquals("Cirebon\n\u2601\uFE0F 31°C · Cloudy",
                Weather.line("Cirebon", 30.6, 3, false, -1, Double.NaN, ENGLISH));
        assertEquals("Cirebon\n\u2600\uFE0F 30°C · Clear",
                Weather.line("  Cirebon ", 30.4, 0, false, -1, Double.NaN, ENGLISH));
        assertEquals("\u2600\uFE0F 31°C · Clear",
                Weather.line("", 31.0, 0, false, -1, Double.NaN, ENGLISH));
        assertEquals("\u2600\uFE0F 31°C · Clear",
                Weather.line(null, 31.0, 0, false, -1, Double.NaN, ENGLISH));
    }

    @Test
    public void formatsFahrenheitLine() {
        assertEquals("Cirebon\n\u2601\uFE0F 87°F · Cloudy",
                Weather.line("Cirebon", 30.6, 3, true, -1, Double.NaN, ENGLISH));
        assertEquals("Cirebon\n\u2600\uFE0F 32°F · Clear",
                Weather.line("Cirebon", 0.0, 0, true, -1, Double.NaN, ENGLISH));
        assertEquals("Cirebon\n\u2601\uFE0F 31°C · Cloudy",
                Weather.line("Cirebon", 30.6, 3, false, -1, Double.NaN, ENGLISH));
        assertEquals("\u2600\uFE0F 31°C · Clear",
                Weather.line("", 31.0, 0, false, -1, Double.NaN, ENGLISH));
    }

    @Test
    public void appendsAirQualityWhenKnown() {
        assertEquals("Cirebon\n\u2601\uFE0F 31°C · Cloudy\nAQI 152 · Unhealthy",
                Weather.line("Cirebon", 30.6, 3, false, 152, Double.NaN, ENGLISH));
        assertEquals("Cirebon\n\u2601\uFE0F 31°C · Cloudy",
                Weather.line("Cirebon", 30.6, 3, false, -1, Double.NaN, ENGLISH));
        assertEquals("\u2600\uFE0F 31°C · Clear\nAQI 42 · Good",
                Weather.line("", 31.0, 0, false, 42, Double.NaN, ENGLISH));
    }

    @Test
    public void mapsAqiToTranslatedCategoryLikeTheWeatherAddon() {
        assertEquals(-1, Weather.aqiGroup(-1));
        assertEquals("Good", ENGLISH.aqi(0));
        assertEquals("Good", ENGLISH.aqi(50));
        assertEquals("Moderate", ENGLISH.aqi(51));
        assertEquals("Moderate", ENGLISH.aqi(100));
        assertEquals("Unhealthy for sensitive groups", ENGLISH.aqi(101));
        assertEquals("Unhealthy for sensitive groups", ENGLISH.aqi(150));
        assertEquals("Unhealthy", ENGLISH.aqi(151));
        assertEquals("Unhealthy", ENGLISH.aqi(200));
        assertEquals("Very unhealthy", ENGLISH.aqi(201));
        assertEquals("Very unhealthy", ENGLISH.aqi(300));
        assertEquals("Hazardous", ENGLISH.aqi(301));
        assertEquals("Baik", INDONESIAN.aqi(42));
        assertEquals("Tidak sehat", INDONESIAN.aqi(152));
        assertEquals("Berbahaya", INDONESIAN.aqi(301));
    }

    @Test
    public void buildsAirQualityUrl() {
        assertEquals("https://air-quality-api.open-meteo.com/v1/air-quality"
                + "?latitude=-6.7320&longitude=108.5523&current=us_aqi", Weather.aqiUrl(-6.732, 108.5523));
    }

    @Test
    public void parsesUsAqiFromCurrentObject() {
        String json = "{\"latitude\":-6.73,\"longitude\":108.55,"
                + "\"current_units\":{\"us_aqi\":\"USAQI\"},"
                + "\"current\":{\"time\":\"2026-12-16T22:00\",\"interval\":3600,\"us_aqi\":152}}";
        assertEquals(152, Weather.parseAqi(json));
        assertEquals(-1, Weather.parseAqi(null));
        assertEquals(-1, Weather.parseAqi("{}"));
        assertEquals(-1, Weather.parseAqi("{\"current\":{\"us_aqi\":null}}"));
    }

    @Test
    public void cacheIsFreshForThirtyMinutes() {
        long now = 1_000_000_000_000L;
        long refreshMs = 30 * 60 * 1000L;
        assertTrue(Weather.isFresh(now - 1000, now, refreshMs));
        assertFalse(Weather.isFresh(now - refreshMs, now, refreshMs));
        assertFalse(Weather.isFresh(0, now, refreshMs));
        assertFalse(Weather.isFresh(now + 5000, now, refreshMs));
    }

    @Test
    public void buildsOpenMeteoUrlFromCoordinates() {
        assertEquals("https://api.open-meteo.com/v1/forecast?latitude=-6.7320&longitude=108.5523"
                + "&current=temperature_2m,apparent_temperature,weather_code,is_day"
                + "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max"
                + "&forecast_days=1&timezone=auto",
                Weather.url(-6.732, 108.5523));
    }

    @Test
    public void buildsGeocodingUrlForFallbackCity() {
        assertEquals("https://geocoding-api.open-meteo.com/v1/search?name=Cirebon&count=1&language=id&format=json",
                Weather.geocodeUrl("Cirebon"));
        assertEquals("https://geocoding-api.open-meteo.com/v1/search?name=Kota+Baru&count=1&language=id&format=json",
                Weather.geocodeUrl(" Kota Baru "));
    }

    @Test
    public void parsesFirstGeocodingResult() {
        Weather.Place place = Weather.geocode(GEOCODE);
        assertNotNull(place);
        assertEquals(-6.7063, place.latitude, 0.0001);
        assertEquals(108.557, place.longitude, 0.0001);
        assertEquals("Cirebon", place.name);
    }

    @Test
    public void rejectsEmptyGeocodingResponse() {
        assertNull(Weather.geocode(null));
        assertNull(Weather.geocode("{\"generationtime_ms\":0.4}"));
        assertNull(Weather.geocode("{\"results\":[]}"));
    }

    @Test
    public void parsesDayNightFlag() {
        // SAMPLE has no is_day: daytime icons are kept as before.
        double[] day = Weather.parse(SAMPLE);
        assertNotNull(day);
        assertEquals(1, day[3], 0.0001);
        double[] night = Weather.parse("{\"current\":{\"temperature_2m\":25.0,\"weather_code\":0,"
                + "\"is_day\":0}}");
        assertNotNull(night);
        assertEquals(0, night[3], 0.0001);
        // current_units carries "is_day":"" (a string), which must not be read as the value.
        double[] withUnits = Weather.parse("{\"current_units\":{\"is_day\":\"\"},"
                + "\"current\":{\"temperature_2m\":25.0,\"weather_code\":0,\"is_day\":0}}");
        assertNotNull(withUnits);
        assertEquals(0, withUnits[3], 0.0001);
    }

    @Test
    public void usesMoonAndCloudIconsAtNight() {
        assertEquals("\uD83C\uDF19", Weather.icon(0, false));
        assertEquals("\uD83C\uDF19", Weather.icon(1, false));
        assertEquals("\u2601\uFE0F", Weather.icon(2, false));
        assertEquals("\u2601\uFE0F", Weather.icon(3, false));
        // Precipitation, fog, snow and thunderstorm icons have no day/night variant.
        assertEquals("\u2601\uFE0F", Weather.icon(3, true));
        assertEquals("\uD83C\uDF27\uFE0F", Weather.icon(61, false));
        assertEquals("\uD83C\uDF2B\uFE0F", Weather.icon(48, false));
        assertEquals("\u2744\uFE0F", Weather.icon(73, false));
        assertEquals("\u26C8\uFE0F", Weather.icon(95, false));
        assertEquals("\uD83C\uDF24\uFE0F", Weather.icon(1234, false));
    }

    @Test
    public void formatsNightLine() {
        assertEquals("Cirebon\n\uD83C\uDF19 25°C · Clear",
                Weather.line("Cirebon", 25.0, 0, false, -1, Double.NaN, false, ENGLISH));
        assertEquals("Cirebon\n\u2601\uFE0F 27°C · Feels like 30°C · Partly cloudy\nAQI 80 · Moderate",
                Weather.line("Cirebon", 26.6, 2, false, 80, 29.8, false, ENGLISH));
    }

    @Test
    public void parsesTodaysHighLowAndRainChance() {
        String json = "{\"daily_units\":{\"time\":\"iso8601\",\"temperature_2m_max\":\"°C\","
                + "\"temperature_2m_min\":\"°C\",\"precipitation_probability_max\":\"%\"},"
                + "\"daily\":{\"time\":[\"2026-12-17\"],\"temperature_2m_max\":[31.8],"
                + "\"temperature_2m_min\":[24.6],\"precipitation_probability_max\":[85]}}";
        double[] daily = Weather.parseDaily(json);
        assertNotNull(daily);
        assertEquals(31.8, daily[0], 0.0001);
        assertEquals(24.6, daily[1], 0.0001);
        assertEquals(85.0, daily[2], 0.0001);
        // Missing rain chance is NaN, not a reason to drop the range.
        double[] noRain = Weather.parseDaily("{\"daily\":{\"temperature_2m_max\":[31.0],"
                + "\"temperature_2m_min\":[24.0],\"precipitation_probability_max\":[null]}}");
        assertNotNull(noRain);
        assertTrue(Double.isNaN(noRain[2]));
        assertNull(Weather.parseDaily(SAMPLE));
        assertNull(Weather.parseDaily(null));
        assertNull(Weather.parseDaily("{}"));
    }

    @Test
    public void formatsTodayForecastInBothLanguagesAndUnits() {
        assertEquals("Today 25–32°C · Rain 85%", Weather.forecast(31.8, 24.6, false, 85, ENGLISH));
        assertEquals("Today 25–32°C", Weather.forecast(31.8, 24.6, false, -1, ENGLISH));
        assertEquals("Today 76–89°F · Rain 20%", Weather.forecast(31.8, 24.6, true, 20, ENGLISH));
        assertEquals("Hari ini 25–32°C · Hujan 85%", Weather.forecast(31.8, 24.6, false, 85, INDONESIAN));
        assertEquals("Hari ini 25–32°C", Weather.forecast(31.8, 24.6, false, -1, INDONESIAN));
    }
}
