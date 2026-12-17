package com.metrogram.app;

import com.metrogram.app.ui.SwipeBackActivity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.metrogram.app.ui.MetroCircleButton;
import com.metrogram.app.ui.MetroToggleSwitch;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.ThemeManager;

public class ChatSettingsActivity extends SwipeBackActivity {
    private String lastThemeKey = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.applyWindowBars(this);
        lastThemeKey = ThemeManager.isLight(this) + ":" + ThemeManager.getAccentHex(this) + ":" + ThemeManager.getUiScale(this);
        buildUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        String curKey = ThemeManager.isLight(this) + ":" + ThemeManager.getAccentHex(this) + ":" + ThemeManager.getUiScale(this);
        if (!curKey.equals(lastThemeKey)) {
            recreate();
        }
    }

    private void buildUi() {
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
        hdr.setText(Strings.get(this, "chat_settings"));
        hdr.setTextSize(ThemeManager.sp(this, 17));
        hdr.setTextColor(ThemeManager.textColor(this));
        hdr.setPadding(ThemeManager.dp(this, 12), 0, 0, 0);
        top.addView(hdr);
        root.addView(top);

        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = ThemeManager.dp(this, 16);
        box.setPadding(p, ThemeManager.dp(this, 6), p, p);

        box.addView(makeSettingRow(Strings.get(this, "theme"), ThemeManager.getAccentName(this),
            v -> startActivity(new Intent(this, ThemeActivity.class))));

        String curStyleLabel = ThemeManager.isWindowsMobileChatStyle(this)
            ? Strings.get(this, "chat_style_wm") : Strings.get(this, "chat_style_default");
        box.addView(makeSettingRow(Strings.get(this, "chat_style"), curStyleLabel, v -> {
            final String[] labels = {
                Strings.get(this, "chat_style_default"),
                Strings.get(this, "chat_style_wm")
            };
            final String[] vals = {"default", "wm"};
            ThemeManager.alert(this)
                .setTitle(Strings.get(this, "chat_style"))
                .setItems(labels, (d, which) -> {
                    ThemeManager.setChatStyle(this, vals[which]);
                    recreate();
                })
                .show();
        }));

        int scalePct = Math.round(ThemeManager.getUiScale(this) * 100);
        box.addView(makeSettingRow(Strings.get(this, "ui_scale"),
            String.format(java.util.Locale.US, Strings.get(this, "ui_scale_sub"), scalePct), v -> {
            final String[] labels = {
                Strings.get(this, "scale_compact"),
                Strings.get(this, "scale_normal"),
                Strings.get(this, "scale_large"),
                Strings.get(this, "scale_xlarge")
            };
            final float[] vals = {0.85f, 1.0f, 1.15f, 1.30f};
            ThemeManager.alert(this)
                .setTitle(Strings.get(this, "ui_scale"))
                .setItems(labels, (d, which) -> {
                    ThemeManager.setUiScale(this, vals[which]);
                    recreate();
                })
                .show();
        }));

        MetroToggleSwitch rearCamToggle = new MetroToggleSwitch(this, Strings.get(this, "video_rear_cam"));
        rearCamToggle.setTextSize(ThemeManager.sp(this, 16));
        rearCamToggle.setChecked(ThemeManager.isStartVideoRearCamera(this));
        rearCamToggle.setOnCheckedChangeListener((b, checked) -> ThemeManager.setStartVideoRearCamera(this, checked));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
        rlp.topMargin = ThemeManager.dp(this, 10);
        box.addView(rearCamToggle, rlp);

        MetroToggleSwitch enterToggle = new MetroToggleSwitch(this, Strings.get(this, "send_on_enter"));
        enterToggle.setTextSize(ThemeManager.sp(this, 16));
        enterToggle.setChecked(ThemeManager.isSendOnEnter(this));
        enterToggle.setOnCheckedChangeListener((b, checked) -> ThemeManager.setSendOnEnter(this, checked));
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(-1, -2);
        elp.topMargin = ThemeManager.dp(this, 6);
        box.addView(enterToggle, elp);

        MetroToggleSwitch attachPosToggle = new MetroToggleSwitch(this, Strings.get(this, "separate_attach_btn"));
        attachPosToggle.setTextSize(ThemeManager.sp(this, 16));
        attachPosToggle.setChecked(ThemeManager.isSeparateAttachBtn(this));
        attachPosToggle.setOnCheckedChangeListener((b, checked) -> ThemeManager.setSeparateAttachBtn(this, checked));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-1, -2);
        alp.topMargin = ThemeManager.dp(this, 6);
        box.addView(attachPosToggle, alp);

        MetroToggleSwitch wp8BubblesToggle = new MetroToggleSwitch(this, Strings.get(this, "wp8_accent_bubbles"));
        wp8BubblesToggle.setTextSize(ThemeManager.sp(this, 16));
        wp8BubblesToggle.setChecked(ThemeManager.isWp8AccentBubbles(this));
        wp8BubblesToggle.setOnCheckedChangeListener((b, checked) -> ThemeManager.setWp8AccentBubbles(this, checked));
        LinearLayout.LayoutParams wblp = new LinearLayout.LayoutParams(-1, -2);
        wblp.topMargin = ThemeManager.dp(this, 6);
        box.addView(wp8BubblesToggle, wblp);

        MetroToggleSwitch legacyToggle = new MetroToggleSwitch(this, Strings.get(this, "legacy_anims"));
        legacyToggle.setTextSize(ThemeManager.sp(this, 16));
        legacyToggle.setChecked(ThemeManager.isLegacyAnimations(this));
        legacyToggle.setOnCheckedChangeListener((b, checked) -> ThemeManager.setLegacyAnimations(this, checked));
        LinearLayout.LayoutParams lglp = new LinearLayout.LayoutParams(-1, -2);
        lglp.topMargin = ThemeManager.dp(this, 6);
        box.addView(legacyToggle, lglp);

        MetroToggleSwitch geistToggle = new MetroToggleSwitch(this, Strings.isEn(this) ? "Geist UI font" : "Шрифт Geist (в интерфейсе)");
        geistToggle.setTextSize(ThemeManager.sp(this, 16));
        geistToggle.setChecked(ThemeManager.isGeistFont(this));
        geistToggle.setOnCheckedChangeListener((b, checked) -> {
            ThemeManager.setGeistFont(this, checked);
            recreate();
        });
        LinearLayout.LayoutParams gflp = new LinearLayout.LayoutParams(-1, -2);
        gflp.topMargin = ThemeManager.dp(this, 6);
        box.addView(geistToggle, gflp);

        String qrTitle = Strings.isEn(this) ? "quick reaction (double tap)" : "быстрая реакция (двойной тап)";
        String curQr = ThemeManager.getQuickReaction(this);
        box.addView(makeSettingRow(qrTitle, curQr, v -> showQuickReactionPicker()));

        sv.addView(box);
        root.addView(sv, new LinearLayout.LayoutParams(-1, -1));
        setContentView(root);
    }

    private View makeSettingRow(String title, String sub, View.OnClickListener l) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, ThemeManager.dp(this, 12), 0, ThemeManager.dp(this, 12));
        TextView t1 = new TextView(this);
        t1.setText(title);
        t1.setTextSize(ThemeManager.sp(this, 21));
        t1.setTypeface(android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL));
        t1.setTextColor(ThemeManager.textColor(this));
        row.addView(t1);
        if (sub != null && !sub.isEmpty()) {
            TextView t2 = new TextView(this);
            t2.setText(sub);
            t2.setTextSize(ThemeManager.sp(this, 13));
            t2.setTextColor(ThemeManager.subTextColor(this));
            row.addView(t2);
        }
        row.setOnClickListener(l);
        return row;
    }
    private void showQuickReactionPicker() {
        final String[] list = {"👍", "❤️", "🔥", "😂", "😮", "😢", "👏", "🎉", "🤩", "💯", "🙏", "💔"};
        final LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(ThemeManager.dp(this, 14), ThemeManager.dp(this, 10), ThemeManager.dp(this, 14), ThemeManager.dp(this, 10));
        final com.metrogram.app.ui.MetroDialog dlg = ThemeManager.alert(this)
            .setTitle(Strings.isEn(this) ? "Quick reaction" : "Быстрая реакция")
            .setView(wrap)
            .setNegativeButton(Strings.get(this, "cancel"), null)
            .create();
        com.metrogram.app.net.ApiClient.getJson(this, "/get_emoji_map", (c, j, e) -> {
            LinearLayout row = null;
            int cellSz = ThemeManager.dp(this, 46);
            String cur = ThemeManager.getQuickReaction(this);
            for (int i = 0; i < list.length; i++) {
                if (i % 4 == 0) {
                    row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    wrap.addView(row);
                }
                final String em = list[i];
                String url = (c == 200 && j != null) ? j.optString(em, j.optString(em.replace("\uFE0F", ""), "")) : "";
                View cell;
                if (!url.isEmpty() && !url.startsWith("tgs:")) {
                    android.widget.ImageView iv = new android.widget.ImageView(this);
                    iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
                    iv.setPadding(ThemeManager.dp(this, 6), ThemeManager.dp(this, 6), ThemeManager.dp(this, 6), ThemeManager.dp(this, 6));
                    com.metrogram.app.net.ApiClient.loadImage(this, url, true, bmp -> { if (bmp != null) iv.setImageBitmap(bmp); });
                    cell = iv;
                } else {
                    TextView tv = new TextView(this);
                    tv.setText(em);
                    tv.setTextSize(24);
                    tv.setGravity(Gravity.CENTER);
                    cell = tv;
                }
                if (em.equals(cur)) cell.setBackgroundColor(ThemeManager.getAccentColor(this));
                cell.setOnClickListener(v -> {
                    ThemeManager.setQuickReaction(this, em);
                    dlg.dismiss();
                    recreate();
                });
                row.addView(cell, new LinearLayout.LayoutParams(0, cellSz, 1f));
            }
        });
        dlg.show();
    }
}