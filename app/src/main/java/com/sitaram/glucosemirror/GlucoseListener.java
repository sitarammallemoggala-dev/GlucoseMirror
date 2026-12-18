package com.sitaram.glucosemirror;

import android.app.Notification;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.RemoteViews;
import android.widget.TextView;

import java.util.Locale;

/** Runs on YOUR phone: reads Vixaa's notification and uploads the value to Firebase. */
public class GlucoseListener extends NotificationListenerService {

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable scan = new Runnable() {
        @Override public void run() {
            scanActive();
            h.postDelayed(this, 60_000);   // re-check every minute
        }
    };

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        h.removeCallbacks(scan);
        h.post(scan);
    }

    @Override
    public void onListenerDisconnected() {
        super.onListenerDisconnected();
        h.removeCallbacks(scan);
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        try {
            handle(sbn, false);
        } catch (Throwable t) {
            Cfg.prefs(this).edit().putString(Cfg.LAST_PUSH, "Listener error: " + t).apply();
        }
    }

    private void scanActive() {
        try {
            StatusBarNotification[] arr = getActiveNotifications();
            if (arr != null) for (StatusBarNotification s : arr) handle(s, true);
        } catch (Throwable ignored) { }
    }

    private void handle(StatusBarNotification sbn, boolean fromScan) {
        SharedPreferences p = Cfg.prefs(this);
        String pkg = sbn.getPackageName();
        if (pkg.equals(getPackageName())) return;
        if (!fromScan) Cfg.rememberPackage(p, pkg);

        String target = p.getString(Cfg.PKG, "").trim();
        boolean match = target.isEmpty()
                ? pkg.toLowerCase(Locale.ROOT).contains("vixaa")
                : pkg.equals(target);
        if (!match) return;

        String raw = extractText(sbn.getNotification());
        p.edit().putString(Cfg.LAST_RAW, raw).putLong(Cfg.LAST_RAW_TIME, System.currentTimeMillis()).apply();

        String value = GlucoseParser.parse(raw);
        if (value == null) {
            p.edit().putString(Cfg.LAST_PUSH, "No glucose number found in: " + raw).apply();
            return;
        }
        String trend = GlucoseParser.trend(raw);
        String key = value + trend;
        String last = p.getString(Cfg.LAST_VALUE, "");
        long lastT = p.getLong(Cfg.LAST_PUSH_TIME, 0);
        long now = System.currentTimeMillis();

        if (key.equals(last)) {
            if (fromScan) return;                 // unchanged, don't fake a fresh timestamp
            if (now - lastT < 50_000) return;     // avoid flooding
        }
        p.edit().putString(Cfg.LAST_VALUE, key).putLong(Cfg.LAST_PUSH_TIME, now).apply();
        FirebaseClient.put(this, value, trend, raw, null);
    }

    @SuppressWarnings("deprecation")
    private String extractText(Notification n) {
        StringBuilder sb = new StringBuilder();
        Bundle ex = n.extras;
        if (ex != null) {
            add(sb, ex.getCharSequence(Notification.EXTRA_TITLE));
            add(sb, ex.getCharSequence(Notification.EXTRA_TEXT));
            add(sb, ex.getCharSequence(Notification.EXTRA_BIG_TEXT));
            add(sb, ex.getCharSequence(Notification.EXTRA_SUB_TEXT));
            add(sb, ex.getCharSequence(Notification.EXTRA_INFO_TEXT));
            add(sb, ex.getCharSequence(Notification.EXTRA_SUMMARY_TEXT));
        }
        add(sb, n.tickerText);
        // Some glucose apps draw a custom notification layout - read its TextViews too.
        if (GlucoseParser.parse(sb.toString()) == null) {
            addViews(sb, n.contentView);
            addViews(sb, n.bigContentView);
        }
        return sb.toString().replace('\n', ' ').trim();
    }

    private static void add(StringBuilder sb, CharSequence cs) {
        if (cs != null && cs.length() > 0) sb.append(cs).append("  ");
    }

    private void addViews(StringBuilder sb, RemoteViews rv) {
        if (rv == null) return;
        try {
            View v = rv.apply(getApplicationContext(), new FrameLayout(getApplicationContext()));
            collect(v, sb);
        } catch (Throwable ignored) { }
    }

    private static void collect(View v, StringBuilder sb) {
        if (v instanceof TextView) {
            add(sb, ((TextView) v).getText());
        } else if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), sb);
        }
    }
}
