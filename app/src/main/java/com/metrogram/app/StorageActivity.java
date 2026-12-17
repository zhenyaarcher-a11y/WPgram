package com.metrogram.app;

import com.metrogram.app.ui.SwipeBackActivity;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.ui.MetroCircleButton;
import com.metrogram.app.ui.MetroToggleSwitch;
import com.metrogram.app.util.DiskCacheManager;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.ThemeManager;
import java.io.File;
import java.util.Locale;

public class StorageActivity extends SwipeBackActivity {
    private TextView gbBig, subTv;
    private View barFill;
    private Button clearBtn;

    private MetroToggleSwitch swMobile, swWifi, swRoaming;
    private MetroToggleSwitch swGalPrivate, swGalGroups, swGalChannels;
    private MetroToggleSwitch swStreaming;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.applyWindowBars(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(ThemeManager.bgColor(this));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 8), ThemeManager.dp(this, 12), ThemeManager.dp(this, 8));
        MetroCircleButton back = new MetroCircleButton(this, MetroCircleButton.IconType.BACK);
        back.setOnClickListener(v -> finish());
        top.addView(back, new LinearLayout.LayoutParams(ThemeManager.dp(this, 32), ThemeManager.dp(this, 32)));
        TextView hdr = new TextView(this);
        hdr.setText(Strings.get(this, "storage").toUpperCase());
        hdr.setTextSize(ThemeManager.sp(this, 17));
        hdr.setTextColor(ThemeManager.textColor(this));
        hdr.setPadding(ThemeManager.dp(this, 12), 0, 0, 0);
        top.addView(hdr);
        root.addView(top);

        ScrollView sv = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int p = ThemeManager.dp(this, 16);
        body.setPadding(p, p, p, ThemeManager.dp(this, 28));

        gbBig = new TextView(this);
        gbBig.setText(Strings.isEn(this) ? "0.00 / 25 GB" : "0.00 / 25 ГБ");
        gbBig.setTextSize(ThemeManager.sp(this, 32));
        gbBig.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        gbBig.setTextColor(ThemeManager.textColor(this));
        body.addView(gbBig);

        subTv = new TextView(this);
        subTv.setText(Strings.isEn(this) ? "Calculating..." : "Подсчёт...");
        subTv.setTextSize(ThemeManager.sp(this, 14));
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

        // --- Автозагрузка медиа ---
        body.addView(makeSectionHeader(Strings.get(this, "auto_dl_hdr")));

        swMobile = new MetroToggleSwitch(this, Strings.get(this, "auto_dl_mobile"));
        swMobile.setTextSize(ThemeManager.sp(this, 16));
        swMobile.setSubtitle(formatAutoDlSub("mobile"));
        swMobile.setChecked(ThemeManager.isAutoDlMobile(this));
        swMobile.setOnCheckedChangeListener((v, ch) -> ThemeManager.setAutoDlMobile(this, ch));
        swMobile.setOnBodyClickListener(v -> showAutoDlDialog("mobile", Strings.get(this, "auto_dl_mobile"), swMobile));
        body.addView(swMobile);

        swWifi = new MetroToggleSwitch(this, Strings.get(this, "auto_dl_wifi"));
        swWifi.setTextSize(ThemeManager.sp(this, 16));
        swWifi.setSubtitle(formatAutoDlSub("wifi"));
        swWifi.setChecked(ThemeManager.isAutoDlWifi(this));
        swWifi.setOnCheckedChangeListener((v, ch) -> ThemeManager.setAutoDlWifi(this, ch));
        swWifi.setOnBodyClickListener(v -> showAutoDlDialog("wifi", Strings.get(this, "auto_dl_wifi"), swWifi));
        body.addView(swWifi);

        swRoaming = new MetroToggleSwitch(this, Strings.get(this, "auto_dl_roaming"));
        swRoaming.setTextSize(ThemeManager.sp(this, 16));
        swRoaming.setSubtitle(formatAutoDlSub("roaming"));
        swRoaming.setChecked(ThemeManager.isAutoDlRoaming(this));
        swRoaming.setOnCheckedChangeListener((v, ch) -> ThemeManager.setAutoDlRoaming(this, ch));
        swRoaming.setOnBodyClickListener(v -> showAutoDlDialog("roaming", Strings.get(this, "auto_dl_roaming"), swRoaming));
        body.addView(swRoaming);

        TextView resetTv = new TextView(this);
        resetTv.setText(Strings.get(this, "reset_dl_settings"));
        resetTv.setTextSize(ThemeManager.sp(this, 15));
        resetTv.setTextColor(0xFFE53935);
        resetTv.setPadding(0, ThemeManager.dp(this, 12), 0, ThemeManager.dp(this, 12));
        resetTv.setOnClickListener(v -> {
            ThemeManager.resetDataStorageSettings(this);
            syncTogglesFromPrefs();
            Toast.makeText(this, Strings.get(this, "reset_dl_done"), Toast.LENGTH_SHORT).show();
        });
        body.addView(resetTv);

        // --- Сохранять в галерее ---
        body.addView(makeSectionHeader(Strings.get(this, "save_gallery_hdr")));

        swGalPrivate = new MetroToggleSwitch(this, Strings.get(this, "save_gal_private"));
        swGalPrivate.setTextSize(ThemeManager.sp(this, 16));
        swGalPrivate.setChecked(ThemeManager.isSaveGalleryPrivate(this));
        swGalPrivate.setSubtitle(Strings.get(this, ThemeManager.isSaveGalleryPrivate(this) ? "yes_word" : "no_word"));
        swGalPrivate.setOnCheckedChangeListener((v, ch) -> {
            ThemeManager.setSaveGalleryPrivate(this, ch);
            swGalPrivate.setSubtitle(Strings.get(this, ch ? "yes_word" : "no_word"));
        });
        body.addView(swGalPrivate);

        swGalGroups = new MetroToggleSwitch(this, Strings.get(this, "save_gal_groups"));
        swGalGroups.setTextSize(ThemeManager.sp(this, 16));
        swGalGroups.setChecked(ThemeManager.isSaveGalleryGroups(this));
        swGalGroups.setSubtitle(Strings.get(this, ThemeManager.isSaveGalleryGroups(this) ? "yes_word" : "no_word"));
        swGalGroups.setOnCheckedChangeListener((v, ch) -> {
            ThemeManager.setSaveGalleryGroups(this, ch);
            swGalGroups.setSubtitle(Strings.get(this, ch ? "yes_word" : "no_word"));
        });
        body.addView(swGalGroups);

        swGalChannels = new MetroToggleSwitch(this, Strings.get(this, "save_gal_channels"));
        swGalChannels.setTextSize(ThemeManager.sp(this, 16));
        swGalChannels.setChecked(ThemeManager.isSaveGalleryChannels(this));
        swGalChannels.setSubtitle(Strings.get(this, ThemeManager.isSaveGalleryChannels(this) ? "yes_word" : "no_word"));
        swGalChannels.setOnCheckedChangeListener((v, ch) -> {
            ThemeManager.setSaveGalleryChannels(this, ch);
            swGalChannels.setSubtitle(Strings.get(this, ch ? "yes_word" : "no_word"));
        });
        body.addView(swGalChannels);

        // --- Стриминг ---
        body.addView(makeSectionHeader(Strings.get(this, "streaming_hdr")));

        swStreaming = new MetroToggleSwitch(this, Strings.get(this, "streaming_toggle"));
        swStreaming.setTextSize(ThemeManager.sp(this, 16));
        swStreaming.setChecked(ThemeManager.isStreamingEnabled(this));
        swStreaming.setOnCheckedChangeListener((v, ch) -> ThemeManager.setStreamingEnabled(this, ch));
        body.addView(swStreaming);

        TextView streamDesc = new TextView(this);
        streamDesc.setText(Strings.get(this, "streaming_desc"));
        streamDesc.setTextSize(ThemeManager.sp(this, 12.5f));
        streamDesc.setTextColor(ThemeManager.subTextColor(this));
        streamDesc.setPadding(0, ThemeManager.dp(this, 2), 0, ThemeManager.dp(this, 12));
        body.addView(streamDesc);

        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(-1, -1));
        setContentView(root);
        refreshStats();
    }

    private TextView makeSectionHeader(String title) {
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextSize(ThemeManager.sp(this, 12.5f));
        if (Build.VERSION.SDK_INT >= 21) tv.setLetterSpacing(0.08f);
        tv.setTextColor(ThemeManager.getAccentColor(this));
        tv.setPadding(0, ThemeManager.dp(this, 22), 0, ThemeManager.dp(this, 6));
        return tv;
    }

    private String formatAutoDlSub(String net) {
        boolean en = Strings.isEn(this);
        boolean ph = ThemeManager.isAutoDlPhotos(this, net);
        int vMb = ThemeManager.getAutoDlVideoMb(this, net);
        int fMb = ThemeManager.getAutoDlFileMb(this, net);
        java.util.ArrayList<String> parts = new java.util.ArrayList<>();
        if (ph) parts.add(en ? "Photos" : "Фото");
        if (vMb > 0) parts.add((en ? "Videos (" : "Видео (") + vMb + " MB)");
        if (fMb > 0) parts.add((en ? "Files (" : "Файлы (") + fMb + " MB)");
        if (parts.isEmpty()) return Strings.get(this, "no_word");
        return android.text.TextUtils.join(", ", parts);
    }

    private void showAutoDlDialog(String net, String title, MetroToggleSwitch targetSwitch) {
        boolean en = Strings.isEn(this);
        LinearLayout dlgBox = new LinearLayout(this);
        dlgBox.setOrientation(LinearLayout.VERTICAL);
        int p = ThemeManager.dp(this, 16);
        dlgBox.setPadding(p, ThemeManager.dp(this, 8), p, ThemeManager.dp(this, 8));

        MetroToggleSwitch phSw = new MetroToggleSwitch(this, en ? "Photos" : "Фото");
        phSw.setChecked(ThemeManager.isAutoDlPhotos(this, net));
        phSw.setOnCheckedChangeListener((v, ch) -> {
            ThemeManager.setAutoDlPhotos(this, net, ch);
            targetSwitch.setSubtitle(formatAutoDlSub(net));
        });
        dlgBox.addView(phSw);

        final int[] vidOpts = {0, 5, 10, 15, 30, 50, 100};
        final int[] fileOpts = {0, 1, 3, 5, 10, 25};

        TextView vidTv = new TextView(this);
        vidTv.setTextSize(ThemeManager.sp(this, 15));
        vidTv.setTextColor(ThemeManager.textColor(this));
        vidTv.setPadding(0, ThemeManager.dp(this, 12), 0, ThemeManager.dp(this, 12));
        Runnable updVid = () -> {
            int cur = ThemeManager.getAutoDlVideoMb(this, net);
            vidTv.setText((en ? "Videos limit: " : "Видео до: ") + (cur <= 0 ? (en ? "Off" : "Выкл") : (cur + " MB")));
        };
        updVid.run();
        vidTv.setOnClickListener(v -> {
            String[] labels = new String[vidOpts.length];
            for (int i = 0; i < vidOpts.length; i++) {
                labels[i] = vidOpts[i] <= 0 ? (en ? "Off" : "Выкл") : (vidOpts[i] + " MB");
            }
            ThemeManager.alert(this)
                .setTitle(en ? "Videos size limit" : "Лимит видео")
                .setItems(labels, (d, w) -> {
                    ThemeManager.setAutoDlVideoMb(this, net, vidOpts[w]);
                    updVid.run();
                    targetSwitch.setSubtitle(formatAutoDlSub(net));
                }).show();
        });
        dlgBox.addView(vidTv);

        TextView fileTv = new TextView(this);
        fileTv.setTextSize(ThemeManager.sp(this, 15));
        fileTv.setTextColor(ThemeManager.textColor(this));
        fileTv.setPadding(0, ThemeManager.dp(this, 12), 0, ThemeManager.dp(this, 12));
        Runnable updFile = () -> {
            int cur = ThemeManager.getAutoDlFileMb(this, net);
            fileTv.setText((en ? "Files limit: " : "Файлы до: ") + (cur <= 0 ? (en ? "Off" : "Выкл") : (cur + " MB")));
        };
        updFile.run();
        fileTv.setOnClickListener(v -> {
            String[] labels = new String[fileOpts.length];
            for (int i = 0; i < fileOpts.length; i++) {
                labels[i] = fileOpts[i] <= 0 ? (en ? "Off" : "Выкл") : (fileOpts[i] + " MB");
            }
            ThemeManager.alert(this)
                .setTitle(en ? "Files size limit" : "Лимит файлов")
                .setItems(labels, (d, w) -> {
                    ThemeManager.setAutoDlFileMb(this, net, fileOpts[w]);
                    updFile.run();
                    targetSwitch.setSubtitle(formatAutoDlSub(net));
                }).show();
        });
        dlgBox.addView(fileTv);

        ThemeManager.alert(this)
            .setTitle(title)
            .setView(dlgBox)
            .setPositiveButton(Strings.get(this, "close"), null)
            .show();
    }

    private void syncTogglesFromPrefs() {
        swMobile.setChecked(ThemeManager.isAutoDlMobile(this));
        swMobile.setSubtitle(formatAutoDlSub("mobile"));
        swWifi.setChecked(ThemeManager.isAutoDlWifi(this));
        swWifi.setSubtitle(formatAutoDlSub("wifi"));
        swRoaming.setChecked(ThemeManager.isAutoDlRoaming(this));
        swRoaming.setSubtitle(formatAutoDlSub("roaming"));
        boolean gp = ThemeManager.isSaveGalleryPrivate(this);
        swGalPrivate.setChecked(gp);
        swGalPrivate.setSubtitle(Strings.get(this, gp ? "yes_word" : "no_word"));
        boolean gg = ThemeManager.isSaveGalleryGroups(this);
        swGalGroups.setChecked(gg);
        swGalGroups.setSubtitle(Strings.get(this, gg ? "yes_word" : "no_word"));
        boolean gc = ThemeManager.isSaveGalleryChannels(this);
        swGalChannels.setChecked(gc);
        swGalChannels.setSubtitle(Strings.get(this, gc ? "yes_word" : "no_word"));
        swStreaming.setChecked(ThemeManager.isStreamingEnabled(this));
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
