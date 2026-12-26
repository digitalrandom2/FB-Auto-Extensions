package com.autopost.reels;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;

import com.yausername.ffmpeg.FFmpeg;
import com.yausername.youtubedl_android.YoutubeDL;
import com.yausername.youtubedl_android.YoutubeDLRequest;
import com.yausername.youtubedl_android.YoutubeDLResponse;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Link jobs: the user gives a link to their own TikTok / YouTube channel (or one video). FB Auto keeps a few days
 * of posts ready: it downloads new videos (never the same one twice), fits them to 9:16 and trims them, writes the
 * caption next to each, and puts them in the job's own folder — the normal schedule then posts them.
 */
final class LinkGrabber {
    private LinkGrabber() {
    }

    private static final long MIN = 60_000L, HOUR = 60 * MIN;
    private static final ExecutorService ONE = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Set<String> queued = new HashSet<>();
    private static volatile String status = "";
    private static volatile boolean busy;
    private static boolean inited;

    /** What the downloader is doing right now ("" when idle), for the screen. */
    static String status() {
        return status;
    }

    static boolean busy() {
        return busy;
    }

    /** A link job's videos are kept in the app's own storage, so no folder has to be chosen. */
    static String folderFor(Context c, String app) {
        Context b = Target.base(c);
        File root = b.getExternalFilesDir(null);
        if (root == null) root = b.getFilesDir();
        File d = new File(root, "links/" + app + "-reels");
        d.mkdirs();
        return d.getAbsolutePath();
    }

    private static File archiveFor(Context c, String app) {
        File d = new File(Target.base(c).getFilesDir(), "links");
        d.mkdirs();
        return new File(d, app + "-reels.archive");
    }

    private static SharedPreferences sp(Context c) {
        return Target.base(c).getSharedPreferences("links", Context.MODE_PRIVATE);
    }

    /** "Checked 12 min ago · 3 new" — the last check of {@code app}'s link, "" if never. */
    static String lastText(Context c, String app) {
        SharedPreferences s = sp(c);
        long at = s.getLong(app + ".at", 0);
        if (at == 0) return "";
        return "Checked " + android.text.format.DateUtils.getRelativeTimeSpanString(at, System.currentTimeMillis(),
                android.text.format.DateUtils.MINUTE_IN_MILLIS) + " · " + s.getString(app + ".result", "");
    }

    /** How many videos the link job has downloaded so far (all time). */
    static int downloadedTotal(Context c, String app) {
        File a = archiveFor(c, app);
        if (!a.exists()) return 0;
        return LinkText.archiveCount(read(a));
    }

    // ---------- when to check ----------

    /** Every ~30 min (and after posts): link jobs that run low get more videos. */
    static void tick(Context c) {
        Context base = Target.base(c).getApplicationContext();
        for (String app : Target.ALL) {
            if (Target.LITE.equals(app) && !Target.installed(base, app)) continue;
            Context tc = Target.wrap(base, app);
            Prefs.Config k = Prefs.load(tc);
            Prefs.TypeCfg r = k.types.get(Prefs.REEL);
            if (!r.enabled || !r.isLink() || r.link.trim().isEmpty() || !k.running) continue;
            int ready = ready(tc, k);
            int want = LinkText.wantReady(r.perDay, r.keepDays);
            if (ready >= want) continue;
            long since = System.currentTimeMillis() - sp(base).getLong(app + ".at", 0);
            long gap = ready == 0 ? 20 * MIN : ready < want / 2 ? HOUR : 3 * HOUR;
            if (since > gap) checkNow(base, app, false);
        }
        if (System.currentTimeMillis() - sp(base).getLong("updatedAt", 0) > 7 * 24 * HOUR && anyLinkJob(base)) {
            updateDownloader(base, false, null);
        }
    }

    /** Videos of the link job waiting to be posted. */
    static int ready(Context tc, Prefs.Config k) {
        Prefs.Config kr = k.ofType(Prefs.REEL);
        if (kr.folder.isEmpty()) return 0;
        return Folder.waiting(tc, Folder.scan(tc, kr)).size();
    }

