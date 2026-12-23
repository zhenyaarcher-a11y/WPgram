package com.metrogram.app.util;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Build;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.style.MetricAffectingSpan;
import android.text.style.StyleSpan;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Resolves custom Unicode nickname fonts (Mathematical Alphanumeric Symbols, Fraktur, Script,
 * Double-Struck, Fullwidth, Small Caps, Enclosed) so they never render as tofu [x] boxes:
 * 1) Automatically downloads and caches OFL NotoSansMath-Regular.ttf on first missing glyph.
 * 2) Applies NotoSansMath via MetricAffectingSpan for unsupported glyphs when available.
 * 3) Falls back immediately to styled ASCII (Bold/Italic/Mono) for any glyph still missing.
 */
public class NicknameFontHelper {
    private static final String FONT_URL =
        "https://raw.githubusercontent.com/google/fonts/main/ofl/notosansmath/NotoSansMath-Regular.ttf";
    private static final String PREF_FAIL_TS = "nick_font_fail_ts";
    private static volatile Typeface mathTypeface;
    private static final AtomicBoolean downloading = new AtomicBoolean(false);
    private static Paint sysPaint;
    private static Paint mathPaint;

    public static void ensureLoaded(final Context ctx) {
        if (ctx == null || mathTypeface != null) return;
        File f = getFontFile(ctx);
        if (f.exists() && f.length() > 50_000) {
            try {
                Typeface tf = Typeface.createFromFile(f);
                if (tf != null) {
                    mathTypeface = tf;
                    Paint mp = new Paint();
                    mp.setTypeface(tf);
                    mathPaint = mp;
                }
            } catch (Exception ignored) {}
        }
    }

