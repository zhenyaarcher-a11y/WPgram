package com.metrogram.app;

import com.metrogram.app.util.Strings;
import com.metrogram.app.ui.SwipeBackActivity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import com.metrogram.app.ui.MetroToggleSwitch;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.metrogram.app.ui.MetroCircleButton;
import com.metrogram.app.util.ThemeManager;
import com.metrogram.app.util.WpSoundHelper;

public class NotificationsActivity extends SwipeBackActivity {
    private final TextView[] soundRows = new TextView[WpSoundHelper.SOUNDS.length];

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
        hdr.setText(Strings.get(this, "notif_title"));
        hdr.setTextSize(ThemeManager.sp(this, 17));
        hdr.setTextColor(ThemeManager.textColor(this));
        hdr.setPadding(ThemeManager.dp(this, 12), 0, 0, 0);
        top.addView(hdr);
        root.addView(top);

        ScrollView sv = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int p = ThemeManager.dp(this, 16);
        body.setPadding(p, p, p, p);

        MetroToggleSwitch toggle = new MetroToggleSwitch(this, Strings.get(this, "notif_enable"));
        toggle.setTextSize(ThemeManager.sp(this, 18));
        toggle.setChecked(WpSoundHelper.isNotificationsEnabled(this));
        toggle.setOnCheckedChangeListener((b, checked) -> WpSoundHelper.setNotificationsEnabled(this, checked));
        body.addView(toggle);

        MetroToggleSwitch mentionToggle = new MetroToggleSwitch(this, Strings.get(this, "notif_mentions"));
        mentionToggle.setTextSize(ThemeManager.sp(this, 15));
        mentionToggle.setChecked(WpSoundHelper.isNotifyOnMentionInMuted(this));
        mentionToggle.setOnCheckedChangeListener((b, checked) -> WpSoundHelper.setNotifyOnMentionInMuted(this, checked));
        body.addView(mentionToggle);

        MetroToggleSwitch uiSoundsToggle = new MetroToggleSwitch(this, Strings.isEn(this) ? "UI interaction sounds" : "Звуки интерфейса");
        uiSoundsToggle.setTextSize(ThemeManager.sp(this, 15));
        uiSoundsToggle.setChecked(WpSoundHelper.isUiSoundsEnabled(this));
        uiSoundsToggle.setOnCheckedChangeListener((b, checked) -> WpSoundHelper.setUiSoundsEnabled(this, checked));
        body.addView(uiSoundsToggle);

        TextView sub = new TextView(this);
        sub.setText(Strings.get(this, "notif_sound_hdr"));
        sub.setTextSize(12);
        sub.setTextColor(ThemeManager.getAccentColor(this));
        sub.setPadding(0, ThemeManager.dp(this, 20), 0, ThemeManager.dp(this, 8));
        body.addView(sub);

        for (int i = 0; i < WpSoundHelper.SOUNDS.length; i++) {
            final String key = WpSoundHelper.SOUNDS[i][0];
            final String label = WpSoundHelper.getSoundLabel(this, key);
            TextView tv = new TextView(this);
            tv.setText(label);
            tv.setTextSize(ThemeManager.sp(this, 17));
            tv.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
            tv.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 12), ThemeManager.dp(this, 10), ThemeManager.dp(this, 12));
            tv.setOnClickListener(v -> {
                WpSoundHelper.setSelectedSound(this, key);
                refreshSelection();
                WpSoundHelper.playSelectedSound(this);
            });
            soundRows[i] = tv;
            body.addView(tv);
        }

        refreshSelection();
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(-1, -1));
        setContentView(root);
    }

    private void refreshSelection() {
        String cur = WpSoundHelper.getSelectedSound(this);
        int acc = ThemeManager.getAccentColor(this);
        int txt = ThemeManager.textColor(this);
        for (int i = 0; i < WpSoundHelper.SOUNDS.length; i++) {
            boolean sel = WpSoundHelper.SOUNDS[i][0].equals(cur);
            soundRows[i].setTextColor(sel ? 0xFFFFFFFF : txt);
            soundRows[i].setBackgroundColor(sel ? acc : 0x00000000);
        }
    }
}
