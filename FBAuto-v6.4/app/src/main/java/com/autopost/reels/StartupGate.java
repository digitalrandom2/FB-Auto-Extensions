package com.autopost.reels;

final class StartupGate {
    private StartupGate() {
    }

    static boolean launcher(String action, boolean category, boolean busy) {
        return !busy && "android.intent.action.MAIN".equals(action) && category;
    }

    static boolean autoClose(boolean hasAd, boolean hasUpdate, boolean updatePressed) {
        return !hasAd && !hasUpdate && !updatePressed;
    }

    static boolean dueSoon(long now, long next, long window) {
        return next >= now && next - now <= window;
    }

    static boolean startupContinues(boolean hasAd, boolean hasUpdate, boolean pressed, boolean active) {
        return active && !autoClose(hasAd, hasUpdate, pressed);
    }
}
