package com.afrousapl.watch9;

import android.content.*;
import java.nio.charset.StandardCharsets;
import java.net.URLEncoder;
import java.time.LocalDate;
import java.util.*;
import org.json.*;

/** Weather from open-meteo.com for a town chosen by the user. */
final class Weather {
    private static final String[] NAMES = {"", "Clear", "Partly cloudy", "Overcast", "Showers", "Thunderstorm", "Light rain", "Rain", "Sleet", "Snow", "", "Dust", "Fog"};
    private static boolean working;

    interface Towns { void found(List<String> names, List<String> places); }
    static void search(String name, Towns t) {
        new Thread(() -> {
            List<String> names = new ArrayList<>(), places = new ArrayList<>();
            try {
                JSONArray a = json("https://geocoding-api.open-meteo.com/v1/search?count=8&language=en&format=json&name=" + URLEncoder.encode(name, "UTF-8")).optJSONArray("results");
                for (int i = 0; a != null && i < a.length(); i++) {
                    JSONObject o = a.getJSONObject(i);
                    String region = o.optString("admin2", o.optString("admin1"));
                    names.add(o.getString("name") + (region.isEmpty() ? "" : ", " + region) + ", " + o.optString("country"));
                    places.add(String.format(Locale.ROOT, "%.2f,%.2f", o.getDouble("latitude"), o.getDouble("longitude")));
                }
            } catch (Exception e) { WatchService.log("! Town search failed: " + e); }
            WatchService.ui.post(() -> t.found(names, places));
        }).start();
    }
    /** Sends the stored forecast at once if it is fresh, otherwise downloads a new one first. */
    static void update(Context c, boolean force) {
        SharedPreferences p = WatchService.prefs(c);
        String place = p.getString("place", null);
        if (place == null) return;
        if (!force && System.currentTimeMillis() - p.getLong("weatherAt", 0) < 45 * 60_000L) { send(c); return; }
        if (working) return;
        working = true;
        new Thread(() -> {
            try {
                String[] l = place.split(",");
                JSONObject o = json("https://api.open-meteo.com/v1/forecast?latitude=" + l[0] + "&longitude=" + l[1]
                        + "&current=temperature_2m,weather_code,relative_humidity_2m,surface_pressure,visibility"
                        + "&daily=weather_code,temperature_2m_max,temperature_2m_min,uv_index_max,precipitation_sum,wind_speed_10m_max,wind_direction_10m_dominant&timezone=auto&forecast_days=7");
                o.getJSONObject("current").getDouble("temperature_2m");
                p.edit().putString("weather", o.toString()).putLong("weatherAt", System.currentTimeMillis()).apply();
                WatchService.log("Weather updated: " + text(c));
            } catch (Exception e) { WatchService.log("! Weather failed: " + e); }
            finally { working = false; }
            WatchService.ui.post(() -> send(c));
        }).start();
    }
    private static JSONObject json(String url) throws Exception { return new JSONObject(new String(Updater.get(url, 200_000), StandardCharsets.UTF_8)); }
    private static JSONObject saved(Context c) {
        SharedPreferences p = WatchService.prefs(c);
        if (System.currentTimeMillis() - p.getLong("weatherAt", 0) > 12 * 3600_000L) return null;
        try { return new JSONObject(p.getString("weather", "")); } catch (JSONException e) { return null; }
    }
    static String text(Context c) {
        try {
            JSONObject o = saved(c), n = o.getJSONObject("current"), d = o.getJSONObject("daily");
            return Math.round(n.getDouble("temperature_2m")) + "°C, " + NAMES[type(n.getInt("weather_code"))] + "\nToday " + Math.round(d.getJSONArray("temperature_2m_min").getDouble(0))
                    + "° to " + Math.round(d.getJSONArray("temperature_2m_max").getDouble(0)) + "°";
        } catch (Exception e) { return ""; }
    }
    private static void send(Context c) {
        JSONObject o = saved(c);
        if (o == null || !WatchService.ready) return;
        try {
            JSONObject n = o.getJSONObject("current"), d = o.getJSONObject("daily");
            WatchService.command(Proto.write(Proto.WEATHER_NOW, type(n.getInt("weather_code")), (int) Math.round(n.getDouble("temperature_2m"))), "weather now");
            JSONArray days = d.getJSONArray("time");
            int[][] f = new int[Math.min(7, days.length())][];
            for (int i = 0; i < f.length; i++) f[i] = new int[]{LocalDate.parse(days.getString(i)).getDayOfWeek().getValue() % 7, type(num(d, "weather_code", i)), num(d, "temperature_2m_max", i), num(d, "temperature_2m_min", i),
                    (int) n.optDouble("surface_pressure", 1013), num(d, "uv_index_max", i), (int) n.optDouble("relative_humidity_2m", 0), Proto.windDirection(num(d, "wind_direction_10m_dominant", i)),
                    Proto.beaufort(num(d, "wind_speed_10m_max", i)), (int) Math.min(65000, n.optDouble("visibility", 10000)), num(d, "precipitation_sum", i)};
            WatchService.command(Proto.forecast(f), "weather forecast");
        } catch (Exception e) { WatchService.log("! Weather data not usable: " + e); }
    }
    private static int num(JSONObject d, String k, int i) { JSONArray a = d.optJSONArray(k); double v = a == null ? 0 : a.optDouble(i, 0); return (int) Math.round(Double.isNaN(v) ? 0 : v); }
    /** WMO weather code to the watch's own number. */
    static int type(int wmo) {
        if (wmo <= 1) return 1;
        if (wmo == 2) return 2;
        if (wmo == 3) return 3;
        if (wmo == 45 || wmo == 48) return 12;
        if (wmo == 56 || wmo == 57 || wmo == 66 || wmo == 67) return 8;
        if (wmo >= 51 && wmo <= 61) return 6;
        if (wmo <= 65) return 7;
        if (wmo <= 77 || wmo == 85 || wmo == 86) return 9;
        if (wmo <= 82) return 4;
        return 5;
    }
    private Weather() {}
}
