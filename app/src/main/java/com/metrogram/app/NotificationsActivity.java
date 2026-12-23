package com.metrogram.app;

import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.metrogram.app.ui.MetroCircleButton;
import com.metrogram.app.ui.MetroToggleSwitch;
import com.metrogram.app.ui.SwipeBackActivity;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.ThemeManager;
import com.metrogram.app.util.WpSoundHelper;

public class NotificationsActivity extends SwipeBackActivity {
    private boolean soundDropdownOpen = false;
    private LinearLayout soundClosedBox, soundListBox;
    private ScrollView soundOpenBox;
    private TextView soundValueTv;
    private View dismissOverlay;
    private final TextView[] soundRows = new TextView[WpSoundHelper.SOUNDS.length];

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

        boolean light = ThemeManager.isLight(this);
        int bgCol = ThemeManager.bgColor(this);
        int txtCol = ThemeManager.textColor(this);
        int subCol = ThemeManager.subTextColor(this);
        int accCol = ThemeManager.getAccentColor(this);

        FrameLayout outer = new FrameLayout(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bgCol);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 8), ThemeManager.dp(this, 12), ThemeManager.dp(this, 8));
        MetroCircleButton back = new MetroCircleButton(this, MetroCircleButton.IconType.BACK);
        back.setOnClickListener(v -> finish());
        top.addView(back, new LinearLayout.LayoutParams(ThemeManager.dp(this, 32), ThemeManager.dp(this, 32)));
        TextView hdr = new TextView(this);
        hdr.setText(Strings.get(this, "notif_title"));
        hdr.setTextSize(ThemeManager.sp(this, 15.5f));
        hdr.setTextColor(txtCol);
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
        sub.setTextSize(ThemeManager.sp(this, 13));
        sub.setTextColor(subCol);
        sub.setPadding(0, ThemeManager.dp(this, 20), 0, ThemeManager.dp(this, 6));
        body.addView(sub);

        // WP8 dropdown selector (same style & animation as ThemeActivity)
        soundClosedBox = new LinearLayout(this);
        soundClosedBox.setOrientation(LinearLayout.HORIZONTAL);
        soundClosedBox.setGravity(Gravity.CENTER_VERTICAL);
        soundClosedBox.setMinimumHeight(ThemeManager.dp(this, 36));
        soundClosedBox.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 5), ThemeManager.dp(this, 10), ThemeManager.dp(this, 5));
        soundClosedBox.setBackground(makeWpBorderRect(0x00000000, txtCol));

        soundValueTv = new TextView(this);
        soundValueTv.setTextSize(ThemeManager.sp(this, 15.5f));
        soundValueTv.setTextColor(txtCol);
        soundClosedBox.addView(soundValueTv, new LinearLayout.LayoutParams(-1, -2));
        soundClosedBox.setOnClickListener(v -> toggleSoundDropdown(true));
        body.addView(soundClosedBox, new LinearLayout.LayoutParams(-1, -2));

        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(-1, -1));
        outer.addView(root, new FrameLayout.LayoutParams(-1, -1));

        // Full-screen transparent overlay to collapse dropdown on outside tap
        dismissOverlay = new View(this);
        dismissOverlay.setVisibility(View.GONE);
        dismissOverlay.setClickable(true);
        dismissOverlay.setOnClickListener(v -> toggleSoundDropdown(false));
        outer.addView(dismissOverlay, new FrameLayout.LayoutParams(-1, -1));

        // Expanded WP8 sound menu
        soundOpenBox = new ScrollView(this);
        soundOpenBox.setVisibility(View.GONE);
        int openBg = light ? 0xFF1A1A1A : 0xFFFFFFFF;
        soundOpenBox.setBackground(makeWpBorderRect(openBg, accCol));
        soundListBox = new LinearLayout(this);
        soundListBox.setOrientation(LinearLayout.VERTICAL);
        soundListBox.setPadding(0, ThemeManager.dp(this, 4), 0, ThemeManager.dp(this, 4));
        for (int i = 0; i < WpSoundHelper.SOUNDS.length; i++) {
            final String key = WpSoundHelper.SOUNDS[i][0];
            final String label = WpSoundHelper.getSoundLabel(this, key);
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
                toggleSoundDropdown(false);
                WpSoundHelper.setSelectedSound(this, key);
                refreshSelection();
                WpSoundHelper.playSelectedSound(this);
            });
            soundRows[i] = tv;
            soundListBox.addView(tv);
        }
        soundOpenBox.addView(soundListBox);
        outer.addView(soundOpenBox, new FrameLayout.LayoutParams(-1, -2));

        refreshSelection();
        setContentView(outer);
    }

    private void positionSoundOpenBox() {
        if (soundClosedBox == null || soundOpenBox == null) return;
        int[] boxLoc = new int[2];
        int[] parentLoc = new int[2];
        soundClosedBox.getLocationInWindow(boxLoc);
        View parent = (View) soundOpenBox.getParent();
        parent.getLocationInWindow(parentLoc);
        int topMargin = boxLoc[1] - parentLoc[1];
        int availH = parent.getHeight() - topMargin - ThemeManager.dp(this, 16);
        int maxH = Math.max(ThemeManager.dp(this, 120), Math.min(availH, ThemeManager.dp(this, 320)));
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) soundOpenBox.getLayoutParams();
        lp.width = soundClosedBox.getWidth();
        lp.leftMargin = boxLoc[0] - parentLoc[0];
        lp.topMargin = topMargin;
        soundListBox.measure(
            View.MeasureSpec.makeMeasureSpec(lp.width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        );
        int desiredH = soundListBox.getMeasuredHeight() + ThemeManager.dp(this, 8);
        lp.height = Math.min(desiredH, maxH);
        soundOpenBox.setLayoutParams(lp);
    }

    private void toggleSoundDropdown(boolean open) {
        if (soundDropdownOpen == open) return;
        soundDropdownOpen = open;
        soundOpenBox.animate().cancel();
        if (open) {
            positionSoundOpenBox();
            dismissOverlay.setVisibility(View.VISIBLE);
            soundOpenBox.setVisibility(View.VISIBLE);
            soundOpenBox.setPivotY(0f);
            soundOpenBox.setAlpha(0f);
            soundOpenBox.setScaleY(0.65f);
            soundOpenBox.animate()
                .alpha(1f)
                .scaleY(1f)
                .setDuration(220)
                .setInterpolator(outExpo())
                .start();
        } else {
            dismissOverlay.setVisibility(View.GONE);
            soundOpenBox.setPivotY(0f);
            soundOpenBox.animate()
                .alpha(0f)
                .scaleY(0.65f)
                .setDuration(180)
                .setInterpolator(inExpo())
                .withEndAction(() -> {
                    if (!soundDropdownOpen) soundOpenBox.setVisibility(View.GONE);
                })
                .start();
        }
    }

    @Override
    public void onBackPressed() {
        if (soundDropdownOpen) {
            toggleSoundDropdown(false);
            return;
        }
        super.onBackPressed();
    }

    private GradientDrawable makeWpBorderRect(int fillColor, int strokeColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(0f);
        gd.setColor(fillColor);
        gd.setStroke(Math.max(2, ThemeManager.dp(this, 2)), strokeColor);
        return gd;
    }

    private void refreshSelection() {
        String cur = WpSoundHelper.getSelectedSound(this);
        boolean light = ThemeManager.isLight(this);
        int acc = ThemeManager.getAccentColor(this);
        int inactiveOpenTxt = light ? 0xCCFFFFFF : 0xCC000000;
        if (soundValueTv != null) {
            soundValueTv.setText(WpSoundHelper.getSelectedSoundLabel(this));
        }
        for (int i = 0; i < WpSoundHelper.SOUNDS.length; i++) {
            boolean sel = WpSoundHelper.SOUNDS[i][0].equals(cur);
            if (soundRows[i] != null) {
                soundRows[i].setTextColor(sel ? acc : inactiveOpenTxt);
                soundRows[i].setTypeface(sel ? ThemeManager.semiboldTypeface() : null);
                soundRows[i].setBackgroundColor(0x00000000);
            }
        }
    }
}
