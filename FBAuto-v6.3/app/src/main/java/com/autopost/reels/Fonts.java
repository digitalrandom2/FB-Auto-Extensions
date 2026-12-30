package com.autopost.reels;

import android.content.Context;
import android.graphics.Typeface;
import android.os.Build;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/** The Digital Random fonts (res/font). Letters they lack, such as Khmer, Chinese and emoji, come from the phone. */
final class Fonts {
    private static Typeface sans, strong, display;

    /** Normal text. */
    static synchronized Typeface sans(Context c) {
        return sans != null ? sans : (sans = load(c, R.font.dr_sans_regular, "dr_sans_regular", Typeface.SANS_SERIF));
    }

    /** Buttons and other text that stands out. */
    static synchronized Typeface strong(Context c) {
        return strong != null ? strong : (strong = load(c, R.font.dr_sans_bold, "dr_sans_bold", Typeface.DEFAULT_BOLD));
    }

    /** Titles and big numbers. */
    static synchronized Typeface display(Context c) {
        return display != null ? display : (display = load(c, R.font.dr_display_semibold, "dr_display_semibold", Typeface.DEFAULT_BOLD));
    }

    private static Typeface load(Context c, int id, String name, Typeface instead) {
        try {
            if (Build.VERSION.SDK_INT >= 26) return c.getResources().getFont(id);
            // Older versions can only open a font from a file.
            File f = File.createTempFile(name, ".ttf", c.getCacheDir());
            try {
                try (InputStream in = c.getResources().openRawResource(id); OutputStream out = new FileOutputStream(f)) {
                    byte[] b = new byte[16384];
                    for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
                }
                return Typeface.createFromFile(f);
            } finally {
                f.delete(); // the open font keeps its data
            }
        } catch (Exception e) {
            return instead;
        }
    }
}
