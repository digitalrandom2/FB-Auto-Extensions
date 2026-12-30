package com.autopost.reels;

import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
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

import java.util.List;

/**
 * Sets up one posting job (an app × a type) in 4 short steps: ① app & type, ② where the items come from (a folder,
 * or a link for Reels), ③ when, ④ caption & after posting + summary. Editing a job opens step ② with every step
 * one tap away.
 */
public class JobActivity extends BaseActivity {

    static final String EXTRA_APP = "app", EXTRA_TYPE = "type";
    private static final int PICK_FOLDER = 71;
    private static final int STEP_APP = 0, STEP_SOURCE = 1, STEP_WHEN = 2, STEP_FINISH = 3;

    private String app = Target.FB, type = Prefs.REEL;
    private boolean editing;          // opened for an existing job
    private int step;
    private Prefs.Config k;           // the app's settings; k's plain fields = this job's type
    private LinearLayout body;
    private TextView titleView;
    private LinearLayout stepBars;
    private Button backBtn, nextBtn;
    private EditText linkEdit;
    private TextView linkResult;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        String a = getIntent().getStringExtra(EXTRA_APP), t = getIntent().getStringExtra(EXTRA_TYPE);
        editing = a != null && t != null;
        if (a != null) app = a;
        if (t != null) type = t;
        if (b != null) {
            app = b.getString("app", app);
            type = b.getString("type", type);
        }
        load();
        step = editing ? STEP_SOURCE : STEP_APP;
        if (b != null) step = b.getInt("step", step);
        build();
        show();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("app", app);
        out.putString("type", type);
        out.putInt("step", step);
    }

    private Context tc() {
        return Target.wrap(this, app);
    }

    private void load() {
        k = Prefs.load(tc());
        k.setType(type);
        if (!Prefs.REEL.equals(type)) k.source = Prefs.SRC_FOLDER;
    }

    private Prefs.TypeCfg job() {
        k.store();
        return k.types.get(type);
    }

    // ---------- frame ----------

    private void build() {
        try {
            getWindow().setStatusBarColor(FB_BLUE_DARK);
        } catch (Exception ignored) {
        }
        LinearLayout page = vbox();
        page.setBackgroundColor(FB_BG);
        LinearLayout bar = row();
        bar.setBackgroundColor(FB_BLUE);
        bar.setPadding(dp(8), dp(10), dp(16), dp(10));
        TextView close = text("✕", 20, Color.WHITE, true);
        close.setPadding(dp(10), dp(4), dp(14), dp(4));
        close.setOnClickListener(v -> finish());
        bar.addView(close);
        titleView = text("", 18, Color.WHITE, true);
        titleView.setSingleLine(true);
        bar.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        page.addView(bar);
        stepBars = row();
        stepBars.setPadding(dp(16), dp(10), dp(16), dp(4));
        page.addView(stepBars);
        ScrollView sv = new ScrollView(this);
        body = vbox();
        body.setPadding(dp(12), dp(8), dp(12), dp(24));
        sv.addView(body);
        page.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout foot = row();
        foot.setBackgroundColor(Color.WHITE);
        foot.setPadding(dp(12), dp(8), dp(12), dp(10));
        foot.setElevation(dp(4));
        backBtn = button("← Back", BTN_SECONDARY);
        nextBtn = button("Next →", BTN_PRIMARY);
        addWeighted(foot, backBtn, 1, 0);
        addWeighted(foot, nextBtn, 1.4f, 10);
        backBtn.setOnClickListener(v -> back());
        nextBtn.setOnClickListener(v -> next());
        page.addView(foot);
        setContentView(page);
    }

    private void show() {
        titleView.setText((editing ? "" : "New job · ") + Target.emoji(app) + " " + Target.name(app) + " · "
                + Prefs.typeEmoji(type) + " " + Prefs.typeName(type));
        stepBars.removeAllViews();
        String[] names = {"App", "Source", "When", "Finish"};
        for (int i = editing ? 1 : 0; i < 4; i++) {
            final int s = i;
            LinearLayout col = vbox();
            View bar = new View(this);
            bar.setBackground(rounded(i <= step ? FB_BLUE : FB_DIVIDER, 2));
            col.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(4)));
            TextView l = text(names[i], 11, i == step ? FB_BLUE : GREY, i == step);
            l.setGravity(Gravity.CENTER);
            l.setPadding(0, dp(3), 0, 0);
            col.addView(l);
            if (editing) col.setOnClickListener(v -> go(s));     // editing: every step one tap away
            addWeighted(stepBars, col, 1, i == (editing ? 1 : 0) ? 0 : 6);
        }
        body.removeAllViews();
        if (step == STEP_APP) stepApp();
        else if (step == STEP_SOURCE) stepSource();
        else if (step == STEP_WHEN) stepWhen();
        else stepFinish();
        backBtn.setText(step == (editing ? STEP_SOURCE : STEP_APP) ? "Cancel" : "← Back");
        nextBtn.setText(step == STEP_FINISH ? "✓  Save job" : editing ? "Next →" : "Next →");
        nextBtn.setBackground(ripple(rounded(step == STEP_FINISH ? FB_GREEN : FB_BLUE, 24)));
    }

    private void go(int s) {
        readLink();
        if (s > step && !valid()) return;
        step = s;
        show();
    }

    private void back() {
        readLink();
        if (step == (editing ? STEP_SOURCE : STEP_APP)) {
            finish();
            return;
        }
        step--;
        show();
    }

    private void next() {
        readLink();
        if (!valid()) return;
        if (step == STEP_FINISH) {
            save();
            return;
        }
        step++;
        show();
    }

    /** Can we leave this step? */
    private boolean valid() {
        if (step == STEP_APP) {
            if (!Target.installed(this, app)) {
                toast(Target.name(app) + " isn't installed on this " + Device.where() + " — install it first");
                return false;
            }
        }
        if (step == STEP_SOURCE) {
            if (k.isLink()) {
                if (LinkText.normalize(k.link).isEmpty()) {
                    toast("Paste your TikTok or YouTube link first");
                    return false;
                }
            } else if (k.folder.isEmpty()) {
                toast("Choose the folder first");
                return false;
            }
        }
        if (step == STEP_WHEN && Prefs.slots(k).isEmpty()) {
            toast("Choose a start time, e.g. 08:00");
            return false;
        }
        return true;
    }

    // ---------- ① app & type ----------

    private void stepApp() {
        body.addView(text("Which app posts it?", 17, FB_TEXT, true));
        for (String a : Target.ALL) {
            boolean inst = Target.installed(this, a);
            LinearLayout c = card(body);
            c.setBackground(ripple(outlined(a.equals(app) ? FB_LIGHT_BLUE : Color.WHITE, a.equals(app) ? FB_BLUE : FB_DIVIDER, 12)));
            c.addView(titled(Target.label(a), inst ? "Installed ✓" : "Not installed on this " + Device.where()));
            c.setOnClickListener(v -> {
                app = a;
                load();
                show();
            });
        }
        TextView q = text("What does it post?", 17, FB_TEXT, true);
        q.setPadding(0, dp(10), 0, dp(8));
        body.addView(q);
        String[] labels = {"🎬  Reels (videos)", "🖼  Photos", "📝  Text"};
        int sel = Prefs.IMAGE.equals(type) ? 1 : Prefs.TEXT.equals(type) ? 2 : 0;
        body.addView(chips(labels, sel, i -> {
            type = Prefs.TYPES[i];
            load();
            show();
        }));
        Prefs.TypeCfg x = job();
        if (x.isSetUp() && !x.folder.isEmpty()) {
            LinearLayout n = tinted(body, LIGHT_ORANGE, Color.rgb(255, 204, 128));
            n.setPadding(dp(14), dp(10), dp(14), dp(10));
            ((LinearLayout.LayoutParams) n.getLayoutParams()).topMargin = dp(12);
            n.addView(text("This job already exists (" + sourceText(x) + ") — you'll change it.", 13, FB_TEXT, false));
        }
    }

    // ---------- ② source ----------

    private void stepSource() {
        if (Prefs.REEL.equals(type)) {
            body.addView(text("Where do the videos come from?", 17, FB_TEXT, true));
            Flow f = chips(new String[]{"🔗  From a link", "📁  From a folder"}, k.isLink() ? 0 : 1, i -> {
                readLink();
                k.source = i == 0 ? Prefs.SRC_LINK : Prefs.SRC_FOLDER;
                if (k.isLink()) k.folder = LinkGrabber.folderFor(this, app);
                else if (k.folder.startsWith(LinkGrabber.folderFor(this, app))) k.folder = "";
                show();
            });
            f.setPadding(0, dp(8), 0, dp(10));
            body.addView(f);
        }
        if (k.isLink()) linkSource();
        else folderSource();
    }

    private void linkSource() {
        LinearLayout c = card(body);
        c.addView(titled("🔗 Your TikTok or YouTube link",
                "Your own profile or channel: FB Auto downloads each new video once, makes it ready for Reels and posts it on "
                        + "your schedule. One video's link works too."));
        linkEdit = field(k.link, "https://www.tiktok.com/@yourname");
        add(c, linkEdit, 10);
        LinearLayout r = row();
        Button paste = button("📋  Paste", BTN_LIGHT);
        Button test = button("Test link", BTN_SECONDARY);
        addWeighted(r, paste, 1, 0);
        addWeighted(r, test, 1, 8);
        add(c, r, 8);
        linkResult = text(LinkGrabber.lastText(this, app), 13, GREY, false);
        linkResult.setPadding(0, dp(8), 0, 0);
        c.addView(linkResult);
        paste.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            CharSequence s = cm.hasPrimaryClip() && cm.getPrimaryClip().getItemCount() > 0
                    ? cm.getPrimaryClip().getItemAt(0).coerceToText(this) : "";
            String l = LinkText.normalize(String.valueOf(s));
            if (l.isEmpty()) toast("No link copied — in TikTok/YouTube tap Share → Copy link");
            else linkEdit.setText(l);
        });
        test.setOnClickListener(v -> {
            readLink();
            linkResult.setTextColor(GREY);
            linkResult.setText("Testing… (the first time also prepares the downloader — up to a minute)");
            LinkGrabber.test(this, k.link, (ok, msg) -> {
                if (isFinishing()) return;
                linkResult.setTextColor(ok ? DARK_GREEN : FB_RED);
                linkResult.setText(msg);
            });
        });
        TextView hint = text("Examples:\n• TikTok: https://www.tiktok.com/@yourname\n• YouTube Shorts: https://www.youtube.com/@yourname/shorts\n"
                + "• YouTube videos: https://www.youtube.com/@yourname/videos", 12, GREY, false);
        hint.setPadding(0, dp(10), 0, 0);
        c.addView(hint);

        LinearLayout e = card(body);
        e.addView(titled("✂️ Make it ready for Reels", "Done to each video right after it's downloaded."));
        LinearLayout fr = row();
        fr.setPadding(0, dp(10), 0, dp(4));
        fr.addView(titled("Fit to 9:16 (full screen)", "Wide videos get a blurred background instead of black bars"),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Switch fit = toggle(k.fit916);
        fit.setOnCheckedChangeListener((b, on) -> k.fit916 = on);
        fr.addView(fit);
        e.addView(fr);
        TextView tl = text("Longest video", 14, FB_TEXT, true);
        tl.setPadding(0, dp(10), 0, dp(6));
        e.addView(tl);
        int[] secs = {60, 90, 180, 0};
        int sel = 1;
        for (int i = 0; i < secs.length; i++) if (secs[i] == k.maxSec) sel = i;
        e.addView(chips(new String[]{"1 min", "90 s", "3 min", "Full length"}, sel, i -> k.maxSec = secs[i]));
        TextView kl = text("Keep ready (downloaded ahead)", 14, FB_TEXT, true);
        kl.setPadding(0, dp(12), 0, dp(6));
        e.addView(kl);
        int kd = Math.max(1, Math.min(3, k.keepDays));
        e.addView(chips(new String[]{"1 day of posts", "2 days", "3 days"}, kd - 1, i -> k.keepDays = i + 1));
        TextView note = text("Longer videos are cut at that length. 90 s works on every Facebook account.", 12, GREY, false);
        note.setPadding(0, dp(8), 0, 0);
        e.addView(note);
    }

    private void readLink() {
        if (linkEdit != null && k.isLink() && step == STEP_SOURCE) {
            String n = LinkText.normalize(linkEdit.getText().toString());
            k.link = n.isEmpty() ? linkEdit.getText().toString().trim() : n;
        }
    }

    private void folderSource() {
        String what = Prefs.TEXT.equals(type) ? "texts (one .txt file per post)" : Prefs.IMAGE.equals(type) ? "photos" : "videos";
        LinearLayout c = card(body);
        c.addView(titled("📁 Folder with your " + what, Prefs.TEXT.equals(type) ? null
                : "Optional caption: a .txt with the same name (clip01.mp4 + clip01.txt)."));
        Prefs.TypeCfg x = job();
        TextView name = text(sourceText(x), 16, FB_TEXT, true);
        name.setPadding(0, dp(10), 0, 0);
        c.addView(name);
        if (!k.folder.isEmpty()) {
            List<Folder.Video> all = Folder.scan(tc(), k);
            int left = Folder.waiting(tc(), all).size();
            TextView n = text(left + " waiting to post · " + all.size() + " in the folder", 13, all.isEmpty() ? FB_RED : GREY, false);
            c.addView(n);
            String other = sharedWith();
            if (other != null) {
                LinearLayout w = tinted(body, LIGHT_ORANGE, Color.rgb(255, 204, 128));
                w.addView(text("⚠️ This folder is also used by " + other + ". The same items could be posted twice — "
                        + "use a separate folder for each job.", 13, FB_TEXT, false));
            }
            if (!Prefs.KEEP.equals(k.afterPost) && !Folder.canChange(tc(), k.folder)) {
                TextView pw = text("⚠️ FB Auto can't move/delete files here — choose the folder again to allow it.", 13, FB_RED, false);
                pw.setPadding(0, dp(6), 0, 0);
                c.addView(pw);
            }
        }
        Button choose = button(k.folder.isEmpty() ? "📁  Choose folder" : "📁  Choose another folder", BTN_LIGHT);
        choose.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            try {
                startActivityForResult(i, PICK_FOLDER);
            } catch (Exception e) {
                toast("This " + Device.where() + " has no folder picker");
            }
        });
        add(c, choose, 12);
        if (Device.emu()) {
            TextView t = text(Device.buildName() + ": videos copied from the PC usually land in Pictures, Movies or Download.", 12, GREY, false);
            t.setPadding(0, dp(8), 0, 0);
            c.addView(t);
        }
    }

    /** Another job (any app/type) with the same folder, e.g. "⚡ Facebook Lite · 🎬 Reels"; null if none. */
    private String sharedWith() {
        for (String a : Target.ALL) {
            Prefs.Config o = a.equals(app) ? k : Prefs.load(Target.wrap(this, a));
            o.store();
            for (String t : Prefs.TYPES) {
                if (a.equals(app) && t.equals(type)) continue;
                Prefs.TypeCfg x = o.types.get(t);
                if (!x.isLink() && x.enabled && !x.folder.isEmpty() && x.folder.equals(k.folder))
                    return Target.label(a) + " · " + Prefs.typeEmoji(t) + " " + Prefs.typeName(t);
            }
        }
        return null;
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != PICK_FOLDER || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri tree = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(tree,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        } catch (Exception ignored) {
        }
        k.source = Prefs.SRC_FOLDER;
        k.folder = tree.toString();
        show();
    }

    // ---------- ③ when ----------

    private void stepWhen() {
        LinearLayout c = card(body);
        c.addView(text("Posts per day", 16, FB_TEXT, true));
        int[] per = {1, 2, 3, 4, 6, 8, 12};
        int sel = -1;
        for (int i = 0; i < per.length; i++) if (per[i] == k.perDay) sel = i;
        String[] pl = new String[per.length + 1];
        for (int i = 0; i < per.length; i++) pl[i] = String.valueOf(per[i]);
        pl[per.length] = sel < 0 ? k.perDay + " ✎" : "Other…";
        Flow f1 = chips(pl, sel < 0 ? per.length : sel, i -> {
            if (i < per.length) {
                k.perDay = per[i];
                show();
            } else {
                askNumber("Posts per day", k.perDay, 1, 48, v -> {
                    k.perDay = v;
                    show();
                });
            }
        });
        f1.setPadding(0, dp(8), 0, 0);
        c.addView(f1);

        TextView st = text("First post each day", 16, FB_TEXT, true);
        st.setPadding(0, dp(16), 0, dp(8));
        c.addView(st);
        Button time = button("🕗  " + (Prefs.parseTime(k.startTime) < 0 ? "08:00" : Prefs.hhmm(Prefs.parseTime(k.startTime))), BTN_LIGHT);
        time.setOnClickListener(v -> {
            int m = Prefs.parseTime(k.startTime);
            if (m < 0) m = 8 * 60;
            new TimePickerDialog(this, (tp, h, mi) -> {
                k.startTime = String.format(java.util.Locale.US, "%02d:%02d", h, mi);
                show();
            }, m / 60, m % 60, true).show();
        });
        c.addView(time, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView ev = text("Then one post every", 16, FB_TEXT, true);
        ev.setPadding(0, dp(16), 0, dp(8));
        c.addView(ev);
        int[] mins = {30, 60, 120, 180, 240, 360};
        String[] el = {"30 min", "1 h", "2 h", "3 h", "4 h", "6 h", "Other…"};
        int cur = k.everyMinutes(), es = -1;
        for (int i = 0; i < mins.length; i++) if (mins[i] == cur) es = i;
        if (es < 0) el[6] = (k.everyHours ? k.every + " h" : k.every + " min") + " ✎";
        c.addView(chips(el, es < 0 ? 6 : es, i -> {
            if (i < mins.length) {
                setEvery(mins[i]);
                show();
            } else {
                askNumber("Minutes between posts", k.everyMinutes(), 5, 24 * 60, v -> {
                    setEvery(v);
                    show();
                });
            }
        }));

        List<Integer> s = Prefs.slots(k);
        LinearLayout t = tinted(body, FB_LIGHT_BLUE, Color.rgb(185, 212, 251));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.size(); i++) {
            if (i == 10 && s.size() > 11) {
                sb.append(" … ").append(Prefs.hhmm(s.get(s.size() - 1)));
                break;
            }
            sb.append(i == 0 ? "" : " · ").append(Prefs.hhmm(s.get(i)));
        }
        t.addView(text("Posts every day at", 13, GREY, true));
        TextView times = text(s.isEmpty() ? "—" : sb.toString(), 15, FB_BLUE_DARK, true);
        times.setPadding(0, dp(4), 0, 0);
        t.addView(times);
        if (!s.isEmpty() && s.size() < k.perDay) {
            TextView w = text("⚠️ Only " + s.size() + " of " + k.perDay + " fit before midnight — start earlier or post more often.",
                    13, ORANGE, false);
            w.setPadding(0, dp(6), 0, 0);
            t.addView(w);
        }
    }

    private void setEvery(int minutes) {
        if (minutes % 60 == 0) {
            k.every = minutes / 60;
            k.everyHours = true;
        } else {
            k.every = minutes;
            k.everyHours = false;
        }
    }

    interface Num {
        void value(int v);
    }

    private void askNumber(String title, int value, int min, int max, Num done) {
        EditText e = field(String.valueOf(value), "");
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setGravity(Gravity.CENTER);
        LinearLayout box = vbox();
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(e);
        new AlertDialog.Builder(this).setTitle(title).setView(box)
                .setPositiveButton("OK", (d, w) -> {
                    try {
                        int v = Integer.parseInt(e.getText().toString().trim());
                        done.value(Math.max(min, Math.min(max, v)));
                    } catch (Exception ignored) {
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }

    // ---------- ④ caption, after posting, summary ----------

    private void stepFinish() {
        if (Prefs.TEXT.equals(type)) {
            LinearLayout c = card(body);
            c.addView(titled("🎨 Text background", "Facebook only allows coloured backgrounds for short texts (about 130 characters)."));
            int sel = Prefs.BG_OFF.equals(k.textBg) ? 2 : Prefs.BG_NUMBER.equals(k.textBg) ? 1 : 0;
            Flow f = chips(new String[]{"Random colour", "Always #" + k.bgNumber + " ✎", "None"}, sel, i -> {
                if (i == 0) k.textBg = Prefs.BG_RANDOM;
                else if (i == 2) k.textBg = Prefs.BG_OFF;
                else askNumber("Background number (1 = Facebook's first)", k.bgNumber, 1, 30, v -> {
                    k.bgNumber = v;
                    k.textBg = Prefs.BG_NUMBER;
                    show();
                });
            });
            f.setPadding(0, dp(10), 0, 0);
            c.addView(f);
        } else if (k.isLink()) {
            LinearLayout c = card(body);
            c.addView(titled("✏️ Caption", "Each post uses the video's own text from " + (LinkText.site(k.link).isEmpty()
                    ? "the link" : LinkText.site(k.link)) + " (title / description with its hashtags)."));
        } else {
            LinearLayout c = card(body);
            c.addView(titled("✏️ Caption", "A leading number like \"0123.\" is removed automatically."));
            Flow f = chips(new String[]{"From the .txt file", "The file name"}, k.captionFromTxt ? 0 : 1,
                    i -> k.captionFromTxt = i == 0);
            f.setPadding(0, dp(10), 0, 0);
            c.addView(f);
        }

        if (k.isLink()) {
            k.afterPost = Prefs.DELETE;           // downloaded copies: removed once posted (never re-downloaded)
        } else {
            LinearLayout a = card(body);
            a.addView(titled("📦 After posting", "What happens to the file once it's on Facebook."));
            int sel = Prefs.DELETE.equals(k.afterPost) ? 1 : Prefs.KEEP.equals(k.afterPost) ? 2 : 0;
            Flow f = chips(new String[]{"Move to \"Posted\"", "Delete it", "Keep (repeat when all done)"}, sel, i -> {
                if (i == 1 && !Prefs.DELETE.equals(k.afterPost)) {
                    new AlertDialog.Builder(this).setTitle("Delete files after posting?")
                            .setMessage("Each file (and its .txt) is deleted from this " + Device.where()
                                    + " after it is posted. This can't be undone.")
                            .setPositiveButton("Yes, delete", (d, w) -> k.afterPost = Prefs.DELETE)
                            .setNegativeButton("Cancel", (d, w) -> show())
                            .setCancelable(false).show();
                } else {
                    k.afterPost = i == 0 ? Prefs.MOVE : i == 2 ? Prefs.KEEP : Prefs.DELETE;
                }
            });
            f.setPadding(0, dp(10), 0, 0);
            a.addView(f);
        }

        // summary
        LinearLayout s = tinted(body, LIGHT_GREEN, Color.rgb(165, 214, 167));
        s.addView(text("Summary", 13, DARK_GREEN, true));
        List<Integer> sl = Prefs.slots(k);
        StringBuilder sum = new StringBuilder();
        sum.append(Target.label(app)).append(" · ").append(Prefs.typeEmoji(type)).append(' ').append(Prefs.typeName(type)).append('\n');
        sum.append(sourceText(job())).append('\n');
        sum.append(Math.min(k.perDay, sl.size())).append(" a day");
        if (!sl.isEmpty()) sum.append(", ").append(Prefs.hhmm(sl.get(0))).append(sl.size() > 1 ? "–" + Prefs.hhmm(sl.get(sl.size() - 1)) : "");
        if (k.isLink()) {
            sum.append("\n").append(k.fit916 ? "Fit 9:16" : "As it is").append(" · ")
                    .append(k.maxSec > 0 ? "max " + (k.maxSec % 60 == 0 ? k.maxSec / 60 + " min" : k.maxSec + " s") : "full length")
                    .append(" · ").append(LinkText.wantReady(k.perDay, k.keepDays)).append(" kept ready");
        } else if (!k.folder.isEmpty()) {
            int left = Folder.waiting(tc(), Folder.scan(tc(), k)).size();
            int perDay = Math.max(1, Math.min(k.perDay, sl.size()));
            sum.append("\n").append(left).append(" waiting");
            if (!Prefs.KEEP.equals(k.afterPost)) sum.append(" · lasts about ").append(Math.max(1, (left + perDay - 1) / perDay)).append(" days");
        }
        TextView st = text(sum.toString(), 14, FB_TEXT, false);
        st.setPadding(0, dp(4), 0, 0);
        s.addView(st);

        LinearLayout on = card(body);
        LinearLayout r = row();
        r.addView(titled("Job is on", "Off = kept, but not posted by the schedule"),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Switch sw = toggle(k.enabled || !editing);
        if (!editing) k.enabled = true;
        sw.setOnCheckedChangeListener((b, v) -> k.enabled = v);
        r.addView(sw);
        on.addView(r);

        if (editing) {
            Button del = button("🗑  Remove this job", BTN_SECONDARY);
            del.setTextColor(FB_RED);
            del.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle("Remove this job?")
                    .setMessage("The schedule stops posting " + Prefs.typeName(type) + " to " + Target.name(app)
                            + ". Your files stay where they are.")
                    .setPositiveButton("Remove", (d, w) -> remove())
                    .setNegativeButton("Cancel", null).show());
            add(body, del, 6);
        }
    }

    private void save() {
        if (k.isLink()) {
            k.link = LinkText.normalize(k.link).isEmpty() ? k.link : LinkText.normalize(k.link);
            k.folder = LinkGrabber.folderFor(this, app);
            k.afterPost = Prefs.DELETE;
        }
        Prefs.save(tc(), k);
        Scheduler.reschedule(this);
        LinkGrabber.arm(this);
        Poster.logLine("💾 " + Target.tag(app) + "Job saved: " + Prefs.typeName(type) + " · " + sourceText(job())
                + " · " + k.perDay + "/day from " + k.startTime + (k.enabled ? "" : " (off)"));
        if (k.isLink() && k.enabled) {
            LinkGrabber.checkNow(this, app, true);   // get the first videos ready now
            toast("Saved — getting the first videos from your link now");
        } else {
            toast("Saved");
        }
        finish();
    }

    private void remove() {
        k.enabled = false;
        k.folder = "";
        k.link = "";
        k.source = Prefs.SRC_FOLDER;
        Prefs.save(tc(), k);
        Scheduler.reschedule(this);
        LinkGrabber.arm(this);
        Poster.logLine("🗑 " + Target.tag(app) + "Job removed: " + Prefs.typeName(type));
        toast("Removed");
        finish();
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }
}
