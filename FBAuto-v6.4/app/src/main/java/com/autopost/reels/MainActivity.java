package com.autopost.reels;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.digitalrandom.adhub.AdBannerView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * FB Auto's main screen (v6.0): 🏠 Home (is it running, what's next, anything wrong), 📋 Jobs (everything that
 * will post), 📣 Reports and ⚙️ More — plus the setup checklist shown on first open and whenever something breaks.
 */
public class MainActivity extends BaseActivity implements Poster.Listener {

    private static final int TAB_HOME = 0, TAB_JOBS = 1, TAB_REPORTS = 2, TAB_MORE = 3, PAGE_SETUP = 9;
    private static int tab = TAB_HOME;           // kept while the app is open

    private final Handler handler = new Handler(Looper.getMainLooper());
    private LinearLayout content, nav, problemBar, topInfo;
    private ScrollView scroll;
    private TextView headerPill, subtitle;
    // live views (updated every second)
    private TextView statusTitle, statusSub, liveText, linkLive;
    private Switch runSwitch;
    private LinearLayout liveCard;
    private TextView logView, usageState;
    private AdBannerView adTop, adBottom;        // outside content, so that redrawing the page doesn't restart them
    private boolean rendering, lastConnected;
    private boolean mainBuilt;
    private boolean mainDestroyed;
    private boolean mainResumed;
    private StartupScreen startupScreen;
    private long lastRender;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (!mainBuilt || mainDestroyed || isFinishing()) return;
            refreshLive();
            if (System.currentTimeMillis() - lastRender > 20_000 && (tab == TAB_HOME || tab == TAB_JOBS)) {
                IpLocation.refresh(MainActivity.this, false, MainActivity.this::render);   // only when 30+ min old
                render();
            }
            handler.postDelayed(this, 1000);
        }
    };

    private final Runnable renderSoon = this::render;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Poster.initLog(this);
        Reports.arm(this);
        LinkGrabber.arm(this);
        if (b == null) {
            Poster.logLine("📱 FB Auto v" + versionName() + " (" + Device.buildName() + ") opened · Accessibility: "
                    + (Poster.isOn() ? "on" : "OFF — switch FB Auto OFF and ON in Accessibility")
                    + " · upload tracking: " + (Uploads.isConnected() ? "on" : "off"));
            if (!Device.setupDone(this) || blockingProblems() > 0) tab = PAGE_SETUP;
        }
        boolean showStartup = b != null && b.getBoolean("showingStartup", false);
        if (b == null) {
            showStartup = StartupGate.launcher(getIntent() == null ? null : getIntent().getAction(),
                    getIntent() != null && getIntent().hasCategory(Intent.CATEGORY_LAUNCHER), Ads.working());
        }
        if (showStartup) {
            startupScreen = new StartupScreen(this, b, this::continueStartup);
            setContentView(startupScreen);
        } else {
            build();
        }
    }

    @Override
    protected void onStart() {
        Ads.start(this);
        super.onStart();
    }

    @Override
    protected void onResume() {
        super.onResume();
        mainResumed = true;
        if (startupScreen != null) {
            startupScreen.onResume();
            return;
        }
        if (!mainBuilt || mainDestroyed || isFinishing()) return;
        resumeMain();
    }

    private void resumeMain() {
        if (!mainBuilt || mainDestroyed || isFinishing()) return;
        Poster.setListener(this);
        Scheduler.cleanupBoth(this);
        rebindUploadsIfNeeded();
        IpLocation.refresh(this, false, this::render);
        render();
        if (tab != PAGE_SETUP) Ads.askOnce(this);
        handler.post(ticker);
    }

    @Override
    protected void onPause() {
        mainResumed = false;
        if (startupScreen != null) startupScreen.onPause();
        super.onPause();
        handler.removeCallbacks(ticker);
        handler.removeCallbacks(renderSoon);
    }

    @Override
    public void onChange() {
        if (!mainBuilt || mainDestroyed || isFinishing()) return;
        if (Uploads.isConnected() != lastConnected) lastConnected = Uploads.isConnected();
        handler.removeCallbacks(renderSoon);
        handler.postDelayed(renderSoon, 700);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (startupScreen != null) startupScreen.onNewIntent(intent);
    }

    @Override
    protected void onStop() {
        if (startupScreen != null) startupScreen.onStop();
        super.onStop();
    }

    private void continueStartup() {
        if (startupScreen == null || mainDestroyed || isFinishing()) return;
        startupScreen.destroy();
        startupScreen = null;
        build();
        if (mainResumed) resumeMain();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        out.putBoolean("showingStartup", startupScreen != null);
        if (startupScreen != null) startupScreen.saveState(out);
        super.onSaveInstanceState(out);
    }

    @Override
    protected void onDestroy() {
        mainDestroyed = true;
        Poster.clearListener(this);
        if (startupScreen != null) startupScreen.destroy();
        startupScreen = null;
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    // ---------- frame: top bar, problem bar, content, bottom nav ----------

    private void build() {
        try {
            getWindow().setStatusBarColor(FB_BLUE_DARK);
            getWindow().setNavigationBarColor(Color.WHITE);
        } catch (Exception ignored) {
        }
        LinearLayout page = vbox();
        page.setBackgroundColor(FB_BG);

        LinearLayout bar = row();
        bar.setBackgroundColor(FB_BLUE);
        bar.setPadding(dp(16), dp(10), dp(12), dp(10));
        bar.setElevation(dp(3));
        LinearLayout brand = vbox();
        TextView word = text("FB Auto", 22, Color.WHITE, true);
        brand.addView(word);
        subtitle = text("", 12, Color.argb(225, 255, 255, 255), false);
        brand.addView(subtitle);
        bar.addView(brand, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        headerPill = text("", 13, Color.WHITE, true);
        headerPill.setPadding(dp(12), dp(6), dp(12), dp(6));
        headerPill.setBackground(rounded(Color.argb(60, 255, 255, 255), 16));
        bar.addView(headerPill);
        page.addView(bar);

        // Always at the top: the Page each app is ready to post to + where this device is (IP location)
        topInfo = vbox();
        topInfo.setBackgroundColor(Color.WHITE);
        topInfo.setPadding(dp(14), dp(8), dp(14), dp(8));
        topInfo.setElevation(dp(2));
        page.addView(topInfo);

        problemBar = row();
        problemBar.setPadding(dp(16), dp(10), dp(16), dp(10));
        problemBar.setBackgroundColor(FB_RED);
        problemBar.setOnClickListener(v -> show(PAGE_SETUP));
        page.addView(problemBar);

        scroll = new ScrollView(this);
        content = vbox();
        content.setPadding(dp(10), dp(10), dp(10), dp(24));
        LinearLayout body = vbox();
        adTop = adPlace(body, Ads.TOP, 10, 0);
        body.addView(content);
        adBottom = adPlace(body, Ads.BOTTOM, 0, 16);
        scroll.addView(body);
        page.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        nav = row();
        nav.setBackgroundColor(Color.WHITE);
        nav.setElevation(dp(8));
        page.addView(nav);
        setContentView(page);
        mainBuilt = true;
    }

    /** An ad place. AdHub can hide each one, and it takes no space without an ad. */
    private AdBannerView adPlace(LinearLayout parent, String slot, int aboveDp, int belowDp) {
        AdBannerView v = new AdBannerView(this);
        v.setSlot(slot);
        v.setSpacing(dp(aboveDp), dp(belowDp));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = lp.rightMargin = dp(10);
        parent.addView(v, lp);
        return v;
    }

    private void show(int t) {
        if (!mainBuilt || mainDestroyed || isFinishing()) return;
        tab = t;
        scroll.scrollTo(0, 0);
        render();
    }

    private void renderNav() {
        nav.removeAllViews();
        String[][] items = {{"🏠", "Home"}, {"📋", "Jobs"}, {"📣", "Reports"}, {"⚙️", "More"}};
        for (int i = 0; i < items.length; i++) {
            final int t = i;
            LinearLayout col = vbox();
            col.setGravity(Gravity.CENTER);
            col.setPadding(0, dp(7), 0, dp(8));
            TextView ic = text(items[i][0], 19, FB_TEXT, false);
            ic.setGravity(Gravity.CENTER);
            col.addView(ic);
            TextView l = text(items[i][1], 12, i == tab ? FB_BLUE : GREY, i == tab);
            l.setGravity(Gravity.CENTER);
            col.addView(l);
            if (i == tab) {
                View line = new View(this);
                line.setBackgroundColor(FB_BLUE);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(28), dp(3));
                lp.topMargin = dp(4);
                lp.gravity = Gravity.CENTER_HORIZONTAL;
                col.addView(line, lp);
            }
            col.setBackground(ripple(rounded(Color.WHITE, 0)));
            col.setOnClickListener(v -> show(t));
            nav.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        nav.setVisibility(tab == PAGE_SETUP ? View.GONE : View.VISIBLE);
    }

    private void render() {
        if (!mainBuilt || mainDestroyed || isFinishing()) return;
        if (rendering) return;
        rendering = true;
        lastRender = System.currentTimeMillis();
        int y = scroll.getScrollY();
        try {
            String dn = Device.name(this);
            subtitle.setText((dn.isEmpty() ? "" : dn + "  ·  ") + "v" + versionName() + "  ·  "
                    + Device.badge());
            int bp = blockingProblems();
            problemBar.removeAllViews();
            if (bp > 0 && tab != PAGE_SETUP) {
                problemBar.addView(text("⚠️  Posting can't work: fix " + bp + " thing" + (bp == 1 ? "" : "s") + "  ›", 15,
                        Color.WHITE, true));
                problemBar.setVisibility(View.VISIBLE);
            } else {
                problemBar.setVisibility(View.GONE);
            }
            renderNav();
            renderTopInfo();
            content.removeAllViews();
            statusTitle = statusSub = liveText = linkLive = null;
            runSwitch = null;
            liveCard = null;
            logView = usageState = null;
            if (tab == PAGE_SETUP) setup();
            else if (tab == TAB_JOBS) jobs();
            else if (tab == TAB_REPORTS) reports();
            else if (tab == TAB_MORE) more();
            else home();
            refreshLive();
        } catch (Exception e) {
            Poster.logLine("Screen error: " + e);
        } finally {
            rendering = false;
        }
        scroll.post(() -> scroll.scrollTo(0, y));
    }

    // ---------- top strip: Page ready to post + IP location ----------

    private void renderTopInfo() {
        topInfo.removeAllViews();
        LinearLayout pages = row();
        TextView lab = label("Posting to");
        lab.setPadding(0, 0, dp(8), 0);
        pages.addView(lab);
        LinearLayout list = vbox();
        int shown = 0;
        for (String a : Target.ALL) {
            Context c = Target.wrap(this, a);
            boolean inst = Target.installed(this, a);
            if (!inst && Prefs.load(c).scheduledTypes().isEmpty()) continue;
            String page = Prefs.pageName(c);
            boolean ready = inst && Poster.isOn() && !page.isEmpty();
            String t = Target.emoji(a) + " " + (page.isEmpty() ? Target.name(a) + " · Page not read yet" : page)
                    + (!inst ? "  ⚠️ not installed" : ready ? "  ✓ ready" : !Poster.isOn() ? "  ⚠️ not allowed" : "");
            TextView tv = text(t, page.isEmpty() ? 14 : 16, page.isEmpty() ? GREY : FB_TEXT, !page.isEmpty());
            tv.setSingleLine(true);
            tv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            if (ready) {
                android.text.SpannableString sp = new android.text.SpannableString(t);
                int i = t.indexOf("✓ ready");
                sp.setSpan(new android.text.style.ForegroundColorSpan(DARK_GREEN), i, t.length(), 0);
                tv.setText(sp);
            }
            tv.setOnClickListener(v -> readPageNameOf(a));
            list.addView(tv);
            shown++;
        }
        if (shown == 0) list.addView(text("Install Facebook or Facebook Lite", 14, GREY, false));
        pages.addView(list, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        topInfo.addView(pages);

        IpLocation.Place pl = IpLocation.last(this);
        String loc;
        if (IpLocation.busy() && !pl.ok()) loc = "📍 Finding this device's location…";
        else if (!pl.ok()) loc = "📍 Location unavailable" + (IpLocation.lastError(this).isEmpty() ? "" : " (no internet?)") + " · tap to retry";
        else loc = "📍 " + IpLocation.line(pl) + "  ·  IP " + pl.ip + "  ·  "
                + DateUtils.getRelativeTimeSpanString(pl.at, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS);
        TextView lt = text(loc, 13, FB_BLUE_DARK, false);
        lt.setPadding(0, dp(4), 0, 0);
        lt.setSingleLine(true);
        lt.setEllipsize(android.text.TextUtils.TruncateAt.END);
        lt.setOnClickListener(v -> {
            toast("Checking this device's internet location…");
            IpLocation.refresh(this, true, this::render);
            render();
        });
        topInfo.addView(lt);
    }

    private void readPageNameOf(String a) {
        Poster p = Poster.get();
        if (p == null) {
            toast("First allow FB Auto to control Facebook (Setup check)");
        } else if (Target.LITE.equals(a)) {
            toast("In Facebook Lite, tap your name at the top (⌄) once — FB Auto reads the Page from there");
        } else if (!p.readPageName(true, a)) {
            toast("Busy — try again when the current job is done");
        } else {
            toast("Opening Facebook to read the Page that's open…");
        }
    }

    // ---------- 🏠 Home ----------

    private void home() {
        Prefs.Config base = Prefs.load(Target.base(this));
        boolean any = !jobsSetUp().isEmpty();

        LinearLayout st = card(content);
        LinearLayout r = row();
        LinearLayout tt = vbox();
        tt.addView(label("Status"));
        statusTitle = text("", 24, FB_TEXT, true);
        tt.addView(statusTitle);
        r.addView(tt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        runSwitch = toggle(base.running);
        runSwitch.setScaleX(1.3f);
        runSwitch.setScaleY(1.3f);
        runSwitch.setOnCheckedChangeListener((b, on) -> {
            if (rendering) return;
            setRunning(on);
        });
        r.addView(runSwitch);
        st.addView(r);
        statusSub = text("", 14, GREY, false);
        statusSub.setPadding(0, dp(6), 0, 0);
        st.addView(statusSub);

        liveCard = tinted(content, FB_LIGHT_BLUE, Color.rgb(185, 212, 251));
        LinearLayout lr = row();
        liveText = text("", 14, FB_BLUE_DARK, true);
        lr.addView(liveText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button stop = button("Stop", BTN_SECONDARY);
        stop.setOnClickListener(v -> {
            Poster p = Poster.get();
            if (p != null && p.isBusy()) p.stopAll();
            toast("Stopped the current job (the schedule stays on)");
        });
        lr.addView(stop);
        liveCard.addView(lr);
        linkLive = text("", 13, FB_BLUE_DARK, false);
        liveCard.addView(linkLive);

        if (!any) {
            LinearLayout e = tinted(content, LIGHT_ORANGE, Color.rgb(255, 204, 128));
            e.addView(titled("No posting jobs yet", "Add one: a TikTok/YouTube link or a folder, and when to post."));
            Button add = button("＋  Add a posting job", BTN_PRIMARY);
            add.setOnClickListener(v -> startActivity(new Intent(this, JobActivity.class)));
            add(e, add, 10);
        }

        for (String a : Target.ALL) appCard(a);

        // earnings (small)
        StringBuilder earn = new StringBuilder();
        for (String a : Target.ALL) {
            List<Earnings.Earning> l = Earnings.earnings(Target.wrap(this, a));
            if (l.isEmpty()) continue;
            Earnings.Earning last = l.get(l.size() - 1);
            if (earn.length() > 0) earn.append('\n');
            earn.append(Target.emoji(a)).append("  ").append(last.text);
            if (l.size() >= 2) {
                double d = last.value - l.get(l.size() - 2).value;
                earn.append(d > 0 ? "   ▲ +" : d < 0 ? "   ▼ " : "   ■ ").append(String.format(Locale.US, "%.2f", d));
            }
        }
        if (earn.length() > 0) {
            LinearLayout ec = card(content);
            ec.addView(label("💰 Earnings"));
            TextView et = text(earn.toString(), 18, FB_GREEN, true);
            et.setPadding(0, dp(4), 0, 0);
            ec.addView(et);
            ec.setOnClickListener(v -> show(TAB_MORE));
        }

        if (any) {
            Button now = button("📤  Post 1 now", BTN_PRIMARY);
            now.setMinHeight(dp(52));
            now.setTextSize(17);
            now.setOnClickListener(v -> postNow());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(10);
            content.addView(now, lp);
        }

        // last posts (both apps, newest first)
        List<JSONObject> rec = recentBoth();
        LinearLayout rc = card(content);
        rc.addView(label("Last posts"));
        if (rec.isEmpty()) {
            TextView n = text("Nothing posted yet.", 14, GREY, false);
            n.setPadding(0, dp(6), 0, 0);
            rc.addView(n);
        }
        for (int i = 0; i < Math.min(8, rec.size()); i++) {
            JSONObject o = rec.get(i);
            boolean ok = o.optBoolean("ok");
            String when = DateUtils.getRelativeTimeSpanString(o.optLong("t"), System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString();
            String note = o.optString("note");
            TextView t = text((ok ? "✅ " : "❌ ") + o.optString("app") + "  " + o.optString("name"), 14, FB_TEXT, ok);
            t.setPadding(0, dp(8), 0, 0);
            t.setMaxLines(2);
            rc.addView(t);
            rc.addView(text(when + (note.isEmpty() ? "" : " · " + note), 12, ok ? GREY : FB_RED, false));
        }
    }

    /** One app's card on Home: Page name, today's posts per type, next time. Hidden if the app has no jobs. */
    private void appCard(String a) {
        Context c = Target.wrap(this, a);
        Prefs.Config k = Prefs.load(c);
        List<String> on = k.scheduledTypes();
        if (on.isEmpty() && Prefs.postedToday(c) == 0) return;
        LinearLayout ac = card(content);
        String page = Prefs.pageName(c);
        LinearLayout r = row();
        r.addView(text(Target.emoji(a) + "  " + (page.isEmpty() ? Target.name(a) : page), 17, FB_TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        int quota = 0, done = 0;
        for (String t : on) {
            quota += k.ofType(t).perDay;
            done += Prefs.scheduledToday(c, t);
        }
        r.addView(text(done + " / " + quota + " today", 13, GREY, true));
        ac.addView(r);
        StringBuilder per = new StringBuilder();
        for (String t : on) {
            if (per.length() > 0) per.append("  ·  ");
            per.append(Prefs.typeEmoji(t)).append(' ').append(Prefs.scheduledToday(c, t)).append('/').append(k.ofType(t).perDay);
        }
        String[] nt = new String[1];
        Calendar n = Scheduler.nextAny(c, k, nt);
        if (n != null && k.running) per.append(per.length() > 0 ? "  ·  " : "").append("next ").append(hhmm(n));
        if (!Target.installed(this, a)) per.append("\n⚠️ ").append(Target.name(a)).append(" isn't installed");
        TextView s = text(per.length() == 0 ? "No jobs on" : per.toString(), 13, GREY, false);
        s.setPadding(0, dp(4), 0, 0);
        ac.addView(s);
        Prefs.TypeCfg reel = k.types.get(Prefs.REEL);
        if (reel.enabled && reel.isLink()) {
            int ready = LinkGrabber.ready(c, k);
            TextView l = text("🔗 " + ready + " video" + (ready == 1 ? "" : "s") + " ready from your link"
                    + (ready == 0 ? " — getting more…" : ""), 13, ready == 0 ? ORANGE : DARK_GREEN, false);
            l.setPadding(0, dp(4), 0, 0);
            ac.addView(l);
        }
        ac.setOnClickListener(v -> show(TAB_JOBS));
    }

    private void refreshLive() {
        if (!mainBuilt || mainDestroyed || isFinishing()) return;
        Poster p = Poster.get();
        boolean busy = p != null && p.isBusy();
        boolean running = Prefs.load(Target.base(this)).running;
        if (headerPill != null) headerPill.setText(busy ? "⚡ Working" : running ? "● Running" : "⏸ Stopped");
        if (statusTitle != null) {
            statusTitle.setText(running ? "● Running" : "⏸ Stopped");
            statusTitle.setTextColor(running ? DARK_GREEN : GREY);
            String[] na = new String[1], nt = new String[1];
            Calendar n = running ? Scheduler.nextAll(this, na, nt) : null;
            String sub;
            if (!running) {
                sub = jobsSetUp().isEmpty() ? "Add a posting job, then switch on." : "Switch on to post on your schedule.";
            } else if (n == null) {
                sub = "No posting times — check your jobs.";
            } else {
                long mins = Math.max(0, (n.getTimeInMillis() - System.currentTimeMillis()) / 60_000);
                boolean tomorrow = n.get(Calendar.DAY_OF_YEAR) != Calendar.getInstance().get(Calendar.DAY_OF_YEAR);
                sub = "Next: " + Target.emoji(na[0]) + " " + Prefs.typeEmoji(nt[0]) + " " + Prefs.typeName(nt[0]) + " at " + hhmm(n)
                        + (tomorrow ? " tomorrow" : mins < 1 ? " · now" : " · in " + (mins >= 60 ? mins / 60 + " h " + mins % 60 + " min" : mins + " min"));
            }
            statusSub.setText(sub);
            if (runSwitch != null && runSwitch.isChecked() != running) {
                rendering = true;
                runSwitch.setChecked(running);
                rendering = false;
            }
        }
        if (liveCard != null) {
            String ps = p == null ? "" : p.status();
            String ls = LinkGrabber.status();
            liveText.setText(ps.isEmpty() ? "" : "⚡ " + ps);
            liveText.setVisibility(ps.isEmpty() ? View.GONE : View.VISIBLE);
            ((View) liveText.getParent()).setVisibility(ps.isEmpty() ? View.GONE : View.VISIBLE);
            linkLive.setText(ls.isEmpty() ? "" : "🔗 " + ls);
            linkLive.setVisibility(ls.isEmpty() ? View.GONE : View.VISIBLE);
            liveCard.setVisibility(ps.isEmpty() && ls.isEmpty() ? View.GONE : View.VISIBLE);
        }
        if (logView != null) logView.setText(logText());
        if (usageState != null) usageState.setText(Ads.allowed() ? "On · tap to stop and delete" : "Off · tap to change");
        // Not counted as seen while FB Auto works by itself. Invisible, not gone, so the page doesn't jump.
        int ads = !Ads.ON ? View.GONE : Ads.working() ? View.INVISIBLE : View.VISIBLE;
        adTop.setVisibility(ads);
        adBottom.setVisibility(ads);
    }

    private void setRunning(boolean on) {
        Context b = Target.base(this);
        Prefs.Config k = Prefs.load(b);
        if (on) {
            String why = readyToStart();
            if (why != null) {
                toast(why);
                render();
                return;
            }
            k.running = true;
            Prefs.save(b, k);
            Scheduler.reschedule(this);
            LinkGrabber.arm(this);
            LinkGrabber.tick(this);
            String[] t = new String[1], a = new String[1];
            Calendar n = Scheduler.nextAll(this, a, t);
            Poster.logLine("▶ Schedule ON" + (n == null ? "" : " · first post " + Target.tag(a[0]) + Prefs.typeName(t[0]) + " at " + hhmm(n)));
            toast("On! " + (n == null ? "" : "First post at " + hhmm(n)));
        } else {
            k.running = false;
            Prefs.save(b, k);
            Scheduler.cancelAll(this);
            Poster p = Poster.get();
            if (p != null) p.stop();
            Poster.logLine("⏸ Schedule OFF");
            toast("Stopped — nothing posts until you switch on again");
        }
        render();
    }

    /** null if START can go; otherwise the reason in plain words. */
    private String readyToStart() {
        if (!Poster.isOn()) return "First allow FB Auto to control Facebook (tap the red bar)";
        int jobs = 0;
        for (String a : Target.ALL) {
            Context c = Target.wrap(this, a);
            Prefs.Config k = Prefs.load(c);
            for (String t : k.scheduledTypes()) {
                if (!Target.installed(this, a)) return Target.name(a) + " isn't installed — install it or switch off its jobs";
                Prefs.Config kt = k.ofType(t);
                if (Prefs.slots(kt).isEmpty()) return Target.label(a) + " · " + Prefs.typeName(t) + ": check its start time";
                if (!kt.isLink() && Folder.scan(c, kt).isEmpty())
                    return Target.label(a) + " · " + Prefs.typeName(t) + ": its folder is empty";
                jobs++;
            }
        }
        return jobs == 0 ? "Add a posting job first (Jobs tab)" : null;
    }

    private void postNow() {
        if (!Poster.isOn()) {
            toast("First allow FB Auto to control Facebook (tap the red bar)");
            return;
        }
        List<String[]> js = jobsSetUp();
        if (js.isEmpty()) return;
        String[] labels = new String[js.size()];
        for (int i = 0; i < js.size(); i++) {
            String[] j = js.get(i);
            Context c = Target.wrap(this, j[0]);
            Prefs.Config kt = Prefs.load(c).ofType(j[1]);
            int left = Folder.waiting(c, Folder.scan(c, kt)).size();
            labels[i] = Target.emoji(j[0]) + " " + Target.name(j[0]) + " · " + Prefs.typeEmoji(j[1]) + " " + Prefs.typeName(j[1])
                    + "  (" + left + " ready)";
        }
        new AlertDialog.Builder(this).setTitle("📤 Post one now — which job?")
                .setItems(labels, (d, w) -> {
                    String[] j = js.get(w);
                    Poster p = Poster.get();
                    if (p == null) return;
                    if (p.postNext("Post now", j[1], j[0])) {
                        toast("Posting now… (doesn't change the schedule)");
                        Ads.feature("post_now");
                    } else toast(p.isBusy() ? "Already working — please wait" : "Nothing ready to post for that job (see the log in More)");
                })
                .setNegativeButton("Cancel", null).show();
    }

    // ---------- 📋 Jobs ----------

    private void jobs() {
        LinearLayout top = row();
        top.setPadding(dp(4), 0, 0, dp(8));
        top.addView(text("Posting jobs", 20, FB_TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button add = button("＋ New", BTN_PRIMARY);
        add.setOnClickListener(v -> startActivity(new Intent(this, JobActivity.class)));
        top.addView(add);
        content.addView(top);
        for (String a : Target.ALL) {
            boolean inst = Target.installed(this, a);
            TextView h = label(Target.emoji(a) + " " + Target.name(a) + (inst ? "" : " · not installed"));
            h.setPadding(dp(4), dp(8), 0, dp(6));
            content.addView(h);
            Context c = Target.wrap(this, a);
            Prefs.Config k = Prefs.load(c);
            for (String t : Prefs.TYPES) jobCard(a, t, c, k, inst);
        }
        TextView tip = text("Tap a job to change it. Each job has its own folder or link and its own times. "
                + "When jobs are due at the same time, one waits a few minutes.", 12, GREY, false);
        tip.setPadding(dp(4), dp(6), dp(4), 0);
        content.addView(tip);
    }

    private void jobCard(String a, String t, Context c, Prefs.Config k, boolean inst) {
        Prefs.TypeCfg x = k.types.get(t);
        boolean setUp = x.isSetUp() && !x.folder.isEmpty();
        LinearLayout card = card(content);
        card.setBackground(ripple(outlined(Color.WHITE, FB_DIVIDER, 12)));
        if (!setUp) card.setAlpha(0.65f);
        LinearLayout r = row();
        r.addView(text(Prefs.typeEmoji(t) + "  " + Prefs.typeName(t), 17, FB_TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Switch sw = toggle(setUp && x.enabled);
        sw.setEnabled(setUp);
        sw.setOnCheckedChangeListener((b, on) -> {
            if (rendering) return;
            Prefs.Config kk = Prefs.load(c);
            kk.types.get(t).enabled = on;
            kk.pull();
            Prefs.save(c, kk);
            Scheduler.reschedule(this);
            LinkGrabber.arm(this);
            Poster.logLine((on ? "▶ " : "⏸ ") + Target.tag(a) + Prefs.typeName(t) + " job " + (on ? "on" : "off"));
            render();
        });
        r.addView(sw);
        card.addView(r);
        if (!setUp) {
            card.addView(text(inst ? "Not set up · tap to set up" : "Install " + Target.name(a) + " first", 13, GREY, false));
        } else {
            StringBuilder s = new StringBuilder(sourceText(x));
            Prefs.Config kt = k.ofType(t);
            int left = Folder.waiting(c, Folder.scan(c, kt)).size();
            s.append("\n").append(left).append(x.isLink() ? " ready" : " left").append("  ·  ")
                    .append(x.perDay).append("/day from ").append(Prefs.hhmm(Math.max(0, Prefs.parseTime(x.startTime))))
                    .append(", ").append(everyText(x));
            TextView st = text(s.toString(), 13, GREY, false);
            st.setPadding(0, dp(4), 0, 0);
            card.addView(st);
            int low = Math.max(2, x.perDay);
            if (!x.isLink() && left == 0) card.addView(warn("⚠️ Folder is empty — add more " + Prefs.typeName(t).toLowerCase(Locale.ROOT)));
            else if (!x.isLink() && left < low && !Prefs.KEEP.equals(x.afterPost))
                card.addView(warn("⚠️ Running low — about " + Math.max(1, left / Math.max(1, x.perDay)) + " day left"));
            if (x.isLink()) {
                String lt = LinkGrabber.lastText(this, a);
                if (!lt.isEmpty()) {
                    TextView l = text(lt, 12, lt.contains("❌") ? FB_RED : GREY, false);
                    l.setPadding(0, dp(4), 0, 0);
                    card.addView(l);
                }
                Button chk = button("🔄  Check link now", BTN_LIGHT);
                chk.setOnClickListener(v -> {
                    LinkGrabber.checkNow(this, a, true);
                    toast("Checking your link — see Home for progress");
                });
                add(card, chk, 8);
            }
            if (!inst) card.addView(warn("⚠️ " + Target.name(a) + " isn't installed"));
        }
        card.setOnClickListener(v -> {
            if (!inst && !setUp) {
                toast("Install " + Target.name(a) + " first");
                return;
            }
            Intent i = new Intent(this, JobActivity.class);
            if (setUp) {
                i.putExtra(JobActivity.EXTRA_APP, a);
                i.putExtra(JobActivity.EXTRA_TYPE, t);
            }
            startActivity(i);
        });
    }

    private TextView warn(String s) {
        TextView w = text(s, 13, ORANGE, true);
        w.setPadding(0, dp(4), 0, 0);
        return w;
    }

    /** {app, type} of every job that is set up and on. */
    private List<String[]> jobsSetUp() {
        List<String[]> out = new ArrayList<>();
        for (String a : Target.ALL) {
            Prefs.Config k = Prefs.load(Target.wrap(this, a));
            for (String t : k.scheduledTypes()) out.add(new String[]{a, t});
        }
        return out;
    }

    // ---------- 📣 Reports ----------

    private void reports() {
        Reports.Settings k = Reports.Settings.load(this);
        LinearLayout c = card(content);
        c.addView(titled("📣 Reports by Telegram & email",
                "A message after every post, an alert when something fails, and a full report every day."));
        String st;
        int color = FB_TEXT;
        if (!k.tgOn && !k.mailOn) {
            st = "Off";
            color = GREY;
        } else {
            int w = Reports.waiting(this);
            st = (k.tgOn ? "✈️ Telegram " + (Reports.lastOk(this, "tg") ? "✅" : "❌") + "   " : "")
                    + (k.mailOn ? "✉️ Email " + (Reports.lastOk(this, "mail") ? "✅" : "❌") : "")
                    + (w > 0 ? "\n" + w + " message" + (w == 1 ? "" : "s") + " waiting to send" : "")
                    + "\n" + Reports.nextDailyText(this);
        }
        TextView s = text(st, 15, color, true);
        s.setPadding(0, dp(10), 0, 0);
        c.addView(s);
        Button open = button(!k.tgOn && !k.mailOn ? "Set up reports" : "Open report settings", BTN_PRIMARY);
        open.setOnClickListener(v -> startActivity(new Intent(this, ReportsActivity.class)));
        add(c, open, 12);
        String dn = Device.name(this);
        TextView d = text(dn.isEmpty() ? "Tip: give this " + Device.where()
                + " a name in More → Device name, so its reports are easy to tell apart." : "Reports are marked \"" + dn + "\".", 12, GREY, false);
        d.setPadding(0, dp(10), 0, 0);
        c.addView(d);
    }

    // ---------- ⚙️ More ----------

    private void more() {
        // setup
        LinearLayout s = card(content);
        int bp = blockingProblems();
        s.addView(titled("✅ Setup check", bp == 0 ? "All good · tap to see the list" : bp + " thing" + (bp == 1 ? "" : "s") + " to fix"));
        s.setOnClickListener(v -> show(PAGE_SETUP));

        // device name
        LinearLayout dn = card(content);
        String name = Device.name(this);
        dn.addView(titled("🏷 Device name", name.isEmpty() ? "Not set — shown on Home and in reports" : name));
        dn.setOnClickListener(v -> askDeviceName(null));

        // phone or emulator (detected; can be changed)
        LinearLayout dk = card(content);
        String det = Device.emulatorName();
        dk.addView(titled("🖥 Device type", "Detected: " + (det.isEmpty() ? "real phone" : det)
                + " · decides the screen-lock and portrait checks"));
        String ov = Device.override();
        Flow kinds = chips(new String[]{"Auto", "Phone", "Emulator"}, "phone".equals(ov) ? 1 : "emulator".equals(ov) ? 2 : 0, i -> {
            Device.setOverride(this, i == 1 ? "phone" : i == 2 ? "emulator" : "auto");
            Poster.logLine("🖥 Device type: " + (i == 1 ? "phone" : i == 2 ? "emulator" : "auto (" + Device.buildName() + ")"));
            render();
        });
        kinds.setPadding(0, dp(8), 0, 0);
        dk.addView(kinds);

        // lock after posting
        Context b = Target.base(this);
        LinearLayout lk = card(content);
        LinearLayout lr = row();
        lr.addView(titled("🔒 Lock the screen after posting", Device.emu() ? "Usually off on emulators (keeps the window visible)"
                : "Saves battery; the phone must have no PIN/pattern"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Switch ls = toggle(Prefs.load(b).lockAfter);
        ls.setOnCheckedChangeListener((x, on) -> {
            Prefs.Config k = Prefs.load(b);
            k.lockAfter = on;
            Prefs.save(b, k);
        });
        lr.addView(ls);
        lk.addView(lr);

        // earnings & page names
        for (String a : Target.ALL) {
            Context c = Target.wrap(this, a);
            if (!Target.installed(this, a) && Earnings.earnings(c).isEmpty()) continue;
            LinearLayout ec = card(content);
            String page = Prefs.pageName(c);
            ec.addView(titled(Target.label(a), page.isEmpty() ? "Page: not read yet" : "Posting as: " + page));
            List<Earnings.Earning> list = Earnings.earnings(c);
            if (!list.isEmpty()) {
                Earnings.Earning last = list.get(list.size() - 1);
                TextView amt = text(last.text, 26, FB_GREEN, true);
                amt.setPadding(0, dp(8), 0, 0);
                ec.addView(amt);
                ec.addView(text(last.label + " · updated " + DateUtils.getRelativeTimeSpanString(last.time,
                        System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS), 12, GREY, false));
                ChartView ch = new ChartView(this);
                ch.setData(list);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(110));
                clp.topMargin = dp(8);
                ec.addView(ch, clp);
            }
            LinearLayout br = row();
            Button re = button("↻ Earnings", BTN_LIGHT);
            re.setOnClickListener(v -> {
                Poster p = Poster.get();
                if (p == null) toast("Allow FB Auto to control Facebook first");
                else {
                    p.refreshEarnings(a);
                    toast("Opening " + Target.name(a) + " to read your earnings…");
                }
            });
            Button pn = button("↻ Page name", BTN_LIGHT);
            pn.setOnClickListener(v -> {
                Poster p = Poster.get();
                if (p == null) toast("Allow FB Auto to control Facebook first");
                else if (Target.LITE.equals(a)) toast("In Facebook Lite, tap your name at the top (⌄) once — FB Auto reads it from there");
                else if (!p.readPageName(true, a)) toast("Busy — try again when the current job is done");
            });
            addWeighted(br, re, 1, 0);
            addWeighted(br, pn, 1, 8);
            add(ec, br, 10);
        }

        // downloader
        if (LinkGrabber.anyLinkJob(this)) {
            LinearLayout dl = card(content);
            dl.addView(titled("⬇️ Link downloader", "TikTok/YouTube change often — update if links stop working. It also updates itself weekly."));
            Button up = button("Update downloader", BTN_LIGHT);
            up.setOnClickListener(v -> {
                toast("Updating…");
                LinkGrabber.updateDownloader(this, true, (ok, msg) -> toast(msg));
            });
            add(dl, up, 10);
        }

        // usage counting (AdHub)
        if (Ads.ON) {
            LinearLayout uc = card(content);
            uc.addView(titled("📊 Usage counting", null));
            usageState = text("", 13, GREY, false);
            usageState.setPadding(0, dp(2), 0, 0);
            uc.addView(usageState);
            uc.setOnClickListener(v -> Ads.change(this));
        }

        // log
        LinearLayout lg = card(content);
        LinearLayout lh = row();
        lh.addView(text("📜 Log", 16, FB_TEXT, true), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button copy = button("📋 Copy", BTN_LIGHT);
        copy.setOnClickListener(v -> {
            android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("FB Auto log", String.join("\n", Poster.log())));
            toast("Log copied — paste it in the chat for support");
        });
        lh.addView(copy);
        lg.addView(lh);
        logView = text("", 11, Color.rgb(40, 40, 40), false);
        logView.setTypeface(Typeface.MONOSPACE);
        logView.setTextIsSelectable(true);
        logView.setPadding(dp(10), dp(10), dp(10), dp(10));
        logView.setBackground(rounded(FB_BG, 8));
        add(lg, logView, 8);

        // stop everything
        Button stopAll = button("⏹  Stop everything now", BTN_RED);
        stopAll.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Stop everything?")
                .setMessage("Stops the post being made now, any earnings check, and switches the schedule off. "
                        + "(If Share wasn't tapped yet, that item can be posted again later.)")
                .setPositiveButton("Stop everything", (d, w) -> stopAll())
                .setNegativeButton("Cancel", null).show());
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.bottomMargin = dp(10);
        content.addView(stopAll, sp);

        // advanced
        LinearLayout adv = card(content);
        adv.addView(titled("🧩 Advanced", null));
        Button notif = button("🔔  Notification access", BTN_SECONDARY);
        notif.setOnClickListener(v -> openNotificationSettings());
        add(adv, notif, 8);
        Button bat = button("🔋  Run in background (battery)", BTN_SECONDARY);
        bat.setOnClickListener(v -> openBattery());
        add(adv, bat, 8);
        Button appId = button("Facebook App ID (only if asked)", BTN_SECONDARY);
        appId.setOnClickListener(v -> editAppId());
        add(adv, appId, 8);
        Button link = button("Earnings page link", BTN_SECONDARY);
        link.setOnClickListener(v -> editEarningsLink());
        add(adv, link, 8);

        TextView about = text("Facebook Auto Post v" + versionName() + " · " + Device.buildName() + " · Android "
                + android.os.Build.VERSION.RELEASE + "\nby Digital Random", 12, GREY, false);
        about.setGravity(Gravity.CENTER);
        about.setPadding(0, dp(6), 0, 0);
        content.addView(about);
    }

    private String logText() {
        StringBuilder sb = new StringBuilder();
        List<String> l = Poster.log();
        for (int i = Math.max(0, l.size() - 80); i < l.size(); i++) sb.append(l.get(i)).append('\n');
        return sb.length() == 0 ? "(empty)" : sb.toString();
    }

    private void stopAll() {
        Context b = Target.base(this);
        Prefs.Config k = Prefs.load(b);
        k.running = false;
        Prefs.save(b, k);
        Scheduler.cancelAll(this);
        Poster p = Poster.get();
        if (p != null) p.stopAll();
        else Poster.logLine("⏹ All jobs stopped (schedule off)");
        toast("Everything stopped — the schedule is off");
        render();
    }

    private void askDeviceName(Runnable then) {
        EditText e = field(Device.name(this), "e.g. " + Device.exampleName());
        e.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        LinearLayout box = vbox();
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(e);
        new AlertDialog.Builder(this).setTitle("🏷 Name this " + Device.where())
                .setMessage("Shown on Home and in every report, so you can tell your devices apart.")
                .setView(box)
                .setPositiveButton("Save", (d, w) -> {
                    Device.setName(this, e.getText().toString());
                    if (then != null) then.run();
                    render();
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void editAppId() {
        Context fb = Target.wrap(this, Target.FB);
        Prefs.Config k = Prefs.load(fb);
        EditText e = field(k.appId, "Facebook App ID");
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        LinearLayout box = vbox();
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(e);
        new AlertDialog.Builder(this).setTitle("Facebook App ID")
                .setMessage("Only if Facebook asks for it when sharing to Reels. Leave empty otherwise.")
                .setView(box)
                .setPositiveButton("Save", (d, w) -> {
                    Prefs.Config kk = Prefs.load(fb);
                    kk.appId = e.getText().toString().trim();
                    Prefs.save(fb, kk);
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void editEarningsLink() {
        Context fb = Target.wrap(this, Target.FB);
        EditText e = field(Earnings.earningsLink(fb), "");
        LinearLayout box = vbox();
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(e);
        new AlertDialog.Builder(this).setTitle("Earnings page link")
                .setMessage("Optional — leave it as it is. FB Auto otherwise goes ☰ Menu → Dashboard → Monetization by itself.")
                .setView(box)
                .setPositiveButton("Save", (d, w) -> Earnings.setEarningsLink(fb, e.getText().toString()))
                .setNeutralButton("Reset", (d, w) -> Earnings.setEarningsLink(fb, "https://www.facebook.com/professional_dashboard/"))
                .setNegativeButton("Cancel", null).show();
    }

    // ---------- ✅ Setup checklist ----------

    /** Things that stop posting from working at all. */
    private int blockingProblems() {
        int n = 0;
        if (!Poster.isOn()) n++;
        if (!Device.languageOk()) n++;
        if (Device.emu() && !Device.portrait(this)) n++;
        if (!Device.emu() && secureLock()) n++;
        if (!Target.installed(this, Target.FB) && !Target.installed(this, Target.LITE)) n++;
        return n;
    }

    private boolean secureLock() {
        android.app.KeyguardManager km = (android.app.KeyguardManager) getSystemService(KEYGUARD_SERVICE);
        return km != null && km.isDeviceSecure();
    }

    private boolean batteryOk() {
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        return pm == null || pm.isIgnoringBatteryOptimizations(getPackageName());
    }

    private void setup() {
        LinearLayout head = vbox();
        head.setPadding(dp(4), dp(4), dp(4), dp(10));
        head.addView(text("Setup check", 22, FB_TEXT, true));
        head.addView(text("Each row turns green by itself. Fix the red ones, then tap Done.", 14, GREY, false));
        content.addView(head);

        String where = Device.where();
        String andr = "Android " + android.os.Build.VERSION.RELEASE;
        check(Device.languageOk(), "Language: " + (Device.languageOk() ? "English" : Device.languageName()),
                Device.languageOk() ? null : "FB Auto reads Facebook's English buttons. Set Android's language to English.",
                "Open language settings", () -> openSettings(Settings.ACTION_LOCALE_SETTINGS), true);
        if (Device.emu()) {
            check(Device.portrait(this), "Screen: " + (Device.portrait(this) ? "portrait phone" : "landscape / tablet"),
                    Device.portrait(this) ? null : "In " + Device.buildName() + "'s settings choose a phone (portrait) resolution, e.g. 720×1280 with DPI 320"
                            + ("LDPlayer".equals(Device.buildName()) ? " (Settings → Advanced → Resolution → Phone)" : "") + ", then restart it.",
                    null, null, true);
        }
        check(Device.androidOk(), andr, Device.androidOk() ? null : (Device.emu()
                        ? "Use an emulator with Android 11 or newer (e.g. LDPlayer 14, MuMu 12). On older Android some steps and Facebook Lite photos/videos may fail."
                        : "Android 11 or newer works best. Older Android: some steps may fail."), null, null, false);
        check(Poster.isOn(), "FB Auto can control Facebook", Poster.isOn() ? null
                        : "Accessibility → FB Auto → switch ON. After every update: switch it OFF and ON again.",
                "Fix it", () -> {
                    toast("Find \"" + getString(R.string.app_short) + "\" and switch it ON");
                    openSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS);
                }, true);
        boolean notif = notificationAccess();
        check(notif, "Sees Facebook's upload progress", notif ? null
                        : "Needed to know when an upload really finished. Switch FB Auto ON in Notification access.",
                "Fix it", this::openNotificationSettings, false);
        check(batteryOk(), "Runs in the background", batteryOk() ? null
                : "Let FB Auto run in the background so posts go out on time.", "Fix it", this::openBattery, false);
        if (!Device.emu()) {
            check(!secureLock(), "Screen lock: " + (secureLock() ? "PIN / pattern / fingerprint" : "none or swipe"),
                    secureLock() ? "Android doesn't let any app unlock a PIN. Set Screen lock to Swipe or None so posts run while the phone sleeps." : null,
                    "Open lock settings", () -> openSettings(Settings.ACTION_SECURITY_SETTINGS), true);
        }
        boolean fb = Target.installed(this, Target.FB), lite = Target.installed(this, Target.LITE);
        check(fb || lite, "Apps: " + (fb ? "📘 Facebook ✓" : "📘 Facebook —") + "   " + (lite ? "⚡ Lite ✓" : "⚡ Lite —"),
                fb || lite ? null : "Install Facebook and/or Facebook Lite and log in to your Page.", null, null, true);
        String dn = Device.name(this);
        check(!dn.isEmpty(), "Device name: " + (dn.isEmpty() ? "not set" : dn),
                dn.isEmpty() ? "Optional: name this " + where + " (e.g. " + Device.exampleName() + ") so reports are easy to tell apart." : null,
                "Set name", () -> askDeviceName(null), false);

        Button done = button(blockingProblems() == 0 ? "✓  Done" : "Continue anyway", blockingProblems() == 0 ? BTN_GREEN : BTN_SECONDARY);
        done.setMinHeight(dp(52));
        done.setOnClickListener(v -> {
            Device.setSetupDone(this);
            boolean noJobs = jobsSetUp().isEmpty();
            show(noJobs ? TAB_JOBS : TAB_HOME);
            if (noJobs) startActivity(new Intent(this, JobActivity.class));
            else Ads.askOnce(this);              // otherwise when this screen is back
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        content.addView(done, lp);
        TextView rs = text("A switch greyed out? Settings → Apps → " + getString(R.string.app_name)
                + " → ⋮ → Allow restricted settings, then try again.", 12, GREY, false);
        rs.setPadding(dp(4), dp(10), dp(4), 0);
        content.addView(rs);
    }

    /** One checklist row: ✅ / ❌ (or ⚠️ when not blocking), the explanation and a Fix button. */
    private void check(boolean ok, String title, String why, String fix, Runnable action, boolean blocking) {
        LinearLayout c = ok ? card(content) : tinted(content, blocking ? LIGHT_RED : LIGHT_ORANGE,
                blocking ? Color.rgb(244, 160, 170) : Color.rgb(255, 204, 128));
        c.addView(text((ok ? "✅  " : blocking ? "❌  " : "⚠️  ") + title, 15, FB_TEXT, true));
        if (!ok && why != null) {
            TextView w = text(why, 13, FB_TEXT, false);
            w.setPadding(0, dp(4), 0, 0);
            c.addView(w);
        }
        if (!ok && fix != null && action != null) {
            Button b = button(fix, BTN_PRIMARY);
            b.setOnClickListener(v -> action.run());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(8);
            c.addView(b, lp);
        }
    }

    private void openSettings(String action) {
        try {
            startActivity(new Intent(action));
        } catch (Exception e) {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    private void openBattery() {
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            openSettings(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
        }
    }

    private void openNotificationSettings() {
        toast("Find \"" + getString(R.string.app_short) + "\" and switch it ON");
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            try {
                Intent i = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS);
                i.putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                        new android.content.ComponentName(this, Uploads.class).flattenToString());
                startActivity(i);
                return;
            } catch (Exception ignored) {
            }
        }
        openSettings("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS");
    }

    /** Allowed in Settings, but Android hasn't started the watcher (happens after an update): ask it to. */
    private void rebindUploadsIfNeeded() {
        if (Uploads.isConnected() || !notificationAllowedInSettings()) return;
        try {
            android.service.notification.NotificationListenerService.requestRebind(
                    new android.content.ComponentName(this, Uploads.class));
        } catch (Exception ignored) {
        }
    }

    private boolean notificationAllowedInSettings() {
        String flat = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        if (flat == null) return false;
        android.content.ComponentName me = new android.content.ComponentName(this, Uploads.class);
        for (String part : flat.split(":")) {
            if (me.equals(android.content.ComponentName.unflattenFromString(part))) return true;
        }
        return false;
    }

    private boolean notificationAccess() {
        return Uploads.isConnected() || notificationAllowedInSettings();
    }

    // ---------- helpers ----------

    /** Both apps' recent results, newest first, each tagged with its app and type emoji. */
    private List<JSONObject> recentBoth() {
        List<JSONObject> all = new ArrayList<>();
        for (String a : Target.ALL) {
            JSONArray arr = Prefs.recent(Target.wrap(this, a));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                try {
                    o.put("app", Target.emoji(a));
                } catch (Exception ignored) {
                }
                all.add(o);
            }
        }
        all.sort((x, y) -> Long.compare(y.optLong("t"), x.optLong("t")));
        return all;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    static class ChartView extends View {
        private List<Earnings.Earning> data;
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);

        ChartView(Context c) {
            super(c);
            float d = c.getResources().getDisplayMetrics().density;
            line.setColor(FB_BLUE);
            line.setStrokeWidth(2.5f * d);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeJoin(Paint.Join.ROUND);
            fill.setColor(Color.argb(36, 24, 119, 242));
            dot.setColor(FB_BLUE);
            label.setColor(GREY);
            label.setTextSize(11 * d);
        }

        void setData(List<Earnings.Earning> d) {
            int from = Math.max(0, d.size() - 30);
            data = d.subList(from, d.size());
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            float d = getResources().getDisplayMetrics().density;
            float w = getWidth(), h = getHeight(), pad = 8 * d, bottom = h - 16 * d;
            if (data == null || data.size() < 2) {
                c.drawText("The chart appears after readings on 2 different days", pad, h / 2, label);
                return;
            }
            double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
            for (Earnings.Earning e : data) {
                min = Math.min(min, e.value);
                max = Math.max(max, e.value);
            }
            if (max - min < 0.01) {
                max += 1;
                min = Math.max(0, min - 1);
            }
            Path p = new Path(), area = new Path();
            int n = data.size();
            for (int i = 0; i < n; i++) {
                float x = pad + (w - 2 * pad) * i / (n - 1);
                float y = (float) (bottom - (bottom - pad) * (data.get(i).value - min) / (max - min));
                if (i == 0) {
                    p.moveTo(x, y);
                    area.moveTo(x, bottom);
                }
                p.lineTo(x, y);
                area.lineTo(x, y);
                if (i == n - 1) {
                    area.lineTo(x, bottom);
                    c.drawCircle(x, y, 4 * d, dot);
                }
            }
            area.close();
            c.drawPath(area, fill);
            c.drawPath(p, line);
            int f = DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_ABBREV_MONTH | DateUtils.FORMAT_NO_YEAR;
            c.drawText(DateUtils.formatDateTime(getContext(), data.get(0).time, f), pad, h - 2 * d, label);
            String end = DateUtils.formatDateTime(getContext(), data.get(n - 1).time, f);
            c.drawText(end, w - pad - label.measureText(end), h - 2 * d, label);
        }
    }
}

