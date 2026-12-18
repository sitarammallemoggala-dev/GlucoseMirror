package com.sitaram.glucosemirror;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.Date;

/** Runs on the OLD phone: full-screen, always-on glucose display. */
public class DisplayActivity extends Activity {

    private static final int RED = Color.rgb(255, 70, 70);
    private static final int ORANGE = Color.rgb(255, 170, 0);
    private static final int GREEN = Color.rgb(80, 220, 110);

    private TextView clockTv, valueTv, agoTv;
    private final Handler h = new Handler(Looper.getMainLooper());
    private String value = null, trend = "", error = null;
    private long readingTime = 0, offset = 0;

    private final Runnable fetchLoop = new Runnable() {
        @Override public void run() { fetch(); h.postDelayed(this, 30_000); }
    };
    private final Runnable tick = new Runnable() {
        @Override public void run() { render(); h.postDelayed(this, 10_000); }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.BLACK);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        clockTv = tv(30, Color.GRAY);
        valueTv = tv(120, Color.WHITE);
        valueTv.setTypeface(Typeface.DEFAULT_BOLD);
        valueTv.setMaxLines(1);
        valueTv.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        if (Build.VERSION.SDK_INT >= 26) {
            valueTv.setAutoSizeTextTypeUniformWithConfiguration(40, 400, 4, TypedValue.COMPLEX_UNIT_SP);
        }
        agoTv = tv(30, Color.LTGRAY);
        TextView hint = tv(13, Color.DKGRAY);
        hint.setText("Tap = dim / bright     Long-press = settings");

        root.addView(clockTv);
        root.addView(valueTv);
        root.addView(agoTv);
        root.addView(hint);
        root.setOnClickListener(v -> toggleDim());
        root.setOnLongClickListener(v -> {
            startActivity(new Intent(this, MainActivity.class).putExtra("noauto", true));
            finish();
            return true;
        });
        setContentView(root);

        valueTv.setText("--");
        agoTv.setText("Connecting...");
        applyDim(Cfg.prefs(this).getBoolean(Cfg.DIM, false));
    }

    private TextView tv(float sp, int color) {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        t.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return t;
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideBars();
        h.post(fetchLoop);
        h.post(tick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        h.removeCallbacks(fetchLoop);
        h.removeCallbacks(tick);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideBars();
    }

    @SuppressWarnings("deprecation")
    private void hideBars() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    private void toggleDim() {
        boolean dim = !Cfg.prefs(this).getBoolean(Cfg.DIM, false);
        Cfg.prefs(this).edit().putBoolean(Cfg.DIM, dim).apply();
        applyDim(dim);
    }

    private void applyDim(boolean dim) {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = dim ? 0.02f : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        getWindow().setAttributes(lp);
    }

    private void fetch() {
        new Thread(() -> {
            try {
                final JSONObject o = FirebaseClient.get(this);
                runOnUiThread(() -> {
                    error = null;
                    if (o != null) {
                        value = o.optString("value", "--");
                        trend = o.optString("trend", "");
                        readingTime = o.optLong("time", 0);
                        offset = o.optLong("_offset", 0);
                    }
                    render();
                });
            } catch (Exception e) {
                final String m = e.getMessage() == null ? e.toString() : e.getMessage();
                runOnUiThread(() -> { error = m; render(); });
            }
        }).start();
    }

    private void render() {
        clockTv.setText(DateFormat.getTimeFormat(this).format(new Date()));
        if (value == null) {
            valueTv.setText("--");
            valueTv.setTextColor(Color.GRAY);
            agoTv.setText(error != null ? "Connection problem: " + error : "Waiting for first reading...");
            agoTv.setTextColor(ORANGE);
            return;
        }
        long mins = readingTime > 0
                ? Math.max(0, (System.currentTimeMillis() + offset - readingTime) / 60_000) : -1;
        boolean stale = mins < 0 || mins >= 10;

        valueTv.setText(trend.isEmpty() ? value : value + " " + trend);
        valueTv.setTextColor(stale ? Color.GRAY : colorFor(value));

        String ago = mins < 0 ? "" : (mins == 0 ? "just now" : mins + " min ago");
        if (stale) ago = "NO NEW DATA - last reading " + ago;
        if (error != null) ago += "  (offline)";
        agoTv.setText(ago);
        agoTv.setTextColor(stale || error != null ? ORANGE : Color.LTGRAY);
    }

    static int colorFor(String v) {
        if ("LO".equals(v) || "HI".equals(v)) return RED;
        try {
            double d = Double.parseDouble(v);
            if (v.contains(".")) d = d * 18.0;   // mmol/L -> mg/dL
            if (d < 70 || d > 250) return RED;
            if (d > 180) return ORANGE;
            return GREEN;
        } catch (Exception e) {
            return Color.WHITE;
        }
    }
}
