package com.metrogram.app;

import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.ui.MetroCircleButton;
import com.metrogram.app.ui.SwipeBackActivity;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.ThemeManager;
import org.json.JSONArray;
import org.json.JSONObject;

public class LanguageActivity extends SwipeBackActivity {
    private LinearLayout packsBox;
    private TextView statusTv;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.applyWindowBars(this);
        buildUi();
        loadPacks();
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
        hdr.setText(Strings.get(this, "language").toUpperCase());
        hdr.setTextSize(ThemeManager.sp(this, 17));
        hdr.setTextColor(ThemeManager.textColor(this));
        hdr.setPadding(ThemeManager.dp(this, 12), 0, 0, 0);
        top.addView(hdr);
        root.addView(top);

        ScrollView sv = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int p = ThemeManager.dp(this, 16);
        body.setPadding(p, ThemeManager.dp(this, 6), p, ThemeManager.dp(this, 24));

        // Install by link / ID
        TextView installBtn = new TextView(this);
        installBtn.setText("+ " + Strings.get(this, "custom_lang_install"));
        installBtn.setTextSize(ThemeManager.sp(this, 16));
        installBtn.setTextColor(ThemeManager.getAccentColor(this));
        installBtn.setPadding(0, ThemeManager.dp(this, 10), 0, ThemeManager.dp(this, 14));
        installBtn.setOnClickListener(v -> promptInstallByLink());
        body.addView(installBtn);

        body.addView(makeSectionHeader(Strings.get(this, "custom_lang_builtin")));
        String curCustom = ThemeManager.getCustomLangId(this);
        String curLang = ThemeManager.getLang(this);

        body.addView(makeLangRow("Русский", "Russian", curCustom.isEmpty() && "ru".equals(curLang), v -> {
            ThemeManager.setLang(this, "ru");
            Toast.makeText(this, Strings.get(this, "custom_lang_applied"), Toast.LENGTH_SHORT).show();
            recreate();
        }, null));

        body.addView(makeLangRow("English", "Английский", curCustom.isEmpty() && "en".equals(curLang), v -> {
            ThemeManager.setLang(this, "en");
            Toast.makeText(this, Strings.get(this, "custom_lang_applied"), Toast.LENGTH_SHORT).show();
            recreate();
        }, null));

        body.addView(makeSectionHeader(Strings.get(this, "custom_lang_packs")));

        statusTv = new TextView(this);
        statusTv.setText(Strings.get(this, "loading"));
        statusTv.setTextSize(ThemeManager.sp(this, 14));
        statusTv.setTextColor(ThemeManager.subTextColor(this));
        statusTv.setPadding(0, ThemeManager.dp(this, 8), 0, ThemeManager.dp(this, 8));
        body.addView(statusTv);

