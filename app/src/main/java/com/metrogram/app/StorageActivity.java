package com.metrogram.app;

import com.metrogram.app.ui.SwipeBackActivity;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.ui.MetroCircleButton;
import com.metrogram.app.util.DiskCacheManager;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.ThemeManager;
import java.io.File;
import java.util.Locale;

public class StorageActivity extends SwipeBackActivity {
    private TextView gbBig, subTv;
    private View barFill;
    private Button clearBtn;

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
        hdr.setText(Strings.get(this, "storage").toUpperCase());
        hdr.setTextSize(17);
        hdr.setTextColor(ThemeManager.textColor(this));
        hdr.setPadding(ThemeManager.dp(this, 12), 0, 0, 0);
        top.addView(hdr);
        root.addView(top);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int p = ThemeManager.dp(this, 16);
        body.setPadding(p, p, p, p);

        gbBig = new TextView(this);
        gbBig.setText(Strings.isEn(this) ? "0.00 / 25 GB" : "0.00 / 25 ГБ");
        gbBig.setTextSize(32);
        gbBig.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        gbBig.setTextColor(ThemeManager.textColor(this));
        body.addView(gbBig);

        subTv = new TextView(this);
        subTv.setText(Strings.isEn(this) ? "Calculating..." : "Подсчёт...");
        subTv.setTextSize(14);
        subTv.setTextColor(ThemeManager.subTextColor(this));
        body.addView(subTv);

        LinearLayout barBg = new LinearLayout(this);
        barBg.setBackgroundColor(ThemeManager.isLight(this) ? 0xFFE0E0E0 : 0xFF2A2A2A);
        LinearLayout.LayoutParams bglp = new LinearLayout.LayoutParams(-1, ThemeManager.dp(this, 8));
        bglp.topMargin = ThemeManager.dp(this, 12);
        bglp.bottomMargin = ThemeManager.dp(this, 18);
        barFill = new View(this);
        barFill.setBackgroundColor(ThemeManager.getAccentColor(this));
        barBg.addView(barFill, new LinearLayout.LayoutParams(0, -1));
        body.addView(barBg, bglp);

        clearBtn = new Button(this);
        clearBtn.setText(Strings.get(this, "clear_cache"));
        clearBtn.setBackgroundColor(ThemeManager.getAccentColor(this));
        clearBtn.setTextColor(0xFFFFFFFF);
        clearBtn.setOnClickListener(v -> clearAllCaches());
        body.addView(clearBtn);

        root.addView(body);
        setContentView(root);
        refreshStats();
    }

    private void clearAllCaches() {
        clearBtn.setEnabled(false);
        clearBtn.setText(Strings.isEn(this) ? "CLEARING..." : "ОЧИСТКА...");
        new Thread(() -> {
            DiskCacheManager.get(this).clearAll();
            deleteDirContents(getCacheDir());
            deleteDirContents(getExternalCacheDir());
            if (Build.VERSION.SDK_INT >= 21) {
                deleteDirContents(getCodeCacheDir());
            }
            getSharedPreferences("metrogram_cache", MODE_PRIVATE).edit().clear().apply();
            runOnUiThread(() -> ApiClient.getJson(this, "/clear_cache", (c, j, e) -> {
                clearBtn.setEnabled(true);
                clearBtn.setText(Strings.get(this, "clear_cache"));
                Toast.makeText(this, Strings.isEn(this) ? "Cache cleared" : "Кэш очищен", Toast.LENGTH_SHORT).show();
                refreshStats();
            }));
        }).start();
    }

    private void refreshStats() {
        ApiClient.getJson(this, "/storage_stats", (c, j, e) -> {
            long tdBytes = (c == 200 && j != null) ? j.optLong("tdlib_bytes", 0L) : 0L;
            long tdFiles = (c == 200 && j != null) ? j.optLong("tdlib_files", 0L) : 0L;

            long[] localAppStats = new long[2];
            collectDirStats(getCacheDir(), localAppStats);
            collectDirStats(getExternalCacheDir(), localAppStats);
            if (Build.VERSION.SDK_INT >= 21) {
                collectDirStats(getCodeCacheDir(), localAppStats);
            }

            long totalBytes = DiskCacheManager.get(this).getTotalBytes() + localAppStats[0] + tdBytes;
            long totalFiles = DiskCacheManager.get(this).getFileCount() + localAppStats[1] + tdFiles;

            double gb = totalBytes / (1024.0 * 1024.0 * 1024.0);
            double mb = totalBytes / (1024.0 * 1024.0);
            gbBig.setText(String.format(Locale.US, Strings.isEn(this) ? "%.2f / 25 GB" : "%.2f / 25 ГБ", gb));
            subTv.setText(String.format(Locale.US, Strings.isEn(this) ? "%.1f MB • Files: %d" : "%.1f МБ • Файлов: %d", mb, totalFiles));
            float pct = Math.min(1f, (float) totalBytes / (float) DiskCacheManager.MAX_CACHE_BYTES);
            barFill.post(() -> {
                int fullW = ((View) barFill.getParent()).getWidth();
                barFill.getLayoutParams().width = Math.max(4, Math.round(fullW * pct));
                barFill.requestLayout();
            });
        });
    }

    private static void collectDirStats(File dir, long[] res) {
        if (dir == null || !dir.exists()) return;
        File[] list = dir.listFiles();
        if (list == null) return;
        for (File f : list) {
            if (f.isDirectory()) collectDirStats(f, res);
            else if (f.isFile()) {
                res[0] += f.length();
                res[1] += 1;
            }
        }
    }

    private static void deleteDirContents(File dir) {
        if (dir == null || !dir.exists()) return;
        File[] list = dir.listFiles();
        if (list == null) return;
        for (File f : list) {
            if (f.isDirectory()) {
                deleteDirContents(f);
                f.delete();
            } else {
                f.delete();
            }
        }
    }
}
