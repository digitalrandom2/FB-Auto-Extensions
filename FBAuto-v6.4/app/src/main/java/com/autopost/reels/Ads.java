package com.autopost.reels;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import com.digitalrandom.adhub.AdBannerView;

import com.digitalrandom.adhub.AdHub;
import com.digitalrandom.adhub.core.Engine;

import java.util.HashSet;
import java.util.Set;

/**
 * The only link to Digital Random | AdHub. Without an address in gradle.properties it does nothing.
 * Ads are plain views inside FB Auto's own main screen; nothing is ever drawn over Facebook or another app.
 */
final class Ads {

    static final boolean ON = !BuildConfig.ADHUB_ENDPOINT.isEmpty();
    /** Slot IDs in AdHub: the place above the page's content, and the one below it. */
    static final String TOP = "top", BOTTOM = "home", STARTUP = "startup";
    private static final java.lang.reflect.Field AD_SHOWN = shownField();

    private Ads() {
    }

    /** Call before super.onStart(), so that AdHub sees this screen start. */
    static void start(Activity a) {
        if (ON && !working()) AdHub.init(new UserScreens(a), new AdHub.Config(BuildConfig.ADHUB_ENDPOINT, "fb-auto").test(BuildConfig.ADHUB_TEST).startup(true));
    }

    /** FB Auto is operating the device: nobody may be looking, so nothing that happens now is a visit or an ad view. */
    static boolean working() {
        Poster p = Poster.get();
        return p != null && p.isBusy();
    }

    static void feature(String name) {
        if (ON) AdHub.feature(name);
    }

    static boolean allowed() {
        return ON && AdHub.consent() == Engine.Consent.GRANTED;
    }

    /** AdHub 1.3.0 keeps the rendered Engine.Display in AdBannerView.shown; the AAR exposes no public query. */
    static boolean hasCreative(AdBannerView view) {
        if (!ON || view == null || !view.isAttachedToWindow()) return false;
        try {
            return AD_SHOWN != null && AD_SHOWN.get(view) != null;
        } catch (Exception ignored) {
            return false;
        }
    }

    private static java.lang.reflect.Field shownField() {
        try {
            java.lang.reflect.Field field = AdBannerView.class.getDeclaredField("shown");
            field.setAccessible(true);
            return field;
        } catch (Exception ignored) {
            return null;
        }
    }

    /** Asks one time. Closing the question without an answer means no, and it is not asked again. */
    static void askOnce(Activity a) {
        if (!ON || working()) return;
        SharedPreferences p = a.getSharedPreferences("ads", Context.MODE_PRIVATE);
        if (p.getBoolean("asked", false)) return;
        p.edit().putBoolean("asked", true).apply();
        AdHub.showConsentDialog(a);
    }

    /** More → Usage counting. */
    static void change(Activity a) {
        if (!allowed()) {
            AdHub.showConsentDialog(a);
            return;
        }
        new AlertDialog.Builder(a).setTitle("Stop usage counting?")
                .setMessage("FB Auto stops counting and asks the service to delete what it stored about this installation.")
                .setPositiveButton("Stop and delete", (d, w) -> AdHub.deleteMyData())
                .setNegativeButton("Cancel", null).show();
    }

    /**
     * What AdHub gets instead of the real Application. AdHub counts a visit when any screen of the app starts, but
     * WakeActivity starts by itself before every scheduled post, and FB Auto's own screen can come back when the device
     * is woken for one. Those starts are not passed on.
     */
    private static final class UserScreens extends Application {
        private final Application app;

        UserScreens(Activity a) {
            app = a.getApplication();
            attachBaseContext(app);
        }

        @Override
        public Context getApplicationContext() {
            return this;
        }

        @Override
        public void registerActivityLifecycleCallbacks(ActivityLifecycleCallbacks to) {
            app.registerActivityLifecycleCallbacks(new StartsAndStops(to));
        }
    }

    /** AdHub uses only starts and stops. A stop is passed on only if its start was. */
    private static final class StartsAndStops implements Application.ActivityLifecycleCallbacks {
        private final Application.ActivityLifecycleCallbacks to;
        private final Set<Activity> started = new HashSet<>();

        StartsAndStops(Application.ActivityLifecycleCallbacks to) {
            this.to = to;
        }

        @Override
        public void onActivityStarted(Activity a) {
            if (a instanceof BaseActivity && !working() && started.add(a)) to.onActivityStarted(a);
        }

        @Override
        public void onActivityStopped(Activity a) {
            if (started.remove(a)) to.onActivityStopped(a);
        }

        @Override
        public void onActivityCreated(Activity a, Bundle b) {
        }

        @Override
        public void onActivityResumed(Activity a) {
        }

        @Override
        public void onActivityPaused(Activity a) {
        }

        @Override
        public void onActivitySaveInstanceState(Activity a, Bundle b) {
        }

        @Override
        public void onActivityDestroyed(Activity a) {
        }
    }
}

