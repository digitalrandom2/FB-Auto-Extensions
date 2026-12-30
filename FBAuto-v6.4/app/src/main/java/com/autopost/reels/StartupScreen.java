package com.autopost.reels;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.digitalrandom.adhub.AdBannerView;

/** Launcher welcome, square sponsor slot, and user-confirmed app update flow. */
final class StartupScreen extends LinearLayout {
    private static final long AUTO_CLOSE_MS = 2000;
    private static final long TIMER_TICK_MS = 100;

    private final MainActivity activity;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable closeTick = this::tickClose;
    private final Runnable creativeCheck = this::checkCreative;
    private final Runnable continueAction;
    private AdBannerView ad;
    private TextView status;
    private Button update;
    private UpdateManifest manifest;
    private UpdateManager.DownloadTask download;
    private UpdateManager.Callback refreshCallback;
    private UpdateManager.Callback downloadCallback;
    private long remainingMs = AUTO_CLOSE_MS;
    private long lastTickAt;
    private boolean resumed;
    private boolean updatePressed;
    private boolean closeStopped;
    private boolean destroyed;

    StartupScreen(MainActivity activity, Bundle state, Runnable continueAction) {
        super(activity);
        this.activity = activity;
        this.continueAction = continueAction;
        setOrientation(VERTICAL);
        if (state != null) {
            remainingMs = state.getLong("startupCloseRemaining", AUTO_CLOSE_MS);
            updatePressed = state.getBoolean("startupUpdatePressed", false);
            closeStopped = state.getBoolean("startupCloseStopped", false);
        }
        buildScreen();
        String cached = UpdateManifest.cached(activity);
        if (cached != null) showManifest(UpdateManifest.from(cached, "fb-auto"));
        refreshManifest();
    }

