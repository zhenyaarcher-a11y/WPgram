package com.metrogram.app;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.ui.MetroCircleButton;
import com.metrogram.app.util.DiskCacheManager;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.ThemeManager;
import java.util.Locale;

public class StorageActivity extends Activity {
    private TextView gbBig, subTv;
    private View barFill;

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
        gbBig.setTextSize(32);
        gbBig.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        gbBig.setTextColor(ThemeManager.textColor(this));
        body.addView(gbBig);

        subTv = new TextView(this);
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

        Button clearBtn = new Button(this);
        clearBtn.setText(Strings.get(this, "clear_cache"));
        clearBtn.setBackgroundColor(ThemeManager.getAccentColor(this));
        clearBtn.setTextColor(0xFFFFFFFF);
        clearBtn.setOnClickListener(v -> {
            DiskCacheManager.get(this).clearAll();
            ApiClient.getJson(this, "/clear_cache", (c, j, e) -> refreshStats());
            refreshStats();
        });
        body.addView(clearBtn);

        root.addView(body);
        setContentView(root);
        refreshStats();
    }

    private void refreshStats() {
        long localBytes = DiskCacheManager.get(this).getTotalBytes();
        int files = DiskCacheManager.get(this).getFileCount();
        double gb = localBytes / (1024.0 * 1024.0 * 1024.0);
        double mb = localBytes / (1024.0 * 1024.0);
        gbBig.setText(String.format(Locale.US, Strings.isEn(this) ? "%.2f / 25 GB" : "%.2f / 25 ГБ", gb));
        subTv.setText(String.format(Locale.US, Strings.isEn(this) ? "%.1f MB • Files: %d" : "%.1f МБ • Файлов: %d", mb, files));
        float pct = Math.min(1f, (float) localBytes / (float) DiskCacheManager.MAX_CACHE_BYTES);
        barFill.post(() -> {
            int fullW = ((View) barFill.getParent()).getWidth();
            barFill.getLayoutParams().width = Math.max(4, Math.round(fullW * pct));
            barFill.requestLayout();
        });
    }
}
