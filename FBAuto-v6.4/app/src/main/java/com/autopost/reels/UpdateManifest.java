package com.autopost.reels;

import android.content.Context;
import org.json.JSONObject;

final class UpdateManifest {
    final String version;
    final String url;
    final String sha256;
    final long bytes;

    private UpdateManifest(String version, String url, long bytes, String sha256) {
        this.version = version;
        this.url = url;
        this.bytes = bytes;
        this.sha256 = sha256;
    }

    static UpdateManifest from(String json, String app) {
        try {
            JSONObject root = new JSONObject(json);
            JSONObject apps = root.optJSONObject("apps");
            JSONObject entry = apps == null ? null : apps.optJSONObject(app);
            if (entry == null || !entry.optBoolean("show", true)) return null;
            JSONObject file = entry.optJSONObject("file");
            if (file == null) return null;
            String version = file.optString("version", "");
            String url = file.optString("url", "");
            String hash = file.optString("sha256", "");
            long bytes = file.optLong("bytes", -1);
            if (!UpdateRules.validVersion(version) || !UpdateRules.allowedUrl(url)
                    || bytes < 1 || hash.length() != 64) return null;
            return new UpdateManifest(version, url, bytes, hash);
        } catch (Exception ignored) {
            return null;
        }
    }

    static String cached(Context context) {
        return context.getSharedPreferences("updates", Context.MODE_PRIVATE).getString("site", null);
    }

    static void save(Context context, String site) {
        context.getSharedPreferences("updates", Context.MODE_PRIVATE).edit().putString("site", site).apply();
    }
}
