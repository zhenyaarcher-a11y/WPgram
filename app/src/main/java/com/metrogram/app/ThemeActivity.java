package com.metrogram.app;

import com.metrogram.app.ui.SwipeBackActivity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.ui.MetroCircleButton;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.ThemeManager;

public class ThemeActivity extends SwipeBackActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.applyWindowBars(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(ThemeManager.bgColor(this));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 8), ThemeManager.dp(this, 12), ThemeManager.dp(this, 8));
        MetroCircleButton back = new MetroCircleButton(this, MetroCircleButton.IconType.BACK);
        back.setOnClickListener(v -> finish());
        top.addView(back, new LinearLayout.LayoutParams(ThemeManager.dp(this, 32), ThemeManager.dp(this, 32)));
        TextView hdr = new TextView(this);
        hdr.setText(Strings.get(this, "theme").toUpperCase());
        hdr.setTextSize(17);
        hdr.setTextColor(ThemeManager.textColor(this));
        hdr.setPadding(ThemeManager.dp(this, 12), 0, 0, 0);
        top.addView(hdr);
        root.addView(top);

        ScrollView sv = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int p = ThemeManager.dp(this, 16);
        body.setPadding(p, p, p, p);

        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        Button darkBtn = new Button(this);
        darkBtn.setText(Strings.get(this, "theme_dark"));
        darkBtn.setBackgroundColor(0xFF222222);
        darkBtn.setTextColor(0xFFFFFFFF);
        darkBtn.setOnClickListener(v -> {
            ThemeManager.setThemeMode(this, "dark");
            ApiClient.getJson(this, "/set_theme_mode?mode=dark", null);
            recreate();
        });
        Button lightBtn = new Button(this);
        lightBtn.setText(Strings.get(this, "theme_light"));
        lightBtn.setBackgroundColor(0xFFE5E5E5);
        lightBtn.setTextColor(0xFF000000);
        lightBtn.setOnClickListener(v -> {
            ThemeManager.setThemeMode(this, "light");
            ApiClient.getJson(this, "/set_theme_mode?mode=light", null);
            recreate();
        });
        modeRow.addView(darkBtn, new LinearLayout.LayoutParams(0, -2, 1f));
        modeRow.addView(lightBtn, new LinearLayout.LayoutParams(0, -2, 1f));
        body.addView(modeRow);

        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(4);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(-1, -2);
        glp.topMargin = ThemeManager.dp(this, 18);
        int tileSz = ThemeManager.dp(this, 68);
        int m = ThemeManager.dp(this, 6);

        for (final String[] acc : ThemeManager.ACCENTS) {
            View tile = new View(this);
            tile.setBackgroundColor(Color.parseColor(acc[0]));
            GridLayout.LayoutParams tlp = new GridLayout.LayoutParams();
            tlp.width = tileSz;
            tlp.height = tileSz;
            tlp.setMargins(m, m, m, m);
            tile.setOnClickListener(v -> {
                ThemeManager.setAccent(this, acc[0], acc[1], acc[2]);
                ApiClient.getJson(this, "/set_theme?color=" + ApiClient.enc(acc[0]) + "&name=" + ApiClient.enc(acc[1]), null);
                finish();
            });
            grid.addView(tile, tlp);
        }
        body.addView(grid, glp);
        sv.addView(body);
        root.addView(sv);
        setContentView(root);
    }
}
