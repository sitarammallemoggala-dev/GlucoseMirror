package com.sitaram.glucosemirror;

import android.content.Context;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Tiny Firebase Realtime Database REST client (no Google SDK / google-services.json needed). */
public final class FirebaseClient {

    public interface Callback { void done(boolean ok, String msg); }

    private FirebaseClient() {}

    public static void put(final Context ctx, final String value, final String trend,
                           final String raw, final Callback cb) {
        final String endpoint = Cfg.endpoint(ctx);
        if (endpoint == null) {
            if (cb != null) cb.done(false, "Set Firebase URL and pairing code first");
            return;
        }
        new Thread(() -> {
            boolean ok = false;
            String msg;
            HttpURLConnection c = null;
            try {
                JSONObject o = new JSONObject();
                o.put("value", value);
                o.put("trend", trend);
                o.put("raw", raw.length() > 200 ? raw.substring(0, 200) : raw);
                o.put("phoneTime", System.currentTimeMillis());
                JSONObject ts = new JSONObject();
                ts.put(".sv", "timestamp");
                o.put("time", ts);

                c = (HttpURLConnection) new URL(endpoint).openConnection();
                c.setRequestMethod("PUT");
                c.setDoOutput(true);
                c.setConnectTimeout(15000);
                c.setReadTimeout(15000);
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                OutputStream os = c.getOutputStream();
                os.write(o.toString().getBytes("UTF-8"));
                os.close();
                int code = c.getResponseCode();
                ok = code >= 200 && code < 300;
                msg = ok ? "Sent " + value + " " + trend : "HTTP " + code + " " + readErr(c);
            } catch (Exception e) {
                msg = "Error: " + e.getMessage();
            } finally {
                if (c != null) c.disconnect();
            }
            String stamp = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
            Cfg.prefs(ctx).edit().putString(Cfg.LAST_PUSH, stamp + "  " + msg).apply();
            if (cb != null) cb.done(ok, msg);
        }).start();
    }

    /** Returns the latest reading (adds "_offset" = server clock - phone clock), or null if none. */
    public static JSONObject get(Context ctx) throws Exception {
        String endpoint = Cfg.endpoint(ctx);
        if (endpoint == null) throw new IllegalStateException("Long-press screen > set Firebase URL + code");
        HttpURLConnection c = (HttpURLConnection) new URL(endpoint).openConnection();
        try {
            c.setConnectTimeout(15000);
            c.setReadTimeout(15000);
            c.setUseCaches(false);
            int code = c.getResponseCode();
            if (code < 200 || code >= 300) throw new IllegalStateException("HTTP " + code + " " + readErr(c));
            long serverNow = c.getHeaderFieldDate("Date", 0);
            String body = readAll(c.getInputStream()).trim();
            if (body.isEmpty() || body.equals("null")) return null;
            JSONObject o = new JSONObject(body);
            o.put("_offset", serverNow > 0 ? serverNow - System.currentTimeMillis() : 0);
            return o;
        } finally {
            c.disconnect();
        }
    }

    static String readAll(InputStream in) throws IOException {
        BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = r.readLine()) != null) sb.append(line);
        r.close();
        return sb.toString();
    }

    static String readErr(HttpURLConnection c) {
        try {
            InputStream e = c.getErrorStream();
            return e == null ? "" : readAll(e);
        } catch (Exception ex) {
            return "";
        }
    }
}
