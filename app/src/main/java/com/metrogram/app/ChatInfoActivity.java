package com.metrogram.app;

import com.metrogram.app.ui.SwipeBackActivity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.ui.MetroAudioPlayerView;
import com.metrogram.app.ui.MetroCircleButton;
import com.metrogram.app.ui.Win10DotsLoaderView;
import com.metrogram.app.util.MetroAudioManager;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.NicknameFontHelper;
import com.metrogram.app.util.ThemeManager;
import com.metrogram.app.util.WpSoundHelper;
import org.json.JSONArray;
import org.json.JSONObject;

public class ChatInfoActivity extends SwipeBackActivity {
    private String cid, title, ctype;
    private TextView titleTv, subTv, descTv, btnJoinInfo;
    private boolean isMember = true;
    private LinearLayout renameBox, contentBox, tabsRow, bottomBar;
    private EditText renameInput;
    private ImageView avatarIv;
    private JSONArray cachedMembers = new JSONArray();
    private final TextView[] tabBtns = new TextView[6];
    private final String[] tabKeys = {"members", "media", "audio", "files", "links", "gifts"};
    private String[] tabLabels;
    private int activeTab = 0;
    private boolean isMuted = false;
    private long enterStartMs = 0L;
    private MetroCircleButton btnMute;