    static boolean anyLinkJob(Context c) {
        for (String app : Target.ALL) {
            Prefs.TypeCfg r = Prefs.load(Target.wrap(c, app)).types.get(Prefs.REEL);
            if (r.enabled && r.isLink() && !r.link.trim().isEmpty()) return true;
        }
        return false;
    }

    /**
     * A post found nothing ready: check the link, but not more than once every 15 minutes (the post is retried
     * every 3 minutes — that must not hit TikTok/YouTube each time). true = a check was started.
     */
    static boolean requestSoon(Context c, String app) {
        if (busy) return false;
        long since = System.currentTimeMillis() - sp(c).getLong(app + ".at", 0);
        if (since < 15 * MIN) return false;
        checkNow(c, app, false);
        return true;
    }

    /** Checks {@code app}'s link now (in the background, one job at a time). */
    static void checkNow(Context c, String app, boolean manual) {
        final Context base = Target.base(c).getApplicationContext();
        synchronized (queued) {
            if (!queued.add(app)) {
                if (manual) Poster.logLine("🔗 " + Target.tag(app) + "Link check already waiting");
                return;
            }
        }
        ONE.execute(() -> {
            try {
                refill(base, app, manual);
            } catch (Throwable t) {
                Poster.logLine("⚠️ " + Target.tag(app) + "Link download failed: " + t);
            } finally {
                synchronized (queued) {
                    queued.remove(app);
                }
            }
        });
    }

    // ---------- the work ----------

    private static synchronized void init(Context base) throws Exception {
        if (inited) return;
        status = "Preparing the downloader (first time takes a minute)…";
        YoutubeDL.getInstance().init(base);
        FFmpeg.getInstance().init(base);
        inited = true;
    }

