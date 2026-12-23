package com.metrogram.app;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.ui.ColorWheelView;
import com.metrogram.app.ui.MetroCircleButton;
import com.metrogram.app.ui.MetroGlyphView;
import com.metrogram.app.ui.SwipeBackActivity;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.ThemeManager;
import java.util.Locale;

public class AccentPickerActivity extends SwipeBackActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.applyWindowBars(this);

        boolean en = Strings.isEn(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(ThemeManager.bgColor(this));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 10), ThemeManager.dp(this, 12), ThemeManager.dp(this, 8));
        MetroCircleButton back = new MetroCircleButton(this, MetroCircleButton.IconType.BACK);
        back.setOnClickListener(v -> finish());
        top.addView(back, new LinearLayout.LayoutParams(ThemeManager.dp(this, 32), ThemeManager.dp(this, 32)));
        TextView hdr = new TextView(this);
        hdr.setText(en ? "ACCENT COLOR" : "ЦВЕТ АКЦЕНТА");
        hdr.setTextSize(17);
        hdr.setTypeface(ThemeManager.semiboldTypeface());
        hdr.setTextColor(ThemeManager.textColor(this));
        hdr.setPadding(ThemeManager.dp(this, 12), 0, 0, 0);
        top.addView(hdr);
        root.addView(top);

        ScrollView sv = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int pad = ThemeManager.dp(this, 16);
        body.setPadding(pad, ThemeManager.dp(this, 10), pad, pad);

        int screenW = getResources().getDisplayMetrics().widthPixels;
        int cols = 4;
        int margin = ThemeManager.dp(this, 5);
        int availW = screenW - pad * 2 - margin * 2 * cols;
        int tileSz = Math.max(ThemeManager.dp(this, 52), availW / cols);
        String curHex = ThemeManager.getAccentHex(this);

        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(cols);

        int tileIdx = 0;
        android.view.animation.DecelerateInterpolator tileInterp = new android.view.animation.DecelerateInterpolator(1.5f);
        for (final String[] acc : ThemeManager.ACCENTS) {
            FrameLayout cell = new FrameLayout(this);
            cell.setBackgroundColor(Color.parseColor(acc[0]));
            if (acc[0].equalsIgnoreCase(curHex)) {
                GradientDrawable sel = new GradientDrawable();
                sel.setColor(Color.parseColor(acc[0]));
                sel.setStroke(ThemeManager.dp(this, 3), ThemeManager.textColor(this));
                cell.setBackground(sel);
            }
            GridLayout.LayoutParams tlp = new GridLayout.LayoutParams();
            tlp.width = tileSz;
            tlp.height = tileSz;
            tlp.setMargins(margin, margin, margin, margin);
            cell.setOnClickListener(v -> {
                ThemeManager.setAccent(this, acc[0], acc[1], acc[2]);
                ApiClient.getJson(this, "/set_theme?color=" + ApiClient.enc(acc[0]) + "&name=" + ApiClient.enc(acc[1]), null);
                finish();
            });
            cell.setAlpha(0f);
            cell.setScaleX(0.86f);
            cell.setScaleY(0.86f);
            cell.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(240)
                .setStartDelay(tileIdx * 16L)
                .setInterpolator(tileInterp)
                .start();
            tileIdx++;
            grid.addView(cell, tlp);
        }

        // Последний квадратик с "+" для своего HEX-цвета
        FrameLayout addTile = new FrameLayout(this);
        GradientDrawable addBg = new GradientDrawable();
        addBg.setColor(ThemeManager.isLight(this) ? 0x14000000 : 0x22FFFFFF);
        addBg.setStroke(Math.max(1, ThemeManager.dp(this, 2)), ThemeManager.borderColor(this));
        addTile.setBackground(addBg);
        MetroGlyphView plusGlyph = new MetroGlyphView(this, MetroGlyphView.Glyph.PLUS, ThemeManager.textColor(this), 2.2f);
        int pgSz = Math.round(tileSz * 0.42f);
        addTile.addView(plusGlyph, new FrameLayout.LayoutParams(pgSz, pgSz, Gravity.CENTER));
        GridLayout.LayoutParams alp = new GridLayout.LayoutParams();
        alp.width = tileSz;
        alp.height = tileSz;
        alp.setMargins(margin, margin, margin, margin);
        addTile.setOnClickListener(v -> showCustomColorDialog());
        addTile.setAlpha(0f);
        addTile.setScaleX(0.86f);
        addTile.setScaleY(0.86f);
        addTile.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(240)
            .setStartDelay(tileIdx * 16L)
            .setInterpolator(tileInterp)
            .start();
        grid.addView(addTile, alp);

        body.addView(grid, new LinearLayout.LayoutParams(-1, -2));
        sv.addView(body);
        root.addView(sv);
        setContentView(root);
    }

    private void showCustomColorDialog() {
        final boolean en = Strings.isEn(this);
        final int initColor = ThemeManager.getAccentColor(this);
        final boolean[] updatingFromCode = {false};

        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setGravity(Gravity.CENTER_HORIZONTAL);
        int p = ThemeManager.dp(this, 16);
        wrap.setPadding(p, ThemeManager.dp(this, 12), p, ThemeManager.dp(this, 8));

        final View preview = new View(this);
        preview.setBackgroundColor(initColor);
        LinearLayout.LayoutParams prLp = new LinearLayout.LayoutParams(-1, ThemeManager.dp(this, 36));
        prLp.bottomMargin = ThemeManager.dp(this, 14);
        wrap.addView(preview, prLp);

        final ColorWheelView wheel = new ColorWheelView(this);
        wheel.setColor(initColor);
        int wheelSz = ThemeManager.dp(this, 220);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(wheelSz, wheelSz);
        wlp.bottomMargin = ThemeManager.dp(this, 12);
        wrap.addView(wheel, wlp);

        TextView brLbl = new TextView(this);
        brLbl.setText(en ? "Brightness" : "Яркость");
        brLbl.setTextSize(12);
        brLbl.setTextColor(ThemeManager.subTextColor(this));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
        wrap.addView(brLbl, blp);

        final SeekBar brightBar = new SeekBar(this);
        brightBar.setMax(100);
        brightBar.setProgress(Math.round(wheel.getBrightness() * 100f));
        LinearLayout.LayoutParams sblp = new LinearLayout.LayoutParams(-1, -2);
        sblp.bottomMargin = ThemeManager.dp(this, 10);
        wrap.addView(brightBar, sblp);

        final EditText hexInput = new EditText(this);
        hexInput.setText(String.format(Locale.US, "#%06X", (0xFFFFFF & initColor)));
        hexInput.setHint("#RRGGBB");
        hexInput.setSingleLine(true);
        hexInput.setTypeface(Typeface.MONOSPACE);
        hexInput.setTextColor(ThemeManager.textColor(this));
        hexInput.setHintTextColor(ThemeManager.subTextColor(this));
        hexInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
        GradientDrawable edBg = new GradientDrawable();
        edBg.setColor(ThemeManager.isLight(this) ? 0x10000000 : 0x18FFFFFF);
        edBg.setStroke(Math.max(1, ThemeManager.dp(this, 1.5f)), ThemeManager.borderColor(this));
        hexInput.setBackground(edBg);
        hexInput.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 10), ThemeManager.dp(this, 12), ThemeManager.dp(this, 10));
        wrap.addView(hexInput, new LinearLayout.LayoutParams(-1, -2));

        wheel.setOnColorChangedListener(col -> {
            preview.setBackgroundColor(col);
            if (!updatingFromCode[0]) {
                updatingFromCode[0] = true;
                hexInput.setText(String.format(Locale.US, "#%06X", (0xFFFFFF & col)));
                hexInput.setSelection(hexInput.getText().length());
                updatingFromCode[0] = false;
            }
        });

        brightBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) wheel.setBrightness(progress / 100f);
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        hexInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                if (updatingFromCode[0]) return;
                String raw = s.toString().trim();
                if (!raw.startsWith("#")) raw = "#" + raw;
                if (raw.matches("^#[0-9a-fA-F]{6}$")) {
                    try {
                        int col = Color.parseColor(raw);
                        updatingFromCode[0] = true;
                        wheel.setColor(col);
                        brightBar.setProgress(Math.round(wheel.getBrightness() * 100f));
                        preview.setBackgroundColor(col);
                        updatingFromCode[0] = false;
                    } catch (Exception ignored) {}
                }
            }
        });

        ThemeManager.alert(this)
            .setTitle(en ? "Custom accent color" : "Свой цвет акцента")
            .setView(wrap)
            .setPositiveButton(en ? "Apply" : "Применить", (d, w) -> {
                String raw = hexInput.getText().toString().trim();
                if (!raw.startsWith("#")) raw = "#" + raw;
                int finalColor;
                String finalHex;
                if (raw.matches("^#[0-9a-fA-F]{6}$")) {
                    try {
                        finalColor = Color.parseColor(raw);
                        finalHex = String.format(Locale.US, "#%06X", (0xFFFFFF & finalColor));
                    } catch (Exception e) {
                        Toast.makeText(this, en ? "Invalid HEX color" : "Неверный HEX-цвет", Toast.LENGTH_SHORT).show();
                        return;
                    }
                } else {
                    finalColor = wheel.getColor();
                    finalHex = String.format(Locale.US, "#%06X", (0xFFFFFF & finalColor));
                }
                ThemeManager.setAccent(this, finalHex.toLowerCase(Locale.US), finalHex, finalHex);
                ApiClient.getJson(this, "/set_theme?color=" + ApiClient.enc(finalHex) + "&name=" + ApiClient.enc(finalHex), null);
                finish();
            })
            .setNegativeButton(Strings.get(this, "cancel"), null)
            .show();
    }
}
