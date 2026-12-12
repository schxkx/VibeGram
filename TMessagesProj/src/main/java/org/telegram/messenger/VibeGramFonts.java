package org.telegram.messenger;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;

/** Local, system-supplied font choices. No hidden Android APIs or downloaded font files. */
public final class VibeGramFonts {
    public static final String[] LABELS = {"Telegram / Standard", "Sans Serif", "Serif", "Monospace", "Sans Condensed"};
    private static final String[] FAMILIES = {"", "sans-serif", "serif", "monospace", "sans-serif-condensed"};
    private static volatile int cached = -1;
    private static Typeface normal, heavy;
    private static SharedPreferences prefs() { return ApplicationLoader.applicationContext.getSharedPreferences("vibegram_style", Context.MODE_PRIVATE); }
    public static int selected() { return ApplicationLoader.applicationContext == null ? 0 : Math.max(0, Math.min(FAMILIES.length-1, prefs().getInt("font",0))); }
    public static void select(int index) { if (index >= 0 && index < FAMILIES.length) prefs().edit().putInt("font",index).apply(); }
    private static synchronized void update() {
        int id = selected();
        if (id == cached) return;
        normal = id == 0 ? null : Typeface.create(FAMILIES[id], Typeface.NORMAL);
        heavy = id == 0 ? null : Typeface.create(FAMILIES[id], Typeface.BOLD);
        cached = id;
    }
    public static synchronized Typeface regular() { update(); return normal; }
    public static synchronized Typeface bold() { update(); return heavy; }
    private VibeGramFonts() {}
}