    private static File getFontFile(Context ctx) {
        File dir = new File(ctx.getFilesDir(), "fonts");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, "NotoSansMath-Regular.ttf");
    }

    private static void triggerDownloadAsync(final Context ctx) {
        if (ctx == null || mathTypeface != null) return;
        final Context appCtx = ctx.getApplicationContext();
        File f = getFontFile(appCtx);
        if (f.exists() && f.length() > 50_000) {
            ensureLoaded(appCtx);
            return;
        }
        SharedPreferences prefs = appCtx.getSharedPreferences("metrogram_prefs", Context.MODE_PRIVATE);
        long lastFail = prefs.getLong(PREF_FAIL_TS, 0L);
        if (System.currentTimeMillis() - lastFail < 30 * 60_000L) return;
        if (!downloading.compareAndSet(false, true)) return;

        new Thread(() -> {
            HttpURLConnection conn = null;
            File tmp = new File(f.getParentFile(), "NotoSansMath-Regular.tmp");
            try {
                conn = (HttpURLConnection) new URL(FONT_URL).openConnection();
                conn.setConnectTimeout(10_000);
                conn.setReadTimeout(20_000);
                conn.setInstanceFollowRedirects(true);
                if (conn.getResponseCode() == 200) {
                    try (InputStream in = conn.getInputStream();
                         FileOutputStream out = new FileOutputStream(tmp)) {
                        byte[] buf = new byte[8192];
                        int r;
                        while ((r = in.read(buf)) != -1) out.write(buf, 0, r);
                    }
                    if (tmp.length() > 50_000 && tmp.renameTo(f)) {
                        ensureLoaded(appCtx);
                    } else {
                        tmp.delete();
                        prefs.edit().putLong(PREF_FAIL_TS, System.currentTimeMillis()).apply();
                    }
                } else {
                    prefs.edit().putLong(PREF_FAIL_TS, System.currentTimeMillis()).apply();
                }
            } catch (Exception e) {
                if (tmp.exists()) tmp.delete();
                prefs.edit().putLong(PREF_FAIL_TS, System.currentTimeMillis()).apply();
            } finally {
                if (conn != null) conn.disconnect();
                downloading.set(false);
            }
        }).start();
    }

    private static boolean isPotentiallyStyled(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isHighSurrogate(c) || (c >= 0x1D00 && c <= 0x1DBF)
                    || (c >= 0x2100 && c <= 0x214F)
                    || (c >= 0x24B6 && c <= 0x24FF)
                    || (c >= 0xFF01 && c <= 0xFF5E)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasSystemGlyph(String ch) {
        if (Build.VERSION.SDK_INT >= 23) {
            if (sysPaint == null) sysPaint = new Paint();
            return sysPaint.hasGlyph(ch);
        }
        // On API 21-22, assume BMP ASCII/Cyrillic is present, while U+1D400..U+1D7FF is typically missing
        int cp = Character.codePointAt(ch, 0);
        return cp < 0x1D400 || cp > 0x1D7FF;
    }

    private static boolean hasMathGlyph(String ch) {
        if (mathTypeface == null) return false;
        if (Build.VERSION.SDK_INT >= 23 && mathPaint != null) {
            return mathPaint.hasGlyph(ch);
        }
        int cp = Character.codePointAt(ch, 0);
        return cp >= 0x1D400 && cp <= 0x1D7FF;
    }

    public static CharSequence format(Context ctx, CharSequence input) {
        if (input == null || input.length() == 0) return input;
        String s = input.toString();
        if (!isPotentiallyStyled(s)) return input;

        ensureLoaded(ctx);
        SpannableStringBuilder out = null;
        int len = s.length();

        for (int i = 0; i < len; ) {
            int cp = s.codePointAt(i);
            int charCount = Character.charCount(cp);
            int outStart = out != null ? out.length() : i;
            String ch = s.substring(i, i + charCount);

            boolean isStyledBlock = (cp >= 0x1D400 && cp <= 0x1D7FF)
                    || (cp >= 0x2100 && cp <= 0x214F)
                    || (cp >= 0x1D00 && cp <= 0x1D2B)
                    || (cp >= 0x24B6 && cp <= 0x24EA)
                    || (cp >= 0x1F130 && cp <= 0x1F189)
                    || (cp >= 0xFF01 && cp <= 0xFF5E);

            if (isStyledBlock && !hasSystemGlyph(ch)) {
                if (out == null) {
                    out = new SpannableStringBuilder(s.substring(0, i));
                }
                if (cp >= 0x1D400 && cp <= 0x1D7FF && hasMathGlyph(ch)) {
                    out.append(ch);
                    final Typeface tf = mathTypeface;
                    out.setSpan(new CustomTypefaceSpan(tf), outStart, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                } else {
                    if (cp >= 0x1D400 && cp <= 0x1D7FF && mathTypeface == null) {
                        triggerDownloadAsync(ctx);
                    }
                    int[] mapped = mapStyledCodePoint(cp);
                    if (mapped != null) {
                        out.append((char) mapped[0]);
                        int style = mapped[1];
                        if (style == 4) {
                            final Typeface mono = ThemeManager.geistMonoTypeface(ctx);
                            out.setSpan(new CustomTypefaceSpan(mono), outStart, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        } else if (style != Typeface.NORMAL) {
                            out.setSpan(new StyleSpan(style), outStart, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        }
                    } else {
                        out.append(ch);
                    }
                }
            } else if (out != null) {
                out.append(ch);
            }
            i += charCount;
        }
        return out != null ? out : input;
    }

    private static class CustomTypefaceSpan extends MetricAffectingSpan {
        private final Typeface tf;
        CustomTypefaceSpan(Typeface tf) { this.tf = tf; }
        @Override public void updateDrawState(TextPaint tp) { if (tf != null) tp.setTypeface(tf); }
        @Override public void updateMeasureState(TextPaint tp) { if (tf != null) tp.setTypeface(tf); }
    }

    /**
     * Maps styled Unicode codepoint to {asciiChar, styleFlag} where styleFlag 4 = monospace.
     */
    private static int[] mapStyledCodePoint(int cp) {
        // Mathematical Alphanumeric Symbols (U+1D400..U+1D6A3, 26-letter blocks)
        if (cp >= 0x1D400 && cp <= 0x1D6A3) {
            int offset = cp - 0x1D400;
            int block = offset / 26;
            int idx = offset % 26;
            // Blocks:
            // 0: Bold A-Z, 1: Bold a-z
            // 2: Italic A-Z, 3: Italic a-z
            // 4: Bold Italic A-Z, 5: Bold Italic a-z
            // 6: Script A-Z, 7: Script a-z
            // 8: Bold Script A-Z, 9: Bold Script a-z
            // 10: Fraktur A-Z, 11: Fraktur a-z
            // 12: Double-Struck A-Z, 13: Double-Struck a-z
            // 14: Bold Fraktur A-Z, 15: Bold Fraktur a-z
            // 16: Sans A-Z, 17: Sans a-z
            // 18: Sans Bold A-Z, 19: Sans Bold a-z
            // 20: Sans Italic A-Z, 21: Sans Italic a-z
            // 22: Sans Bold Italic A-Z, 23: Sans Bold Italic a-z
            // 24: Monospace A-Z, 25: Monospace a-z
            char ch = (char) (((block % 2 == 0) ? 'A' : 'a') + idx);
            int style = Typeface.NORMAL;
            int kind = block / 2;
            if (kind == 0 || kind == 4 || kind == 7 || kind == 9) style = Typeface.BOLD;
            else if (kind == 1 || kind == 3 || kind == 10) style = Typeface.ITALIC;
            else if (kind == 2 || kind == 11) style = Typeface.BOLD_ITALIC;
            else if (kind == 12) style = 4; // Monospace
            return new int[]{ch, style};
        }
        // Mathematical Digits (U+1D7CE..U+1D7FF)
        if (cp >= 0x1D7CE && cp <= 0x1D7FF) {
            int offset = cp - 0x1D7CE;
            int block = offset / 10;
            int digit = offset % 10;
            int style = (block == 0 || block == 3) ? Typeface.BOLD : (block == 4 ? 4 : Typeface.NORMAL);
            return new int[]{(char) ('0' + digit), style};
        }
        // Fullwidth ASCII (U+FF01..U+FF5E)
        if (cp >= 0xFF01 && cp <= 0xFF5E) {
            return new int[]{(char) (cp - 0xFF01 + 0x21), Typeface.NORMAL};
        }
        // Circled letters (U+24B6..U+24E9)
        if (cp >= 0x24B6 && cp <= 0x24CF) return new int[]{(char) ('A' + (cp - 0x24B6)), Typeface.BOLD};
        if (cp >= 0x24D0 && cp <= 0x24E9) return new int[]{(char) ('a' + (cp - 0x24D0)), Typeface.NORMAL};
        // Squared / Negative Squared Latin (U+1F130..U+1F189)
        if (cp >= 0x1F130 && cp <= 0x1F149) return new int[]{(char) ('A' + (cp - 0x1F130)), Typeface.BOLD};
        if (cp >= 0x1F150 && cp <= 0x1F169) return new int[]{(char) ('A' + (cp - 0x1F150)), Typeface.BOLD};
        if (cp >= 0x1F170 && cp <= 0x1F189) return new int[]{(char) ('A' + (cp - 0x1F170)), Typeface.BOLD};
        // Letterlike symbols exceptions (Planck, Script/Fraktur/Double-Struck holes in U+2100..U+214F)
        switch (cp) {
            case 0x2102: return new int[]{'C', Typeface.BOLD};
            case 0x210A: return new int[]{'g', Typeface.ITALIC};
            case 0x210B: case 0x210C: case 0x210D: return new int[]{'H', Typeface.BOLD};
            case 0x210E: return new int[]{'h', Typeface.ITALIC};
            case 0x2110: case 0x2111: return new int[]{'I', Typeface.BOLD};
            case 0x2112: return new int[]{'L', Typeface.ITALIC};
            case 0x2113: return new int[]{'l', Typeface.ITALIC};
            case 0x2115: return new int[]{'N', Typeface.BOLD};
            case 0x2119: return new int[]{'P', Typeface.BOLD};
            case 0x211A: return new int[]{'Q', Typeface.BOLD};
            case 0x211B: case 0x211C: case 0x211D: return new int[]{'R', Typeface.BOLD};
            case 0x2124: return new int[]{'Z', Typeface.BOLD};
            case 0x2128: return new int[]{'Z', Typeface.BOLD};
            case 0x212C: return new int[]{'B', Typeface.ITALIC};
            case 0x212D: return new int[]{'C', Typeface.BOLD};
            case 0x212F: return new int[]{'e', Typeface.ITALIC};
            case 0x2130: return new int[]{'E', Typeface.ITALIC};
            case 0x2131: return new int[]{'F', Typeface.ITALIC};
            case 0x2133: return new int[]{'M', Typeface.ITALIC};
            case 0x2134: return new int[]{'o', Typeface.ITALIC};
        }
        // Common Small Caps
        switch (cp) {
            case 0x1D00: return new int[]{'A', Typeface.NORMAL};
            case 0x1D04: return new int[]{'C', Typeface.NORMAL};
            case 0x1D05: return new int[]{'D', Typeface.NORMAL};
            case 0x1D07: return new int[]{'E', Typeface.NORMAL};
            case 0x1D0A: return new int[]{'J', Typeface.NORMAL};
            case 0x1D0B: return new int[]{'K', Typeface.NORMAL};
            case 0x1D0D: return new int[]{'M', Typeface.NORMAL};
            case 0x1D0F: return new int[]{'O', Typeface.NORMAL};
            case 0x1D18: return new int[]{'P', Typeface.NORMAL};
            case 0x1D1B: return new int[]{'T', Typeface.NORMAL};
            case 0x1D1C: return new int[]{'U', Typeface.NORMAL};
            case 0x1D20: return new int[]{'V', Typeface.NORMAL};
            case 0x1D21: return new int[]{'W', Typeface.NORMAL};
            case 0x1D22: return new int[]{'Z', Typeface.NORMAL};
        }
        return null;
    }
}