    private static void refill(Context base, String app, boolean manual) {
        Context tc = Target.wrap(base, app);
        Prefs.Config k = Prefs.load(tc);
        Prefs.TypeCfg r = k.types.get(Prefs.REEL);
        String link = LinkText.normalize(r.link);
        if (!r.isLink() || link.isEmpty()) return;
        // the job's own folder (set when the job is saved; made sure of here)
        String folder = folderFor(base, app);
        if (!folder.equals(r.folder)) {
            k.setType(Prefs.REEL);
            k.folder = folder;
            Prefs.save(tc, k);
            k = Prefs.load(tc);
            r = k.types.get(Prefs.REEL);
        }
        int ready = ready(tc, k);
        int want = LinkText.wantReady(r.perDay, r.keepDays);
        int n = Math.max(manual ? 1 : 0, want - ready);
        if (n <= 0) {
            if (manual) Poster.logLine("🔗 " + Target.tag(app) + ready + " videos are already ready — nothing to download now");
            done(base, app, ready + " ready");
            return;
        }
        PowerManager pm = (PowerManager) base.getSystemService(Context.POWER_SERVICE);
        PowerManager.WakeLock wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "fbauto:link");
        wl.acquire(45 * MIN);
        busy = true;
        String tag = Target.tag(app);
        try {
            init(base);
            status = tag + "Checking " + LinkText.site(link) + " link…";
            Poster.logLine("🔗 " + tag + "Checking " + link + " for up to " + n + " new video" + (n == 1 ? "" : "s"));
            File work = new File(base.getCacheDir(), "linkwork/" + app);
            clear(work);
            work.mkdirs();
            YoutubeDLRequest q = new YoutubeDLRequest(link);
            q.addOption("--download-archive", archiveFor(base, app).getAbsolutePath());
            q.addOption("--max-downloads", n);
            q.addOption("--playlist-end", 100);
            q.addOption("--match-filter", "!is_live & live_status!=?is_upcoming");   // "?": TikTok has no live_status
            q.addOption("-S", "res:1080,vcodec:h264,ext:mp4:m4a");
            q.addOption("--merge-output-format", "mp4");
            q.addOption("-o", new File(work, "%(id)s.%(ext)s").getAbsolutePath());
            q.addOption("-o", "infojson:" + new File(work, "%(id)s").getAbsolutePath());
            q.addOption("--write-info-json");
            q.addOption("--no-mtime");
            q.addOption("--no-overwrites");
            q.addOption("--ignore-errors");
            q.addOption("--socket-timeout", 30);
            q.addOption("--retries", 5);
            q.addOption("--fragment-retries", 5);
            String err = "";
            try {
                YoutubeDL.getInstance().execute(q, "link-" + app, false,
                        (Float pct, Long eta, String line) -> {
                            if (pct != null && pct > 0) status = tag + "Downloading… " + Math.round(pct) + "%";
                            return kotlin.Unit.INSTANCE;
                        });
            } catch (Exception e) {
                err = e.getMessage() == null ? e.toString() : e.getMessage();
            }
            int got = 0;
            File[] files = work.listFiles();
            if (files != null) {
                for (File f : files) {
                    String name = f.getName();
                    if (!Gallery.isVideo(name) || name.endsWith(".part")) continue;
                    String id = name.substring(0, name.lastIndexOf('.'));
                    JSONObject info = json(new File(work, id + ".info.json"));
                    String title = info.optString("title", ""), desc = info.optString("description", "");
                    String baseName = unique(new File(folder), LinkText.fileName(title, id));
                    File out = new File(folder, baseName + ".mp4");
                    File edited = new File(work, id + ".edited.mp4");
                    status = tag + "Making it ready for Reels (" + (got + 1) + ")…";
                    String note = VideoEdit.make(base, f, edited, r.fit916, r.maxSec);
                    if (!VideoEdit.copy(edited, out)) {
                        Poster.logLine("⚠️ " + tag + "Couldn't save " + baseName + " into the job's folder");
                        continue;
                    }
                    String cap = LinkText.caption(title, desc);
                    if (!cap.isEmpty()) write(new File(folder, baseName + ".txt"), cap);
                    got++;
                    Poster.logLine("🔗 " + tag + "Ready: " + baseName + (note == null ? "" : " — ⚠️ " + note));
                }
            }
            clear(work);
            if (got > 0) {
                Poster.logLine("✅ " + tag + got + " new video" + (got == 1 ? "" : "s") + " from the link ready to post ("
                        + (ready + got) + " waiting)");
                done(base, app, got + " new");
            } else if (!err.isEmpty() && !LinkText.reachedMax(err)) {
                String why = LinkText.reason(err);
                Poster.logLine("⚠️ " + tag + "Couldn't get videos from the link: " + why);
                done(base, app, "❌ " + why);
            } else {
                if (manual || ready == 0) Poster.logLine("🔗 " + tag + "No new videos on the link yet ("
                        + downloadedTotal(base, app) + " downloaded so far)" + (ready == 0
                        ? " — post new videos on your channel, or add a link with more videos" : ""));
                done(base, app, "no new videos");
            }
        } catch (Throwable t) {
            String why = LinkText.reason(t.getMessage() == null ? t.toString() : t.getMessage());
            Poster.logLine("⚠️ " + tag + "The downloader didn't start: " + why);
            done(base, app, "❌ " + why);
        } finally {
            busy = false;
            status = "";
            if (wl.isHeld()) wl.release();
        }
    }

    private static void done(Context base, String app, String result) {
        sp(base).edit().putLong(app + ".at", System.currentTimeMillis()).putString(app + ".result", result).apply();
    }

    /** Tests a link before it is saved: what it is and how many videos it has (on a background thread). */
    interface Answer {
        void result(boolean ok, String text);
    }

    static void test(Context c, String pasted, Answer answer) {
        final Context base = Target.base(c).getApplicationContext();
        final String link = LinkText.normalize(pasted);
        if (link.isEmpty()) {
            answer.result(false, "That doesn't look like a link. Copy it from TikTok/YouTube (Share → Copy link).");
            return;
        }
        new Thread(() -> {
            boolean ok = false;
            String text;
            try {
                init(base);
                YoutubeDLRequest q = new YoutubeDLRequest(link);
                q.addOption("--flat-playlist");
                q.addOption("-J");
                q.addOption("--playlist-end", 30);
                q.addOption("--socket-timeout", 30);
                YoutubeDLResponse res = YoutubeDL.getInstance().execute(q);
                JSONObject o = new JSONObject(res.getOut());
                JSONArray entries = o.optJSONArray("entries");
                String who = first(o.optString("channel"), o.optString("uploader"), o.optString("title"));
                if (entries != null) {
                    int n = countVideos(entries);
                    ok = n > 0;
                    text = ok ? "✅ " + LinkText.site(link) + " · " + who + " · " + (n >= 30 ? "30+" : String.valueOf(n))
                            + " videos found (newest first)" : "⚠️ No videos found on this link";
                } else {
                    ok = true;
                    long d = Math.round(o.optDouble("duration", 0));
                    text = "✅ One video: " + o.optString("title", "") + (d > 0 ? " (" + d / 60 + ":" + String.format(java.util.Locale.US, "%02d", d % 60) + ")" : "")
                            + "\nTip: a channel or profile link keeps bringing new videos.";
                }
            } catch (Throwable t) {
                text = "❌ " + LinkText.reason(t.getMessage() == null ? t.toString() : t.getMessage());
            }
            final boolean fOk = ok;
            final String fText = text;
            MAIN.post(() -> answer.result(fOk, fText));
        }, "link-test").start();
    }

    private static int countVideos(JSONArray entries) {
        int n = 0;
        for (int i = 0; i < entries.length(); i++) {
            JSONObject e = entries.optJSONObject(i);
            if (e == null) continue;
            JSONArray sub = e.optJSONArray("entries");
            n += sub != null ? sub.length() : 1;        // a YouTube channel lists its tabs (Videos, Shorts) first
        }
        return n;
    }

    /** Updates yt-dlp (sites change often; an old one stops working). */
    static void updateDownloader(Context c, boolean manual, Answer answer) {
        final Context base = Target.base(c).getApplicationContext();
        ONE.execute(() -> {
            String text;
            boolean ok = false;
            try {
                init(base);
                status = "Updating the downloader…";
                YoutubeDL.UpdateStatus st = YoutubeDL.getInstance().updateYoutubeDL(base, YoutubeDL.UpdateChannel._STABLE);
                ok = true;
                String v = YoutubeDL.getInstance().versionName(base);
                text = (st == YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE ? "✅ Downloader is up to date" : "✅ Downloader updated")
                        + (v == null ? "" : " (yt-dlp " + v + ")");
                sp(base).edit().putLong("updatedAt", System.currentTimeMillis()).apply();
            } catch (Throwable t) {
                text = "❌ Couldn't update the downloader: " + LinkText.reason(t.getMessage() == null ? t.toString() : t.getMessage());
            } finally {
                status = "";
            }
            if (manual || !ok) Poster.logLine(text);
            final boolean fOk = ok;
            final String fText = text;
            if (answer != null) MAIN.post(() -> answer.result(fOk, fText));
        });
    }

    // ---------- alarm ----------

    /** Every ~30 minutes while a link job exists. */
    static void arm(Context c) {
        Context app = c.getApplicationContext();
        AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = PendingIntent.getBroadcast(app, 30, new Intent(app, Tick.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        if (anyLinkJob(app)) {
            am.setInexactRepeating(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 2 * MIN,
                    AlarmManager.INTERVAL_HALF_HOUR, pi);
        } else {
            am.cancel(pi);
        }
    }

    public static class Tick extends BroadcastReceiver {
        @Override
        public void onReceive(Context c, Intent intent) {
            Poster.initLog(c);
            try {
                tick(c);
            } catch (Exception e) {
                Poster.logLine("⚠️ Link check: " + e);
            }
        }
    }

    // ---------- small helpers ----------

    private static String first(String... s) {
        for (String x : s) if (x != null && !x.trim().isEmpty() && !"null".equals(x)) return x.trim();
        return "";
    }

    private static String unique(File dir, String base) {
        String b = base;
        for (int i = 2; new File(dir, b + ".mp4").exists() || new File(dir, b + ".txt").exists(); i++) b = base + " (" + i + ")";
        return b;
    }

    private static JSONObject json(File f) {
        try {
            return new JSONObject(read(f));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    private static String read(File f) {
        try (InputStream is = new FileInputStream(f)) {
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bo.write(buf, 0, n);
            return bo.toString("UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    private static void write(File f, String text) {
        try (OutputStream os = new FileOutputStream(f)) {
            os.write(text.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
        }
    }

    private static void clear(File dir) {
        File[] fs = dir.listFiles();
        if (fs == null) return;
        for (File f : fs) {
            if (f.isDirectory()) clear(f);
            f.delete();
        }
    }
}
