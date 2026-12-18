package com.sitaram.glucosemirror;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import java.security.SecureRandom;
import java.util.LinkedHashSet;

/** Shared settings for both phones. */
public final class Cfg {
    public static final String PREFS = "cfg";
    public static final String URL = "db_url";
    public static final String CODE = "code";
    public static final String PKG = "pkg";
    public static final String AUTO_DISPLAY = "auto_display";
    public static final String DIM = "dim";
    public static final String LAST_RAW = "last_raw";
    public static final String LAST_RAW_TIME = "last_raw_time";
    public static final String LAST_PUSH = "last_push";
    public static final String LAST_VALUE = "last_value";
    public static final String LAST_PUSH_TIME = "last_push_time";
    public static final String SEEN_PKGS = "seen_pkgs";

    private Cfg() {}

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Builds https://xxx.firebaseio.com/glucose/<code>.json or returns null if not configured. */
    public static String endpoint(Context c) {
        SharedPreferences p = prefs(c);
        String url = p.getString(URL, "").trim();
        String code = p.getString(CODE, "").trim();
        if (url.isEmpty() || code.isEmpty()) return null;
        while (url.endsWith("/")) url = url.substring(0, url.length() - 1);
        if (!url.startsWith("http")) url = "https://" + url;
        return url + "/glucose/" + code + ".json";
    }

    public static String cleanCode(String s) {
        return s == null ? "" : s.trim().replaceAll("[^A-Za-z0-9_-]", "");
    }

    public static String randomCode() {
        String chars = "abcdefghjkmnpqrstuvwxyz23456789";
        SecureRandom r = new SecureRandom();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 16; i++) sb.append(chars.charAt(r.nextInt(chars.length())));
        return sb.toString();
    }

    /** Remembers the last few apps that posted notifications (helps find Vixaa's package name). */
    public static void rememberPackage(SharedPreferences p, String pkg) {
        String seen = p.getString(SEEN_PKGS, "");
        if (seen.startsWith(pkg + "\n") || seen.equals(pkg)) return;
        LinkedHashSet<String> set = new LinkedHashSet<>();
        set.add(pkg);
        for (String s : seen.split("\n")) {
            if (set.size() >= 10) break;
            if (!s.isEmpty()) set.add(s);
        }
        p.edit().putString(SEEN_PKGS, TextUtils.join("\n", set)).apply();
    }
}
