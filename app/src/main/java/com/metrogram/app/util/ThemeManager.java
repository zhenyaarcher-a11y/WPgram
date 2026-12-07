package com.metrogram.app.util;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Build;
import android.view.Window;

public class ThemeManager {
    private static final java.util.concurrent.atomic.AtomicInteger NEXT_ID = new java.util.concurrent.atomic.AtomicInteger(1000);
    public static int genId() { return NEXT_ID.incrementAndGet(); }
    private static final String PREFS = "metrogram_prefs";

    public static final String[][] ACCENTS = {
        {"#a4c639", "Лаймовый", "Lime"},
        {"#60a917", "Зеленый", "Green"},
        {"#008a00", "Изумрудный", "Emerald"},
        {"#00aba9", "Бирюзовый", "Teal"},
        {"#0050b3", "Кобальтовый", "Cobalt"},
        {"#1ba1e2", "Голубой", "Cyan"},
        {"#6a00ff", "Индиго", "Indigo"},
        {"#aa00ff", "Фиолетовый", "Violet"},
        {"#f0a30a", "Янтарный", "Amber"},
        {"#e3c800", "Золотой", "Gold"},
        {"#a40000", "Багровый", "Crimson"},
        {"#e51400", "Красный", "Red"},
        {"#fa6800", "Оранжевый", "Orange"},
        {"#d80073", "Пурпурный", "Magenta"},
        {"#825a2c", "Коричневый", "Brown"},
        {"#6d8764", "Оливковый", "Olive"},
        {"#647687", "Стальной", "Steel"},
        {"#76608a", "Сиреневый", "Mauve"},
        {"#87794e", "Туманный", "Taupe"},
        {"#0078d7", "Синий", "Blue"}
    };

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static int getAccentColor(Context c) {
        String hex = prefs(c).getString("accent_hex", "#0050b3");
        try { return Color.parseColor(hex); } catch (Exception e) { return 0xFF0050B3; }
    }

    public static String getAccentHex(Context c) {
        return prefs(c).getString("accent_hex", "#0050b3");
    }

    public static String getAccentName(Context c) {
        boolean en = "en".equals(getLang(c));
        return prefs(c).getString(en ? "accent_name_en" : "accent_name_ru", en ? "Cobalt" : "Кобальтовый");
    }

    public static void setAccent(Context c, String hex, String nameRu, String nameEn) {
        prefs(c).edit()
            .putString("accent_hex", hex)
            .putString("accent_name_ru", nameRu)
            .putString("accent_name_en", nameEn)
            .apply();
    }

    public static boolean isLight(Context c) {
        return "light".equals(prefs(c).getString("theme_mode", "dark"));
    }

    public static void setThemeMode(Context c, String mode) {
        prefs(c).edit().putString("theme_mode", "light".equals(mode) ? "light" : "dark").apply();
    }

    public static String getLang(Context c) {
        String l = prefs(c).getString("app_lang", "ru");
        com.metrogram.app.net.TdLibEngine.isEnglish = "en".equals(l);
        return l;
    }

    public static void setLang(Context c, String lang) {
        boolean en = "en".equals(lang);
        com.metrogram.app.net.TdLibEngine.isEnglish = en;
        prefs(c).edit().putString("app_lang", en ? "en" : "ru").putBoolean("lang_chosen", true).apply();
    }

    public static boolean isLangChosen(Context c) {
        return prefs(c).getBoolean("lang_chosen", false);
    }

    public static int bgColor(Context c) { return isLight(c) ? 0xFFFFFFFF : 0xFF000000; }
    public static int textColor(Context c) { return isLight(c) ? 0xFF000000 : 0xFFFFFFFF; }
    public static int subTextColor(Context c) { return isLight(c) ? 0xFF555555 : 0xFF888888; }
    public static int barColor(Context c) { return isLight(c) ? 0xFFF0F0F0 : 0xFF222222; }
    public static int bubbleInColor(Context c) { return isLight(c) ? 0xFFE2E2E2 : 0xFF262626; }
    public static int borderColor(Context c) { return isLight(c) ? 0xFFDDDDDD : 0xFF262626; }

