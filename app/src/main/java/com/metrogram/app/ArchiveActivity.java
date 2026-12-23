package com.metrogram.app;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import com.metrogram.app.model.ChatItem;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.ui.MetroCircleButton;
import com.metrogram.app.ui.SwipeBackActivity;
import com.metrogram.app.util.NicknameFontHelper;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.ThemeManager;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public class ArchiveActivity extends SwipeBackActivity {
    private final List<ChatItem> items = new ArrayList<>();
    private ArchiveAdapter adapter;
    private TextView emptyTv;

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
        top.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 10), ThemeManager.dp(this, 12), ThemeManager.dp(this, 8));
        MetroCircleButton back = new MetroCircleButton(this, MetroCircleButton.IconType.BACK);
        back.setOnClickListener(v -> finish());
        top.addView(back, new LinearLayout.LayoutParams(ThemeManager.dp(this, 32), ThemeManager.dp(this, 32)));

        TextView hdr = new TextView(this);
        hdr.setText(Strings.isEn(this) ? "Archive" : "Архив");
        hdr.setTextSize(ThemeManager.sp(this, 20));
        hdr.setTypeface(ThemeManager.uiTypeface(this));
        hdr.setTextColor(ThemeManager.textColor(this));
        hdr.setPadding(ThemeManager.dp(this, 12), 0, 0, 0);
        top.addView(hdr);
        root.addView(top);

        emptyTv = new TextView(this);
        emptyTv.setText(Strings.isEn(this) ? "Archive is empty" : "Архив пуст");
        emptyTv.setTextSize(15);
        emptyTv.setTextColor(ThemeManager.subTextColor(this));
        emptyTv.setGravity(Gravity.CENTER);
        emptyTv.setPadding(0, ThemeManager.dp(this, 48), 0, 0);
        emptyTv.setVisibility(View.GONE);
        root.addView(emptyTv, new LinearLayout.LayoutParams(-1, -2));

        ListView lv = new ListView(this);
        lv.setDivider(null);
        lv.setDividerHeight(0);
        lv.setCacheColorHint(Color.TRANSPARENT);
        adapter = new ArchiveAdapter();
        lv.setAdapter(adapter);
        lv.setOnItemClickListener((parent, view, pos, id) -> {
            if (pos < 0 || pos >= items.size()) return;
            ChatItem it = items.get(pos);
            Intent intent = new Intent(this, ChatActivity.class);
            intent.putExtra("cid", it.cid);
            intent.putExtra("title", it.title);
            intent.putExtra("type", it.type);
            startActivity(intent);
        });
        lv.setOnItemLongClickListener((parent, view, pos, id) -> {
            if (pos < 0 || pos >= items.size()) return true;
            final ChatItem it = items.get(pos);
            String unarch = Strings.isEn(this) ? "Unarchive" : "Убрать из архива";
            ThemeManager.alert(this)
                .setTitle(it.title)
                .setItems(new CharSequence[]{unarch}, (d, which) -> {
                    ApiClient.getJson(this, "/toggle_archive?id=" + ApiClient.enc(it.cid) + "&archive=0", (c, j, e) -> {
                        Toast.makeText(this, Strings.isEn(this) ? "Unarchived" : "Убрано из архива", Toast.LENGTH_SHORT).show();
                        loadArchive();
                    });
                })
                .show();
            return true;
        });
        root.addView(lv, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadArchive();
    }

    private void loadArchive() {
        ApiClient.getJson(this, "/get_archive_chats", (code, json, err) -> {
            items.clear();
            if (code == 200 && json != null) {
                JSONArray arr = json.optJSONArray("chats");
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o == null) continue;
                        ChatItem ci = new ChatItem();
                        ci.cid = o.optString("cid", "");
                        ci.title = o.optString("title", "Chat");
                        ci.preview = o.optString("preview", "");
                        ci.type = o.optString("type", "private");
                        ci.unreadCount = o.optInt("unread_count", 0);
                        ci.mentionsCount = o.optInt("mentions_count", 0);
                        ci.pinned = o.optBoolean("pinned", false);
                        items.add(ci);
                    }
                }
            }
            emptyTv.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
            adapter.notifyDataSetChanged();
        });
    }

    private class ArchiveAdapter extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int pos) { return items.get(pos); }
        @Override public long getItemId(int pos) { return pos; }

        @Override
        public View getView(int pos, View convertView, ViewGroup parent) {
            LinearLayout row;
            ImageView av;
            TextView titleTv;
            TextView prevTv;
            TextView unreadTv;
            if (convertView == null) {
                row = new LinearLayout(ArchiveActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(ThemeManager.dp(ArchiveActivity.this, 16), ThemeManager.dp(ArchiveActivity.this, 8),
                    ThemeManager.dp(ArchiveActivity.this, 16), ThemeManager.dp(ArchiveActivity.this, 8));

                av = new ImageView(ArchiveActivity.this);
                av.setScaleType(ImageView.ScaleType.CENTER_CROP);
                int sz = ThemeManager.dp(ArchiveActivity.this, 48);
                LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(sz, sz);
                alp.rightMargin = ThemeManager.dp(ArchiveActivity.this, 12);
                row.addView(av, alp);

                LinearLayout mid = new LinearLayout(ArchiveActivity.this);
                mid.setOrientation(LinearLayout.VERTICAL);
                titleTv = new TextView(ArchiveActivity.this);
                titleTv.setTextSize(ThemeManager.sp(ArchiveActivity.this, 17));
                titleTv.setTypeface(ThemeManager.uiTypeface(ArchiveActivity.this));
                titleTv.setSingleLine(true);
                titleTv.setEllipsize(TextUtils.TruncateAt.END);
                mid.addView(titleTv);

                prevTv = new TextView(ArchiveActivity.this);
                prevTv.setTextSize(ThemeManager.sp(ArchiveActivity.this, 13));
                prevTv.setSingleLine(true);
                prevTv.setEllipsize(TextUtils.TruncateAt.END);
                mid.addView(prevTv);
                row.addView(mid, new LinearLayout.LayoutParams(0, -2, 1f));

                unreadTv = new TextView(ArchiveActivity.this);
                unreadTv.setTextSize(13);
                unreadTv.setTypeface(Typeface.DEFAULT_BOLD);
                unreadTv.setPadding(ThemeManager.dp(ArchiveActivity.this, 8), 0, 0, 0);
                row.addView(unreadTv);
                row.setTag(new Object[]{av, titleTv, prevTv, unreadTv});
            } else {
                row = (LinearLayout) convertView;
                Object[] tag = (Object[]) row.getTag();
                av = (ImageView) tag[0];
                titleTv = (TextView) tag[1];
                prevTv = (TextView) tag[2];
                unreadTv = (TextView) tag[3];
            }

            ChatItem it = items.get(pos);
            int acc = ThemeManager.getAccentColor(ArchiveActivity.this);
            titleTv.setText(NicknameFontHelper.format(ArchiveActivity.this, it.title));
            titleTv.setTextColor(ThemeManager.textColor(ArchiveActivity.this));
            prevTv.setText(it.preview);
            prevTv.setTextColor(acc);
            if (!it.cid.equals(av.getTag())) {
                av.setImageBitmap(ThemeManager.makeInitialAvatarBitmap(ArchiveActivity.this, it.cid, it.title, 48));
                av.setTag(it.cid);
            }
            final String cidSnap = it.cid;
            ApiClient.loadImage(ArchiveActivity.this, "/avatar?id=" + ApiClient.enc(cidSnap), true, bmp -> {
                if (bmp != null && cidSnap.equals(av.getTag())) av.setImageBitmap(bmp);
            });
            if (it.unreadCount > 0 || it.mentionsCount > 0) {
                unreadTv.setVisibility(View.VISIBLE);
                String b = (it.mentionsCount > 0 ? "@ " : "") + (it.unreadCount > 0 ? String.valueOf(it.unreadCount) : "");
                unreadTv.setText(b.trim());
                unreadTv.setTextColor(acc);
            } else {
                unreadTv.setVisibility(View.GONE);
            }
            return row;
        }
    }
}
