package com.metrogram.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.util.ThemeManager;

public class WelcomeLangActivity extends Activity {
    private EditText serverInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.applyWindowBars(this);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(ThemeManager.bgColor(this));

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = ThemeManager.dp(this, 20);
        box.setPadding(pad, ThemeManager.dp(this, 28), pad, pad);

        TextView app = new TextView(this);
        app.setText("TELEGRAM");
        app.setTextSize(12);
        if (android.os.Build.VERSION.SDK_INT >= 21) app.setLetterSpacing(0.15f);
        app.setTextColor(ThemeManager.subTextColor(this));

        TextView title = new TextView(this);
        title.setText("язык / language");
        title.setTextSize(32);
        title.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        title.setTextColor(ThemeManager.textColor(this));

        TextView srvLbl = new TextView(this);
        srvLbl.setVisibility(View.GONE);
        srvLbl.setTextSize(11);
        srvLbl.setTextColor(ThemeManager.subTextColor(this));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.topMargin = ThemeManager.dp(this, 20);
        slp.bottomMargin = ThemeManager.dp(this, 6);

        serverInput = new EditText(this);
        serverInput.setText(ApiClient.getServerUrl(this));
        serverInput.setTextColor(ThemeManager.textColor(this));
        serverInput.setBackgroundColor(ThemeManager.isLight(this) ? 0xFFF2F2F2 : 0xFF161616);
        serverInput.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 10), ThemeManager.dp(this, 12), ThemeManager.dp(this, 10));
        serverInput.setSingleLine(true);

        box.addView(app);
        box.addView(title);
        box.addView(srvLbl, slp);
        serverInput.setVisibility(View.GONE); box.addView(serverInput);

        box.addView(makeLangTile("Русский", "RUSSIAN (RU)", "ru"));
        box.addView(makeLangTile("English", "АНГЛИЙСКИЙ (EN)", "en"));

        sv.addView(box);
        setContentView(sv);
    }

    private View makeLangTile(String main, String sub, final String code) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
        rlp.topMargin = ThemeManager.dp(this, 14);
        row.setLayoutParams(rlp);
        row.setBackgroundColor(ThemeManager.isLight(this) ? 0xFFF4F4F4 : 0xFF141414);

        View bar = new View(this);
        bar.setBackgroundColor(ThemeManager.getAccentColor(this));
        row.addView(bar, new LinearLayout.LayoutParams(ThemeManager.dp(this, 5), -1));

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        int p = ThemeManager.dp(this, 14);
        inner.setPadding(p, p, p, p);

        TextView t1 = new TextView(this);
        t1.setText(main);
        t1.setTextSize(22);
        t1.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        t1.setTextColor(ThemeManager.textColor(this));

        TextView t2 = new TextView(this);
        t2.setText(sub);
        t2.setTextSize(11);
        t2.setTextColor(ThemeManager.subTextColor(this));

        inner.addView(t1);
        inner.addView(t2);
        row.addView(inner, new LinearLayout.LayoutParams(-1, -2));

        row.setOnClickListener(v -> {
            ApiClient.setServerUrl(this, serverInput.getText().toString());
            ThemeManager.setLang(this, code);
            com.metrogram.app.net.TdLibEngine.isEnglish = "en".equals(code);
            ApiClient.getJson(this, "/set_lang?lang=" + code, null);
            Intent it = new Intent(this, AuthActivity.class);
            it.putExtra("mode", getIntent().getStringExtra("mode"));
            startActivity(it);
            finish();
        });
        return row;
    }
}
