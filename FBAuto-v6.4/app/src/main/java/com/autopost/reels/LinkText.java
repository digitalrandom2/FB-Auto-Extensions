package com.autopost.reels;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Plain-Java rules for link jobs (no Android calls, so they are unit-tested): reading a pasted link, naming the
 * downloaded file, writing its caption, and deciding how to edit it for Reels (9:16, trim).
 */
final class LinkText {
    private LinkText() {
    }

    // ---------- the link ----------

    private static final Pattern URL = Pattern.compile("(https?://[^\\s<>\"']+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern BARE = Pattern.compile("\\b((?:www\\.|m\\.|vm\\.|vt\\.)?(?:tiktok\\.com|youtube\\.com|youtu\\.be)/[^\\s<>\"']*)",
            Pattern.CASE_INSENSITIVE);

    /**
     * The link inside whatever was pasted. TikTok's "Copy link" often adds words around it ("Check out … on TikTok!
     * https://vt.tiktok.com/… "); a link without https:// gets it. "" if there is no link.
     */
    static String normalize(String pasted) {
        if (pasted == null) return "";
        String s = pasted.trim();
        Matcher m = URL.matcher(s);
        String u;
        if (m.find()) {
            u = m.group(1);
        } else {
            Matcher b = BARE.matcher(s);
            if (!b.find()) return "";
            u = "https://" + b.group(1);
        }
        while (!u.isEmpty() && ".,;:!?)]}".indexOf(u.charAt(u.length() - 1)) >= 0) u = u.substring(0, u.length() - 1);
        return u;
    }

    /** "TikTok", "YouTube" or "" (other sites still work if yt-dlp knows them). */
    static String site(String link) {
        String l = link.toLowerCase(Locale.ROOT);
        if (l.contains("tiktok.com")) return "TikTok";
        if (l.contains("youtube.com") || l.contains("youtu.be")) return "YouTube";
        return "";
    }

    /** A channel / profile / playlist (many videos), not one video. */
    static boolean isChannel(String link) {
        String l = link.toLowerCase(Locale.ROOT);
        if (l.contains("tiktok.com")) return l.matches(".*tiktok\\.com/@[^/?#]+/?(\\?.*)?$");
        if (l.contains("youtu.be/") || l.contains("/watch?") || l.contains("/shorts/") && !l.endsWith("/shorts")
                && !l.endsWith("/shorts/")) return false;
        return l.contains("youtube.com/@") || l.contains("youtube.com/channel/") || l.contains("youtube.com/c/")
                || l.contains("youtube.com/user/") || l.contains("list=");
    }

    // ---------- how many to keep ready ----------

    /** Videos to keep downloaded and waiting: {@code keepDays} days of posts, at least 2, at most 30. */
    static int wantReady(int perDay, int keepDays) {
        return Math.max(2, Math.min(30, Math.max(1, perDay) * Math.max(1, keepDays)));
    }

    // ---------- file name and caption ----------

    /**
     * A safe file name (without extension) from the video title: letters of every language, digits and
     * {@code - _ , . ( ) ' ! & #} are kept; emojis and other symbols go; at most 80 characters; never empty.
     */
    static String fileName(String title, String id) {
        StringBuilder b = new StringBuilder();
        String t = title == null ? "" : title;
        for (int i = 0; i < t.length(); ) {
            int cp = t.codePointAt(i);
            i += Character.charCount(cp);
            if (Character.isLetterOrDigit(cp) || Character.getType(cp) == Character.NON_SPACING_MARK
                    || Character.getType(cp) == Character.COMBINING_SPACING_MARK) {
                b.appendCodePoint(cp);
            } else if (Character.isWhitespace(cp)) {
                b.append(' ');
            } else if ("-_,.()'!&#".indexOf(cp) >= 0) {
                b.appendCodePoint(cp);
            } else {
                b.append(' ');
            }
        }
        String s = b.toString().replaceAll("\\s+", " ").trim();
        while (s.startsWith(".")) s = s.substring(1).trim();          // no hidden files
        if (s.length() > 80) {
            s = s.substring(0, 80);
            int sp = s.lastIndexOf(' ');
            if (sp > 40) s = s.substring(0, sp);
            s = s.trim();
        }
        if (s.isEmpty()) s = "Video " + (id == null || id.isEmpty() ? "" : id);
        return s.trim();
    }

    /**
     * The post's caption, written next to the video as a .txt: the title (TikTok puts the whole description with
     * hashtags there); if the title is only a generic name, the description. Emojis are kept. At most 2,000 chars.
     */
    static String caption(String title, String description) {
        String t = title == null ? "" : title.trim();
        String d = description == null ? "" : description.trim();
        boolean generic = t.isEmpty() || t.matches("(?i)(video|tiktok video|youtube video|untitled)( by .*)?")
                || t.matches("(?i)#?shorts?");
        String c = generic ? d : t;
        if (!generic && !d.isEmpty() && d.length() > t.length() && d.startsWith(t)) c = d;  // the title cut off: use all
        if (c.length() > 2000) c = c.substring(0, 2000).trim();
        return c;
    }

    // ---------- editing ----------

    static final int COPY = 0, TRIM_ONLY = 1, REENCODE = 2;

    /** Width:height close to 9:16 (portrait full screen), allowing for odd sizes like 576×1024 or 720×1280. */
    static boolean is916(int w, int h) {
        if (w <= 0 || h <= 0) return false;
        double r = (double) w / h;
        return Math.abs(r - 9.0 / 16.0) < 0.03;
    }

    /**
     * What to do with a downloaded video: keep as it is (COPY), only cut its length (TRIM_ONLY, no quality loss),
     * or make it 9:16 (REENCODE). {@code w,h} are the displayed size (after rotation).
     */
    static int plan(int w, int h, double seconds, boolean fit916, int maxSec) {
        boolean tooLong = maxSec > 0 && seconds > maxSec + 0.5;
        if (fit916 && !is916(w, h) && w > 0 && h > 0) return REENCODE;
        return tooLong ? TRIM_ONLY : COPY;
    }

    /** 1080×1920 for HD sources, else 720×1280 (no point blowing up a small video). */
    static int[] target(int w, int h) {
        return Math.min(w, h) >= 720 ? new int[]{1080, 1920} : new int[]{720, 1280};
    }

    /**
     * ffmpeg arguments (without the program name). REENCODE: the video, scaled to fit inside the 9:16 frame, over
     * a blurred, zoomed copy of itself (no black bars), H.264 + AAC, fast start for upload. {@code encoder}:
     * "libx264" or the fallback "mpeg4".
     */
    static List<String> ffmpegArgs(String in, String out, int plan, int w, int h, int maxSec, String encoder) {
        List<String> a = new ArrayList<>();
        a.add("-hide_banner");
        a.add("-nostdin");
        a.add("-y");
        a.add("-i");
        a.add(in);
        if (plan == REENCODE) {
            int[] t = target(w, h);
            int W = t[0], H = t[1];
            a.add("-filter_complex");
            a.add("[0:v]scale=" + (W / 4) + ":" + (H / 4) + ":force_original_aspect_ratio=increase,crop=" + (W / 4) + ":" + (H / 4)
                    + ",boxblur=10:2,scale=" + W + ":" + H + ",setsar=1[bg];"
                    + "[0:v]scale=" + W + ":" + H + ":force_original_aspect_ratio=decrease,setsar=1[fg];"
                    + "[bg][fg]overlay=(W-w)/2:(H-h)/2,format=yuv420p[v]");
            a.add("-map");
            a.add("[v]");
            a.add("-map");
            a.add("0:a?");
            a.add("-c:v");
            a.add(encoder);
            if ("libx264".equals(encoder)) {
                a.add("-preset");
                a.add("veryfast");
                a.add("-crf");
                a.add("22");
                a.add("-profile:v");
                a.add("high");
            } else {
                a.add("-q:v");
                a.add("3");
            }
            a.add("-c:a");
            a.add("aac");
            a.add("-b:a");
            a.add("128k");
            a.add("-ar");
            a.add("44100");
        } else {
            a.add("-c");
            a.add("copy");
        }
        if (maxSec > 0) {
            a.add("-t");
            a.add(String.valueOf(maxSec));
        }
        a.add("-movflags");
        a.add("+faststart");
        a.add(out);
        return a;
    }

    /** The video ids yt-dlp's archive file lists ("youtube abc123" per line). */
    static int archiveCount(String archive) {
        if (archive == null) return 0;
        int n = 0;
        for (String l : archive.split("\n")) if (l.trim().contains(" ")) n++;
        return n;
    }

    /** yt-dlp stopped because it got the number of videos asked for (exit 101) — not an error. */
    static boolean reachedMax(String err) {
        return err != null && err.contains("Maximum number of downloads reached");
    }

    /** A short, plain reason from yt-dlp's error output. */
    static String reason(String err) {
        if (err == null || err.trim().isEmpty()) return "unknown error";
        String e = err;
        String low = e.toLowerCase(Locale.ROOT);
        if (low.contains("unable to download webpage") || low.contains("name or service not known")
                || low.contains("network is unreachable") || low.contains("timed out"))
            return "no internet connection, or the site didn't answer";
        if (low.contains("private video") || low.contains("this account is private"))
            return "the video/account is private — make it public";
        if (low.contains("sign in to confirm") || low.contains("login required") || low.contains("cookies"))
            return "the site asks to sign in (bot check) — try again later, or update the downloader in More";
        if (low.contains("unsupported url")) return "this link isn't a TikTok/YouTube video or channel link";
        if (low.contains("http error 404") || low.contains("does not exist") || low.contains("unavailable"))
            return "the link doesn't exist or the video was removed";
        if (low.contains("http error 429") || low.contains("too many requests"))
            return "the site is limiting downloads (too many requests) — it will try again later";
        String last = "";
        for (String l : e.split("\n")) if (l.contains("ERROR")) last = l.trim();
        if (last.isEmpty()) {
            String[] ls = e.trim().split("\n");
            last = ls[ls.length - 1].trim();
        }
        return last.length() > 160 ? last.substring(0, 160) + "…" : last;
    }
}