    public static void applyWindowBars(Activity a) {
        if (a != null && !isTablet(a) && a.getParent() == null) {
            try { a.setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT); } catch (Exception ignored) {}
        }
        Window w = a.getWindow();
        w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(bgColor(a)));
        if (Build.VERSION.SDK_INT >= 21) {
            w.setStatusBarColor(bgColor(a));
            w.setNavigationBarColor(barColor(a));
        }
        if (Build.VERSION.SDK_INT >= 23) {
            android.view.View decor = w.getDecorView();
            int flags = decor.getSystemUiVisibility();
            if (isLight(a)) {
                flags |= android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= 26) flags |= 0x00000010; // SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            } else {
                flags &= ~android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= 26) flags &= ~0x00000010;
            }
            decor.setSystemUiVisibility(flags);
        }
    }

    public static com.metrogram.app.ui.MetroDialog.Builder alert(Context c) {
        return new com.metrogram.app.ui.MetroDialog.Builder(c);
    }

    public static volatile boolean pendingResumeTurnstile = false;
    public static volatile boolean lastScreenHadBottomBar = true;
    public static volatile boolean returningFromSwipe = false;

    public static boolean isDemoMode(Context c) {
        return prefs(c).getBoolean("demo_mode", false);
    }

    public static void setDemoMode(Context c, boolean demo) {
        prefs(c).edit().putBoolean("demo_mode", demo).apply();
    }

    public static boolean isLegacyAnimations(Context c) {
        return prefs(c).getBoolean("legacy_anims", false);
    }

    public static void setLegacyAnimations(Context c, boolean legacy) {
        prefs(c).edit().putBoolean("legacy_anims", legacy).apply();
    }

    public static float getUiScale(Context c) {
        return prefs(c).getFloat("ui_scale", 1.0f);
    }

    public static void setUiScale(Context c, float scale) {
        prefs(c).edit().putFloat("ui_scale", scale).apply();
    }

    private static android.graphics.Typeface LIGHT_TF;
    public static android.graphics.Typeface lightTypeface() {
        if (LIGHT_TF == null) LIGHT_TF = android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL);
        return LIGHT_TF;
    }

    public static boolean isForceTabletMode(Context c) {
        return c != null && prefs(c).getBoolean("force_tablet_mode", false);
    }

    public static void setForceTabletMode(Context c, boolean force) {
        if (c != null) prefs(c).edit().putBoolean("force_tablet_mode", force).apply();
    }

    public static boolean isTablet(Context c) {
        if (c == null) return false;
        if (isForceTabletMode(c)) return true;
        return c.getResources().getConfiguration().smallestScreenWidthDp >= 600;
    }

    public static boolean isSplitScreen(Context c) {
        if (!isTablet(c)) return false;
        return c.getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
    }

    public static float sp(Context c, float baseSp) {
        return baseSp * getUiScale(c);
    }

    public static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density * getUiScale(c));
    }

    public static class BackdropPair {
        public final android.graphics.Bitmap sharp;
        public final android.graphics.Bitmap blurred;
        BackdropPair(android.graphics.Bitmap s, android.graphics.Bitmap b) { sharp = s; blurred = b; }
    }

    private static final java.util.List<BackdropPair> BACKDROPS = new java.util.ArrayList<>();

    public static void captureBackdrop(Activity a) {
        if (a == null) return;
        try {
            android.view.View v = a.findViewById(android.R.id.content);
            if (v == null || v.getWidth() <= 0 || v.getHeight() <= 0) {
                v = a.getWindow().getDecorView().getRootView();
            }
            int w = v.getWidth();
            int h = v.getHeight();
            if (w <= 0 || h <= 0) return;

            float sharpScale = 0.50f;
            int sw = Math.max(1, Math.round(w * sharpScale));
            int sh = Math.max(1, Math.round(h * sharpScale));
            android.graphics.Bitmap sharp = android.graphics.Bitmap.createBitmap(sw, sh, android.graphics.Bitmap.Config.RGB_565);
            android.graphics.Canvas cs = new android.graphics.Canvas(sharp);
            cs.drawColor(bgColor(a));
            cs.scale(sharpScale, sharpScale);
            v.draw(cs);

            float blurScale = 0.20f;
            int bw = Math.max(1, Math.round(w * blurScale));
            int bh = Math.max(1, Math.round(h * blurScale));
            android.graphics.Bitmap blurred = android.graphics.Bitmap.createBitmap(bw, bh, android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas cb = new android.graphics.Canvas(blurred);
            cb.drawColor(bgColor(a));
            cb.drawBitmap(sharp, new android.graphics.Rect(0, 0, sw, sh), new android.graphics.Rect(0, 0, bw, bh), null);
            fastBoxBlur(blurred, 8);
            fastBoxBlur(blurred, 8);

            BACKDROPS.add(new BackdropPair(sharp, blurred));
            if (BACKDROPS.size() > 6) {
                BackdropPair old = BACKDROPS.remove(0);
                if (old != null) {
                    // let GC collect
                    // let GC collect
                }
            }
        } catch (Throwable ignored) {}
    }

    public static BackdropPair peekBackdropPair() {
        if (BACKDROPS.isEmpty()) return null;
        BackdropPair p = BACKDROPS.get(BACKDROPS.size() - 1);
        if (p == null || p.blurred == null || p.blurred.isRecycled() || p.sharp == null || p.sharp.isRecycled()) return null;
        return p;
    }

    public static void popBackdrop() {
        if (!BACKDROPS.isEmpty()) {
            BackdropPair p = BACKDROPS.remove(BACKDROPS.size() - 1);
            if (p != null) {
                // let GC collect
                // let GC collect
            }
        }
    }

    private static void fastBoxBlur(android.graphics.Bitmap bmp, int radius) {
        int w = bmp.getWidth();
        int h = bmp.getHeight();
        if (w <= 1 || h <= 1 || radius < 1) return;
        int[] pix = new int[w * h];
        int[] tmp = new int[w * h];
        bmp.getPixels(pix, 0, w, 0, 0, w, h);
        int div = radius * 2 + 1;
        for (int y = 0; y < h; y++) {
            int rowOff = y * w;
            int rSum = 0, gSum = 0, bSum = 0;
            for (int i = -radius; i <= radius; i++) {
                int c = pix[rowOff + Math.max(0, Math.min(w - 1, i))];
                rSum += (c >> 16) & 0xFF;
                gSum += (c >> 8) & 0xFF;
                bSum += c & 0xFF;
            }
            for (int x = 0; x < w; x++) {
                tmp[rowOff + x] = 0xFF000000 | ((rSum / div) << 16) | ((gSum / div) << 8) | (bSum / div);
                int outC = pix[rowOff + Math.max(0, x - radius)];
                int inC = pix[rowOff + Math.min(w - 1, x + radius + 1)];
                rSum += ((inC >> 16) & 0xFF) - ((outC >> 16) & 0xFF);
                gSum += ((inC >> 8) & 0xFF) - ((outC >> 8) & 0xFF);
                bSum += (inC & 0xFF) - (outC & 0xFF);
            }
        }
        for (int x = 0; x < w; x++) {
            int rSum = 0, gSum = 0, bSum = 0;
            for (int i = -radius; i <= radius; i++) {
                int c = tmp[Math.max(0, Math.min(h - 1, i)) * w + x];
                rSum += (c >> 16) & 0xFF;
                gSum += (c >> 8) & 0xFF;
                bSum += c & 0xFF;
            }
            for (int y = 0; y < h; y++) {
                pix[y * w + x] = 0xFF000000 | ((rSum / div) << 16) | ((gSum / div) << 8) | (bSum / div);
                int outC = tmp[Math.max(0, y - radius) * w + x];
                int inC = tmp[Math.min(h - 1, y + radius + 1) * w + x];
                rSum += ((inC >> 16) & 0xFF) - ((outC >> 16) & 0xFF);
                gSum += ((inC >> 8) & 0xFF) - ((outC >> 8) & 0xFF);
                bSum += (inC & 0xFF) - (outC & 0xFF);
            }
        }
        bmp.setPixels(pix, 0, w, 0, 0, w, h);
    }

    public static boolean isStartVideoRearCamera(Context c) {
        return prefs(c).getBoolean("start_video_rear_cam", false);
    }

    public static void setStartVideoRearCamera(Context c, boolean v) {
        prefs(c).edit().putBoolean("start_video_rear_cam", v).apply();
    }

    public static boolean isSendOnEnter(Context c) {
        return prefs(c).getBoolean("send_on_enter", false);
    }

    public static void setSendOnEnter(Context c, boolean v) {
        prefs(c).edit().putBoolean("send_on_enter", v).apply();
    }

    public static boolean isSeparateAttachBtn(Context c) {
        return prefs(c).getBoolean("separate_attach_btn", true);
    }

    public static String getQuickReaction(Context c) {
        return prefs(c).getString("quick_reaction", "👍");
    }

    public static void setQuickReaction(Context c, String emoji) {
        prefs(c).edit().putString("quick_reaction", (emoji == null || emoji.isEmpty()) ? "👍" : emoji).apply();
    }

    public static void setSeparateAttachBtn(Context c, boolean v) {
        prefs(c).edit().putBoolean("separate_attach_btn", v).apply();
    }
}
