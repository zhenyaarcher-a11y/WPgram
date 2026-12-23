package com.metrogram.app;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.ui.SwipeBackActivity;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.ThemeManager;

public class ThemeActivity extends SwipeBackActivity {
    private boolean modeDropdownOpen = false;
    private boolean styleDropdownOpen = false;
    private LinearLayout root;
    private TextView appHdr, pageTitle, descTv, bgLbl, accLbl, styleLbl;
    private LinearLayout modeClosedBox, modeOpenBox, accBox;
    private LinearLayout styleClosedBox, styleOpenBox;
    private TextView modeValueTv, accentNameTv, styleValueTv;
    private TextView optLightTv, optDarkTv;
    private TextView optStyleDefaultTv, optStyleWmTv;
    private View accentSwatch;
    private View dismissOverlay;

    private static Interpolator outExpo() {
        return Build.VERSION.SDK_INT >= 21
            ? new PathInterpolator(0.16f, 1f, 0.3f, 1f)
            : new DecelerateInterpolator(2.0f);
    }

    private static Interpolator inExpo() {
        return Build.VERSION.SDK_INT >= 21
            ? new PathInterpolator(0.7f, 0f, 0.84f, 0f)
            : new DecelerateInterpolator(1.2f);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.applyWindowBars(this);

        boolean en = Strings.isEn(this);

        FrameLayout outer = new FrameLayout(this);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int padH = ThemeManager.dp(this, 18);
        body.setPadding(padH, ThemeManager.dp(this, 14), padH, ThemeManager.dp(this, 24));

        // 1. Шапка как на WP8: "НАСТРОЙКИ" / "тема"
        appHdr = new TextView(this);
        appHdr.setText(en ? "SETTINGS" : "НАСТРОЙКИ");
        appHdr.setTextSize(ThemeManager.sp(this, 13));
        appHdr.setTypeface(ThemeManager.semiboldTypeface());
        if (Build.VERSION.SDK_INT >= 21) appHdr.setLetterSpacing(0.02f);
        body.addView(appHdr);

        pageTitle = new TextView(this);
        pageTitle.setText(en ? "theme" : "тема");
        pageTitle.setTextSize(ThemeManager.sp(this, 44));
        pageTitle.setTypeface(ThemeManager.lightTypeface());
        LinearLayout.LayoutParams ptlp = new LinearLayout.LayoutParams(-1, -2);
        ptlp.topMargin = -ThemeManager.dp(this, 4);
        ptlp.bottomMargin = ThemeManager.dp(this, 14);
        body.addView(pageTitle, ptlp);

        // 2. Описание с выделением "цвет элементов" / "accent color" цветом акцента
        descTv = new TextView(this);
        descTv.setTextSize(ThemeManager.sp(this, 14.5f));
        descTv.setLineSpacing(ThemeManager.dp(this, 2), 1.0f);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
        dlp.bottomMargin = ThemeManager.dp(this, 22);
        body.addView(descTv, dlp);

        // 3. Поле "Фон"
        bgLbl = new TextView(this);
        bgLbl.setText(en ? "Background" : "Фон");
        bgLbl.setTextSize(ThemeManager.sp(this, 13));
        bgLbl.setPadding(0, 0, 0, ThemeManager.dp(this, 6));
        body.addView(bgLbl);

        modeClosedBox = new LinearLayout(this);
        modeClosedBox.setOrientation(LinearLayout.HORIZONTAL);
        modeClosedBox.setGravity(Gravity.CENTER_VERTICAL);
        modeClosedBox.setMinimumHeight(ThemeManager.dp(this, 36));
        modeClosedBox.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 5), ThemeManager.dp(this, 10), ThemeManager.dp(this, 5));

        modeValueTv = new TextView(this);
        modeValueTv.setTextSize(ThemeManager.sp(this, 15.5f));
        modeClosedBox.addView(modeValueTv, new LinearLayout.LayoutParams(-1, -2));
        modeClosedBox.setOnClickListener(v -> toggleModeDropdown(true));
        body.addView(modeClosedBox, new LinearLayout.LayoutParams(-1, -2));

        // 4. Поле "Цвет элементов"
        accLbl = new TextView(this);
        accLbl.setText(en ? "Accent color" : "Цвет элементов");
        accLbl.setTextSize(ThemeManager.sp(this, 13));
        accLbl.setPadding(0, ThemeManager.dp(this, 18), 0, ThemeManager.dp(this, 6));
        body.addView(accLbl);

        accBox = new LinearLayout(this);
        accBox.setOrientation(LinearLayout.HORIZONTAL);
        accBox.setGravity(Gravity.CENTER_VERTICAL);
        accBox.setMinimumHeight(ThemeManager.dp(this, 36));
        accBox.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 5), ThemeManager.dp(this, 10), ThemeManager.dp(this, 5));

        accentSwatch = new View(this);
        int swSz = ThemeManager.dp(this, 18);
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(swSz, swSz);
        swLp.rightMargin = ThemeManager.dp(this, 10);
        accBox.addView(accentSwatch, swLp);

        accentNameTv = new TextView(this);
        accentNameTv.setTextSize(ThemeManager.sp(this, 15.5f));
        accBox.addView(accentNameTv, new LinearLayout.LayoutParams(-1, -2));

        accBox.setOnClickListener(v -> startActivity(new Intent(this, AccentPickerActivity.class)));
        body.addView(accBox, new LinearLayout.LayoutParams(-1, -2));

        // 5. Поле "Стиль чатов" (такой же выпадающий список, как и "Фон")
        styleLbl = new TextView(this);
        styleLbl.setText(Strings.get(this, "chat_style"));
        styleLbl.setTextSize(ThemeManager.sp(this, 13));
        styleLbl.setPadding(0, ThemeManager.dp(this, 18), 0, ThemeManager.dp(this, 6));
        body.addView(styleLbl);

        styleClosedBox = new LinearLayout(this);
        styleClosedBox.setOrientation(LinearLayout.HORIZONTAL);
        styleClosedBox.setGravity(Gravity.CENTER_VERTICAL);
        styleClosedBox.setMinimumHeight(ThemeManager.dp(this, 36));
        styleClosedBox.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 5), ThemeManager.dp(this, 10), ThemeManager.dp(this, 5));

        styleValueTv = new TextView(this);
        styleValueTv.setTextSize(ThemeManager.sp(this, 15.5f));
        styleClosedBox.addView(styleValueTv, new LinearLayout.LayoutParams(-1, -2));
        styleClosedBox.setOnClickListener(v -> toggleStyleDropdown(true));
        body.addView(styleClosedBox, new LinearLayout.LayoutParams(-1, -2));

        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(-1, -1));
        outer.addView(root, new FrameLayout.LayoutParams(-1, -1));

        // Полноэкранный прозрачный слой для закрытия списка при тапе в любом месте экрана
        dismissOverlay = new View(this);
        dismissOverlay.setVisibility(View.GONE);
        dismissOverlay.setClickable(true);
        dismissOverlay.setOnClickListener(v -> closeAllDropdowns());
        outer.addView(dismissOverlay, new FrameLayout.LayoutParams(-1, -1));

        // Раскрытое меню "Фон"
        modeOpenBox = new LinearLayout(this);
        modeOpenBox.setOrientation(LinearLayout.VERTICAL);
        modeOpenBox.setVisibility(View.GONE);
        modeOpenBox.setPadding(0, ThemeManager.dp(this, 4), 0, ThemeManager.dp(this, 4));
        optLightTv = makeWpOptionRow(en ? "Light" : "Светлый", "light");
        optDarkTv = makeWpOptionRow(en ? "Dark" : "Тёмный", "dark");
        modeOpenBox.addView(optLightTv);
        modeOpenBox.addView(optDarkTv);
        outer.addView(modeOpenBox, new FrameLayout.LayoutParams(-1, -2));

        // Раскрытое меню "Стиль чатов"
        styleOpenBox = new LinearLayout(this);
        styleOpenBox.setOrientation(LinearLayout.VERTICAL);
        styleOpenBox.setVisibility(View.GONE);
        styleOpenBox.setPadding(0, ThemeManager.dp(this, 4), 0, ThemeManager.dp(this, 4));
        optStyleDefaultTv = makeStyleOptionRow(Strings.get(this, "chat_style_default"), "default");
        optStyleWmTv = makeStyleOptionRow(Strings.get(this, "chat_style_wm"), "wm");
        styleOpenBox.addView(optStyleDefaultTv);
        styleOpenBox.addView(optStyleWmTv);
        outer.addView(styleOpenBox, new FrameLayout.LayoutParams(-1, -2));

        applyThemeColors();
        setContentView(outer);
    }

    private void closeAllDropdowns() {
        if (modeDropdownOpen) toggleModeDropdown(false);
        if (styleDropdownOpen) toggleStyleDropdown(false);
    }

    private void positionBoxOver(View anchor, View openBox) {
        if (anchor == null || openBox == null) return;
        int[] boxLoc = new int[2];
        int[] parentLoc = new int[2];
        anchor.getLocationInWindow(boxLoc);
        ((View) openBox.getParent()).getLocationInWindow(parentLoc);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) openBox.getLayoutParams();
        lp.width = anchor.getWidth();
        lp.leftMargin = boxLoc[0] - parentLoc[0];
        lp.topMargin = boxLoc[1] - parentLoc[1];
        openBox.setLayoutParams(lp);
    }

    private void toggleModeDropdown(boolean open) {
        if (modeDropdownOpen == open) return;
        if (open && styleDropdownOpen) toggleStyleDropdown(false);
        modeDropdownOpen = open;
        modeOpenBox.animate().cancel();
        if (open) {
            positionBoxOver(modeClosedBox, modeOpenBox);
            dismissOverlay.setVisibility(View.VISIBLE);
            modeOpenBox.setVisibility(View.VISIBLE);
            modeOpenBox.setPivotY(0f);
            modeOpenBox.setAlpha(0f);
            modeOpenBox.setScaleY(0.65f);
            modeOpenBox.animate()
                .alpha(1f)
                .scaleY(1f)
                .setDuration(220)
                .setInterpolator(outExpo())
                .start();
        } else {
            if (!styleDropdownOpen) dismissOverlay.setVisibility(View.GONE);
            modeOpenBox.setPivotY(0f);
            modeOpenBox.animate()
                .alpha(0f)
                .scaleY(0.65f)
                .setDuration(180)
                .setInterpolator(inExpo())
                .withEndAction(() -> {
                    if (!modeDropdownOpen) modeOpenBox.setVisibility(View.GONE);
                })
                .start();
        }
    }

    private void toggleStyleDropdown(boolean open) {
        if (styleDropdownOpen == open) return;
        if (open && modeDropdownOpen) toggleModeDropdown(false);
        styleDropdownOpen = open;
        styleOpenBox.animate().cancel();
        if (open) {
            positionBoxOver(styleClosedBox, styleOpenBox);
            dismissOverlay.setVisibility(View.VISIBLE);
            styleOpenBox.setVisibility(View.VISIBLE);
            styleOpenBox.setPivotY(0f);
            styleOpenBox.setAlpha(0f);
            styleOpenBox.setScaleY(0.65f);
            styleOpenBox.animate()
                .alpha(1f)
                .scaleY(1f)
                .setDuration(220)
                .setInterpolator(outExpo())
                .start();
        } else {
            if (!modeDropdownOpen) dismissOverlay.setVisibility(View.GONE);
            styleOpenBox.setPivotY(0f);
            styleOpenBox.animate()
                .alpha(0f)
                .scaleY(0.65f)
                .setDuration(180)
                .setInterpolator(inExpo())
                .withEndAction(() -> {
                    if (!styleDropdownOpen) styleOpenBox.setVisibility(View.GONE);
                })
                .start();
        }
    }

    @Override
    public void onBackPressed() {
        if (modeDropdownOpen || styleDropdownOpen) {
            closeAllDropdowns();
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyThemeColors();
    }

    private void applyThemeColors() {
        ThemeManager.applyWindowBars(this);
        boolean en = Strings.isEn(this);
        boolean light = ThemeManager.isLight(this);
        boolean wm = ThemeManager.isWindowsMobileChatStyle(this);
        int bgCol = ThemeManager.bgColor(this);
        int txtCol = ThemeManager.textColor(this);
        int subCol = ThemeManager.subTextColor(this);
        int accCol = ThemeManager.getAccentColor(this);
        int openBg = light ? 0xFF1A1A1A : 0xFFFFFFFF;
        int inactiveOpenTxt = light ? 0xCCFFFFFF : 0xCC000000;

        if (root != null) root.setBackgroundColor(bgCol);
        if (appHdr != null) appHdr.setTextColor(txtCol);
        if (pageTitle != null) pageTitle.setTextColor(txtCol);
        if (bgLbl != null) bgLbl.setTextColor(subCol);
        if (accLbl != null) accLbl.setTextColor(subCol);
        if (styleLbl != null) styleLbl.setTextColor(subCol);
        if (descTv != null) {
            descTv.setTextColor(txtCol);
            updateDescriptionText(en, accCol);
        }
        if (modeClosedBox != null) modeClosedBox.setBackground(makeWpBorderRect(0x00000000, txtCol));
        if (modeValueTv != null) {
            modeValueTv.setText(light ? (en ? "Light" : "Светлый") : (en ? "Dark" : "Тёмный"));
            modeValueTv.setTextColor(txtCol);
        }
        if (accBox != null) accBox.setBackground(makeWpBorderRect(0x00000000, txtCol));
        if (accentSwatch != null) accentSwatch.setBackgroundColor(accCol);
        if (accentNameTv != null) {
            accentNameTv.setText(ThemeManager.getAccentName(this));
            accentNameTv.setTextColor(txtCol);
        }
        if (styleClosedBox != null) styleClosedBox.setBackground(makeWpBorderRect(0x00000000, txtCol));
        if (styleValueTv != null) {
            styleValueTv.setText(wm ? Strings.get(this, "chat_style_wm") : Strings.get(this, "chat_style_default"));
            styleValueTv.setTextColor(txtCol);
        }
        if (modeOpenBox != null) modeOpenBox.setBackground(makeWpBorderRect(openBg, accCol));
        if (optLightTv != null) {
            optLightTv.setTextColor(light ? accCol : inactiveOpenTxt);
            optLightTv.setTypeface(light ? ThemeManager.semiboldTypeface() : null);
        }
        if (optDarkTv != null) {
            optDarkTv.setTextColor(!light ? accCol : inactiveOpenTxt);
            optDarkTv.setTypeface(!light ? ThemeManager.semiboldTypeface() : null);
        }
        if (styleOpenBox != null) styleOpenBox.setBackground(makeWpBorderRect(openBg, accCol));
        if (optStyleDefaultTv != null) {
            optStyleDefaultTv.setTextColor(!wm ? accCol : inactiveOpenTxt);
            optStyleDefaultTv.setTypeface(!wm ? ThemeManager.semiboldTypeface() : null);
        }
        if (optStyleWmTv != null) {
            optStyleWmTv.setTextColor(wm ? accCol : inactiveOpenTxt);
            optStyleWmTv.setTypeface(wm ? ThemeManager.semiboldTypeface() : null);
        }
    }

    private void updateDescriptionText(boolean en, int accCol) {
        String full = en
            ? "Change the app background and accent color to suit your mood for the day, week, or month."
            : "Измените фон приложения и цвет элементов по вашему вкусу на день, неделю или месяц.";
        String target = en ? "accent color" : "цвет элементов";
        SpannableString ss = new SpannableString(full);
        int idx = full.indexOf(target);
        if (idx >= 0) {
            ss.setSpan(new ForegroundColorSpan(accCol), idx, idx + target.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        descTv.setText(ss);
    }

    private GradientDrawable makeWpBorderRect(int fillColor, int strokeColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(0f);
        gd.setColor(fillColor);
        gd.setStroke(Math.max(2, ThemeManager.dp(this, 2)), strokeColor);
        return gd;
    }

    private TextView makeWpOptionRow(final String label, final String mode) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(ThemeManager.sp(this, 15.5f));
        tv.setPadding(
            ThemeManager.dp(this, 12),
            ThemeManager.dp(this, 9),
            ThemeManager.dp(this, 12),
            ThemeManager.dp(this, 9)
        );
        tv.setOnClickListener(v -> {
            toggleModeDropdown(false);
            ThemeManager.setThemeMode(this, mode);
            ApiClient.getJson(this, "/set_theme_mode?mode=" + ApiClient.enc(mode), null);
            applyThemeColors();
        });
        return tv;
    }

    private TextView makeStyleOptionRow(final String label, final String style) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(ThemeManager.sp(this, 15.5f));
        tv.setPadding(
            ThemeManager.dp(this, 12),
            ThemeManager.dp(this, 9),
            ThemeManager.dp(this, 12),
            ThemeManager.dp(this, 9)
        );
        tv.setOnClickListener(v -> {
            toggleStyleDropdown(false);
            ThemeManager.setChatStyle(this, style);
            applyThemeColors();
        });
        return tv;
    }
}
