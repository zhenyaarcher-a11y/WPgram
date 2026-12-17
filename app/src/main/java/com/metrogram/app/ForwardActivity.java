package com.metrogram.app;

import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.ui.MetroCircleButton;
import com.metrogram.app.ui.MetroPivotView;
import com.metrogram.app.ui.SwipeBackActivity;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.NicknameFontHelper;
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
    private final List<String[]> chatsList = new ArrayList<>();
    private final List<String[]> groupsList = new ArrayList<>();
    private final List<String[]> channelsList = new ArrayList<>();
    private final Set<String> selectedCids = new HashSet<>();
    private FwdAdapter chatsAdapter, groupsAdapter, channelsAdapter;
    private final TextView[] tabHeaders = new TextView[3];
    private MetroPivotView pivotView;
    private HorizontalScrollView pivotHeaderScroll;
    private EditText commentInput;
    private boolean isShareMode = false;
    private boolean sharePreparing = false;
    private final ArrayList<String> sharePaths = new ArrayList<>();
    private final ArrayList<String> shareMimes = new ArrayList<>();
    private final ArrayList<String> shareNames = new ArrayList<>();
    private int homeRetryCount = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.applyWindowBars(this);
        android.content.Intent launchIt = getIntent();
        String act = launchIt != null ? launchIt.getAction() : null;
        isShareMode = android.content.Intent.ACTION_SEND.equals(act) || android.content.Intent.ACTION_SEND_MULTIPLE.equals(act);
        if (isShareMode) {
            com.metrogram.app.net.LocalServerManager.ensureStarted(this);
        }
        fromCid = launchIt != null ? launchIt.getStringExtra("from_cid") : null;
        msgId = launchIt != null ? launchIt.getLongExtra("msg_id", 0) : 0;
        msgIds = launchIt != null ? launchIt.getStringExtra("msg_ids") : null;
        if (msgIds == null || msgIds.isEmpty()) msgIds = String.valueOf(msgId);

        RelativeLayout root = new RelativeLayout(this);
        root.setBackgroundColor(ThemeManager.bgColor(this));

        LinearLayout headerWrap = new LinearLayout(this);
        headerWrap.setId(ThemeManager.genId());
        headerWrap.setOrientation(LinearLayout.VERTICAL);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 8), ThemeManager.dp(this, 12), ThemeManager.dp(this, 2));
        MetroCircleButton back = new MetroCircleButton(this, MetroCircleButton.IconType.BACK);
        back.setOnClickListener(v -> finish());
        top.addView(back, new LinearLayout.LayoutParams(ThemeManager.dp(this, 32), ThemeManager.dp(this, 32)));
        TextView hdr = new TextView(this);
        hdr.setText(isShareMode ? (Strings.isEn(this) ? "Send" : "Отправить") : Strings.get(this, "forward_to"));
        hdr.setTextSize(17);
        hdr.setTextColor(ThemeManager.textColor(this));
        hdr.setPadding(ThemeManager.dp(this, 12), 0, 0, 0);
        top.addView(hdr);
        headerWrap.addView(top, new LinearLayout.LayoutParams(-1, ThemeManager.dp(this, 44)));

        pivotHeaderScroll = new HorizontalScrollView(this);
        pivotHeaderScroll.setHorizontalScrollBarEnabled(false);
        pivotHeaderScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        pivotHeaderScroll.setPadding(ThemeManager.dp(this, 14), 0, ThemeManager.dp(this, 14), ThemeManager.dp(this, 4));
        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] tabKeys = {"chats", "groups", "channels"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView tv = new TextView(this);
            tv.setText(Strings.get(this, tabKeys[i]));
            tv.setTextSize(ThemeManager.sp(this, 24));
            tv.setSingleLine(true);
            tv.setTypeface(ThemeManager.lightTypeface());
            tv.setPadding(0, 0, ThemeManager.dp(this, 18), 0);
            tv.setOnClickListener(v -> pivotView.setCurrentPage(idx, true));
            tabHeaders[i] = tv;
            tabRow.addView(tv, new LinearLayout.LayoutParams(-2, -2));
        }
        pivotHeaderScroll.addView(tabRow, new ViewGroup.LayoutParams(-2, -2));
        headerWrap.addView(pivotHeaderScroll, new LinearLayout.LayoutParams(-1, -2));

        RelativeLayout.LayoutParams tlp = new RelativeLayout.LayoutParams(-1, -2);
        tlp.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        root.addView(headerWrap, tlp);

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

        chatsAdapter = new FwdAdapter(chatsList);
        groupsAdapter = new FwdAdapter(groupsList);
        channelsAdapter = new FwdAdapter(channelsList);

        pivotView = new MetroPivotView(this);
        pivotView.addView(makeListView(chatsAdapter));
        pivotView.addView(makeListView(groupsAdapter));
        pivotView.addView(makeListView(channelsAdapter));
        pivotView.setOnPageChangeListener(new MetroPivotView.OnPageChangeListener() {
            @Override public void onPageScrolled(float positionOffset) {}
            @Override public void onPageSelected(int position) { updateTabStyles(position); }
        });
        updateTabStyles(0);

        RelativeLayout.LayoutParams pvlp = new RelativeLayout.LayoutParams(-1, -1);
        pvlp.addRule(RelativeLayout.BELOW, headerWrap.getId());
        pvlp.addRule(RelativeLayout.ABOVE, bottomBar.getId());
        root.addView(pivotView, pvlp);

        setContentView(root);

        if (isShareMode) prepareSharedPayload(launchIt);
        loadHomeChats();
    }

    private ListView makeListView(final FwdAdapter ad) {
        ListView lv = new ListView(this);
        lv.setDivider(null);
        lv.setDividerHeight(0);
        lv.setCacheColorHint(Color.TRANSPARENT);
        lv.setSelector(android.R.color.transparent);
        lv.setAdapter(ad);
        lv.setOnItemClickListener((p, v, pos, id) -> {
            String cid = ad.items.get(pos)[0];
            if (selectedCids.contains(cid)) selectedCids.remove(cid);
            else selectedCids.add(cid);
            ad.notifyDataSetChanged();
        });
        return lv;
    }

    private void updateTabStyles(int activeIdx) {
        int activeCol = ThemeManager.textColor(this);
        int subCol = ThemeManager.subTextColor(this);
        for (int i = 0; i < 3; i++) {
            if (tabHeaders[i] != null) {
                tabHeaders[i].setTextColor(i == activeIdx ? activeCol : subCol);
            }
        }
        if (pivotHeaderScroll != null && tabHeaders[activeIdx] != null) {
            final TextView target = tabHeaders[activeIdx];
            pivotHeaderScroll.post(() -> pivotHeaderScroll.smoothScrollTo(Math.max(0, target.getLeft() - ThemeManager.dp(this, 14)), 0));
        }
    }

    private void loadHomeChats() {
        ApiClient.getJson(this, "/get_home_json", (c, j, e) -> {
            if (isFinishing()) return;
            if (c == 200 && j != null) {
                chatsList.clear();
                groupsList.clear();
                channelsList.clear();
                addArr(j.optJSONArray("chats"), chatsList);
                addArr(j.optJSONArray("groups"), groupsList);
                addArr(j.optJSONArray("channels"), channelsList);
                chatsAdapter.notifyDataSetChanged();
                groupsAdapter.notifyDataSetChanged();
                channelsAdapter.notifyDataSetChanged();
                if (chatsList.isEmpty() && groupsList.isEmpty() && channelsList.isEmpty() && homeRetryCount < 8) {
                    homeRetryCount++;
                    new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(this::loadHomeChats, 650);
                }
            } else if (homeRetryCount < 8) {
                homeRetryCount++;
                new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(this::loadHomeChats, 650);
            }
        });
    }

    private void addArr(JSONArray a, List<String[]> dest) {
        if (a == null) return;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) dest.add(new String[]{o.optString("cid"), o.optString("title")});
        }
    }

    private void prepareSharedPayload(android.content.Intent intent) {
        if (intent == null) return;
        String txt = intent.getStringExtra(android.content.Intent.EXTRA_TEXT);
        if (txt == null) txt = intent.getStringExtra(android.content.Intent.EXTRA_SUBJECT);
        if (txt != null && !txt.isEmpty() && commentInput != null) {
            commentInput.setText(txt);
            commentInput.setSelection(txt.length());
        }
        final List<android.net.Uri> uris = new ArrayList<>();
        if (android.content.Intent.ACTION_SEND.equals(intent.getAction())) {
            android.net.Uri u = intent.getParcelableExtra(android.content.Intent.EXTRA_STREAM);
            if (u != null) uris.add(u);
        } else if (android.content.Intent.ACTION_SEND_MULTIPLE.equals(intent.getAction())) {
            ArrayList<android.net.Uri> list = intent.getParcelableArrayListExtra(android.content.Intent.EXTRA_STREAM);
            if (list != null) uris.addAll(list);
        }
        if (uris.isEmpty()) return;
        sharePreparing = true;
        final String fallbackMime = intent.getType() != null ? intent.getType() : "application/octet-stream";
        new Thread(() -> {
            final ArrayList<String> paths = new ArrayList<>();
            final ArrayList<String> mimes = new ArrayList<>();
            final ArrayList<String> names = new ArrayList<>();
            for (int i = 0; i < uris.size(); i++) {
                android.net.Uri u = uris.get(i);
                if (u == null) continue;
                try {
                    String mime = getContentResolver().getType(u);
                    if (mime == null || mime.isEmpty()) mime = fallbackMime;
                    String name = null;
                    try (android.database.Cursor c = getContentResolver().query(u, new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                        if (c != null && c.moveToFirst()) name = c.getString(0);
                    } catch (Exception ignored) {}
                    if (name == null || name.trim().isEmpty()) {
                        String ext = mime.startsWith("image/") ? ".jpg" : (mime.startsWith("video/") ? ".mp4" : (mime.startsWith("audio/") ? ".mp3" : ".bin"));
                        name = "shared_" + (i + 1) + ext;
                    }
                    java.io.File out = new java.io.File(getCacheDir(), "share_" + System.currentTimeMillis() + "_" + i + "_" + name.replaceAll("[^a-zA-Z0-9._-]", "_"));
                    try (java.io.InputStream is = getContentResolver().openInputStream(u);
                         java.io.FileOutputStream fos = new java.io.FileOutputStream(out)) {
                        if (is != null) {
                            byte[] buf = new byte[16384];
                            int n;
                            while ((n = is.read(buf)) > 0) fos.write(buf, 0, n);
                            paths.add(out.getAbsolutePath());
                            mimes.add(mime);
                            names.add(name);
                        }
                    }
                } catch (Exception ignored) {}
            }
            runOnUiThread(() -> {
                sharePaths.clear();
                shareMimes.clear();
                shareNames.clear();
                sharePaths.addAll(paths);
                shareMimes.addAll(mimes);
                shareNames.addAll(names);
                sharePreparing = false;
            });
        }).start();
    }

    private void doForward() {
        if (selectedCids.isEmpty()) {
            Toast.makeText(this, Strings.get(this, "select_one_chat"), Toast.LENGTH_SHORT).show();
            return;
        }
        if (isShareMode) {
            if (sharePreparing) {
                Toast.makeText(this, Strings.isEn(this) ? "Preparing files..." : "Подготовка файлов...", Toast.LENGTH_SHORT).show();
                return;
            }
            final String comment = commentInput.getText().toString().trim();
            if (sharePaths.isEmpty() && comment.isEmpty()) {
                Toast.makeText(this, Strings.isEn(this) ? "Nothing to send" : "Нечего отправлять", Toast.LENGTH_SHORT).show();
                return;
            }
            final List<String> targets = new ArrayList<>(selectedCids);
            final List<String> paths = new ArrayList<>(sharePaths);
            final List<String> mimes = new ArrayList<>(shareMimes);
            final List<String> names = new ArrayList<>(shareNames);
            Toast.makeText(this, Strings.isEn(this) ? "Sending..." : "Отправка...", Toast.LENGTH_SHORT).show();
            new Thread(() -> {
                try {
                    for (String cid : targets) {
                        for (int i = 0; i < paths.size(); i++) {
                            java.io.File f = new java.io.File(paths.get(i));
                            if (!f.exists()) continue;
                            try (java.io.FileInputStream fis = new java.io.FileInputStream(f)) {
                                java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                                byte[] buf = new byte[16384];
                                int n;
                                while ((n = fis.read(buf)) > 0) bos.write(buf, 0, n);
                                String mime = (i < mimes.size() && mimes.get(i) != null) ? mimes.get(i) : "";
                                String name = (i < names.size() && names.get(i) != null) ? names.get(i) : "file.bin";
                                boolean isVid = mime.startsWith("video/");
                                boolean isImg = mime.startsWith("image/");
                                String ep = isVid ? "/upload_video" : (isImg ? "/upload_photo" : "/upload_file");
                                String fld = isVid ? "video" : (isImg ? "photo" : "file");
                                ApiClient.uploadBytes(this, ep + "?id=" + ApiClient.enc(cid), fld, name, bos.toByteArray(), null);
                            } catch (Exception ignored) {}
                        }
                        if (!comment.isEmpty()) {
                            ApiClient.getJson(this, "/send?id=" + ApiClient.enc(cid) + "&text=" + ApiClient.enc(comment), null);
                        }
                    }
                } finally {
                    for (String p : paths) {
                        try { new java.io.File(p).delete(); } catch (Exception ignored) {}
                    }
                }
                runOnUiThread(() -> {
                    Toast.makeText(this, Strings.isEn(this) ? "Sent" : "Отправлено", Toast.LENGTH_SHORT).show();
                    finish();
                });
            }).start();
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

    private static class FwdHolder {
        ImageView av;
        TextView tv;
        TextView chk;
        String boundCid;
    }

    private class FwdAdapter extends BaseAdapter {
        final List<String[]> items;
        FwdAdapter(List<String[]> items) { this.items = items; }
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int p) { return items.get(p); }
        @Override public long getItemId(int p) { return p; }
        @Override public View getView(int pos, View cv, ViewGroup parent) {
            String[] item = items.get(pos);
            String cid = item[0];
            boolean sel = selectedCids.contains(cid);
            LinearLayout row;
            FwdHolder h;
            if (cv instanceof LinearLayout && cv.getTag() instanceof FwdHolder) {
                row = (LinearLayout) cv;
                h = (FwdHolder) cv.getTag();
            } else {
                row = new LinearLayout(ForwardActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(ThemeManager.dp(ForwardActivity.this, 14), ThemeManager.dp(ForwardActivity.this, 8),
                               ThemeManager.dp(ForwardActivity.this, 14), ThemeManager.dp(ForwardActivity.this, 8));
                h = new FwdHolder();
                h.av = new ImageView(ForwardActivity.this);
                h.av.setScaleType(ImageView.ScaleType.CENTER_CROP);
                h.av.setBackgroundColor(ThemeManager.getAccentColor(ForwardActivity.this));
                int sz = ThemeManager.dp(ForwardActivity.this, 38);
                LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(sz, sz);
                alp.rightMargin = ThemeManager.dp(ForwardActivity.this, 12);
                row.addView(h.av, alp);

                h.tv = new TextView(ForwardActivity.this);
                h.tv.setTextSize(17);
                h.tv.setSingleLine(true);
                h.tv.setEllipsize(TextUtils.TruncateAt.END);
                h.tv.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
                h.tv.setTextColor(ThemeManager.textColor(ForwardActivity.this));
                row.addView(h.tv, new LinearLayout.LayoutParams(0, -2, 1f));

                h.chk = new TextView(ForwardActivity.this);
                h.chk.setTextSize(18);
                h.chk.setTextColor(ThemeManager.getAccentColor(ForwardActivity.this));
                row.addView(h.chk);
                row.setTag(h);
            }

            row.setBackgroundColor(sel ? 0x330050B3 : 0x00000000);
            h.tv.setText(NicknameFontHelper.format(ForwardActivity.this, item[1]));
            h.chk.setText(sel ? "✓" : "");
            if (!cid.equals(h.boundCid)) {
                h.boundCid = cid;
                h.av.setImageBitmap(ThemeManager.makeInitialAvatarBitmap(ForwardActivity.this, cid, item[1], 40));
                final ImageView avRef = h.av;
                final String targetCid = cid;
                ApiClient.loadImage(ForwardActivity.this, "/avatar?id=" + ApiClient.enc(cid), true, bmp -> {
                    if (bmp != null && targetCid.equals(h.boundCid)) avRef.setImageBitmap(bmp);
                });
            }
            return row;
        }
    }
}
