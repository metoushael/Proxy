package com.fatkey.proxyshare.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;
import java.security.SecureRandom;

public final class Credentials {
    public static final String USER = "proxy";

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("proxy", Context.MODE_PRIVATE);
    }

    public static String password(Context c) {
        String p = prefs(c).getString("password", null);
        if (p == null) {
            String abc = "abcdefghjkmnpqrstuvwxyz23456789";
            SecureRandom r = new SecureRandom();
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < 8; i++) b.append(abc.charAt(r.nextInt(abc.length())));
            p = b.toString();
            prefs(c).edit().putString("password", p).apply();
        }
        return p;
    }

    public static boolean enabled(Context c) { return prefs(c).getBoolean("auth", true); }

    public static void setEnabled(Context c, boolean on) { prefs(c).edit().putBoolean("auth", on).apply(); }

    public static String header(Context c) {
        if (!enabled(c)) return null;
        return "Basic " + Base64.encodeToString((USER + ":" + password(c)).getBytes(), Base64.NO_WRAP);
    }
}