    @Override
    protected android.view.ViewGroup getPersistentBottomBar() {
        return bottomBar;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        enterStartMs = android.os.SystemClock.uptimeMillis();
        ThemeManager.applyWindowBars(this);
        cid = getIntent().getStringExtra("cid");
        if (cid == null) cid = "";
        title = getIntent().getStringExtra("title");
        if (title == null) title = "";
        ctype = getIntent().getStringExtra("type");
        if (ctype == null) ctype = "private";

        RelativeLayout root = new RelativeLayout(this);
        root.setBackgroundColor(ThemeManager.bgColor(this));

        LinearLayout top = new LinearLayout(this);
        top.setId(ThemeManager.genId());
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 6), ThemeManager.dp(this, 10), ThemeManager.dp(this, 6));
        MetroCircleButton back = new MetroCircleButton(this, MetroCircleButton.IconType.BACK);
        back.setOnClickListener(v -> finish());
        top.addView(back, new LinearLayout.LayoutParams(ThemeManager.dp(this, 32), ThemeManager.dp(this, 32)));
        TextView hdr = new TextView(this);
        hdr.setText(Strings.get(this, "info"));
        hdr.setTextSize(ThemeManager.sp(this, 17));
        hdr.setTextColor(ThemeManager.textColor(this));
        hdr.setPadding(ThemeManager.dp(this, 12), 0, 0, 0);
        top.addView(hdr);
        RelativeLayout.LayoutParams tlp = new RelativeLayout.LayoutParams(-1, ThemeManager.dp(this, 48));
        tlp.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        root.addView(top, tlp);

        bottomBar = new LinearLayout(this);
        bottomBar.setId(ThemeManager.genId());
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER);
        bottomBar.setBackgroundColor(ThemeManager.barColor(this));
        int bSz = ThemeManager.dp(this, 32);
        MetroCircleButton btnRename = new MetroCircleButton(this, MetroCircleButton.IconType.EDIT);
        btnRename.setOnClickListener(v -> {
            renameInput.setText(titleTv.getText().toString());
            renameBox.setVisibility(renameBox.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
        });
        MetroCircleButton btnOpenChat = new MetroCircleButton(this, MetroCircleButton.IconType.CHAT);
        btnOpenChat.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(bSz, bSz);
        blp.leftMargin = ThemeManager.dp(this, 14);
        blp.rightMargin = ThemeManager.dp(this, 14);
        MetroCircleButton btnClear = new MetroCircleButton(this, MetroCircleButton.IconType.CLEAR);
        btnClear.setOnClickListener(v -> confirmClear());
        isMuted = WpSoundHelper.isChatMutedLocal(this, cid);
        btnMute = new MetroCircleButton(this, isMuted ? MetroCircleButton.IconType.MUTE : MetroCircleButton.IconType.UNMUTE);
        btnMute.setOnClickListener(v -> toggleMute());
        MetroCircleButton btnDel = new MetroCircleButton(this, MetroCircleButton.IconType.DELETE);
        btnDel.setOnClickListener(v -> confirmDeleteChat());
        bottomBar.addView(btnRename, blp);
        bottomBar.addView(btnOpenChat, blp);
        bottomBar.addView(btnClear, blp);
        bottomBar.addView(btnMute, blp);
        bottomBar.addView(btnDel, blp);
        RelativeLayout.LayoutParams bblp = new RelativeLayout.LayoutParams(-1, ThemeManager.dp(this, 44));
        bblp.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
        root.addView(bottomBar, bblp);

        ScrollView sv = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int p = ThemeManager.dp(this, 16);
        body.setPadding(p, p, p, p);

        avatarIv = new ImageView(this);
        avatarIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        avatarIv.setBackgroundColor(ThemeManager.getAccentColor(this));
        int avSz = ThemeManager.dp(this, 96);
        body.addView(avatarIv, new LinearLayout.LayoutParams(avSz, avSz));

        titleTv = new TextView(this);
        titleTv.setText(title);
        titleTv.setTextSize(ThemeManager.sp(this, 22));
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(ThemeManager.textColor(this));
        LinearLayout.LayoutParams ttlp = new LinearLayout.LayoutParams(-1, -2);
        ttlp.topMargin = ThemeManager.dp(this, 10);
        body.addView(titleTv, ttlp);

        renameBox = new LinearLayout(this);
        renameBox.setOrientation(LinearLayout.HORIZONTAL);
        renameBox.setVisibility(View.GONE);
        renameInput = new EditText(this);
        renameInput.setTextColor(ThemeManager.textColor(this));
        renameInput.setBackgroundColor(ThemeManager.isLight(this) ? 0xFFF2F2F2 : 0xFF161616);
        renameBox.addView(renameInput, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView okBtn = new TextView(this);
        okBtn.setText("✓");
        okBtn.setBackgroundColor(ThemeManager.getAccentColor(this));
        okBtn.setTextColor(0xFFFFFFFF);
        okBtn.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 8), ThemeManager.dp(this, 12), ThemeManager.dp(this, 8));
        okBtn.setOnClickListener(v -> submitRename());
        renameBox.addView(okBtn);
        body.addView(renameBox);

        subTv = new TextView(this);
        subTv.setTextColor(ThemeManager.getAccentColor(this));
        body.addView(subTv);

        descTv = new TextView(this);
        descTv.setTextColor(ThemeManager.subTextColor(this));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
        dlp.topMargin = ThemeManager.dp(this, 10);
        body.addView(descTv, dlp);

        btnJoinInfo = new TextView(this);
        btnJoinInfo.setTextSize(ThemeManager.sp(this, 15));
        btnJoinInfo.setTypeface(Typeface.DEFAULT_BOLD);
        btnJoinInfo.setTextColor(0xFFFFFFFF);
        btnJoinInfo.setGravity(Gravity.CENTER);
        btnJoinInfo.setBackgroundColor(ThemeManager.getAccentColor(this));
        btnJoinInfo.setPadding(ThemeManager.dp(this, 20), ThemeManager.dp(this, 10), ThemeManager.dp(this, 20), ThemeManager.dp(this, 10));
        btnJoinInfo.setVisibility(View.GONE);
        btnJoinInfo.setOnClickListener(v -> performJoinFromInfo());
        LinearLayout.LayoutParams jlp = new LinearLayout.LayoutParams(-1, -2);
        jlp.topMargin = ThemeManager.dp(this, 12);
        body.addView(btnJoinInfo, jlp);



        // Вкладки: Участники, Медиа, Аудио, Файлы, Ссылки, Подарки
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        tabsRow = new LinearLayout(this);
        tabsRow.setOrientation(LinearLayout.HORIZONTAL);
        tabLabels = new String[]{Strings.get(this, "tab_members"), Strings.get(this, "tab_media"), Strings.get(this, "tab_audio"), Strings.get(this, "tab_files"), Strings.get(this, "tab_links"), Strings.get(this, "tab_gifts")};
        boolean isGroup = "group".equals(ctype) || "supergroup".equals(ctype);
        for (int i = 0; i < tabKeys.length; i++) {
            final int idx = i;
            TextView tv = new TextView(this);
            tv.setText(tabLabels[i]);
            tv.setTextSize(ThemeManager.sp(this, 14));
            tv.setSingleLine(true);
            tv.setPadding(0, ThemeManager.dp(this, 14), ThemeManager.dp(this, 16), ThemeManager.dp(this, 10));
            tv.setOnClickListener(v -> selectTab(idx));
            if (isGroup && "gifts".equals(tabKeys[i])) tv.setVisibility(View.GONE);
            tabBtns[i] = tv;
            tabsRow.addView(tv);
        }
        hsv.addView(tabsRow);
        body.addView(hsv);

        contentBox = new LinearLayout(this);
        contentBox.setOrientation(LinearLayout.VERTICAL);
        body.addView(contentBox);

        sv.addView(body);
        RelativeLayout.LayoutParams slp = new RelativeLayout.LayoutParams(-1, -1);
        slp.addRule(RelativeLayout.BELOW, top.getId());
        slp.addRule(RelativeLayout.ABOVE, bottomBar.getId());
        root.addView(sv, slp);
        setContentView(root);

        updateTabStyles();

        avatarIv.setImageBitmap(ThemeManager.makeInitialAvatarBitmap(this, cid, title, 72));
        if (!ThemeManager.isDemoMode(this) && !cid.startsWith("demo_")) ApiClient.loadImage(this, "/avatar?id=" + ApiClient.enc(cid), true, bmp -> {
            if (!isDead() && bmp != null) avatarIv.setImageBitmap(bmp);
        });
        loadChatInfo(0);
    }

    private void updateJoinInfoBtn() {
        if (btnJoinInfo == null) return;
        boolean canJoin = !isMember && ("group".equals(ctype) || "supergroup".equals(ctype) || "channel".equals(ctype));
        if (canJoin) {
            btnJoinInfo.setText("channel".equals(ctype) ? (Strings.isEn(this) ? "FOLLOW" : "ПОДПИСАТЬСЯ") : (Strings.isEn(this) ? "JOIN" : "ВСТУПИТЬ"));
            btnJoinInfo.setBackgroundColor(ThemeManager.getAccentColor(this));
            btnJoinInfo.setVisibility(View.VISIBLE);
        } else {
            btnJoinInfo.setVisibility(View.GONE);
        }
    }

    private void performJoinFromInfo() {
        if (btnJoinInfo == null || cid.isEmpty()) return;
        btnJoinInfo.setEnabled(false);
        btnJoinInfo.setText(Strings.isEn(this) ? "Joining..." : "Подключение...");
        ApiClient.getJson(this, "/join_chat?id=" + ApiClient.enc(cid), (c, j, e) -> {
            if (isDead()) return;
            btnJoinInfo.setEnabled(true);
            if (c == 200 && j != null && j.optBoolean("ok", false)) {
                isMember = true;
                updateJoinInfoBtn();
                loadChatInfo(0);
            } else {
                updateJoinInfoBtn();
                String err = j != null ? j.optString("error", "") : "";
                Toast.makeText(this, !err.isEmpty() ? err : (Strings.isEn(this) ? "Failed to join" : "Не удалось вступить"), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private boolean isDead() {
        return isFinishing() || (android.os.Build.VERSION.SDK_INT >= 17 && isDestroyed());
    }

    private void loadChatInfo(final int attempt) {
        if (cid.isEmpty() || isDead()) return;
        if (ThemeManager.isDemoMode(this) || cid.startsWith("demo_")) {
            boolean en = Strings.isEn(this);
            titleTv.setText(title.isEmpty() ? "WPgram Demo" : title);
            subTv.setText(("group".equals(ctype) || "supergroup".equals(ctype)) ? (en ? "128 members" : "128 участников") : "@wpgram_demo");
            descTv.setText(en ? "WPgram Demo Conversation" : "Демонстрационный чат WPgram");
            cachedMembers = new JSONArray();
            if ("group".equals(ctype) || "supergroup".equals(ctype)) {
                try {
                    cachedMembers.put(new JSONObject().put("name", en ? "Alex Mercer" : "Алексей Воронцов").put("role", en ? "Admin" : "Админ").put("user_id", ""));
                    cachedMembers.put(new JSONObject().put("name", en ? "Maria Vance" : "Мария Соколова").put("role", en ? "Member" : "Участник").put("user_id", ""));
                } catch (Exception ignored) {}
            }
            renderMembers();
            return;
        }
        if (attempt == 0 && contentBox != null && contentBox.getChildCount() == 0) {
            Win10DotsLoaderView ild = new Win10DotsLoaderView(this);
            LinearLayout.LayoutParams ildp = new LinearLayout.LayoutParams(ThemeManager.dp(this, 32), ThemeManager.dp(this, 32));
            ildp.gravity = Gravity.CENTER_HORIZONTAL;
            ildp.topMargin = ThemeManager.dp(this, 16);
            contentBox.addView(ild, ildp);
        }
        ApiClient.getJson(this, "/get_chat_info_json?id=" + ApiClient.enc(cid), (c, j, e) -> {
            if (isDead()) return;
            if (c == 200 && j != null) {
                titleTv.setText(j.optString("title", title));
                subTv.setText(j.optString("subtitle", ""));
                descTv.setText(j.optString("description", ""));
                isMuted = j.optBoolean("muted", false);
                updateMuteIcon();
                if (j.has("type")) ctype = j.optString("type", ctype);
                isMember = j.optBoolean("is_member", true);
                updateJoinInfoBtn();
                JSONArray mArr = j.optJSONArray("members");
                if (mArr != null) cachedMembers = mArr;
                long elapsed = android.os.SystemClock.uptimeMillis() - enterStartMs;
                long wait = elapsed < 240 ? (240 - elapsed) : 0;
                Runnable apply = () -> {
                    if (isDead()) return;
                    if (cachedMembers.length() == 0) selectTab(1);
                    else renderMembers();
                };
                if (wait > 0) titleTv.postDelayed(apply, wait);
                else apply.run();
            } else if (attempt < 2) {
                titleTv.postDelayed(() -> loadChatInfo(attempt + 1), 500);
            } else {
                contentBox.removeAllViews();
                addEmptyLabel(Strings.get(this, "load_failed"));
            }
        });
    }

    private TextView makeActionChip(String label, View.OnClickListener l) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(13);
        tv.setTextColor(ThemeManager.textColor(this));
        tv.setBackgroundColor(ThemeManager.barColor(this));
        tv.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 8), ThemeManager.dp(this, 12), ThemeManager.dp(this, 8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.rightMargin = ThemeManager.dp(this, 10);
        tv.setLayoutParams(lp);
        tv.setOnClickListener(l);
        return tv;
    }

    private void selectTab(int idx) {
        activeTab = idx;
        updateTabStyles();
        if (idx == 0) renderMembers();
        else loadMediaTab(tabKeys[idx]);
    }

    private void updateTabStyles() {
        int acc = ThemeManager.getAccentColor(this);
        int sub = ThemeManager.subTextColor(this);
        for (int i = 0; i < tabBtns.length; i++) {
            tabBtns[i].setTextColor(i == activeTab ? acc : sub);
            tabBtns[i].setTypeface(i == activeTab ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
    }

    private void renderMembers() {
        contentBox.removeAllViews();
        if (cachedMembers.length() == 0) {
            addEmptyLabel(Strings.get(this, "no_members"));
            return;
        }
        appendMembersBatch(0, 20);
    }

    private void appendMembersBatch(final int start, final int pageSize) {
        int end = Math.min(cachedMembers.length(), start + pageSize);
        for (int i = start; i < end; i++) {
            JSONObject mo = cachedMembers.optJSONObject(i);
            if (mo == null) continue;
            contentBox.addView(makeMemberRow(mo.optString("name"), mo.optString("role"), mo.optString("user_id")));
        }
        if (end < cachedMembers.length()) {
            final int rem = cachedMembers.length() - end;
            final TextView moreBtn = makeActionChip((Strings.isEn(this) ? "Show more (" : "Показать ещё (") + rem + ")", null);
            moreBtn.setOnClickListener(v -> {
                contentBox.removeView(moreBtn);
                appendMembersBatch(end, pageSize);
            });
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-2, -2);
            mlp.topMargin = ThemeManager.dp(this, 10);
            contentBox.addView(moreBtn, mlp);
        }
    }

    private void loadMediaTab(final String tab) {
        contentBox.removeAllViews();
        Win10DotsLoaderView ild = new Win10DotsLoaderView(this);
        LinearLayout.LayoutParams ildp = new LinearLayout.LayoutParams(ThemeManager.dp(this, 32), ThemeManager.dp(this, 32));
        ildp.gravity = Gravity.CENTER_HORIZONTAL;
        ildp.topMargin = ThemeManager.dp(this, 16);
        contentBox.addView(ild, ildp);
        ApiClient.getJson(this, "/get_chat_media_gifts?id=" + ApiClient.enc(cid) + "&tab=" + ApiClient.enc(tab), (c, j, e) -> {
            if (isDead()) return;
            contentBox.removeAllViews();
            if (c != 200 || j == null) {
                addEmptyLabel(Strings.get(this, "load_failed"));
                return;
            }
            JSONArray items = j.optJSONArray("items");
            if (items == null || items.length() == 0) {
                addEmptyLabel(Strings.get(this, "empty"));
                return;
            }
            if ("media".equals(tab)) {
                final GridLayout grid = new GridLayout(this);
                grid.setColumnCount(3);
                final int cellSz = (getResources().getDisplayMetrics().widthPixels - ThemeManager.dp(this, 40)) / 3;
                contentBox.addView(grid);
                appendMediaBatch(grid, items, 0, 24, cellSz);
            } else if ("audio".equals(tab)) {
                final java.util.List<MetroAudioManager.Track> audioQueue = new java.util.ArrayList<>();
                for (int i = 0; i < items.length(); i++) {
                    JSONObject it = items.optJSONObject(i);
                    if (it == null) continue;
                    String aUrl = it.optString("audio_url", "");
                    String aTitle = it.optString("title", (Strings.isEn(this) ? "Audio" : "Аудио"));
                    if (!aUrl.isEmpty()) {
                        audioQueue.add(new MetroAudioManager.Track(aUrl, aTitle, title != null ? title : ""));
                    }
                }
                int qIdx = 0;
                for (int i = 0; i < items.length(); i++) {
                    JSONObject it = items.optJSONObject(i);
                    if (it == null) continue;
                    String audioUrl = it.optString("audio_url", "");
                    String audioTitle = it.optString("title", (Strings.isEn(this) ? "Audio" : "Аудио"));
                    int dur = it.optInt("duration", 0);
                    if (!audioUrl.isEmpty()) {
                        MetroAudioPlayerView player = new MetroAudioPlayerView(this, audioUrl, audioTitle, false, true);
                        player.setQueue(audioQueue, qIdx++);
                        player.setPadding(0, ThemeManager.dp(this, 8), 0, ThemeManager.dp(this, 8));
                        if (dur > 0) {
                            player.setDefaultStatus((dur / 60) + ":" + (dur % 60 < 10 ? "0" : "") + (dur % 60));
                        }
                        final long aMsgId = it.optLong("id", 0);
                        if (aMsgId > 0) {
                            player.setOnLongClickListener(v -> {
                                v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                                Intent res = new Intent();
                                res.putExtra("jump_msg_id", aMsgId);
                                setResult(RESULT_OK, res);
                                finish();
                                return true;
                            });
                        }
                        contentBox.addView(player, new LinearLayout.LayoutParams(-1, -2));
                        View div = new View(this);
                        div.setBackgroundColor(ThemeManager.borderColor(this));
                        contentBox.addView(div, new LinearLayout.LayoutParams(-1, Math.max(1, ThemeManager.dp(this, 0.7f))));
                    } else {
                        TextView row = new TextView(this);
                        row.setText(audioTitle);
                        row.setTextSize(14);
                        row.setTextColor(ThemeManager.textColor(this));
                        row.setPadding(0, ThemeManager.dp(this, 8), 0, ThemeManager.dp(this, 8));
                        contentBox.addView(row);
                    }
                }
            } else if ("files".equals(tab)) {
                for (int i = 0; i < items.length(); i++) {
                    JSONObject it = items.optJSONObject(i);
                    if (it == null) continue;
                    final long fMsgId = it.optLong("id", 0);
                    String fUrl = it.optString("file_url", "");
                    String fName = it.optString("file_name", it.optString("title", (Strings.isEn(this) ? "File" : "Файл")));
                    long fSz = it.optLong("file_size", 0L);
                    if (!fUrl.isEmpty()) {
                        com.metrogram.app.ui.MetroFileDownloadView fdv = new com.metrogram.app.ui.MetroFileDownloadView(
                            this, fUrl, fName, fSz, false, (file, fn) -> saveFileToDownloads(file, fn));
                        fdv.setPadding(0, ThemeManager.dp(this, 6), 0, ThemeManager.dp(this, 6));
                        if (fMsgId > 0) {
                            fdv.setOnLongClickListener(v -> {
                                v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                                Intent res = new Intent();
                                res.putExtra("jump_msg_id", fMsgId);
                                setResult(RESULT_OK, res);
                                finish();
                                return true;
                            });
                        }
                        contentBox.addView(fdv);
                        View div = new View(this);
                        div.setBackgroundColor(ThemeManager.borderColor(this));
                        contentBox.addView(div, new LinearLayout.LayoutParams(-1, Math.max(1, ThemeManager.dp(this, 0.7f))));
                    }
                }
            } else {
                for (int i = 0; i < items.length(); i++) {
                    JSONObject it = items.optJSONObject(i);
                    if (it == null) continue;
                    final long itMsgId = it.optLong("id", 0);
                    String thumb = it.optString("thumb", "");
                    String lbl = it.optString("title", it.optString("text", it.optString("url", (Strings.isEn(this) ? "Item" : "Элемент"))));
                    final String url = it.optString("url", "");
                    LinearLayout rowWrap = new LinearLayout(this);
                    rowWrap.setOrientation(LinearLayout.HORIZONTAL);
                    rowWrap.setGravity(Gravity.CENTER_VERTICAL);
                    rowWrap.setPadding(0, ThemeManager.dp(this, 8), 0, ThemeManager.dp(this, 8));
                    if (!thumb.isEmpty()) {
                        ImageView tiv = new ImageView(this);
                        tiv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                        int tsz = ThemeManager.dp(this, 44);
                        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(tsz, tsz);
                        tlp.rightMargin = ThemeManager.dp(this, 10);
                        ApiClient.loadImage(this, thumb + (thumb.contains("?") ? "&" : "?") + "thumb=1", true, bmp -> { if (!isDead() && bmp != null) tiv.setImageBitmap(bmp); });
                        rowWrap.addView(tiv, tlp);
                    }
                    TextView row = new TextView(this);
                    row.setText(lbl);
                    row.setTextSize(14);
                    row.setTextColor(!url.isEmpty() ? ThemeManager.getAccentColor(this) : ThemeManager.textColor(this));
                    rowWrap.addView(row, new LinearLayout.LayoutParams(0, -2, 1f));
                    if (!url.isEmpty()) {
                        rowWrap.setOnClickListener(v -> openSmartUrl(url));
                    }
                    if (itMsgId > 0) {
                        rowWrap.setOnLongClickListener(v -> {
                            v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                            Intent res = new Intent();
                            res.putExtra("jump_msg_id", itMsgId);
                            setResult(RESULT_OK, res);
                            finish();
                            return true;
                        });
                    }
                    contentBox.addView(rowWrap);
                    View div = new View(this);
                    div.setBackgroundColor(ThemeManager.borderColor(this));
                    contentBox.addView(div, new LinearLayout.LayoutParams(-1, Math.max(1, ThemeManager.dp(this, 0.7f))));
                }
            }
        });
    }

    private void openSmartUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.trim().isEmpty()) return;
        String u = rawUrl.trim();
        if (!u.contains("://")) u = "https://" + u;
        if (com.metrogram.app.util.DeepLinkHelper.isTelegramLink(u)) {
            com.metrogram.app.util.DeepLinkHelper.openTelegramLink(this, u, true);
        } else {
            com.metrogram.app.util.DeepLinkHelper.openInExternalBrowser(this, u);
        }
    }

    private void saveFileToDownloads(java.io.File src, String fileName) {
        new Thread(() -> {
            try {
                java.io.File dlDir = new java.io.File(android.os.Environment.getExternalStoragePublicDirectory(
                    android.os.Environment.DIRECTORY_DOWNLOADS), "WPgram");
                if (!dlDir.exists()) dlDir.mkdirs();
                String safe = fileName.replaceAll("[^a-zA-Z0-9а-яА-ЯёЁ._-]", "_");
                java.io.File dst = new java.io.File(dlDir, safe);
                try (java.io.FileInputStream in = new java.io.FileInputStream(src);
                     java.io.FileOutputStream out = new java.io.FileOutputStream(dst)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
                runOnUiThread(() -> android.widget.Toast.makeText(this, (Strings.isEn(this) ? "Saved to Downloads/WPgram/" : "Сохранено в Downloads/WPgram/") + safe, android.widget.Toast.LENGTH_SHORT).show());
            } catch (Exception ex) {
                runOnUiThread(() -> android.widget.Toast.makeText(this, (Strings.isEn(this) ? "Save error" : "Ошибка сохранения"), android.widget.Toast.LENGTH_SHORT).show());
            }
        }).start();
    }

    private void appendMediaBatch(final GridLayout grid, final JSONArray items, final int start, final int pageSize, final int cellSz) {
        int end = Math.min(items.length(), start + pageSize);
        for (int i = start; i < end; i++) {
            JSONObject it = items.optJSONObject(i);
            if (it == null) continue;
            final long msgId = it.optLong("id", 0);
            final boolean isVid = it.optBoolean("is_video", false);
            String thumb = it.optString("thumb", it.optString("src", ""));
            android.widget.FrameLayout cell = new android.widget.FrameLayout(this);
            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = cellSz;
            glp.height = cellSz;
            glp.setMargins(ThemeManager.dp(this, 2), ThemeManager.dp(this, 2), ThemeManager.dp(this, 2), ThemeManager.dp(this, 2));
            cell.setLayoutParams(glp);

            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackgroundColor(ThemeManager.barColor(this));
            cell.addView(iv, new android.widget.FrameLayout.LayoutParams(-1, -1));
            if (!thumb.isEmpty()) {
                String thumbUrl = thumb + (thumb.contains("?") ? "&" : "?") + "thumb=1";
                ApiClient.loadImage(this, thumbUrl, true, bmp -> { if (!isDead() && bmp != null) iv.setImageBitmap(bmp); });
            }
            if (isVid) {
                TextView vb = new TextView(this);
                vb.setText("▶");
                vb.setTextSize(11);
                vb.setTextColor(0xFFFFFFFF);
                vb.setBackgroundColor(0x99000000);
                vb.setPadding(ThemeManager.dp(this, 5), ThemeManager.dp(this, 2), ThemeManager.dp(this, 5), ThemeManager.dp(this, 2));
                android.widget.FrameLayout.LayoutParams vlp = new android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START);
                vlp.setMargins(ThemeManager.dp(this, 4), 0, 0, ThemeManager.dp(this, 4));
                cell.addView(vb, vlp);
            }
            final String mediaSrc = it.optString("src", thumb);
            cell.setOnClickListener(v -> {
                if (!mediaSrc.isEmpty()) {
                    Intent mv = new Intent(this, MediaViewerActivity.class);
                    mv.putExtra("kind", isVid ? "video" : "photo");
                    mv.putExtra("url", mediaSrc);
                    mv.putExtra("msg_id", msgId);
                    startActivity(mv);
                }
            });
            if (msgId > 0) {
                cell.setOnLongClickListener(v -> {
                    v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                    Intent res = new Intent();
                    res.putExtra("jump_msg_id", msgId);
                    setResult(RESULT_OK, res);
                    finish();
                    return true;
                });
            }
            grid.addView(cell);
        }
        if (end < items.length()) {
            final int rem = items.length() - end;
            final TextView moreBtn = makeActionChip((Strings.isEn(this) ? "Show more (" : "Показать ещё (") + rem + ")", null);
            moreBtn.setOnClickListener(v -> {
                contentBox.removeView(moreBtn);
                appendMediaBatch(grid, items, end, pageSize, cellSz);
            });
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-2, -2);
            mlp.topMargin = ThemeManager.dp(this, 10);
            contentBox.addView(moreBtn, mlp);
        }
    }

    private void addEmptyLabel(String txt) {
        TextView tv = new TextView(this);
        tv.setText(txt);
        tv.setTextColor(ThemeManager.subTextColor(this));
        tv.setPadding(0, ThemeManager.dp(this, 10), 0, ThemeManager.dp(this, 10));
        contentBox.addView(tv);
    }

    private View makeMemberRow(String name, String role, final String uid) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, ThemeManager.dp(this, 6), 0, ThemeManager.dp(this, 6));

        ImageView av = new ImageView(this);
        av.setScaleType(ImageView.ScaleType.CENTER_CROP);
        av.setBackgroundColor(ThemeManager.getAccentColor(this));
        int sz = ThemeManager.dp(this, 36);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(sz, sz);
        alp.rightMargin = ThemeManager.dp(this, 10);
        r.addView(av, alp);
        av.setImageBitmap(ThemeManager.makeInitialAvatarBitmap(this, uid, name, 36));
        if (uid != null && !uid.isEmpty()) {
            ApiClient.loadImage(this, "/avatar?id=" + ApiClient.enc(uid), true, bmp -> { if (!isDead() && bmp != null) av.setImageBitmap(bmp); });
        }

        LinearLayout txt = new LinearLayout(this);
        txt.setOrientation(LinearLayout.VERTICAL);
        TextView nTv = new TextView(this); nTv.setText(NicknameFontHelper.format(this, name)); nTv.setTextSize(15); nTv.setTextColor(ThemeManager.textColor(this));
        TextView rTv = new TextView(this); rTv.setText(role); rTv.setTextSize(12); rTv.setTextColor(ThemeManager.getAccentColor(this));
        txt.addView(nTv); txt.addView(rTv);
        r.addView(txt);
        return r;
    }

    private void updateMuteIcon() {
        if (btnMute != null) {
            btnMute.setIconType(isMuted ? MetroCircleButton.IconType.MUTE : MetroCircleButton.IconType.UNMUTE);
        }
    }

    private void toggleMute() {
        final boolean target = !isMuted;
        ApiClient.getJson(this, "/toggle_mute?id=" + ApiClient.enc(cid) + "&mute=" + (target ? "1" : "0"), (c, j, e) -> {
            if (isDead()) return;
            isMuted = target;
            updateMuteIcon();
            WpSoundHelper.setChatMutedLocal(this, cid, target);
            Toast.makeText(this, Strings.get(this, isMuted ? "muted_on" : "muted_off"), Toast.LENGTH_SHORT).show();
        });
    }

    private void submitRename() {
        String newName = renameInput.getText().toString().trim();
        renameBox.setVisibility(View.GONE);
        ApiClient.getJson(this, "/rename_chat?id=" + ApiClient.enc(cid) + "&title=" + ApiClient.enc(newName), (c, j, e) -> {
            if (c == 200 && j != null) titleTv.setText(j.optString("title", newName));
        });
    }

    private void confirmClear() {
        ThemeManager.alert(this)
            .setMessage(Strings.get(this, "clear_history_q"))
            .setPositiveButton(Strings.get(this, "yes"), (d, w) -> ApiClient.getJson(this, "/clear_history?id=" + ApiClient.enc(cid), (c, j, e) ->
                Toast.makeText(this, Strings.get(this, "history_cleared"), Toast.LENGTH_SHORT).show()))
            .setNegativeButton(Strings.get(this, "cancel"), null)
            .show();
    }

    private void confirmDeleteChat() {
        ThemeManager.alert(this)
            .setMessage(Strings.get(this, "delete_chat_q"))
            .setPositiveButton(Strings.get(this, "yes"), (d, w) -> ApiClient.getJson(this, "/delete_chat?id=" + ApiClient.enc(cid), (c, j, e) -> finish()))
            .setNegativeButton(Strings.get(this, "cancel"), null)
            .show();
    }
}
