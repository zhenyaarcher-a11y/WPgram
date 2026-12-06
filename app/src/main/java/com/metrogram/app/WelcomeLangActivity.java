package com.metrogram.app;

import com.metrogram.app.ui.SwipeBackActivity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.ui.MetroCircleButton;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.ThemeManager;

public class WelcomeLangActivity extends SwipeBackActivity {
    private boolean fromSettings = false;
    @Override protected boolean isSwipeBackEnabled() { return fromSettings; }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.applyWindowBars(this);
        fromSettings = getIntent().getBooleanExtra("from_settings", false);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(ThemeManager.bgColor(this));

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = ThemeManager.dp(this, 20);
        box.setPadding(pad, ThemeManager.dp(this, 20), pad, pad);

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        if (fromSettings) {
            MetroCircleButton backBtn = new MetroCircleButton(this, MetroCircleButton.IconType.BACK);
            backBtn.setOnClickListener(v -> finish());
            int bSz = ThemeManager.dp(this, 32);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(bSz, bSz);
            blp.rightMargin = ThemeManager.dp(this, 12);
            topRow.addView(backBtn, blp);
        }
        TextView app = new TextView(this);
        app.setText("TELEGRAM");
        app.setTextSize(12);
        if (android.os.Build.VERSION.SDK_INT >= 21) app.setLetterSpacing(0.15f);
        app.setTextColor(ThemeManager.subTextColor(this));
        topRow.addView(app);
        box.addView(topRow);

        TextView title = new TextView(this);
        title.setText(fromSettings ? Strings.get(this, "language") : "язык / language");
        title.setTextSize(32);
        title.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        title.setTextColor(ThemeManager.textColor(this));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.topMargin = ThemeManager.dp(this, 6);
        tlp.bottomMargin = ThemeManager.dp(this, 10);
        box.addView(title, tlp);

        String curLang = ThemeManager.getLang(this);
        box.addView(makeLangTile("Русский", "RUSSIAN (RU)", "ru", "ru".equals(curLang)));
        box.addView(makeLangTile("English", "ENGLISH (EN)", "en", "en".equals(curLang)));

        sv.addView(box);
        setContentView(sv);
    }

    private View makeLangTile(String main, String sub, final String code, boolean active) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
        rlp.topMargin = ThemeManager.dp(this, 14);
        row.setLayoutParams(rlp);
        row.setBackgroundColor(ThemeManager.isLight(this) ? 0xFFF4F4F4 : 0xFF141414);

        View bar = new View(this);
        bar.setBackgroundColor(active ? ThemeManager.getAccentColor(this) : (ThemeManager.isLight(this) ? 0xFFCCCCCC : 0xFF333333));
        row.addView(bar, new LinearLayout.LayoutParams(ThemeManager.dp(this, 5), -1));

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        int p = ThemeManager.dp(this, 14);
        inner.setPadding(p, p, p, p);

        TextView t1 = new TextView(this);
        t1.setText(main);
        t1.setTextSize(22);
        t1.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        t1.setTextColor(active ? ThemeManager.getAccentColor(this) : ThemeManager.textColor(this));

        TextView t2 = new TextView(this);
        t2.setText(active ? (sub + " • " + ("en".equals(code) ? "ACTIVE" : "АКТИВЕН")) : sub);
        t2.setTextSize(11);
        t2.setTextColor(ThemeManager.subTextColor(this));

        inner.addView(t1);
        inner.addView(t2);
        row.addView(inner, new LinearLayout.LayoutParams(-1, -2));

        row.setOnClickListener(v -> {
            ThemeManager.setLang(this, code);
            com.metrogram.app.net.TdLibEngine.isEnglish = "en".equals(code);
            ApiClient.getJson(this, "/set_lang?lang=" + code, null);
            if (!fromSettings) {
                Intent it = new Intent(this, AuthActivity.class);
                it.putExtra("mode", getIntent().getStringExtra("mode"));
                startActivity(it);
            }
            finish();
        });
        return row;
    }
}
