package com.autopost.reels;

import android.content.Context;
import android.os.Build;
import android.util.DisplayMetrics;

import java.util.Locale;

/**
 * Real phone or emulator (LDPlayer, MuMu, BlueStacks, Nox, MEmu…), detected at runtime so ONE APK works everywhere,
 * plus the checks that matter on each. The user can override the detection in More → Device type.
 */
final class Device {
    private Device() {
    }

    private static volatile String detected;          // "" = real phone, else the emulator's name
    private static volatile Context appCtx;

    /** Remembers the app context so the user's "Device type" choice can be read anywhere. */
    static void init(Context c) {
        if (c != null) appCtx = c.getApplicationContext();
    }

    /** Running on an emulator (detected, or chosen in More → Device type). */
    static boolean emu() {
        String o = override();
        if ("phone".equals(o)) return false;
        if ("emulator".equals(o)) return true;
        return !emulatorName().isEmpty();
    }

    /** "auto" (default), "phone" or "emulator". */
    static String override() {
        Context c = appCtx;
        if (c == null) return "auto";
        return base(c).getString("deviceKind", "auto");
    }

    static void setOverride(Context c, String kind) {
        base(c).edit().putString("deviceKind", kind).apply();
    }

    /** "LDPlayer", "MuMu", "BlueStacks", "Nox", "MEmu", "Emulator", or "" on a real phone. Detected once. */
    static String emulatorName() {
        if (detected == null) detected = detect();
        return detected;
    }

    private static String detect() {
        try {
            String all = (Build.FINGERPRINT + "|" + Build.MODEL + "|" + Build.MANUFACTURER + "|" + Build.BRAND + "|"
                    + Build.DEVICE + "|" + Build.PRODUCT + "|" + Build.HARDWARE + "|" + Build.BOARD).toLowerCase(Locale.ROOT);
            String n = nameFrom(all, Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "");
            if (!n.isEmpty()) return n;
            if (exists("/system/bin/ldinit") || exists("/system/bin/ldmountsf") || exists("/system/lib/libldutils.so")) return "LDPlayer";
            if (exists("/system/bin/nemuVM-prop") || exists("/system/lib/libnemuVMprop.so")) return "MuMu";
            if (exists("/system/bin/nox-prop") || exists("/system/bin/noxd")) return "Nox";
            if (exists("/system/bin/microvirt-prop") || exists("/system/bin/microvirtd")) return "MEmu";
            if (exists("/system/bin/bstfolderd") || exists("/system/xbin/bstk")) return "BlueStacks";
            return "";
        } catch (Throwable t) {
            return "";
        }
    }

    /** The emulator's name from Android's build strings and the CPU type ("" = looks like a real phone). Tested. */
    static String nameFrom(String all, String abi) {
        String a = all == null ? "" : all.toLowerCase(Locale.ROOT);
        if (a.contains("ldplayer") || a.contains("ldmnq") || a.contains("changzhi")) return "LDPlayer";
        if (a.contains("mumu") || a.contains("nemu") || a.contains("netease")) return "MuMu";
        if (a.contains("bluestacks") || a.contains("bstk")) return "BlueStacks";
        if (a.contains("nox")) return "Nox";
        if (a.contains("microvirt") || a.contains("memu")) return "MEmu";
        if (a.contains("vbox86") || a.contains("ranchu") || a.contains("goldfish") || a.contains("generic_x86")
                || a.contains("sdk_gphone") || a.contains("emulator")) return "Emulator";
        if (abi != null && abi.toLowerCase(Locale.ROOT).startsWith("x86")) return "Emulator";   // x86 phones are gone
        return "";
    }

    private static boolean exists(String path) {
        try {
            return new java.io.File(path).exists();
        } catch (Throwable t) {
            return false;
        }
    }

    /** "Phone", or the emulator's name ("LDPlayer", "MuMu", "Emulator"). */
    static String buildName() {
        if (!emu()) return "Phone";
        String n = emulatorName();
        return n.isEmpty() ? "Emulator" : n;
    }

    /** "📱 Phone" / "🖥 MuMu". */
    static String badge() {
        return emu() ? "🖥 " + buildName() : "📱 Phone";
    }

    /** "phone" / "LDPlayer window" / "MuMu window" / "emulator window" — for sentences. */
    static String where() {
        if (!emu()) return "phone";
        String n = buildName();
        return ("Emulator".equals(n) ? "emulator" : n) + " window";
    }

    /** Example device name for this device ("LD-01", "MuMu-01", "Phone 1"). */
    static String exampleName() {
        if (!emu()) return "Phone 1";
        String n = buildName();
        return ("LDPlayer".equals(n) ? "LD" : "Emulator".equals(n) ? "EMU" : n) + "-01";
    }

        /** FB Auto reads Facebook's English (or Khmer) words. */
    static boolean languageOk() {
        String l = Locale.getDefault().getLanguage();
        return "en".equals(l) || "km".equals(l);
    }

    static String languageName() {
        return Locale.getDefault().getDisplayLanguage(Locale.ENGLISH);
    }

    /** Portrait (phone layout), which the screen finders are tuned for. */
    static boolean portrait(Context c) {
        DisplayMetrics dm = c.getResources().getDisplayMetrics();
        return dm.heightPixels >= dm.widthPixels;
    }

    /** Android 11+: screen pictures; Android 10+: Lite's composer route. (LDPlayer 14 = Android 14, MuMu 12 = Android 12.) */
    static boolean androidOk() {
        return Build.VERSION.SDK_INT >= 30;
    }

    /** The name the user gave this phone / emulator window (shown on Home and in every report), "" if none. */
    static String name(Context c) {
        return base(c).getString("deviceName", "");
    }

    static void setName(Context c, String n) {
        base(c).edit().putString("deviceName", n == null ? "" : n.trim()).apply();
    }

    /** The first-run setup checklist was finished (or skipped) once. */
    static boolean setupDone(Context c) {
        return base(c).getBoolean("setupDone", false);
    }

    static void setSetupDone(Context c) {
        base(c).edit().putBoolean("setupDone", true).apply();
    }

    private static android.content.SharedPreferences base(Context c) {
        return Target.base(c).getSharedPreferences("reels", Context.MODE_PRIVATE);
    }
}
