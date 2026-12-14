package com.fooddelivery.service;

import com.fooddelivery.model.Restaurant;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lightweight zero-key live weather lookup backed by Open-Meteo with a 10-minute per-city cache.
 */
public final class WeatherService {

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofMillis(2200))
            .build();

    private static final class CachedWeather {
        final String summary;
        final long expiresAt;
        CachedWeather(String summary, long expiresAt) {
            this.summary = summary;
            this.expiresAt = expiresAt;
        }
    }

    private static final Map<String, CachedWeather> CACHE = new ConcurrentHashMap<>();

    private WeatherService() {
    }

    public static String getCurrentWeatherSummary(String rawCity) {
        String city = (rawCity == null || rawCity.isBlank()) ? "Bengaluru" : rawCity.trim();
        String cacheKey = city.toLowerCase();
        CachedWeather hit = CACHE.get(cacheKey);
        if (hit != null && System.currentTimeMillis() < hit.expiresAt) {
            return hit.summary;
        }

        try {
            double lat = 12.9716;
            double lon = 77.5946;
            String resolvedName = city;

            if (!"bengaluru".equals(cacheKey) && !"bangalore".equals(cacheKey)) {
                String geoUrl = "https://geocoding-api.open-meteo.com/v1/search?count=1&language=en&format=json&name="
                        + URLEncoder.encode(city, StandardCharsets.UTF_8);
                HttpRequest geoReq = HttpRequest.newBuilder().uri(URI.create(geoUrl))
                        .timeout(Duration.ofMillis(2200)).GET().build();
                HttpResponse<String> geoRes = HTTP.send(geoReq, HttpResponse.BodyHandlers.ofString());
                if (geoRes.statusCode() == 200 && geoRes.body() != null) {
                    Double gLat = extractDouble(geoRes.body(), "latitude");
                    Double gLon = extractDouble(geoRes.body(), "longitude");
                    if (gLat != null && gLon != null) {
                        lat = gLat;
                        lon = gLon;
                    }
                    String gName = extractString(geoRes.body(), "name");
                    if (!gName.isEmpty()) resolvedName = gName;
                }
            } else {
                resolvedName = "Bengaluru";
            }

            String wxUrl = "https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon
                    + "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m"
                    + "&timezone=Asia%2FKolkata";
            HttpRequest wxReq = HttpRequest.newBuilder().uri(URI.create(wxUrl))
                    .timeout(Duration.ofMillis(2500)).GET().build();
            HttpResponse<String> wxRes = HTTP.send(wxReq, HttpResponse.BodyHandlers.ofString());
            if (wxRes.statusCode() == 200 && wxRes.body() != null) {
                String body = wxRes.body();
                int curIdx = body.indexOf("\"current\"");
                String cur = curIdx >= 0 ? body.substring(curIdx) : body;
                Double temp = extractDouble(cur, "temperature_2m");
                Double feels = extractDouble(cur, "apparent_temperature");
                Double hum = extractDouble(cur, "relative_humidity_2m");
                Double wind = extractDouble(cur, "wind_speed_10m");
                Double code = extractDouble(cur, "weather_code");
                String desc = describeWmoCode(code != null ? code.intValue() : -1);
                String summary = resolvedName + ": " + desc
                        + (temp != null ? (", " + Math.round(temp) + "°C") : "")
                        + (feels != null ? (" (feels like " + Math.round(feels) + "°C)") : "")
                        + (hum != null ? (", humidity " + Math.round(hum) + "%") : "")
                        + (wind != null ? (", wind " + Math.round(wind) + " km/h") : "");
                CACHE.put(cacheKey, new CachedWeather(summary, System.currentTimeMillis() + 600_000L));
                return summary;
            }
        } catch (Exception ignored) {
        }
        return "Live weather is temporarily unreachable right now, though I can still help you with anything else!";
    }

    private static Double extractDouble(String json, String key) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)").matcher(json);
        if (!m.find()) return null;
        try { return Double.parseDouble(m.group(1)); } catch (NumberFormatException e) { return null; }
    }

    private static String extractString(String json, String key) {
        Matcher m = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
        return m.find() ? m.group(1) : "";
    }

    private static String describeWmoCode(int code) {
        switch (code) {
            case 0: return "Clear sky";
            case 1: case 2: return "Partly cloudy";
            case 3: return "Overcast";
            case 45: case 48: return "Foggy";
            case 51: case 53: case 55: return "Light drizzle";
            case 61: case 63: case 65: return "Rainy";
            case 80: case 81: case 82: return "Rain showers";
            case 95: case 96: case 99: return "Thunderstorm";
            default: return "Pleasant weather";
        }
    }
}