    private void buildScreen() {
        LinearLayout page = new LinearLayout(activity);
        page.setOrientation(VERTICAL);
        page.setBackgroundColor(BaseActivity.FB_BG);
        page.setPadding(activity.dp(16), activity.dp(8), activity.dp(16), activity.dp(8));

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(VERTICAL);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView logo = new ImageView(activity);
        logo.setImageResource(R.mipmap.ic_launcher);
        LinearLayout.LayoutParams logoParams = new LinearLayout.LayoutParams(activity.dp(64), activity.dp(64));
        logoParams.bottomMargin = activity.dp(4);
        body.addView(logo, logoParams);
        TextView name = activity.text("Facebook Auto Post", 22, BaseActivity.FB_TEXT, true);
        name.setGravity(Gravity.CENTER);
        body.addView(name);
        TextView version = activity.text("FB Auto v" + activity.versionName(), 13, BaseActivity.GREY, false);
        version.setGravity(Gravity.CENTER);
        body.addView(version);

        ad = new AdBannerView(activity);
        ad.setSlot(Ads.STARTUP);
        // Big, but the text and the buttons keep their room on small and landscape screens.
        ad.setMaxHeight(Math.max(activity.dp(160), activity.getResources().getDisplayMetrics().heightPixels - activity.dp(330)));
        ad.setSpacing(activity.dp(6), activity.dp(6));
        LinearLayout.LayoutParams adParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        adParams.topMargin = activity.dp(6);
        adParams.bottomMargin = activity.dp(6);
        body.addView(ad, adParams);

        status = activity.text("Checking for updates...", 14, BaseActivity.GREY, false);
        status.setGravity(Gravity.CENTER);
        body.addView(status);
        scroll.addView(body);
        page.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        update = activity.button("Check for update", BaseActivity.BTN_PRIMARY);
        page.addView(update, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        Button continueButton = activity.button("Continue", BaseActivity.BTN_SECONDARY);
        LinearLayout.LayoutParams continueParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        continueParams.topMargin = activity.dp(4);
        page.addView(continueButton, continueParams);
        continueButton.setOnClickListener(v -> continueAction.run());
        update.setOnClickListener(v -> checkOrDownload());
        addView(page, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void refreshManifest() {
        refreshCallback = new UpdateManager.Callback() {
            @Override
            public void status(String text, int percent) {
                showStatus(text);
            }

            @Override
            public void done(UpdateManifest value) {
                if (destroyed || activity.isFinishing()) return;
                activity.runOnUiThread(() -> showManifest(value));
            }
        };
        UpdateManager.refresh(activity.getApplicationContext(), refreshCallback);
    }

    private void showManifest(UpdateManifest value) {
        if (destroyed || activity.isFinishing()) return;
        manifest = value;
        if (value != null && UpdateRules.compare(value.version, activity.versionName()) > 0) {
            status.setText("Update available: v" + value.version);
            update.setText("Update to " + value.version);
            stopAutoClose();
        } else if (value == null) {
            status.setText("Update check unavailable.");
            update.setText("Check for update");
        } else {
            status.setText("The app is up to date.");
            update.setText("Check for update");
        }
        checkCreative();
    }

    private void checkOrDownload() {
        updatePressed = true;
        stopAutoClose();
        if (manifest == null || UpdateRules.compare(manifest.version, activity.versionName()) <= 0) {
            update.setEnabled(false);
            status.setText("Checking for updates...");
            refreshCallback = new UpdateManager.Callback() {
                @Override
                public void status(String text, int percent) {
                    showStatus(text);
                }

                @Override
                public void done(UpdateManifest value) {
                    if (destroyed || activity.isFinishing()) return;
                    activity.runOnUiThread(() -> {
                        showManifest(value);
                        if (value == null) status.setText("Could not check. Try again.");
                        update.setEnabled(true);
                        updatePressed = false;
                    });
                }
            };
            UpdateManager.refresh(activity.getApplicationContext(), refreshCallback);
            return;
        }
        String blocked = UpdateManager.blockReason(activity);
        if (blocked != null) {
            status.setText(blocked);
            update.setEnabled(true);
            return;
        }
        if (UpdateManager.needsInstallPermission(activity)) {
            status.setText("Allow installs from FB Auto, then try again.");
            UpdateManager.openInstallPermissionSettings(activity);
            return;
        }
        update.setEnabled(false);
        downloadCallback = new UpdateManager.Callback() {
            @Override
            public void status(String text, int percent) {
                if (destroyed || activity.isFinishing()) return;
                activity.runOnUiThread(() -> {
                    if (destroyed || activity.isFinishing()) return;
                    status.setText(percent >= 0 ? text + " " + percent + "%" : text);
                    if (percent < 0) setKeepScreenOn(false);
                    if (percent < 0 && !text.startsWith("Confirm the update")) update.setEnabled(true);
                });
            }

            @Override
            public void done(UpdateManifest value) {
            }
        };
        download = UpdateManager.downloadAndInstall(activity.getApplicationContext(), manifest, downloadCallback);
        if (download == null) update.setEnabled(true);
        else setKeepScreenOn(true);   // a sleeping screen would stop the download
    }

    private void showStatus(String value) {
        if (destroyed || activity.isFinishing()) return;
        activity.runOnUiThread(() -> {
            if (!destroyed && !activity.isFinishing()) status.setText(value);
        });
    }

    private void checkCreative() {
        if (Ads.hasCreative(ad)) stopAutoClose();
    }

    private void tickClose() {
        if (!resumed || destroyed || activity.isFinishing()) return;
        if (Ads.working()) {
            continueAction.run();
            return;
        }
        if (updatePressed || hasNewerUpdate() || Ads.hasCreative(ad)) {
            closeStopped = true;
            handler.postDelayed(closeTick, TIMER_TICK_MS);
            return;
        }
        if (closeStopped) {
            handler.postDelayed(closeTick, TIMER_TICK_MS);
            return;
        }
        long now = android.os.SystemClock.elapsedRealtime();
        remainingMs -= Math.max(0, now - lastTickAt);
        lastTickAt = now;
        if (remainingMs <= 0) {
            continueAction.run();
            return;
        }
        handler.postDelayed(closeTick, TIMER_TICK_MS);
    }

    private boolean hasNewerUpdate() {
        return manifest != null && UpdateRules.compare(manifest.version, activity.versionName()) > 0;
    }

    private void stopAutoClose() {
        closeStopped = true;
    }

    void onResume() {
        if (destroyed) return;
        resumed = true;
        if (Ads.working()) {
            continueAction.run();
            return;
        }
        if (download != null && download.isCancelled()) {
            download = null;
            status.setText("Update canceled. Try again.");
            update.setEnabled(true);
        }
        lastTickAt = android.os.SystemClock.elapsedRealtime();
        handler.postDelayed(closeTick, TIMER_TICK_MS);
        handler.postDelayed(creativeCheck, TIMER_TICK_MS);
    }

    void onPause() {
        resumed = false;
        handler.removeCallbacksAndMessages(null);
    }

    void onStop() {
        if (download != null && !download.isCommitted()) download.cancel();
    }

    void onNewIntent(Intent intent) {
        // The launcher can deliver a replacement intent while this screen is already visible.
        if (intent != null) activity.setIntent(intent);
    }

    void saveState(Bundle out) {
        out.putLong("startupCloseRemaining", remainingMs);
        out.putBoolean("startupUpdatePressed", updatePressed);
        out.putBoolean("startupCloseStopped", closeStopped);
    }

    void destroy() {
        destroyed = true;
        resumed = false;
        handler.removeCallbacksAndMessages(null);
        if (download != null && !download.isCommitted()) download.cancel();
    }
}
