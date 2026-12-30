package com.autopost.reels;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** The Facebook-style look shared by FB Auto's screens (no libraries: plain views built in code). */
abstract class BaseActivity extends Activity {

    static final int FB_BLUE = Color.rgb(24, 119, 242), FB_BLUE_DARK = Color.rgb(11, 95, 204),
            FB_BG = Color.rgb(240, 242, 245), FB_TEXT = Color.rgb(5, 5, 5), FB_DIVIDER = Color.rgb(228, 230, 235),
            FB_LIGHT_BLUE = Color.rgb(231, 243, 255), FB_GREEN = Color.rgb(66, 183, 42), FB_RED = Color.rgb(228, 30, 63),
            GREY = Color.rgb(101, 103, 107), DARK_GREEN = Color.rgb(30, 110, 40), ORANGE = Color.rgb(176, 96, 0),
            LIGHT_GREEN = Color.rgb(232, 245, 233), LIGHT_RED = Color.rgb(255, 235, 238), LIGHT_ORANGE = Color.rgb(255, 248, 225);
    static final int BTN_PRIMARY = 0, BTN_SECONDARY = 1, BTN_LIGHT = 2, BTN_GREEN = 3, BTN_RED = 4;

    int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    GradientDrawable outlined(int fill, int stroke, int radiusDp) {
        GradientDrawable g = rounded(fill, radiusDp);
        g.setStroke(dp(1), stroke);
        return g;
    }

    Drawable ripple(Drawable d) {
        return new RippleDrawable(ColorStateList.valueOf(Color.argb(40, 0, 0, 0)), d, null);
    }

    TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.1f);
        t.setTypeface(!bold ? Fonts.sans(this) : sp >= 18 ? Fonts.display(this) : Fonts.strong(this));
        return t;
    }

    Button button(String label, int style) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTypeface(Fonts.strong(this));
        b.setStateListAnimator(null);
        b.setMinHeight(dp(46));
        b.setPadding(dp(14), dp(8), dp(14), dp(8));
        int bg = style == BTN_PRIMARY ? FB_BLUE : style == BTN_LIGHT ? FB_LIGHT_BLUE : style == BTN_GREEN ? FB_GREEN
                : style == BTN_RED ? FB_RED : FB_DIVIDER;
        int fg = style == BTN_LIGHT ? FB_BLUE : style == BTN_SECONDARY ? FB_TEXT : Color.WHITE;
        b.setTextColor(fg);
        b.setBackground(ripple(rounded(bg, style == BTN_GREEN || style == BTN_RED || style == BTN_PRIMARY ? 24 : 10)));
        return b;
    }

    LinearLayout vbox() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    void add(LinearLayout parent, View v, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topDp);
        parent.addView(v, lp);
    }

    void addWeighted(LinearLayout row, View v, float weight, int leftDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight);
        lp.leftMargin = dp(leftDp);
        row.addView(v, lp);
    }

    /** A white rounded card. */
    LinearLayout card(LinearLayout parent) {
        LinearLayout c = vbox();
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        c.setBackground(outlined(Color.WHITE, FB_DIVIDER, 12));
        c.setElevation(dp(1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        parent.addView(c, lp);
        return c;
    }

    /** A tinted card (green / red / orange / blue banners). */
    LinearLayout tinted(LinearLayout parent, int fill, int stroke) {
        LinearLayout c = card(parent);
        c.setBackground(outlined(fill, stroke, 12));
        c.setElevation(0);
        return c;
    }

    /** Small grey caps label ("STATUS", "📘 FACEBOOK"). */
    TextView label(String s) {
        TextView t = text(s.toUpperCase(java.util.Locale.ROOT), 12, GREY, true);
        t.setLetterSpacing(0.04f);
        return t;
    }

    /** A title + grey subtitle block. */
    LinearLayout titled(String title, String sub) {
        LinearLayout l = vbox();
        l.addView(text(title, 16, FB_TEXT, true));
        if (sub != null && !sub.isEmpty()) {
            TextView s = text(sub, 13, GREY, false);
            s.setPadding(0, dp(2), 0, 0);
            l.addView(s);
        }
        return l;
    }

    Switch toggle(boolean on) {
        Switch s = new Switch(this);
        s.setTypeface(Fonts.sans(this));
        s.setChecked(on);
        s.setThumbTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{FB_GREEN, Color.rgb(250, 250, 250)}));
        s.setTrackTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{Color.rgb(160, 220, 150), Color.rgb(190, 192, 196)}));
        return s;
    }

    EditText field(String value, String hint) {
        EditText e = new EditText(this);
        e.setTypeface(Fonts.sans(this));
        e.setText(value);
        e.setHint(hint);
        e.setTextSize(16);
        e.setTextColor(FB_TEXT);
        e.setSingleLine(true);
        e.setBackground(outlined(FB_BG, FB_DIVIDER, 10));
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        return e;
    }

    // ---------- chips ----------

    interface Pick {
        void picked(int index);
    }

    /** A wrapping group of pill chips; one is selected. */
    Flow chips(String[] labels, int selected, Pick pick) {
        Flow f = new Flow(this, dp(6));
        List<TextView> all = new ArrayList<>();
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView c = text(labels[i], 14, FB_TEXT, true);
            c.setGravity(Gravity.CENTER);
            c.setPadding(dp(14), dp(9), dp(14), dp(9));
            all.add(c);
            c.setOnClickListener(v -> {
                for (int j = 0; j < all.size(); j++) styleChip(all.get(j), j == idx);
                pick.picked(idx);
            });
            styleChip(c, i == selected);
            f.addView(c);
        }
        return f;
    }

    void styleChip(TextView c, boolean on) {
        c.setBackground(ripple(on ? outlined(FB_BLUE, FB_BLUE, 20) : outlined(Color.WHITE, Color.rgb(204, 208, 213), 20)));
        c.setTextColor(on ? Color.WHITE : FB_TEXT);
    }

    /** A simple wrapping row (chips flow onto the next line when the screen is narrow). */
    static class Flow extends ViewGroup {
        private final int gap;

        Flow(Context c, int gap) {
            super(c);
            this.gap = gap;
        }

        @Override
        protected void onMeasure(int wSpec, int hSpec) {
            int max = MeasureSpec.getSize(wSpec);
            if (MeasureSpec.getMode(wSpec) == MeasureSpec.UNSPECIFIED) max = Integer.MAX_VALUE;
            int x = 0, y = 0, lineH = 0, widest = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View v = getChildAt(i);
                measureChild(v, MeasureSpec.makeMeasureSpec(max, MeasureSpec.AT_MOST), MeasureSpec.UNSPECIFIED);
                int w = v.getMeasuredWidth(), h = v.getMeasuredHeight();
                if (x > 0 && x + w > max) {
                    x = 0;
                    y += lineH + gap;
                    lineH = 0;
                }
                x += w + gap;
                widest = Math.max(widest, x - gap);
                lineH = Math.max(lineH, h);
            }
            int width = MeasureSpec.getMode(wSpec) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(wSpec) : Math.min(widest, max);
            setMeasuredDimension(width, y + lineH);
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int max = r - l, x = 0, y = 0, lineH = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View v = getChildAt(i);
                int w = v.getMeasuredWidth(), h = v.getMeasuredHeight();
                if (x > 0 && x + w > max) {
                    x = 0;
                    y += lineH + gap;
                    lineH = 0;
                }
                v.layout(x, y, x + w, y + h);
                x += w + gap;
                lineH = Math.max(lineH, h);
            }
        }
    }

    // ---------- small shared texts ----------

    String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "?";
        }
    }

    static String hhmm(java.util.Calendar n) {
        return Prefs.hhmm(n.get(java.util.Calendar.HOUR_OF_DAY) * 60 + n.get(java.util.Calendar.MINUTE));
    }

    /** "every 3 h", "every 30 min". */
    static String everyText(Prefs.TypeCfg x) {
        return "every " + x.every + (x.everyHours ? " h" : " min");
    }

    /** "TikTok link", "📁 Movies/MUO". */
    static String sourceText(Prefs.TypeCfg x) {
        if (x.isLink()) {
            String site = LinkText.site(x.link);
            return "🔗 " + (site.isEmpty() ? "Link" : site) + " · " + shortLink(x.link);
        }
        if (x.folder.isEmpty()) return "No folder yet";
        String f = x.folder.startsWith("/") ? x.folder
                : android.net.Uri.decode(String.valueOf(android.net.Uri.parse(x.folder).getLastPathSegment()));
        int colon = f.indexOf(':');
        if (colon >= 0 && !f.startsWith("/")) f = f.substring(colon + 1);
        return "📁 " + (f.isEmpty() ? "(phone storage)" : f);
    }

    static String shortLink(String link) {
        String l = LinkText.normalize(link).replaceFirst("^https?://(www\\.|m\\.)?", "");
        return l.length() > 40 ? l.substring(0, 40) + "…" : l;
    }
}
