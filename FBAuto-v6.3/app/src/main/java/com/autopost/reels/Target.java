package com.autopost.reels;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;

/**
 * Which Facebook app a job, a setting or a count belongs to: the full Facebook app or Facebook Lite.
 *
 * Each app keeps its OWN folders, schedules, captions, after-posting choices, counts, Recent posts, posted names,
 * earnings and Page name. That is done by {@link #wrap}: for Facebook Lite it returns a Context whose settings files
 * are separate ("reels" → "reels_lite", "reels_earnings" → "reels_earnings_lite"), so every existing function (Prefs, Earnings,
 * Folder) works for Lite unchanged when it is given that Context. A few things are shared by both apps
 * (START/STOP, the Log, reports, notification access).
 */
public final class Target {
    private Target() {}

    public static final String FB = "fb", LITE = "lite";
    public static final String[] ALL = {FB, LITE};

    public static final String PKG_FB = "com.facebook.katana", PKG_LITE = "com.facebook.lite";

    /** Settings files that are kept separately for Facebook Lite. */
    private static final String[] SPLIT = {"reels", "reels_earnings"};

    public static String pkg(String target) { return LITE.equals(target) ? PKG_LITE : PKG_FB; }

    /** The target of an app package, or null for any other app. */
    public static String ofPkg(CharSequence pkg) {
        if (pkg == null) return null;
        String p = pkg.toString();
        return PKG_LITE.equals(p) ? LITE : PKG_FB.equals(p) ? FB : null;
    }

    public static String name(String target) { return LITE.equals(target) ? "Facebook Lite" : "Facebook"; }

    public static String emoji(String target) { return LITE.equals(target) ? "⚡" : "📘"; }

    /** "📘 Facebook" / "⚡ Facebook Lite". */
    public static String label(String target) { return emoji(target) + " " + name(target); }

    /** Short tag for log lines and lists: "" for Facebook, "⚡Lite" for Facebook Lite. */
    public static String tag(String target) { return LITE.equals(target) ? "⚡Lite " : ""; }

    /** A Context whose settings belong to {@code target}. Facebook = the normal Context. */
    public static Context wrap(Context c, String target) {
        Context base = base(c);
        return LITE.equals(target) ? new Lite(base) : base;
    }

    /** The target a Context belongs to. */
    public static String of(Context c) { return c instanceof Lite ? LITE : FB; }

    /** The plain Context under a wrapped one (for shared settings). */
    public static Context base(Context c) {
        return c instanceof Lite ? ((Lite) c).getBaseContext() : c;
    }

    /** True if the app is installed. */
    public static boolean installed(Context c, String target) {
        return c.getPackageManager().getLaunchIntentForPackage(pkg(target)) != null;
    }

    // ---- which app the main screen shows (shared setting) ----

    public static String shown(Context c) {
        return base(c).getSharedPreferences("reels", Context.MODE_PRIVATE).getString("uiTarget", FB);
    }

    public static void setShown(Context c, String target) {
        base(c).getSharedPreferences("reels", Context.MODE_PRIVATE).edit().putString("uiTarget", target).apply();
    }

    /** Facebook Lite's view of the app: its own settings files. */
    static final class Lite extends ContextWrapper {
        Lite(Context base) { super(base); }

        @Override
        public SharedPreferences getSharedPreferences(String name, int mode) {
            for (String s : SPLIT) if (s.equals(name)) return super.getSharedPreferences(name + "_lite", mode);
            return super.getSharedPreferences(name, mode);
        }

        @Override
        public Context getApplicationContext() { return this; }   // stay Lite when code asks for the app context
    }
}
