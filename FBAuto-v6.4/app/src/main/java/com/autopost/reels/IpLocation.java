package com.autopost.reels;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

/**
 * Where this phone / emulator window is on the internet: city, region and country from its public IP address
 * (shown at the top of the app). Looked up over HTTPS from free services (no key), kept for 30 minutes, one service
 * after another if one fails. Approximate by nature: it is the internet provider's location, and a VPN or proxy
 * shows the VPN's location.
 */
final class IpLocation {
    private IpLocation() {
    }

    private static final long FRESH_MS = 30 * 60_000L;
    private static volatile boolean busy;

    /** Result of one lookup. */
    static final class Place {
        String ip = "", city = "", region = "", country = "", code = "", source = "";
        long at;

        boolean ok() {
            return !ip.isEmpty() || !country.isEmpty();
        }
    }

    private static SharedPreferences sp(Context c) {
        return Target.base(c).getSharedPreferences("iploc", Context.MODE_PRIVATE);
    }

    /** The last place found (may be empty). */
    static Place last(Context c) {
        SharedPreferences s = sp(c);
        Place p = new Place();
        p.ip = s.getString("ip", "");
        p.city = s.getString("city", "");
        p.region = s.getString("region", "");
        p.country = s.getString("country", "");
        p.code = s.getString("code", "");
        p.source = s.getString("source", "");
        p.at = s.getLong("at", 0);
        return p;
    }

    static String lastError(Context c) {
        return sp(c).getString("error", "");
    }

    static boolean busy() {
        return busy;
    }

    /** Looks it up again if older than 30 minutes (or {@code force}); {@code done} runs on the main thread. */
    static void refresh(Context c, boolean force, Runnable done) {
        Context app = Target.base(c).getApplicationContext();
        Place p = last(app);
        if (busy || (!force && p.ok() && System.currentTimeMillis() - p.at < FRESH_MS)) return;
        busy = true;
        new Thread(() -> {
            Place found = null;
            String err = "";
            String[][] services = {
                    {"https://ipwho.is/", "ipwho.is"},
                    {"https://ipapi.co/json/", "ipapi.co"},
                    {"https://ipinfo.io/json", "ipinfo.io"}};
            for (String[] s : services) {
                try {
                    Place x = parse(s[1], get(s[0]));
                    if (x != null && x.ok()) {
                        found = x;
                        break;
                    }
                } catch (Exception e) {
                    err = s[1] + ": " + e.getMessage();
                }
            }
            SharedPreferences.Editor ed = sp(app).edit();
            if (found != null) {
                found.at = System.currentTimeMillis();
                boolean moved = !found.ip.equals(last(app).ip) && !last(app).ip.isEmpty();
                ed.putString("ip", found.ip).putString("city", found.city).putString("region", found.region)
                        .putString("country", found.country).putString("code", found.code)
                        .putString("source", found.source).putLong("at", found.at).putString("error", "");
                if (moved) Poster.logLine("📍 Internet location changed: " + line(found) + " · IP " + found.ip);
            } else {
                ed.putString("error", err.isEmpty() ? "no answer" : err);
            }
            ed.apply();
            busy = false;
            if (done != null) new Handler(Looper.getMainLooper()).post(done);
        }, "ip-location").start();
    }

    private static String get(String url) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(8000);
        h.setReadTimeout(8000);
        h.setRequestProperty("Accept", "application/json");
        h.setRequestProperty("User-Agent", "FBAuto");
        try {
            int code = h.getResponseCode();
            if (code != 200) throw new Exception("HTTP " + code);
            try (InputStream is = h.getInputStream()) {
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] b = new byte[4096];
                int n;
                while ((n = is.read(b)) > 0) bo.write(b, 0, n);
                return bo.toString("UTF-8");
            }
        } finally {
            h.disconnect();
        }
    }

    /** Reads each service's answer into a Place; null if it reported a failure. */
    private static Place parse(String source, String body) throws Exception {
        JSONObject o = new JSONObject(body);
        Place p = new Place();
        p.source = source;
        switch (source) {
            case "ipwho.is":
                if (!o.optBoolean("success", false)) return null;
                p.ip = o.optString("ip");
                p.city = o.optString("city");
                p.region = o.optString("region");
                p.country = o.optString("country");
                p.code = o.optString("country_code");
                break;
            case "ipapi.co":
                if (o.optBoolean("error", false)) return null;
                p.ip = o.optString("ip");
                p.city = o.optString("city");
                p.region = o.optString("region");
                p.country = o.optString("country_name");
                p.code = o.optString("country_code");
                break;
            default:                                   // ipinfo.io: country is the 2-letter code
                p.ip = o.optString("ip");
                p.city = o.optString("city");
                p.region = o.optString("region");
                p.code = o.optString("country");
                p.country = countryName(p.code);
        }
        return p;
    }

    // ---------- text (plain Java, unit-tested) ----------

    /** "🇰🇭 Phnom Penh, Phnom Penh, Cambodia" → without repeating the region when it equals the city. */
    static String line(Place p) {
        StringBuilder b = new StringBuilder();
        String flag = flag(p.code);
        if (!flag.isEmpty()) b.append(flag).append(' ');
        String city = clean(p.city), region = clean(p.region), country = clean(p.country);
        java.util.List<String> parts = new java.util.ArrayList<>();
        if (!city.isEmpty()) parts.add(city);
        if (!region.isEmpty() && !region.equalsIgnoreCase(city)) parts.add(region);
        if (!country.isEmpty() && !country.equalsIgnoreCase(region)) parts.add(country);
        if (parts.isEmpty()) return "Unknown location";
        return (b + String.join(", ", parts)).trim();
    }

    /** "KH" → 🇰🇭 ("" if not a 2-letter code). */
    static String flag(String code) {
        if (code == null || code.length() != 2) return "";
        String c = code.toUpperCase(Locale.ROOT);
        if (c.charAt(0) < 'A' || c.charAt(0) > 'Z' || c.charAt(1) < 'A' || c.charAt(1) > 'Z') return "";
        int base = 0x1F1E6 - 'A';
        return new String(Character.toChars(base + c.charAt(0))) + new String(Character.toChars(base + c.charAt(1)));
    }

    private static String clean(String s) {
        return s == null || "null".equals(s) ? "" : s.trim();
    }

    private static String countryName(String code) {
        if (code == null || code.isEmpty()) return "";
        String n = new Locale("", code).getDisplayCountry(Locale.ENGLISH);
        return n == null || n.equals(code) ? code : n;
    }
}
