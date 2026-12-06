package com.metrogram.app;

import com.metrogram.app.ui.SwipeBackActivity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.ui.MetroCircleButton;
import com.metrogram.app.ui.Win10DotsLoaderView;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.ThemeManager;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class CreateChatActivity extends SwipeBackActivity {
    private boolean isChannel = false;
    private TextView tabGroup, tabChannel, countTv;
    private EditText titleInput, descInput, searchInput;
    private LinearLayout membersBox;
    private Win10DotsLoaderView loader;
    private final List<String[]> allUsers = new ArrayList<>(); // [cid, title]
    private final Set<String> selectedCids = new HashSet<>();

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
        hdr.setText(Strings.isEn(this) ? "New Chat" : "Новый чат");
        hdr.setTextSize(18);
        hdr.setTextColor(ThemeManager.textColor(this));
        hdr.setPadding(ThemeManager.dp(this, 12), 0, 0, 0);
        top.addView(hdr, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView btnDone = new TextView(this);
        btnDone.setText("✓");
        btnDone.setTextSize(20);
        btnDone.setTypeface(Typeface.DEFAULT_BOLD);
        btnDone.setTextColor(ThemeManager.getAccentColor(this));
        btnDone.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 4), ThemeManager.dp(this, 8), ThemeManager.dp(this, 4));
        btnDone.setOnClickListener(v -> createNow());
        top.addView(btnDone);
        root.addView(top);

        // Переключатель Группа / Канал
        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        modeRow.setPadding(ThemeManager.dp(this, 16), ThemeManager.dp(this, 4), ThemeManager.dp(this, 16), ThemeManager.dp(this, 8));
        tabGroup = new TextView(this);
        tabGroup.setText(Strings.isEn(this) ? "GROUP" : "ГРУППА");
        tabGroup.setTextSize(15);
        tabGroup.setPadding(0, ThemeManager.dp(this, 6), ThemeManager.dp(this, 18), ThemeManager.dp(this, 6));
        tabGroup.setOnClickListener(v -> { isChannel = false; updateModeTabs(); });

        tabChannel = new TextView(this);
        tabChannel.setText(Strings.isEn(this) ? "CHANNEL" : "КАНАЛ");
        tabChannel.setTextSize(15);
        tabChannel.setPadding(0, ThemeManager.dp(this, 6), ThemeManager.dp(this, 18), ThemeManager.dp(this, 6));
        tabChannel.setOnClickListener(v -> { isChannel = true; updateModeTabs(); });
        modeRow.addView(tabGroup);
        modeRow.addView(tabChannel);
        root.addView(modeRow);

        int p = ThemeManager.dp(this, 16);
        titleInput = new EditText(this);
        titleInput.setTextColor(ThemeManager.textColor(this));
        titleInput.setHintTextColor(ThemeManager.subTextColor(this));
        titleInput.setSingleLine(true);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.setMargins(p, ThemeManager.dp(this, 4), p, ThemeManager.dp(this, 6));
        root.addView(titleInput, tlp);

        descInput = new EditText(this);
        descInput.setHint(Strings.isEn(this) ? "Description (optional)" : "Описание (необязательно)");
        descInput.setTextColor(ThemeManager.textColor(this));
        descInput.setHintTextColor(ThemeManager.subTextColor(this));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
        dlp.setMargins(p, 0, p, ThemeManager.dp(this, 8));
        root.addView(descInput, dlp);

        countTv = new TextView(this);
        countTv.setTextSize(12);
        countTv.setTextColor(ThemeManager.getAccentColor(this));
        countTv.setPadding(p, ThemeManager.dp(this, 6), p, ThemeManager.dp(this, 4));
        root.addView(countTv);

        searchInput = new EditText(this);
        searchInput.setHint(Strings.isEn(this) ? "Filter contacts..." : "Поиск участников...");
        searchInput.setTextColor(ThemeManager.textColor(this));
        searchInput.setHintTextColor(ThemeManager.subTextColor(this));
        searchInput.setSingleLine(true);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.setMargins(p, 0, p, ThemeManager.dp(this, 6));
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { renderMembers(s.toString().trim().toLowerCase()); }
        });
        root.addView(searchInput, slp);

        loader = new Win10DotsLoaderView(this);
        LinearLayout.LayoutParams ldp = new LinearLayout.LayoutParams(ThemeManager.dp(this, 28), ThemeManager.dp(this, 28));
        ldp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(loader, ldp);

        ScrollView sv = new ScrollView(this);
        membersBox = new LinearLayout(this);
        membersBox.setOrientation(LinearLayout.VERTICAL);
        membersBox.setPadding(p, 0, p, p);
        sv.addView(membersBox);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));

        setContentView(root);
        updateModeTabs();
        loadContacts();
    }

    private void updateModeTabs() {
        int acc = ThemeManager.getAccentColor(this);
        int sub = ThemeManager.subTextColor(this);
        tabGroup.setTextColor(!isChannel ? acc : sub);
        tabGroup.setTypeface(!isChannel ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tabChannel.setTextColor(isChannel ? acc : sub);
        tabChannel.setTypeface(isChannel ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        titleInput.setHint(isChannel
            ? (Strings.isEn(this) ? "Channel name" : "Название канала")
            : (Strings.isEn(this) ? "Group name" : "Название группы"));
        updateCountLabel();
    }

    private void updateCountLabel() {
        countTv.setText((Strings.isEn(this) ? "SELECTED MEMBERS: " : "ВЫБРАНО УЧАСТНИКОВ: ") + selectedCids.size());
    }

    private void loadContacts() {
        ApiClient.getJson(this, "/get_home_json", (c, j, e) -> {
            loader.setVisibility(View.GONE);
            if (c != 200 || j == null) return;
            JSONArray priv = j.optJSONArray("private");
            allUsers.clear();
            if (priv != null) {
                for (int i = 0; i < priv.length(); i++) {
                    JSONObject o = priv.optJSONObject(i);
                    if (o == null) continue;
                    String cid = o.optString("cid", "");
                    String t = o.optString("title", "");
                    if (!cid.isEmpty() && !cid.startsWith("-")) {
                        allUsers.add(new String[]{cid, t});
                    }
                }
            }
            renderMembers("");
        });
    }

    private void renderMembers(String q) {
        membersBox.removeAllViews();
        int acc = ThemeManager.getAccentColor(this);
        int txt = ThemeManager.textColor(this);
        for (final String[] u : allUsers) {
            final String cid = u[0];
            final String name = u[1];
            if (!q.isEmpty() && !name.toLowerCase().contains(q)) continue;
            final boolean sel = selectedCids.contains(cid);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(ThemeManager.dp(this, 6), ThemeManager.dp(this, 8), ThemeManager.dp(this, 6), ThemeManager.dp(this, 8));
            if (sel) row.setBackgroundColor((acc & 0x00FFFFFF) | 0x26000000);

            int avSz = ThemeManager.dp(this, 40);
            FrameLayout avBox = new FrameLayout(this);
            avBox.setBackgroundColor(acc);
            TextView initTv = new TextView(this);
            initTv.setText(name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase());
            initTv.setTextColor(0xFFFFFFFF);
            initTv.setTextSize(16);
            initTv.setGravity(Gravity.CENTER);
            avBox.addView(initTv, new FrameLayout.LayoutParams(-1, -1));
            ImageView avImg = new ImageView(this);
            avImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
            ApiClient.loadImage(this, "/avatar?id=" + ApiClient.enc(cid), true, bmp -> { if (bmp != null) avImg.setImageBitmap(bmp); });
            avBox.addView(avImg, new FrameLayout.LayoutParams(-1, -1));
            row.addView(avBox, new LinearLayout.LayoutParams(avSz, avSz));

            TextView nameTv = new TextView(this);
            nameTv.setText(name);
            nameTv.setTextSize(16);
            nameTv.setTextColor(txt);
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, -2, 1f);
            nlp.leftMargin = ThemeManager.dp(this, 12);
            row.addView(nameTv, nlp);

            TextView markTv = new TextView(this);
            markTv.setText(sel ? "✓" : "");
            markTv.setTextSize(18);
            markTv.setTextColor(acc);
            markTv.setTypeface(Typeface.DEFAULT_BOLD);
            row.addView(markTv);

            row.setOnClickListener(v -> {
                if (selectedCids.contains(cid)) selectedCids.remove(cid);
                else selectedCids.add(cid);
                updateCountLabel();
                renderMembers(searchInput.getText().toString().trim().toLowerCase());
            });
            membersBox.addView(row);
        }
    }

    private void createNow() {
        final String t = titleInput.getText().toString().trim();
        final String desc = descInput.getText().toString().trim();
        if (t.isEmpty()) {
            Toast.makeText(this, Strings.isEn(this) ? "Enter a title" : "Введите название", Toast.LENGTH_SHORT).show();
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (String cid : selectedCids) {
            if (sb.length() > 0) sb.append(",");
            sb.append(cid);
        }
        Toast.makeText(this, Strings.isEn(this) ? "Creating..." : "Создание...", Toast.LENGTH_SHORT).show();
        ApiClient.getJson(this, "/create_chat?title=" + ApiClient.enc(t)
            + "&desc=" + ApiClient.enc(desc)
            + "&channel=" + (isChannel ? "1" : "0")
            + "&members=" + ApiClient.enc(sb.toString()), (c, j, e) -> {
            if (c == 200 && j != null && !j.optString("cid", "").isEmpty()) {
                Intent it = new Intent(this, ChatActivity.class);
                it.putExtra("cid", j.optString("cid"));
                it.putExtra("title", j.optString("title", t));
                it.putExtra("type", j.optString("type", isChannel ? "channel" : "supergroup"));
                startActivity(it);
                finish();
            } else {
                Toast.makeText(this, Strings.isEn(this) ? "Failed to create" : "Не удалось создать", Toast.LENGTH_SHORT).show();
            }
        });
    }
}
