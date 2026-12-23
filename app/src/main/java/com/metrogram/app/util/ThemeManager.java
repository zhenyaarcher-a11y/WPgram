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
        {"#a3c410", "Лаймовый", "Lime"},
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
        if ("#a4c639".equalsIgnoreCase(hex)) {
            hex = "#a3c410";
            prefs(c).edit().putString("accent_hex", hex).apply();
        }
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
        prefs(c).edit()
            .putString("app_lang", en ? "en" : "ru")
            .putString("custom_lang_id", "")
            .putString("custom_lang_name", "")
            .putBoolean("lang_chosen", true)
            .apply();
        Strings.invalidateCache();
    }

    public static String getCustomLangId(Context c) {
        return prefs(c).getString("custom_lang_id", "");
    }

    public static String getCustomLangName(Context c) {
        return prefs(c).getString("custom_lang_name", "");
    }

    public static boolean isRussianFallbackPack(String id, String baseId) {
        String i = id != null ? id.toLowerCase(java.util.Locale.ROOT) : "";
        String b = baseId != null ? baseId.toLowerCase(java.util.Locale.ROOT) : "";
        return "ru".equals(i) || "uk".equals(i) || "be".equals(i)
            || i.startsWith("ru-") || i.startsWith("uk-") || i.startsWith("be-")
            || i.startsWith("ru_") || i.startsWith("uk_") || i.startsWith("be_")
            || "ru".equals(b) || "uk".equals(b) || "be".equals(b);
    }

    public static void setCustomLang(Context c, String id, String name, boolean baseEn) {
        com.metrogram.app.net.TdLibEngine.isEnglish = baseEn;
        prefs(c).edit()
            .putString("app_lang", baseEn ? "en" : "ru")
            .putString("custom_lang_id", id != null ? id : "")
            .putString("custom_lang_name", name != null ? name : "")
            .putBoolean("lang_chosen", true)
            .apply();
        Strings.invalidateCache();
    }

    public static String getLangDisplayName(Context c) {
        String cid = getCustomLangId(c);
        if (cid != null && !cid.isEmpty()) {
            String cname = getCustomLangName(c);
            return (cname != null && !cname.isEmpty()) ? cname : cid;
        }
        return "en".equals(getLang(c)) ? "English" : "Русский";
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
    private static android.graphics.Typeface SEMIBOLD_TF;
    private static android.graphics.Typeface BLACK_TF;
    private static android.graphics.Typeface SEGOE_TF;
    private static android.graphics.Typeface SEGOE_SEMILIGHT_TF;
    private static android.graphics.Typeface SEGOE_SEMIBOLD_TF;
    private static android.graphics.Typeface SEGOE_BLACK_TF;
    private static boolean SEGOE_CHECKED;
    private static boolean SEGOE_AVAILABLE;
    private static android.graphics.Typeface GEIST_MONO_TF;

    private static final String[] SEGOE_REGULAR_PATHS = {
        "fonts/SegoeWP.ttf",
        "fonts/SegoeWP-Regular.ttf",
        "fonts/SegoeUI.ttf",
        "fonts/segoeui.ttf"
    };
    private static final String[] SEGOE_SEMILIGHT_PATHS = {
        "fonts/SegoeWP-Semilight.ttf",
        "fonts/SegoeWP-SemiLight.ttf",
        "fonts/segoeuisl.ttf",
        "fonts/SegoeUI-Light.ttf"
    };
    private static final String[] SEGOE_SEMIBOLD_PATHS = {
        "fonts/SegoeWP-Semibold.ttf",
        "fonts/SegoeWP-SemiBold.ttf",
        "fonts/seguisb.ttf",
        "fonts/SegoeUI-Semibold.ttf"
    };
    private static final String[] SEGOE_BLACK_PATHS = {
        "fonts/SegoeWP-Black.ttf",
        "fonts/seguibl.ttf",
        "fonts/SegoeUI-Black.ttf"
    };

    private static android.graphics.Typeface loadFirstAssetFont(Context c, String... paths) {
        if (c == null || paths == null) return null;
        for (int i = 0; i < paths.length; i++) {
            try {
                return android.graphics.Typeface.createFromAsset(c.getAssets(), paths[i]);
            } catch (Exception ignored) {}
        }
        return null;
    }

    public static android.graphics.Typeface lightTypeface() {
        if (LIGHT_TF == null) LIGHT_TF = android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL);
        return LIGHT_TF;
    }

    public static android.graphics.Typeface semiboldTypeface() {
        if (SEMIBOLD_TF == null) SEMIBOLD_TF = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL);
        return SEMIBOLD_TF;
    }

    public static android.graphics.Typeface blackTypeface() {
        if (BLACK_TF == null) BLACK_TF = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD);
        return BLACK_TF;
    }

    public static boolean isSegoeFont(Context c) {
        return c != null && prefs(c).getBoolean("use_segoe_font", false);
    }

    public static void setSegoeFont(Context c, boolean enabled) {
        if (c != null) prefs(c).edit().putBoolean("use_segoe_font", enabled).apply();
    }

    public static boolean hasSegoeFontAsset(Context c) {
        if (c == null) return false;
        if (SEGOE_CHECKED) return SEGOE_AVAILABLE;
        SEGOE_CHECKED = true;
        try {
            String[] list = c.getAssets().list("fonts");
            if (list != null) {
                for (int i = 0; i < list.length; i++) {
                    String lower = list[i].toLowerCase(java.util.Locale.US);
                    if (lower.startsWith("segoe") && (lower.endsWith(".ttf") || lower.endsWith(".otf"))) {
                        SEGOE_AVAILABLE = true;
                        break;
                    }
                }
            }
        } catch (Exception ignored) {}
        return SEGOE_AVAILABLE;
    }

    public static android.graphics.Typeface uiTypeface(Context c) {
        return isSegoeFont(c) ? segoeSemiLightTypeface(c) : lightTypeface();
    }

    public static android.graphics.Typeface segoeTypeface(Context c) {
        if (SEGOE_TF == null && c != null) {
            SEGOE_TF = loadFirstAssetFont(c, SEGOE_REGULAR_PATHS);
        }
        return SEGOE_TF != null ? SEGOE_TF : lightTypeface();
    }

    public static android.graphics.Typeface segoeSemiLightTypeface(Context c) {
        if (SEGOE_SEMILIGHT_TF == null && c != null) {
            SEGOE_SEMILIGHT_TF = loadFirstAssetFont(c, SEGOE_SEMILIGHT_PATHS);
        }
        if (SEGOE_SEMILIGHT_TF != null) return SEGOE_SEMILIGHT_TF;
        return segoeTypeface(c);
    }

    public static android.graphics.Typeface segoeSemiBoldTypeface(Context c) {
        if (SEGOE_SEMIBOLD_TF == null && c != null) {
            SEGOE_SEMIBOLD_TF = loadFirstAssetFont(c, SEGOE_SEMIBOLD_PATHS);
        }
        return SEGOE_SEMIBOLD_TF != null ? SEGOE_SEMIBOLD_TF : semiboldTypeface();
    }

    public static android.graphics.Typeface segoeBlackTypeface(Context c) {
        if (SEGOE_BLACK_TF == null && c != null) {
            SEGOE_BLACK_TF = loadFirstAssetFont(c, SEGOE_BLACK_PATHS);
        }
        return SEGOE_BLACK_TF != null ? SEGOE_BLACK_TF : blackTypeface();
    }

    /** Legacy wrappers kept for compatibility; delegate to Segoe UI / WP. */
    public static boolean isGeistFont(Context c) {
        return isSegoeFont(c);
    }

    public static void setGeistFont(Context c, boolean enabled) {
        setSegoeFont(c, enabled);
    }

    public static android.graphics.Typeface geistTypeface(Context c) {
        return segoeSemiLightTypeface(c);
    }

    public static android.graphics.Typeface geistMonoTypeface(Context c) {
        if (GEIST_MONO_TF == null && c != null) {
            try {
                GEIST_MONO_TF = android.graphics.Typeface.createFromAsset(c.getAssets(), "fonts/GeistMono.ttf");
            } catch (Exception ignored) {}
        }
        return GEIST_MONO_TF != null ? GEIST_MONO_TF : android.graphics.Typeface.MONOSPACE;
    }

    public static android.graphics.Typeface cachedMonoTypeface() {
        return GEIST_MONO_TF != null ? GEIST_MONO_TF : android.graphics.Typeface.MONOSPACE;
    }

    private static final int[] AVATAR_TILE_COLORS = {
        0xFF1BA1E2, 0xFF008A00, 0xFFFA6800, 0xFFAA00FF,
        0xFFD80073, 0xFF00ABA9, 0xFF60A917, 0xFFE51400,
        0xFF6A00FF, 0xFF1E88E5
    };
    private static final android.util.LruCache<String, android.graphics.Bitmap> INITIAL_AVATAR_CACHE =
        new android.util.LruCache<>(64);

    public static android.graphics.Bitmap makeInitialAvatarBitmap(Context c, String key, String title, int sizeDp) {
        if (c == null) return null;
        int sz = Math.max(24, dp(c, sizeDp));
        String t = title != null ? title.trim() : "";
        String letter = "?";
        if (!t.isEmpty()) {
            int cp = t.codePointAt(0);
            String first = new String(Character.toChars(cp));
            // If it's a styled Unicode letter, try to get readable ASCII/normal letter
            CharSequence formatted = NicknameFontHelper.format(c, first);
            letter = formatted != null && formatted.length() > 0
                ? formatted.toString().toUpperCase(java.util.Locale.getDefault())
                : first.toUpperCase(java.util.Locale.getDefault());
        }
        int bg = getAccentColor(c);
        String cacheKey = letter + ":" + sz + ":" + bg;
        android.graphics.Bitmap cached = INITIAL_AVATAR_CACHE.get(cacheKey);
        if (cached != null && !cached.isRecycled()) return cached;

        android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(sz, sz, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas cv = new android.graphics.Canvas(bmp);
        cv.drawColor(bg);
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFFFFFFF);
        p.setTextAlign(android.graphics.Paint.Align.CENTER);
        p.setTypeface(uiTypeface(c));
        p.setTextSize(sz * 0.48f);
        android.graphics.Paint.FontMetrics fm = p.getFontMetrics();
        float y = sz / 2f - (fm.ascent + fm.descent) / 2f;
        cv.drawText(letter, sz / 2f, y, p);
        INITIAL_AVATAR_CACHE.put(cacheKey, bmp);
        return bmp;
    }

    public static boolean isForceTabletMode(Context c) {
        return c != null && prefs(c).getBoolean("force_tablet_mode", false);
    }

    public static void setForceTabletMode(Context c, boolean force) {
        if (c != null) prefs(c).edit().putBoolean("force_tablet_mode", force).apply();
    }

    public static boolean isIncludePrereleaseUpdates(Context c) {
        return c != null && prefs(c).getBoolean("include_prerelease_updates", false);
    }

    public static void setIncludePrereleaseUpdates(Context c, boolean enabled) {
        if (c != null) prefs(c).edit().putBoolean("include_prerelease_updates", enabled).apply();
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

            boolean lowApi = (Build.VERSION.SDK_INT <= 22);
            float sharpScale = lowApi ? 0.28f : 0.50f;
            int sw = Math.max(1, Math.round(w * sharpScale));
            int sh = Math.max(1, Math.round(h * sharpScale));
            android.graphics.Bitmap sharp = android.graphics.Bitmap.createBitmap(sw, sh, android.graphics.Bitmap.Config.RGB_565);
            android.graphics.Canvas cs = new android.graphics.Canvas(sharp);
            cs.drawColor(bgColor(a));
            cs.scale(sharpScale, sharpScale);
            v.draw(cs);

            float blurScale = lowApi ? 0.14f : 0.20f;
            int bw = Math.max(1, Math.round(w * blurScale));
            int bh = Math.max(1, Math.round(h * blurScale));
            android.graphics.Bitmap blurred = android.graphics.Bitmap.createBitmap(bw, bh, android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas cb = new android.graphics.Canvas(blurred);
            cb.drawColor(bgColor(a));
            cb.drawBitmap(sharp, new android.graphics.Rect(0, 0, sw, sh), new android.graphics.Rect(0, 0, bw, bh), null);
            fastBoxBlur(blurred, 8);
            fastBoxBlur(blurred, 8);

            BACKDROPS.add(new BackdropPair(sharp, blurred));
            int maxBackdrops = (Build.VERSION.SDK_INT <= 22) ? 2 : 6;
            while (BACKDROPS.size() > maxBackdrops) {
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

    public static void removeBackdrop(BackdropPair target) {
        if (target == null) return;
        BACKDROPS.remove(target);
    }

    public static void clearBackdrops() {
        try { BACKDROPS.clear(); } catch (Throwable ignored) {}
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

    public static String getChatStyle(Context c) {
        return prefs(c).getString("chat_style", "default");
    }

    public static void setChatStyle(Context c, String style) {
        String s = "wm".equals(style) ? "wm" : "default";
        prefs(c).edit()
            .putString("chat_style", s)
            .putBoolean("wp8_accent_bubbles", "wm".equals(s))
            .apply();
    }

    public static boolean isWindowsMobileChatStyle(Context c) {
        return "wm".equals(getChatStyle(c));
    }

    public static boolean isWp8AccentBubbles(Context c) {
        return prefs(c).getBoolean("wp8_accent_bubbles", false);
    }

    public static void setWp8AccentBubbles(Context c, boolean v) {
        prefs(c).edit().putBoolean("wp8_accent_bubbles", v).apply();
    }

    public static int darkenColor(int color, float factor) {
        int a = (color >>> 24) & 0xFF;
        int r = Math.max(0, Math.min(255, Math.round(((color >> 16) & 0xFF) * factor)));
        int g = Math.max(0, Math.min(255, Math.round(((color >> 8) & 0xFF) * factor)));
        int b = Math.max(0, Math.min(255, Math.round((color & 0xFF) * factor)));
        return (a << 24) | (r << 16) | (g << 8) | b;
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

    public static boolean isAutoDlMobile(Context c) { return prefs(c).getBoolean("auto_dl_mobile", true); }
    public static void setAutoDlMobile(Context c, boolean v) { prefs(c).edit().putBoolean("auto_dl_mobile", v).apply(); }

    public static boolean isAutoDlWifi(Context c) { return prefs(c).getBoolean("auto_dl_wifi", true); }
    public static void setAutoDlWifi(Context c, boolean v) { prefs(c).edit().putBoolean("auto_dl_wifi", v).apply(); }

    public static boolean isAutoDlRoaming(Context c) { return prefs(c).getBoolean("auto_dl_roaming", false); }
    public static void setAutoDlRoaming(Context c, boolean v) { prefs(c).edit().putBoolean("auto_dl_roaming", v).apply(); }

    public static boolean isSaveGalleryPrivate(Context c) { return prefs(c).getBoolean("save_gallery_private", false); }
    public static void setSaveGalleryPrivate(Context c, boolean v) { prefs(c).edit().putBoolean("save_gallery_private", v).apply(); }

    public static boolean isSaveGalleryGroups(Context c) { return prefs(c).getBoolean("save_gallery_groups", false); }
    public static void setSaveGalleryGroups(Context c, boolean v) { prefs(c).edit().putBoolean("save_gallery_groups", v).apply(); }

    public static boolean isSaveGalleryChannels(Context c) { return prefs(c).getBoolean("save_gallery_channels", false); }
    public static void setSaveGalleryChannels(Context c, boolean v) { prefs(c).edit().putBoolean("save_gallery_channels", v).apply(); }

    public static boolean isStreamingEnabled(Context c) { return prefs(c).getBoolean("streaming_enabled", true); }
    public static void setStreamingEnabled(Context c, boolean v) { prefs(c).edit().putBoolean("streaming_enabled", v).apply(); }

    public static boolean isAutoDlPhotos(Context c, String net) {
        return prefs(c).getBoolean("auto_dl_" + net + "_photos", true);
    }
    public static void setAutoDlPhotos(Context c, String net, boolean v) {
        prefs(c).edit().putBoolean("auto_dl_" + net + "_photos", v).apply();
    }

    public static int getAutoDlVideoMb(Context c, String net) {
        int def = "wifi".equals(net) ? 15 : ("mobile".equals(net) ? 10 : 0);
        return prefs(c).getInt("auto_dl_" + net + "_video_mb", def);
    }
    public static void setAutoDlVideoMb(Context c, String net, int mb) {
        prefs(c).edit().putInt("auto_dl_" + net + "_video_mb", mb).apply();
    }

    public static int getAutoDlFileMb(Context c, String net) {
        int def = "wifi".equals(net) ? 3 : ("mobile".equals(net) ? 1 : 0);
        return prefs(c).getInt("auto_dl_" + net + "_file_mb", def);
    }
    public static void setAutoDlFileMb(Context c, String net, int mb) {
        prefs(c).edit().putInt("auto_dl_" + net + "_file_mb", mb).apply();
    }

    public static void resetDataStorageSettings(Context c) {
        prefs(c).edit()
            .putBoolean("auto_dl_mobile", true)
            .putBoolean("auto_dl_mobile_photos", true)
            .putInt("auto_dl_mobile_video_mb", 10)
            .putInt("auto_dl_mobile_file_mb", 1)
            .putBoolean("auto_dl_wifi", true)
            .putBoolean("auto_dl_wifi_photos", true)
            .putInt("auto_dl_wifi_video_mb", 15)
            .putInt("auto_dl_wifi_file_mb", 3)
            .putBoolean("auto_dl_roaming", false)
            .putBoolean("auto_dl_roaming_photos", true)
            .putInt("auto_dl_roaming_video_mb", 0)
            .putInt("auto_dl_roaming_file_mb", 0)
            .putBoolean("save_gallery_private", false)
            .putBoolean("save_gallery_groups", false)
            .putBoolean("save_gallery_channels", false)
            .putBoolean("streaming_enabled", true)
            .apply();
    }

    public static boolean shouldAutoDownload(Context c, String mediaType, long sizeBytes) {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            android.net.NetworkInfo ni = cm != null ? cm.getActiveNetworkInfo() : null;
            if (ni == null || !ni.isConnected()) return false;
            String net;
            if (ni.isRoaming()) {
                if (!isAutoDlRoaming(c)) return false;
                net = "roaming";
            } else if (ni.getType() == android.net.ConnectivityManager.TYPE_WIFI) {
                if (!isAutoDlWifi(c)) return false;
                net = "wifi";
            } else {
                if (!isAutoDlMobile(c)) return false;
                net = "mobile";
            }
            if ("photo".equals(mediaType)) return isAutoDlPhotos(c, net);
            if ("video".equals(mediaType)) {
                int mb = getAutoDlVideoMb(c, net);
                if (mb <= 0) return false;
                return sizeBytes <= 0 || sizeBytes <= (long) mb * 1024L * 1024L;
            }
            if ("file".equals(mediaType)) {
                int mb = getAutoDlFileMb(c, net);
                if (mb <= 0) return false;
                return sizeBytes <= 0 || sizeBytes <= (long) mb * 1024L * 1024L;
            }
            return true;
        } catch (Exception ignored) {
            return true;
        }
    }

    public static boolean shouldSaveToGallery(Context c, String chatType) {
        if ("channel".equals(chatType)) return isSaveGalleryChannels(c);
        if ("group".equals(chatType)) return isSaveGalleryGroups(c);
        return isSaveGalleryPrivate(c);
    }

    public static void saveMediaToGalleryIfNeeded(final Context c, final String chatType, final String uniqueKey,
                                                  final java.io.File srcFile, final android.graphics.Bitmap bmp, final boolean isVideo) {
        if (c == null || uniqueKey == null || uniqueKey.isEmpty()) return;
        if (!shouldSaveToGallery(c, chatType)) return;
        final android.content.Context app = c.getApplicationContext();
        final android.content.SharedPreferences sp = app.getSharedPreferences("metrogram_gallery_saved", Context.MODE_PRIVATE);
        if (sp.getBoolean(uniqueKey, false)) return;
        sp.edit().putBoolean(uniqueKey, true).apply();
        new Thread(() -> {
            try {
                String ext = isVideo ? ".mp4" : ".jpg";
                String name = "WPgram_" + Math.abs(uniqueKey.hashCode()) + "_" + System.currentTimeMillis() + ext;
                String mime = isVideo ? "video/mp4" : "image/jpeg";
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    android.content.ContentValues cv = new android.content.ContentValues();
                    cv.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name);
                    cv.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, mime);
                    cv.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH,
                        (isVideo ? android.os.Environment.DIRECTORY_MOVIES : android.os.Environment.DIRECTORY_PICTURES) + "/WPgram");
                    android.net.Uri uri = app.getContentResolver().insert(
                        isVideo ? android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                                : android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                    if (uri != null) {
                        try (java.io.OutputStream os = app.getContentResolver().openOutputStream(uri)) {
                            if (os != null) {
                                if (srcFile != null && srcFile.exists()) {
                                    try (java.io.FileInputStream fis = new java.io.FileInputStream(srcFile)) {
                                        byte[] buf = new byte[8192];
                                        int n;
                                        while ((n = fis.read(buf)) != -1) os.write(buf, 0, n);
                                    }
                                } else if (bmp != null && !bmp.isRecycled()) {
                                    bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, os);
                                }
                            }
                        }
                    }
                } else {
                    java.io.File dir = new java.io.File(
                        android.os.Environment.getExternalStoragePublicDirectory(
                            isVideo ? android.os.Environment.DIRECTORY_MOVIES : android.os.Environment.DIRECTORY_PICTURES),
                        "WPgram");
                    if (!dir.exists()) dir.mkdirs();
                    java.io.File dst = new java.io.File(dir, name);
                    try (java.io.FileOutputStream fos = new java.io.FileOutputStream(dst)) {
                        if (srcFile != null && srcFile.exists()) {
                            try (java.io.FileInputStream fis = new java.io.FileInputStream(srcFile)) {
                                byte[] buf = new byte[8192];
                                int n;
                                while ((n = fis.read(buf)) != -1) fos.write(buf, 0, n);
                            }
                        } else if (bmp != null && !bmp.isRecycled()) {
                            bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, fos);
                        }
                    }
                    android.media.MediaScannerConnection.scanFile(app, new String[]{dst.getAbsolutePath()}, new String[]{mime}, null);
                }
            } catch (Throwable ignored) {}
        }).start();
    }
}