        packsBox = new LinearLayout(this);
        packsBox.setOrientation(LinearLayout.VERTICAL);
        body.addView(packsBox);

        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(-1, -1));
        setContentView(root);
    }

    private TextView makeSectionHeader(String title) {
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextSize(ThemeManager.sp(this, 12.5f));
        if (Build.VERSION.SDK_INT >= 21) tv.setLetterSpacing(0.08f);
        tv.setTextColor(ThemeManager.getAccentColor(this));
        tv.setPadding(0, ThemeManager.dp(this, 16), 0, ThemeManager.dp(this, 6));
        return tv;
    }

    private View makeLangRow(String title, String sub, boolean selected, View.OnClickListener onClick, View.OnLongClickListener onLong) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, ThemeManager.dp(this, 10), 0, ThemeManager.dp(this, 10));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(ThemeManager.sp(this, 17));
        t.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        t.setTextColor(selected ? ThemeManager.getAccentColor(this) : ThemeManager.textColor(this));
        col.addView(t);

        if (sub != null && !sub.isEmpty()) {
            TextView s = new TextView(this);
            s.setText(sub);
            s.setTextSize(ThemeManager.sp(this, 12.5f));
            s.setTextColor(ThemeManager.subTextColor(this));
            col.addView(s);
        }
        row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));

        if (selected) {
            TextView chk = new TextView(this);
            chk.setText("✓");
            chk.setTextSize(ThemeManager.sp(this, 18));
            chk.setTextColor(ThemeManager.getAccentColor(this));
            row.addView(chk);
        }
        row.setOnClickListener(onClick);
        if (onLong != null) row.setOnLongClickListener(onLong);
        return row;
    }

    private void promptInstallByLink() {
        final EditText et = new EditText(this);
        et.setHint(Strings.get(this, "custom_lang_hint"));
        et.setTextColor(ThemeManager.textColor(this));
        et.setHintTextColor(ThemeManager.subTextColor(this));
        et.setSingleLine(true);
        int p = ThemeManager.dp(this, 16);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(p, ThemeManager.dp(this, 8), p, 0);
        wrap.addView(et, new LinearLayout.LayoutParams(-1, -2));

        ThemeManager.alert(this)
            .setTitle(Strings.get(this, "custom_lang_install"))
            .setView(wrap)
            .setPositiveButton(Strings.get(this, "yes"), (d, w) -> {
                String raw = et.getText().toString().trim();
                if (!raw.isEmpty()) applyPack(raw);
            })
            .setNegativeButton(Strings.get(this, "cancel"), null)
            .show();
    }

    private void loadPacks() {
        ApiClient.getJson(this, "/get_language_packs", (c, j, e) -> {
            if (isFinishing()) return;
            packsBox.removeAllViews();
            if (c != 200 || j == null) {
                statusTv.setText(Strings.get(this, "load_failed"));
                return;
            }
            JSONArray arr = j.optJSONArray("packs");
            if (arr == null || arr.length() == 0) {
                statusTv.setText(Strings.get(this, "empty"));
                return;
            }
            statusTv.setVisibility(View.GONE);
            String curCustom = ThemeManager.getCustomLangId(this);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                final String id = o.optString("id", "");
                String natName = o.optString("native_name", id);
                String name = o.optString("name", id);
                boolean official = o.optBoolean("is_official", false);
                int tot = o.optInt("total_count", 0);
                int tr = o.optInt("translated_count", 0);
                int pct = tot > 0 ? Math.min(100, Math.round(tr * 100f / tot)) : 100;
                String sub = name + (official ? "" : " • custom") + " (" + pct + "%)";
                boolean sel = id.equals(curCustom);

                View.OnLongClickListener onLong = official ? null : v -> {
                    ThemeManager.alert(this)
                        .setTitle(natName)
                        .setMessage(Strings.isEn(this) ? "Delete this custom language pack?" : "Удалить этот кастомный языковой пакет?")
                        .setPositiveButton(Strings.get(this, "delete"), (d, w) ->
                            ApiClient.getJson(this, "/delete_language_pack?id=" + ApiClient.enc(id), (dc, dj, de) -> {
                                if (id.equals(ThemeManager.getCustomLangId(this))) {
                                    ThemeManager.setLang(this, "ru");
                                }
                                loadPacks();
                            }))
                        .setNegativeButton(Strings.get(this, "cancel"), null)
                        .show();
                    return true;
                };

                packsBox.addView(makeLangRow(natName, sub, sel, v -> applyPack(id), onLong));
            }
        });
    }

    private void applyPack(String idOrUrl) {
        Toast.makeText(this, Strings.get(this, "loading"), Toast.LENGTH_SHORT).show();
        ApiClient.getJson(this, "/apply_language_pack?id=" + ApiClient.enc(idOrUrl), (c, j, e) -> {
            if (isFinishing()) return;
            if (c == 200 && j != null && j.optBoolean("ok", false)) {
                String id = j.optString("id", idOrUrl);
                String natName = j.optString("native_name", id);
                String baseId = j.optString("base_id", "");
                JSONObject strs = j.optJSONObject("strings");
                if (strs != null) Strings.saveCustomPackStrings(this, id, strs);
                boolean baseEn = !ThemeManager.isRussianFallbackPack(id, baseId);
                ThemeManager.setCustomLang(this, id, natName, baseEn);
                Toast.makeText(this, Strings.get(this, "custom_lang_applied"), Toast.LENGTH_SHORT).show();
                recreate();
            } else {
                Toast.makeText(this, Strings.get(this, "custom_lang_err"), Toast.LENGTH_SHORT).show();
            }
        });
    }
}
