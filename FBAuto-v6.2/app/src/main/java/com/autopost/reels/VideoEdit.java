package com.autopost.reels;

import android.content.Context;
import android.media.MediaMetadataRetriever;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Makes a downloaded video ready for Reels: 9:16 (the video over a blurred copy of itself, no black bars) and/or
 * trimmed, using the ffmpeg that comes with the downloader. Never loses a video: if editing fails, the original
 * is used and the reason is returned.
 */
final class VideoEdit {
    private VideoEdit() {
    }

    private static final long TIMEOUT_MS = 25 * 60_000L;

    /** {@code null} = done as planned; otherwise a short note (the original was kept). */
    static String make(Context c, File in, File out, boolean fit916, int maxSec) {
        int w = 0, h = 0;
        double sec = 0;
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(in.getAbsolutePath());
            w = num(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH));
            h = num(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));
            int rot = num(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION));
            if (rot == 90 || rot == 270) {
                int t = w;
                w = h;
                h = t;
            }
            sec = num(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)) / 1000.0;
        } catch (Exception ignored) {
        } finally {
            try {
                r.release();
            } catch (Exception ignored) {
            }
        }
        int plan = LinkText.plan(w, h, sec, fit916, maxSec);
        if (fit916 && (w <= 0 || h <= 0)) plan = LinkText.REENCODE;      // size unknown: make it 9:16 to be sure
        String n = in.getName().toLowerCase(java.util.Locale.ROOT);
        boolean mp4 = n.endsWith(".mp4") || n.endsWith(".m4v") || n.endsWith(".mov");
        if (!mp4 && plan == LinkText.COPY) plan = LinkText.TRIM_ONLY;     // e.g. .webm: re-pack into .mp4 (-c copy)
        if (plan == LinkText.COPY) {
            return copy(in, out) ? null : "couldn't save the file";
        }
        String why = run(c, LinkText.ffmpegArgs(in.getAbsolutePath(), out.getAbsolutePath(), plan, w, h, maxSec, "libx264"), out);
        if (why != null && plan == LinkText.TRIM_ONLY && !mp4) {          // couldn't re-pack: convert it instead
            plan = LinkText.REENCODE;
            why = run(c, LinkText.ffmpegArgs(in.getAbsolutePath(), out.getAbsolutePath(), plan, w, h, maxSec, "libx264"), out);
        }
        if (why != null && plan == LinkText.REENCODE) {
            Poster.logLine("🎞 H.264 encoder not usable (" + why + ") — trying the basic MPEG-4 encoder");
            why = run(c, LinkText.ffmpegArgs(in.getAbsolutePath(), out.getAbsolutePath(), plan, w, h, maxSec, "mpeg4"), out);
        }
        if (why == null) return null;
        out.delete();
        return copy(in, out) ? "couldn't edit it (" + why + ") — it will be posted as it is" : "couldn't save the file";
    }

    /** Runs the bundled ffmpeg. null = OK, else a short reason. */
    private static String run(Context c, List<String> args, File out) {
        File bin = new File(c.getApplicationInfo().nativeLibraryDir, "libffmpeg.so");
        if (!bin.exists()) return "ffmpeg is missing from this build";
        List<String> cmd = new ArrayList<>();
        cmd.add(bin.getAbsolutePath());
        cmd.addAll(args);
        File pk = new File(c.getNoBackupFilesDir(), "youtubedl-android/packages");
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.environment().put("LD_LIBRARY_PATH", new File(pk, "ffmpeg/usr/lib").getAbsolutePath() + ":"
                + new File(pk, "python/usr/lib").getAbsolutePath());
        pb.environment().put("TMPDIR", c.getCacheDir().getAbsolutePath());
        pb.redirectErrorStream(true);
        final StringBuilder tail = new StringBuilder();
        Process p;
        try {
            p = pb.start();
        } catch (Exception e) {
            return "couldn't start ffmpeg: " + e.getMessage();
        }
        final Process proc = p;
        Thread reader = new Thread(() -> {
            byte[] buf = new byte[4096];
            try (InputStream is = proc.getInputStream()) {
                int n;
                while ((n = is.read(buf)) > 0) {
                    synchronized (tail) {
                        tail.append(new String(buf, 0, n));
                        if (tail.length() > 4000) tail.delete(0, tail.length() - 4000);
                    }
                }
            } catch (Exception ignored) {
            }
        }, "ffmpeg-out");
        reader.start();
        long end = System.currentTimeMillis() + TIMEOUT_MS;
        Integer code = null;
        while (code == null) {
            try {
                code = proc.exitValue();
            } catch (IllegalThreadStateException running) {
                if (System.currentTimeMillis() > end) {
                    proc.destroy();
                    return "took longer than 25 minutes";
                }
                try {
                    Thread.sleep(500);
                } catch (InterruptedException ie) {
                    proc.destroy();
                    return "stopped";
                }
            }
        }
        try {
            reader.join(2000);
        } catch (InterruptedException ignored) {
        }
        if (code == 0 && out.length() > 10_000) return null;
        String t;
        synchronized (tail) {
            t = tail.toString().trim();
        }
        String[] lines = t.split("\n");
        String last = lines.length == 0 ? "" : lines[lines.length - 1].trim();
        return "ffmpeg exit " + code + (last.isEmpty() ? "" : ": " + (last.length() > 120 ? last.substring(0, 120) : last));
    }

    static boolean copy(File from, File to) {
        if (from.getAbsolutePath().equals(to.getAbsolutePath())) return true;
        try (InputStream is = new FileInputStream(from); OutputStream os = new FileOutputStream(to)) {
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = is.read(buf)) > 0) os.write(buf, 0, n);
            return true;
        } catch (Exception e) {
            to.delete();
            return false;
        }
    }

    private static int num(String s) {
        try {
            return s == null ? 0 : (int) Math.round(Double.parseDouble(s.trim()));
        } catch (Exception e) {
            return 0;
        }
    }
}
