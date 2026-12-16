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
            + "\"temperature_2m\":30.6,\"weather_code\":3},"
            + "\"hourly\":{\"time\":[\"2026-12-16T10:00\"],"
            + "\"temperature_2m\":[99.9],\"weather_code\":[0]}}";

    private static final String GEOCODE = "{\"results\":[{"
            + "\"id\":1648472,\"name\":\"Cirebon\",\"latitude\":-6.7063,\"longitude\":108.557,"
            + "\"elevation\":5.0,\"feature_code\":\"PPL\",\"country_code\":\"ID\","
            + "\"admin1_id\":1749534,\"timezone\":\"Asia/Jakarta\"}],\"generationtime_ms\":0.4}";

    @Test
    public void parsesCurrentTemperatureAndCode() {
        double[] reading = Weather.parse(SAMPLE);
        assertNotNull(reading);
        assertEquals(30.6, reading[0], 0.0001);
        assertEquals(3, (int) reading[1]);
    }

    @Test
    public void parsesNegativeTemperature() {
        String json = "{\"current\":{\"temperature_2m\":-2.4,\"weather_code\":71}}";
        double[] reading = Weather.parse(json);
        assertNotNull(reading);
        assertEquals(-2.4, reading[0], 0.0001);
        assertEquals(71, (int) reading[1]);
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
    public void describesWmoCodesInIndonesian() {
        assertEquals("Cerah", Weather.describe(0));
        assertEquals("Mendung", Weather.describe(3));
        assertEquals("Berkabut", Weather.describe(48));
        assertEquals("Gerimis", Weather.describe(55));
        assertEquals("Hujan ringan", Weather.describe(61));
        assertEquals("Hujan lebat", Weather.describe(65));
        assertEquals("Hujan lokal", Weather.describe(82));
        assertEquals("Badai petir", Weather.describe(95));
        assertEquals("Badai petir disertai hujan es", Weather.describe(99));
        assertEquals("Cuaca", Weather.describe(1234));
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
        assertEquals("\u2601\uFE0F Cirebon · 31°C · Mendung", Weather.line("Cirebon", 30.6, 3));
        assertEquals("\u2600\uFE0F Cirebon · 30°C · Cerah", Weather.line("  Cirebon ", 30.4, 0));
        assertEquals("\u2600\uFE0F 31°C · Cerah", Weather.line("", 31.0, 0));
        assertEquals("\u2600\uFE0F 31°C · Cerah", Weather.line(null, 31.0, 0));
    }

    @Test
    public void formatsFahrenheitLine() {
        assertEquals("\u2601\uFE0F Cirebon · 87°F · Mendung", Weather.line("Cirebon", 30.6, 3, true));
        assertEquals("\u2600\uFE0F Cirebon · 32°F · Cerah", Weather.line("Cirebon", 0.0, 0, true));
        assertEquals("\u2601\uFE0F Cirebon · 31°C · Mendung", Weather.line("Cirebon", 30.6, 3, false));
        assertEquals("\u2600\uFE0F 31°C · Cerah", Weather.line("", 31.0, 0, false));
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
                + "&current=temperature_2m,weather_code&timezone=auto",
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
}
