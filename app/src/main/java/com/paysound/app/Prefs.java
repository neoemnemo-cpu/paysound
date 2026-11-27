package com.paysound.app;

import android.content.Context;
import android.content.SharedPreferences;

final class Prefs {
    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences("paysound", Context.MODE_PRIVATE);
    }
    static boolean enabled(Context c)   { return p(c).getBoolean("enabled", true); }
    static boolean malayalam(Context c) { return p(c).getBoolean("malayalam", true); }
    static boolean others(Context c)    { return p(c).getBoolean("others", true); }
    static boolean bank(Context c)      { return p(c).getBoolean("bank", true); }
    static String last(Context c)       { return p(c).getString("last", ""); }
    static void set(Context c, String k, boolean v) { p(c).edit().putBoolean(k, v).apply(); }
    static void setLast(Context c, String v)        { p(c).edit().putString("last", v).apply(); }
}
