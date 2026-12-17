package com.metrogram.app;

import com.metrogram.app.ui.SwipeBackActivity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.ui.MetroCircleButton;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.NicknameFontHelper;
import com.metrogram.app.util.ThemeManager;
import org.json.JSONArray;
import org.json.JSONObject;

public class GlobalSearchActivity extends SwipeBackActivity {
    private LinearLayout resultsBox;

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
        top.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 8), ThemeManager.dp(this, 10), ThemeManager.dp(this, 8));
        MetroCircleButton back = new MetroCircleButton(this, MetroCircleButton.IconType.BACK);
        back.setOnClickListener(v -> finish());
        top.addView(back, new LinearLayout.LayoutParams(ThemeManager.dp(this, 32), ThemeManager.dp(this, 32)));

        EditText inp = new EditText(this);
        inp.setHint(Strings.get(this, "search_global"));
        inp.setTextColor(ThemeManager.textColor(this));
        inp.setHintTextColor(ThemeManager.subTextColor(this));
        inp.setSingleLine(true);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, -2, 1f);
        ilp.leftMargin = ThemeManager.dp(this, 10);
        top.addView(inp, ilp);
        root.addView(top);

        ScrollView sv = new ScrollView(this);
        resultsBox = new LinearLayout(this);
        resultsBox.setOrientation(LinearLayout.VERTICAL);
        int p = ThemeManager.dp(this, 14);
        resultsBox.setPadding(p, p, p, p);
        sv.addView(resultsBox);
        root.addView(sv);
        setContentView(root);

        inp.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override
            public void afterTextChanged(Editable s) {
                String q = s.toString().trim();
                if (q.length() < 2) return;
                ApiClient.getJson(GlobalSearchActivity.this, "/global_search?q=" + ApiClient.enc(q), (c, j, e) -> {
                    resultsBox.removeAllViews();
                    if (c == 200 && j != null) {
                        addSection(Strings.get(GlobalSearchActivity.this, "chats").toUpperCase(), j.optJSONArray("local_chats"));
                        addSection(Strings.get(GlobalSearchActivity.this, "global_search"), j.optJSONArray("global_peers"));
                    }
                });
            }
        });
    }

    private void addSection(String title, JSONArray arr) {
        if (arr == null || arr.length() == 0) return;
        TextView hdr = new TextView(this);
        hdr.setText(title);
        hdr.setTextSize(12);
        hdr.setTextColor(ThemeManager.getAccentColor(this));
        hdr.setPadding(0, ThemeManager.dp(this, 10), 0, ThemeManager.dp(this, 6));
        resultsBox.addView(hdr);

        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            final String cid = o.optString("cid");
            final String ct = o.optString("title", "Чат");
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, ThemeManager.dp(this, 7), 0, ThemeManager.dp(this, 7));

            int avSz = ThemeManager.dp(this, 44);
            android.widget.FrameLayout avBox = new android.widget.FrameLayout(this);
            avBox.setBackgroundColor(ThemeManager.getAccentColor(this));
            TextView initTv = new TextView(this);
            initTv.setText(ct.isEmpty() ? "?" : ct.substring(0, 1).toUpperCase());
            initTv.setTextColor(0xFFFFFFFF);
            initTv.setTextSize(18);
            initTv.setGravity(Gravity.CENTER);
            avBox.addView(initTv, new android.widget.FrameLayout.LayoutParams(-1, -1));

            android.widget.ImageView avImg = new android.widget.ImageView(this);
            avImg.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            String avUrl = "/avatar?id=" + ApiClient.enc(cid);
            avImg.setTag(avUrl);
            ApiClient.loadImage(this, avUrl, true, bmp -> {
                if (bmp != null && avUrl.equals(avImg.getTag())) avImg.setImageBitmap(bmp);
            });
            avBox.addView(avImg, new android.widget.FrameLayout.LayoutParams(-1, -1));
            row.addView(avBox, new LinearLayout.LayoutParams(avSz, avSz));

            TextView titleTv = new TextView(this);
            titleTv.setText(NicknameFontHelper.format(this, ct));
            titleTv.setTextSize(18);
            titleTv.setTextColor(ThemeManager.textColor(this));
            titleTv.setSingleLine(true);
            titleTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1f);
            tlp.leftMargin = ThemeManager.dp(this, 12);
            row.addView(titleTv, tlp);

            row.setOnClickListener(v -> {
                Intent it = new Intent(this, ChatActivity.class);
                it.putExtra("cid", cid);
                it.putExtra("title", ct);
                it.putExtra("type", o.optString("type", "private"));
                startActivity(it);
                finish();
            });
            resultsBox.addView(row);
        }
    }
}
