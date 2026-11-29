package com.metrogram.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.net.LocalServerManager;
import com.metrogram.app.ui.Win10DotsLoaderView;
import com.metrogram.app.util.ThemeManager;

public class SplashActivity extends Activity {
    private long startMs;
    private boolean finished = false;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.applyWindowBars(this);
        startMs = System.currentTimeMillis();

        RelativeLayout root = new RelativeLayout(this);
        root.setBackgroundColor(ThemeManager.bgColor(this));

        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView logo = new TextView(this);
        logo.setText("WPGRAM");
        logo.setTextSize(32);
        logo.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        if (android.os.Build.VERSION.SDK_INT >= 21) logo.setLetterSpacing(0.12f);
        logo.setTextColor(ThemeManager.textColor(this));
        logo.setGravity(Gravity.CENTER);

        Win10DotsLoaderView dots = new Win10DotsLoaderView(this);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ThemeManager.dp(this, 240), ThemeManager.dp(this, 28));
        dlp.topMargin = ThemeManager.dp(this, 16);

        center.addView(logo);
        center.addView(dots, dlp);

        RelativeLayout.LayoutParams clp = new RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.WRAP_CONTENT, RelativeLayout.LayoutParams.WRAP_CONTENT);
        clp.addRule(RelativeLayout.CENTER_IN_PARENT);
        root.addView(center, clp);
        setContentView(root);

        LocalServerManager.ensureStarted(this);
        handler.postDelayed(this::checkAuthLoop, 400);
        handler.postDelayed(() -> routeNext(false, "account"), 7000);
    }

    private void checkAuthLoop() {
        if (finished) return;
        ApiClient.getJson(this, "/check_auth", (code, json, err) -> {
            if (finished) return;
            if (code == 200 && json != null) {
                boolean auth = json.optBoolean("authorized", false);
                boolean botReady = json.optBoolean("bot_ready", false);
                boolean checked = json.optBoolean("auth_checked", true);
                String mode = json.optString("mode", "account");
                if (auth || ("bot".equals(mode) && botReady)) {
                    routeNext(true, mode);
                    return;
                }
                if (!checked && (System.currentTimeMillis() - startMs) < 5000) {
                    handler.postDelayed(this::checkAuthLoop, 350);
                    return;
                }
                routeNext(false, mode);
            } else if ((System.currentTimeMillis() - startMs) < 5500) {
                handler.postDelayed(this::checkAuthLoop, 400);
            } else {
                routeNext(false, "account");
            }
        });
    }

    private void routeNext(final boolean authorized, final String mode) {
        if (finished) return;
        long elapsed = System.currentTimeMillis() - startMs;
        long remain = 2000 - elapsed;
        if (remain > 0) {
            handler.postDelayed(() -> routeNext(authorized, mode), remain);
            return;
        }
        finished = true;
        Intent it;
        if (authorized) {
            it = new Intent(this, MainActivity.class);
            it.putExtra("mode", mode);
        } else if (!ThemeManager.isLangChosen(this)) {
            it = new Intent(this, WelcomeLangActivity.class);
            it.putExtra("mode", mode);
        } else {
            it = new Intent(this, AuthActivity.class);
            it.putExtra("mode", mode);
        }
        startActivity(it);
        finish();
        overridePendingTransition(0, 0);
    }
}
