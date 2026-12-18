package com.sitaram.glucosemirror;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Date;

/** Settings screen used on both phones. */
public class MainActivity extends Activity {

    private EditText urlEt, codeEt, pkgEt;
    private TextView statusTv;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable refresher = new Runnable() {
        @Override public void run() { refresh(); h.postDelayed(this, 3000); }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        SharedPreferences p = Cfg.prefs(this);
        if (p.getString(Cfg.CODE, "").isEmpty()) p.edit().putString(Cfg.CODE, Cfg.randomCode()).apply();

        if (p.getBoolean(Cfg.AUTO_DISPLAY, false)
                && !getIntent().getBooleanExtra("noauto", false)
                && Cfg.endpoint(this) != null) {
            startActivity(new Intent(this, DisplayActivity.class));
            finish();
            return;
        }

        int pad = dp(16);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(pad, pad, pad, pad);
        ScrollView sv = new ScrollView(this);
        sv.addView(l);
        setContentView(sv);

        l.addView(header("Settings (same on BOTH phones)"));
        l.addView(text("Install this same app on both phones and enter the SAME Firebase URL and pairing code."));
        l.addView(label("Firebase Realtime Database URL"));
        urlEt = edit(p.getString(Cfg.URL, ""), "https://your-project-default-rtdb.firebaseio.com");
        l.addView(urlEt);
        l.addView(label("Pairing code (type the same code on the other phone)"));
        codeEt = edit(p.getString(Cfg.CODE, ""), "pairing code");
        l.addView(codeEt);
        l.addView(label("Vixaa package name (leave EMPTY to auto-detect)"));
        pkgEt = edit(p.getString(Cfg.PKG, ""), "e.g. com.vixaa.xxxx");
        l.addView(pkgEt);
        l.addView(button("SAVE SETTINGS", v -> save(true)));

        l.addView(header("MY phone (sender - where Vixaa runs)"));
        l.addView(button("A. Android 13+: App info > \u22EE menu > Allow restricted settings",
                v -> open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())))));
        l.addView(button("B. Allow notification access",
                v -> open(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))));
        l.addView(button("C. Turn off battery optimisation",
                v -> open(new Intent("android.settings.IGNORE_BATTERY_OPTIMIZATION_SETTINGS"))));
        l.addView(button("D. Send TEST value (123)", v -> {
            save(false);
            FirebaseClient.put(this, "123", "\u2192", "TEST", (ok, msg) -> runOnUiThread(() -> {
                Toast.makeText(this, (ok ? "OK: " : "FAILED: ") + msg, Toast.LENGTH_LONG).show();
                refresh();
            }));
        }));
        statusTv = text("");
        statusTv.setTextIsSelectable(true);
        l.addView(statusTv);

        l.addView(header("OLD phone (bedroom display)"));
        CheckBox autoCb = new CheckBox(this);
        autoCb.setText("Open the big display automatically when this app starts");
        autoCb.setChecked(p.getBoolean(Cfg.AUTO_DISPLAY, false));
        autoCb.setOnCheckedChangeListener((c, on) ->
                Cfg.prefs(this).edit().putBoolean(Cfg.AUTO_DISPLAY, on).apply());
        l.addView(autoCb);
        l.addView(button("START BIG DISPLAY", v -> {
            save(false);
            startActivity(new Intent(this, DisplayActivity.class));
        }));

        TextView safety = text("Safety: convenience display only. Keep Vixaa's own alarms ON and "
                + "always use Vixaa / your meter for treatment decisions.");
        safety.setTextColor(Color.rgb(176, 28, 135));
        l.addView(safety);
    }

    @Override
    protected void onResume() {
        super.onResume();
        h.post(refresher);
    }

    @Override
    protected void onPause() {
        super.onPause();
        h.removeCallbacks(refresher);
    }

    private void save(boolean toast) {
        String code = Cfg.cleanCode(codeEt.getText().toString());
        codeEt.setText(code);
        Cfg.prefs(this).edit()
                .putString(Cfg.URL, urlEt.getText().toString().trim())
                .putString(Cfg.CODE, code)
                .putString(Cfg.PKG, pkgEt.getText().toString().trim())
                .apply();
        if (toast) Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show();
    }

    private void refresh() {
        if (statusTv == null) return;
        SharedPreferences p = Cfg.prefs(this);
        String flat = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        boolean access = flat != null && flat.contains(getPackageName());
        long t = p.getLong(Cfg.LAST_RAW_TIME, 0);
        StringBuilder sb = new StringBuilder();
        sb.append("Notification access: ").append(access ? "ON \u2714" : "OFF \u2718").append("\n\n");
        sb.append("Last Vixaa notification: ");
        if (t == 0) sb.append("none yet");
        else sb.append(DateFormat.getTimeFormat(this).format(new Date(t)))
                .append("\n\"").append(p.getString(Cfg.LAST_RAW, "")).append("\"");
        sb.append("\n\nLast upload: ").append(p.getString(Cfg.LAST_PUSH, "none yet"));
        sb.append("\n\nApps that recently posted notifications\n(long-press to copy Vixaa's name if auto-detect fails):\n")
                .append(p.getString(Cfg.SEEN_PKGS, "(none yet)"));
        statusTv.setText(sb);
    }

    private void open(Intent i) {
        try {
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, "Not available on this phone - find it in Settings", Toast.LENGTH_LONG).show();
        }
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private TextView header(String s) {
        TextView t = text(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(Color.rgb(88, 40, 115));
        t.setPadding(0, dp(20), 0, dp(6));
        return t;
    }

    private TextView label(String s) {
        TextView t = text(s);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(10), 0, 0);
        return t;
    }

    private TextView text(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        t.setPadding(0, dp(4), 0, dp(4));
        return t;
    }

    private EditText edit(String value, String hint) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setText(value);
        e.setHint(hint);
        return e;
    }

    private Button button(String s, View.OnClickListener l) {
        Button btn = new Button(this);
        btn.setText(s);
        btn.setAllCaps(false);
        btn.setOnClickListener(l);
        return btn;
    }
}
