package com.metrogram.app;

import com.metrogram.app.util.Strings;
import com.metrogram.app.ui.SwipeBackActivity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.ui.MetroCircleButton;
import com.metrogram.app.util.ThemeManager;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ForwardActivity extends SwipeBackActivity {
    private String fromCid;
    private long msgId;
    private String msgIds;
    private final List<String[]> chats = new ArrayList<>();
    private final Set<String> selectedCids = new HashSet<>();
    private FwdAdapter adapter;
    private EditText commentInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.applyWindowBars(this);
        fromCid = getIntent().getStringExtra("from_cid");
        msgId = getIntent().getLongExtra("msg_id", 0);
        msgIds = getIntent().getStringExtra("msg_ids");
        if (msgIds == null || msgIds.isEmpty()) msgIds = String.valueOf(msgId);

        RelativeLayout root = new RelativeLayout(this);
        root.setBackgroundColor(ThemeManager.bgColor(this));

        LinearLayout top = new LinearLayout(this);
        top.setId(ThemeManager.genId());
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 8), ThemeManager.dp(this, 12), ThemeManager.dp(this, 8));
        MetroCircleButton back = new MetroCircleButton(this, MetroCircleButton.IconType.BACK);
        back.setOnClickListener(v -> finish());
        top.addView(back, new LinearLayout.LayoutParams(ThemeManager.dp(this, 32), ThemeManager.dp(this, 32)));
        TextView hdr = new TextView(this);
        hdr.setText(Strings.get(this, "forward_to"));
        hdr.setTextSize(17);
        hdr.setTextColor(ThemeManager.textColor(this));
        hdr.setPadding(ThemeManager.dp(this, 12), 0, 0, 0);
        top.addView(hdr);
        RelativeLayout.LayoutParams tlp = new RelativeLayout.LayoutParams(-1, ThemeManager.dp(this, 48));
        tlp.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        root.addView(top, tlp);

        // Нижняя серая строка с полем комментария и кнопкой Отправить
        LinearLayout bottomBar = new LinearLayout(this);
        bottomBar.setId(ThemeManager.genId());
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER_VERTICAL);
        bottomBar.setBackgroundColor(ThemeManager.barColor(this));
        bottomBar.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 5), ThemeManager.dp(this, 8), ThemeManager.dp(this, 5));

        commentInput = new EditText(this);
        commentInput.setHint(Strings.get(this, "comment_opt"));
        commentInput.setBackgroundColor(0xFFFFFFFF);
        commentInput.setTextColor(0xFF000000);
        commentInput.setHintTextColor(0xFF888888);
        commentInput.setTextSize(14);
        commentInput.setSingleLine(true);
        commentInput.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 4), ThemeManager.dp(this, 8), ThemeManager.dp(this, 4));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, ThemeManager.dp(this, 34), 1f);
        ilp.rightMargin = ThemeManager.dp(this, 8);
        bottomBar.addView(commentInput, ilp);

        MetroCircleButton btnSend = new MetroCircleButton(this, MetroCircleButton.IconType.SEND);
        btnSend.setOnClickListener(v -> doForward());
        bottomBar.addView(btnSend, new LinearLayout.LayoutParams(ThemeManager.dp(this, 32), ThemeManager.dp(this, 32)));

        RelativeLayout.LayoutParams bblp = new RelativeLayout.LayoutParams(-1, ThemeManager.dp(this, 44));
        bblp.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
        root.addView(bottomBar, bblp);

        ListView lv = new ListView(this);
        lv.setDivider(null);
        lv.setDividerHeight(0);
        adapter = new FwdAdapter();
        lv.setAdapter(adapter);
        lv.setOnItemClickListener((p, v, pos, id) -> {
            String cid = chats.get(pos)[0];
            if (selectedCids.contains(cid)) selectedCids.remove(cid);
            else selectedCids.add(cid);
            adapter.notifyDataSetChanged();
        });

        RelativeLayout.LayoutParams lvlp = new RelativeLayout.LayoutParams(-1, -1);
        lvlp.addRule(RelativeLayout.BELOW, top.getId());
        lvlp.addRule(RelativeLayout.ABOVE, bottomBar.getId());
        root.addView(lv, lvlp);

        setContentView(root);

        ApiClient.getJson(this, "/get_home_json", (c, j, e) -> {
            if (c == 200 && j != null) {
                addArr(j.optJSONArray("chats"));
                addArr(j.optJSONArray("groups"));
                addArr(j.optJSONArray("channels"));
                adapter.notifyDataSetChanged();
            }
        });
    }

    private void addArr(JSONArray a) {
        if (a == null) return;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) chats.add(new String[]{o.optString("cid"), o.optString("title")});
        }
    }

    private void doForward() {
        if (selectedCids.isEmpty()) {
            Toast.makeText(this, Strings.get(this, "select_one_chat"), Toast.LENGTH_SHORT).show();
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (String cid : selectedCids) {
            if (sb.length() > 0) sb.append(",");
            sb.append(cid);
        }
        String comment = commentInput.getText().toString().trim();
        String url = "/forward_message?from_id=" + ApiClient.enc(fromCid)
            + "&msg_ids=" + ApiClient.enc(msgIds)
            + "&to_ids=" + ApiClient.enc(sb.toString())
            + "&comment=" + ApiClient.enc(comment);
        ApiClient.getJson(this, url, (c, j, e) -> {
            Toast.makeText(this, Strings.get(this, "forwarded"), Toast.LENGTH_SHORT).show();
            finish();
        });
    }

    private class FwdAdapter extends BaseAdapter {
        @Override public int getCount() { return chats.size(); }
        @Override public Object getItem(int p) { return chats.get(p); }
        @Override public long getItemId(int p) { return p; }
        @Override public View getView(int pos, View cv, ViewGroup parent) {
            String[] item = chats.get(pos);
            boolean sel = selectedCids.contains(item[0]);
            LinearLayout row = new LinearLayout(ForwardActivity.this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(ThemeManager.dp(ForwardActivity.this, 14), ThemeManager.dp(ForwardActivity.this, 8),
                           ThemeManager.dp(ForwardActivity.this, 14), ThemeManager.dp(ForwardActivity.this, 8));
            row.setBackgroundColor(sel ? 0x330050B3 : 0x00000000);

            ImageView av = new ImageView(ForwardActivity.this);
            av.setScaleType(ImageView.ScaleType.CENTER_CROP);
            av.setBackgroundColor(ThemeManager.getAccentColor(ForwardActivity.this));
            int sz = ThemeManager.dp(ForwardActivity.this, 38);
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(sz, sz);
            alp.rightMargin = ThemeManager.dp(ForwardActivity.this, 12);
            ApiClient.loadImage(ForwardActivity.this, "/avatar?id=" + ApiClient.enc(item[0]), true, bmp -> {
                if (bmp != null) av.setImageBitmap(bmp);
            });
            row.addView(av, alp);

            TextView tv = new TextView(ForwardActivity.this);
            tv.setText(item[1]);
            tv.setTextSize(17);
            tv.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
            tv.setTextColor(ThemeManager.textColor(ForwardActivity.this));
            row.addView(tv, new LinearLayout.LayoutParams(0, -2, 1f));

            TextView chk = new TextView(ForwardActivity.this);
            chk.setText(sel ? "✓" : "");
            chk.setTextSize(18);
            chk.setTextColor(ThemeManager.getAccentColor(ForwardActivity.this));
            row.addView(chk);
            return row;
        }
    }
}
