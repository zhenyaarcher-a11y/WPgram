package com.metrogram.app;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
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
import com.metrogram.app.ui.MetroPivotView;
import com.metrogram.app.ui.SwipeBackActivity;
import com.metrogram.app.ui.Win10DotsLoaderView;
import com.metrogram.app.util.MetroAudioManager;
import com.metrogram.app.util.NicknameFontHelper;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.ThemeManager;
import com.metrogram.app.util.WpSoundHelper;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public class ChatInfoActivity extends SwipeBackActivity {
    private String cid, title, ctype;
    private TextView headerKickerTv, titleTv, subTv, descTv, btnJoinInfo;
    private boolean isMember = true;
    private LinearLayout bottomBar;
    private RelativeLayout bottomIconsRow;
    private int moreDrawerHeight = 0;
    private ImageView avatarIv;
    private JSONArray cachedMembers = new JSONArray();
    private boolean membersLoaded = false;

    private HorizontalScrollView pivotHeaderScroll;
    private LinearLayout pivotHeaderRow;
    private MetroPivotView pivotView;
    private final List<String> tabKeys = new ArrayList<>();
    private final List<TextView> tabHeaders = new ArrayList<>();
    private final List<LinearLayout> tabBodies = new ArrayList<>();
    private final List<Boolean> tabLoaded = new ArrayList<>();
    private int currentPage = 0;

    private boolean isMuted = false;
    private MetroCircleButton btnMute;
    private LinearLayout moreDrawer;
    private View moreBackdrop;
    private boolean moreOpen = false;

    @Override
    protected android.view.ViewGroup getPersistentBottomBar() {
        return bottomIconsRow != null ? bottomIconsRow : bottomBar;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.applyWindowBars(this);
        cid = getIntent().getStringExtra("cid");
        if (cid == null) cid = "";
        title = getIntent().getStringExtra("title");
        if (title == null) title = "";
        ctype = getIntent().getStringExtra("type");
        if (ctype == null) ctype = "private";

        boolean en = Strings.isEn(this);
        boolean isGroup = "group".equals(ctype) || "supergroup".equals(ctype);
        boolean isChannel = "channel".equals(ctype);

        RelativeLayout root = new RelativeLayout(this);
        root.setBackgroundColor(ThemeManager.bgColor(this));

        // WP8 Pivot Header (без кнопки "назад" — используется системная кнопка / свайп-бэк)
        LinearLayout header = new LinearLayout(this);
        header.setId(ThemeManager.genId());
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(0, ThemeManager.dp(this, 10), 0, 0);

        headerKickerTv = new TextView(this);
        String kicker = isChannel
            ? (en ? "CHANNEL" : "КАНАЛ")
            : (isGroup ? (en ? "GROUP" : "ГРУППА") : (en ? "PROFILE" : "ПРОФИЛЬ"));
        headerKickerTv.setText(kicker);
        headerKickerTv.setTextSize(ThemeManager.sp(this, 13));
        headerKickerTv.setTypeface(ThemeManager.semiboldTypeface());
        if (Build.VERSION.SDK_INT >= 21) headerKickerTv.setLetterSpacing(0f);
        headerKickerTv.setTextColor(ThemeManager.subTextColor(this));
        headerKickerTv.setPadding(ThemeManager.dp(this, 16), 0, ThemeManager.dp(this, 12), 0);
        header.addView(headerKickerTv);

        pivotHeaderScroll = new HorizontalScrollView(this);
        pivotHeaderScroll.setHorizontalScrollBarEnabled(false);
        pivotHeaderScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        pivotHeaderScroll.setClipToPadding(false);
        pivotHeaderScroll.setPadding(ThemeManager.dp(this, 16), 0, ThemeManager.dp(this, 12), 0);

        pivotHeaderRow = new LinearLayout(this);
        pivotHeaderRow.setOrientation(LinearLayout.HORIZONTAL);

        // Вкладки WP8 Pivot: profile, members, media, audio, files, links, (gifts)
        addTabDef("profile", en ? "profile" : "профиль");
        addTabDef("members", Strings.get(this, "tab_members").toLowerCase(java.util.Locale.getDefault()));
        addTabDef("media", Strings.get(this, "tab_media").toLowerCase(java.util.Locale.getDefault()));
        addTabDef("audio", Strings.get(this, "tab_audio").toLowerCase(java.util.Locale.getDefault()));
        addTabDef("files", Strings.get(this, "tab_files").toLowerCase(java.util.Locale.getDefault()));
        addTabDef("links", Strings.get(this, "tab_links").toLowerCase(java.util.Locale.getDefault()));
        if (!isGroup) {
            addTabDef("gifts", Strings.get(this, "tab_gifts").toLowerCase(java.util.Locale.getDefault()));
        }

        int trailingPad = Math.max(ThemeManager.dp(this, 200), (int) (getResources().getDisplayMetrics().widthPixels * 0.75f));
        pivotHeaderRow.setPadding(0, 0, trailingPad, 0);
        pivotHeaderScroll.addView(pivotHeaderRow);
        LinearLayout.LayoutParams phlp = new LinearLayout.LayoutParams(-1, -2);
        phlp.topMargin = ThemeManager.dp(this, 6);
        header.addView(pivotHeaderScroll, phlp);
        header.setPadding(0, ThemeManager.dp(this, 10), 0, ThemeManager.dp(this, 12));

        RelativeLayout.LayoutParams hlp = new RelativeLayout.LayoutParams(-1, -2);
        hlp.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        root.addView(header, hlp);

        // Невидимый якорь 48dp, чтобы pivotView не прыгал при подъёме панели WP8 AppBar
        View bottomAnchor = new View(this);
        bottomAnchor.setId(ThemeManager.genId());
        RelativeLayout.LayoutParams balp = new RelativeLayout.LayoutParams(-1, ThemeManager.dp(this, 48));
        balp.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
        root.addView(bottomAnchor, balp);

        // Затемнение позади поднимающейся панели
        moreBackdrop = new View(this);
        moreBackdrop.setBackgroundColor(0x66000000);
        moreBackdrop.setVisibility(View.GONE);
        moreBackdrop.setOnClickListener(v -> closeMoreMenu());
        root.addView(moreBackdrop, new RelativeLayout.LayoutParams(-1, -1));

        // Единая серая панель WP8 AppBar: сверху 4 круглые кнопки + тонкие ···, СНИЗУ выезжающие пункты
        bottomBar = new LinearLayout(this);
        bottomBar.setId(ThemeManager.genId());
        bottomBar.setOrientation(LinearLayout.VERTICAL);
        bottomBar.setBackgroundColor(ThemeManager.barColor(this));

        bottomIconsRow = new RelativeLayout(this);
        LinearLayout iconsRow = new LinearLayout(this);
        iconsRow.setOrientation(LinearLayout.HORIZONTAL);
        iconsRow.setGravity(Gravity.CENTER);
        int bSz = ThemeManager.dp(this, 32);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(bSz, bSz);
        blp.leftMargin = ThemeManager.dp(this, 13);
        blp.rightMargin = ThemeManager.dp(this, 13);

        MetroCircleButton btnRename = new MetroCircleButton(this, MetroCircleButton.IconType.EDIT);
        btnRename.setOnClickListener(v -> {
            closeMoreMenu();
            showRenameDialog();
        });
        MetroCircleButton btnOpenChat = new MetroCircleButton(this, MetroCircleButton.IconType.CHAT);
        btnOpenChat.setOnClickListener(v -> { closeMoreMenu(); finish(); });
        MetroCircleButton btnClear = new MetroCircleButton(this, MetroCircleButton.IconType.CLEAR);
        btnClear.setOnClickListener(v -> { closeMoreMenu(); confirmClear(); });
        isMuted = WpSoundHelper.isChatMutedLocal(this, cid);
        btnMute = new MetroCircleButton(this, isMuted ? MetroCircleButton.IconType.MUTE : MetroCircleButton.IconType.UNMUTE);
        btnMute.setOnClickListener(v -> { closeMoreMenu(); toggleMute(); });

        iconsRow.addView(btnRename, blp);
        iconsRow.addView(btnOpenChat, blp);
        iconsRow.addView(btnClear, blp);
        iconsRow.addView(btnMute, blp);
        RelativeLayout.LayoutParams irlp = new RelativeLayout.LayoutParams(-2, -1);
        irlp.addRule(RelativeLayout.CENTER_IN_PARENT);
        bottomIconsRow.addView(iconsRow, irlp);

        TextView btnMoreDots = new TextView(this);
        btnMoreDots.setText("···");
        btnMoreDots.setTextSize(ThemeManager.sp(this, 20));
        btnMoreDots.setTypeface(ThemeManager.lightTypeface());
        btnMoreDots.setIncludeFontPadding(false);
        if (android.os.Build.VERSION.SDK_INT >= 21) btnMoreDots.setLetterSpacing(0.12f);
        btnMoreDots.setTextColor(ThemeManager.textColor(this));
        btnMoreDots.setGravity(Gravity.TOP | Gravity.RIGHT);
        btnMoreDots.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 1), ThemeManager.dp(this, 12), ThemeManager.dp(this, 8));
        btnMoreDots.setOnClickListener(v -> toggleMoreMenu());
        RelativeLayout.LayoutParams mdBtnLp = new RelativeLayout.LayoutParams(-2, -1);
        mdBtnLp.addRule(RelativeLayout.ALIGN_PARENT_RIGHT);
        mdBtnLp.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        bottomIconsRow.addView(btnMoreDots, mdBtnLp);

        bottomBar.addView(bottomIconsRow, new LinearLayout.LayoutParams(-1, ThemeManager.dp(this, 48)));

        moreDrawer = new LinearLayout(this);
        moreDrawer.setOrientation(LinearLayout.VERTICAL);
        moreDrawer.setPadding(ThemeManager.dp(this, 22), ThemeManager.dp(this, 4), ThemeManager.dp(this, 22), ThemeManager.dp(this, 18));

        boolean isEn = Strings.isEn(this);
        moreDrawer.addView(makeMoreMenuItem(isEn ? "delete" : "удалить", () -> {
            closeMoreMenu();
            confirmDeleteChat();
        }));
        moreDrawer.addView(makeMoreMenuItem(isEn ? "block" : "заблокировать", () -> {
            closeMoreMenu();
            confirmBlockChat();
        }));
        moreDrawer.addView(makeMoreMenuItem(isEn ? "report spam" : "пожаловаться на спам", () -> {
            closeMoreMenu();
            confirmReportSpam();
        }));
        bottomBar.addView(moreDrawer, new LinearLayout.LayoutParams(-1, -2));

        // Measure drawer height and tuck it below the bottom edge of the screen until "..." is tapped
        moreDrawer.measure(
            View.MeasureSpec.makeMeasureSpec(rootWidthSafe(), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        );
        moreDrawerHeight = Math.max(ThemeManager.dp(this, 140), moreDrawer.getMeasuredHeight());
        bottomBar.setTranslationY(moreDrawerHeight);

        RelativeLayout.LayoutParams bblp = new RelativeLayout.LayoutParams(-1, -2);
        bblp.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
        root.addView(bottomBar, bblp);

        // Pivot контент
        pivotView = new MetroPivotView(this);
        for (int i = 0; i < tabKeys.size(); i++) {
            String key = tabKeys.get(i);
            ScrollView sv = new ScrollView(this);
            sv.setFillViewport(true);
            LinearLayout body = new LinearLayout(this);
            body.setOrientation(LinearLayout.VERTICAL);
            int p = ThemeManager.dp(this, 16);
            body.setPadding(p, ThemeManager.dp(this, 4), p, ThemeManager.dp(this, 16));
            if ("profile".equals(key)) {
                buildProfilePage(body);
            }
            tabBodies.add(body);
            tabLoaded.add("profile".equals(key));
            sv.addView(body);
            pivotView.addView(sv);
        }

        pivotView.setOnPageChangeListener(new MetroPivotView.OnPageChangeListener() {
            @Override
            public void onPageScrolled(float pos) {
                int cnt = tabHeaders.size();
                if (cnt == 0) return;
                int idx = Math.min(cnt - 1, Math.max(0, (int) Math.floor(pos)));
                int next = Math.min(cnt - 1, idx + 1);
                float frac = pos - idx;
                int active = ThemeManager.textColor(ChatInfoActivity.this);
                int inactive = ThemeManager.subTextColor(ChatInfoActivity.this);
                for (int i = 0; i < cnt; i++) {
                    TextView tv = tabHeaders.get(i);
                    if (i == idx) tv.setTextColor(blendColors(active, inactive, frac));
                    else if (i == next) tv.setTextColor(blendColors(inactive, active, frac));
                    else tv.setTextColor(inactive);
                }
                TextView t0 = tabHeaders.get(idx);
                TextView t1 = tabHeaders.get(next);
                int targetX = (int) (t0.getLeft() + (t1.getLeft() - t0.getLeft()) * frac);
                pivotHeaderScroll.scrollTo(Math.max(0, targetX), 0);
            }

            @Override
            public void onPageSelected(int pos) {
                currentPage = pos;
                updateTabStyles();
                if (pos >= 0 && pos < tabHeaders.size()) {
                    final TextView tv = tabHeaders.get(pos);
                    pivotHeaderScroll.post(() -> pivotHeaderScroll.smoothScrollTo(Math.max(0, tv.getLeft()), 0));
                }
                ensureTabLoaded(pos);
            }
        });

        RelativeLayout.LayoutParams plp = new RelativeLayout.LayoutParams(-1, -1);
        plp.addRule(RelativeLayout.BELOW, header.getId());
        plp.addRule(RelativeLayout.ABOVE, bottomAnchor.getId());
        root.addView(pivotView, plp);
        if (moreBackdrop != null) moreBackdrop.bringToFront();
        if (bottomBar != null) bottomBar.bringToFront();
        setContentView(root);

        updateTabStyles();

        avatarIv.setImageBitmap(ThemeManager.makeInitialAvatarBitmap(this, cid, title, 96));
        if (!ThemeManager.isDemoMode(this) && !cid.startsWith("demo_")) {
            ApiClient.loadImage(this, "/avatar?id=" + ApiClient.enc(cid), true, bmp -> {
                if (!isDead() && bmp != null) avatarIv.setImageBitmap(bmp);
            });
        }
        loadChatInfo(0);
    }

    private void addTabDef(final String key, String label) {
        final int idx = tabKeys.size();
        tabKeys.add(key);
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(ThemeManager.sp(this, 42));
        tv.setSingleLine(true);
        tv.setMaxLines(1);
        tv.setTypeface(ThemeManager.lightTypeface());
        tv.setPadding(0, 0, ThemeManager.dp(this, 26), 0);
        tv.setOnClickListener(v -> {
            if (pivotView != null) pivotView.setCurrentPage(idx, true);
        });
        tabHeaders.add(tv);
        pivotHeaderRow.addView(tv, new LinearLayout.LayoutParams(-2, -2));
    }

    private void buildProfilePage(LinearLayout body) {
        avatarIv = new ImageView(this);
        avatarIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        avatarIv.setBackgroundColor(ThemeManager.getAccentColor(this));
        int avSz = ThemeManager.dp(this, 120);
        body.addView(avatarIv, new LinearLayout.LayoutParams(avSz, avSz));

        titleTv = new TextView(this);
        titleTv.setText(title);
        titleTv.setTextSize(ThemeManager.sp(this, 26));
        titleTv.setTypeface(ThemeManager.lightTypeface());
        titleTv.setTextColor(ThemeManager.textColor(this));
        LinearLayout.LayoutParams ttlp = new LinearLayout.LayoutParams(-1, -2);
        ttlp.topMargin = ThemeManager.dp(this, 12);
        body.addView(titleTv, ttlp);

        subTv = new TextView(this);
        subTv.setTextSize(ThemeManager.sp(this, 14));
        subTv.setTextColor(ThemeManager.subTextColor(this));
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(-1, -2);
        stlp.topMargin = ThemeManager.dp(this, 2);
        body.addView(subTv, stlp);

        descTv = new TextView(this);
        descTv.setTextSize(ThemeManager.sp(this, 15));
        descTv.setTextColor(ThemeManager.textColor(this));
        descTv.setLineSpacing(ThemeManager.dp(this, 2), 1.0f);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
        dlp.topMargin = ThemeManager.dp(this, 16);
        body.addView(descTv, dlp);

        btnJoinInfo = new TextView(this);
        btnJoinInfo.setTextSize(ThemeManager.sp(this, 15));
        btnJoinInfo.setTypeface(ThemeManager.semiboldTypeface());
        btnJoinInfo.setTextColor(0xFFFFFFFF);
        btnJoinInfo.setGravity(Gravity.CENTER);
        btnJoinInfo.setBackgroundColor(ThemeManager.getAccentColor(this));
        btnJoinInfo.setPadding(ThemeManager.dp(this, 20), ThemeManager.dp(this, 10), ThemeManager.dp(this, 20), ThemeManager.dp(this, 10));
        btnJoinInfo.setVisibility(View.GONE);
        btnJoinInfo.setOnClickListener(v -> performJoinFromInfo());
        LinearLayout.LayoutParams jlp = new LinearLayout.LayoutParams(-1, -2);
        jlp.topMargin = ThemeManager.dp(this, 18);
        body.addView(btnJoinInfo, jlp);
    }

    private void updateTabStyles() {
        int active = ThemeManager.textColor(this);
        int inactive = ThemeManager.subTextColor(this);
        for (int i = 0; i < tabHeaders.size(); i++) {
            tabHeaders.get(i).setTextColor(i == currentPage ? active : inactive);
        }
    }

    private static int blendColors(int c1, int c2, float frac) {
        float r = 1f - frac;
        return Color.argb(
            (int) (Color.alpha(c1) * r + Color.alpha(c2) * frac),
            (int) (Color.red(c1) * r + Color.red(c2) * frac),
            (int) (Color.green(c1) * r + Color.green(c2) * frac),
            (int) (Color.blue(c1) * r + Color.blue(c2) * frac)
        );
    }

    private void ensureTabLoaded(int idx) {
        if (idx < 0 || idx >= tabKeys.size()) return;
        String key = tabKeys.get(idx);
        LinearLayout box = tabBodies.get(idx);
        if ("profile".equals(key)) return;
        if ("members".equals(key)) {
            if (!tabLoaded.get(idx) && membersLoaded) {
                tabLoaded.set(idx, true);
                renderMembers(box);
            } else if (!membersLoaded && box.getChildCount() == 0) {
                addLoader(box);
            }
            return;
        }
        if (tabLoaded.get(idx)) return;
        tabLoaded.set(idx, true);
        loadMediaTab(key, box);
    }

    private void addLoader(LinearLayout box) {
        Win10DotsLoaderView ild = new Win10DotsLoaderView(this);
        LinearLayout.LayoutParams ildp = new LinearLayout.LayoutParams(ThemeManager.dp(this, 32), ThemeManager.dp(this, 32));
        ildp.gravity = Gravity.CENTER_HORIZONTAL;
        ildp.topMargin = ThemeManager.dp(this, 20);
        box.addView(ild, ildp);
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
        return isFinishing() || (Build.VERSION.SDK_INT >= 17 && isDestroyed());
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
            membersLoaded = true;
            int mIdx = tabKeys.indexOf("members");
            if (mIdx >= 0 && currentPage == mIdx) {
                tabLoaded.set(mIdx, true);
                renderMembers(tabBodies.get(mIdx));
            }
            return;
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
                membersLoaded = true;
                int mIdx = tabKeys.indexOf("members");
                if (mIdx >= 0) {
                    tabLoaded.set(mIdx, true);
                    renderMembers(tabBodies.get(mIdx));
                }
            } else if (attempt < 2) {
                titleTv.postDelayed(() -> loadChatInfo(attempt + 1), 500);
            } else {
                int mIdx = tabKeys.indexOf("members");
                if (mIdx >= 0) {
                    LinearLayout box = tabBodies.get(mIdx);
                    box.removeAllViews();
                    addEmptyLabel(box, Strings.get(this, "load_failed"));
                }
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

    private void renderMembers(LinearLayout box) {
        box.removeAllViews();
        if (cachedMembers.length() == 0) {
            addEmptyLabel(box, Strings.get(this, "no_members"));
            return;
        }
        appendMembersBatch(box, 0, 20);
    }

    private void appendMembersBatch(final LinearLayout box, final int start, final int pageSize) {
        int end = Math.min(cachedMembers.length(), start + pageSize);
        for (int i = start; i < end; i++) {
            JSONObject mo = cachedMembers.optJSONObject(i);
            if (mo == null) continue;
            box.addView(makeMemberRow(mo.optString("name"), mo.optString("role"), mo.optString("user_id")));
        }
        if (end < cachedMembers.length()) {
            final int rem = cachedMembers.length() - end;
            final TextView moreBtn = makeActionChip((Strings.isEn(this) ? "Show more (" : "Показать ещё (") + rem + ")", null);
            moreBtn.setOnClickListener(v -> {
                box.removeView(moreBtn);
                appendMembersBatch(box, end, pageSize);
            });
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-2, -2);
            mlp.topMargin = ThemeManager.dp(this, 10);
            box.addView(moreBtn, mlp);
        }
    }

    private void loadMediaTab(final String tab, final LinearLayout box) {
        box.removeAllViews();
        addLoader(box);
        ApiClient.getJson(this, "/get_chat_media_gifts?id=" + ApiClient.enc(cid) + "&tab=" + ApiClient.enc(tab), (c, j, e) -> {
            if (isDead()) return;
            box.removeAllViews();
            if (c != 200 || j == null) {
                addEmptyLabel(box, Strings.get(this, "load_failed"));
                return;
            }
            JSONArray items = j.optJSONArray("items");
            if (items == null || items.length() == 0) {
                addEmptyLabel(box, Strings.get(this, "empty"));
                return;
            }
            if ("media".equals(tab)) {
                final GridLayout grid = new GridLayout(this);
                grid.setColumnCount(3);
                final int cellSz = (getResources().getDisplayMetrics().widthPixels - ThemeManager.dp(this, 40)) / 3;
                box.addView(grid);
                appendMediaBatch(box, grid, items, 0, 24, cellSz);
            } else if ("audio".equals(tab)) {
                final List<MetroAudioManager.Track> audioQueue = new ArrayList<>();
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
                        box.addView(player, new LinearLayout.LayoutParams(-1, -2));
                        View div = new View(this);
                        div.setBackgroundColor(ThemeManager.borderColor(this));
                        box.addView(div, new LinearLayout.LayoutParams(-1, Math.max(1, ThemeManager.dp(this, 0.7f))));
                    } else {
                        TextView row = new TextView(this);
                        row.setText(audioTitle);
                        row.setTextSize(14);
                        row.setTextColor(ThemeManager.textColor(this));
                        row.setPadding(0, ThemeManager.dp(this, 8), 0, ThemeManager.dp(this, 8));
                        box.addView(row);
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
                        box.addView(fdv);
                        View div = new View(this);
                        div.setBackgroundColor(ThemeManager.borderColor(this));
                        box.addView(div, new LinearLayout.LayoutParams(-1, Math.max(1, ThemeManager.dp(this, 0.7f))));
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
                    box.addView(rowWrap);
                    View div = new View(this);
                    div.setBackgroundColor(ThemeManager.borderColor(this));
                    box.addView(div, new LinearLayout.LayoutParams(-1, Math.max(1, ThemeManager.dp(this, 0.7f))));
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
                runOnUiThread(() -> Toast.makeText(this, (Strings.isEn(this) ? "Saved to Downloads/WPgram/" : "Сохранено в Downloads/WPgram/") + safe, Toast.LENGTH_SHORT).show());
            } catch (Exception ex) {
                runOnUiThread(() -> Toast.makeText(this, (Strings.isEn(this) ? "Save error" : "Ошибка сохранения"), Toast.LENGTH_SHORT).show());
            }
        }).start();
    }

    private void appendMediaBatch(final LinearLayout box, final GridLayout grid, final JSONArray items, final int start, final int pageSize, final int cellSz) {
        int end = Math.min(items.length(), start + pageSize);
        for (int i = start; i < end; i++) {
            JSONObject it = items.optJSONObject(i);
            if (it == null) continue;
            final long msgId = it.optLong("id", 0);
            final boolean isVid = it.optBoolean("is_video", false);
            String thumb = it.optString("thumb", it.optString("src", ""));
            FrameLayout cell = new FrameLayout(this);
            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = cellSz;
            glp.height = cellSz;
            glp.setMargins(ThemeManager.dp(this, 2), ThemeManager.dp(this, 2), ThemeManager.dp(this, 2), ThemeManager.dp(this, 2));
            cell.setLayoutParams(glp);

            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackgroundColor(ThemeManager.barColor(this));
            cell.addView(iv, new FrameLayout.LayoutParams(-1, -1));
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
                FrameLayout.LayoutParams vlp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START);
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
                box.removeView(moreBtn);
                appendMediaBatch(box, grid, items, end, pageSize, cellSz);
            });
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-2, -2);
            mlp.topMargin = ThemeManager.dp(this, 10);
            box.addView(moreBtn, mlp);
        }
    }

    private void addEmptyLabel(LinearLayout box, String txt) {
        TextView tv = new TextView(this);
        tv.setText(txt);
        tv.setTextColor(ThemeManager.subTextColor(this));
        tv.setPadding(0, ThemeManager.dp(this, 10), 0, ThemeManager.dp(this, 10));
        box.addView(tv);
    }

    private View makeMemberRow(String name, String role, final String uid) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, ThemeManager.dp(this, 6), 0, ThemeManager.dp(this, 6));

        ImageView av = new ImageView(this);
        av.setScaleType(ImageView.ScaleType.CENTER_CROP);
        av.setBackgroundColor(ThemeManager.getAccentColor(this));
        int sz = ThemeManager.dp(this, 42);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(sz, sz);
        alp.rightMargin = ThemeManager.dp(this, 12);
        r.addView(av, alp);
        av.setImageBitmap(ThemeManager.makeInitialAvatarBitmap(this, uid, name, 42));
        if (uid != null && !uid.isEmpty()) {
            ApiClient.loadImage(this, "/avatar?id=" + ApiClient.enc(uid), true, bmp -> { if (!isDead() && bmp != null) av.setImageBitmap(bmp); });
        }

        LinearLayout txt = new LinearLayout(this);
        txt.setOrientation(LinearLayout.VERTICAL);
        TextView nTv = new TextView(this);
        nTv.setText(NicknameFontHelper.format(this, name));
        nTv.setTextSize(ThemeManager.sp(this, 18));
        nTv.setTypeface(ThemeManager.lightTypeface());
        nTv.setTextColor(ThemeManager.textColor(this));
        TextView rTv = new TextView(this);
        rTv.setText(role);
        rTv.setTextSize(ThemeManager.sp(this, 12.5f));
        rTv.setTextColor(ThemeManager.subTextColor(this));
        txt.addView(nTv);
        txt.addView(rTv);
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

    private void showRenameDialog() {
        boolean en = Strings.isEn(this);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(ThemeManager.dp(this, 16), ThemeManager.dp(this, 8), ThemeManager.dp(this, 16), ThemeManager.dp(this, 4));

        final EditText input = new EditText(this);
        String cur = titleTv != null ? titleTv.getText().toString() : (title != null ? title : "");
        input.setText(cur);
        input.setSelection(cur.length());
        input.setSingleLine(true);
        input.setTextColor(0xFF000000);
        input.setHintTextColor(0xFF555555);
        input.setTextSize(ThemeManager.sp(this, 16));
        int pd = ThemeManager.dp(this, 10);
        input.setPadding(pd, pd, pd, pd);

        final GradientDrawable normalBg = new GradientDrawable();
        normalBg.setCornerRadius(0f);
        normalBg.setColor(ThemeManager.isLight(this) ? 0xFFE5E5E5 : 0xFFBFBFBF);

        final GradientDrawable focusBg = new GradientDrawable();
        focusBg.setCornerRadius(0f);
        focusBg.setColor(0xFFFFFFFF);
        focusBg.setStroke(ThemeManager.dp(this, 2), ThemeManager.getAccentColor(this));

        input.setBackground(normalBg);
        input.setOnFocusChangeListener((v, hasFocus) -> input.setBackground(hasFocus ? focusBg : normalBg));
        wrap.addView(input, new LinearLayout.LayoutParams(-1, -2));

        ThemeManager.alert(this)
            .setTitle(en ? "rename chat" : "изменить название")
            .setView(wrap)
            .setPositiveButton(en ? "ok" : "ок", (d, w) -> {
                String newName = input.getText().toString().trim();
                if (newName.isEmpty()) return;
                ApiClient.getJson(this, "/rename_chat?id=" + ApiClient.enc(cid) + "&title=" + ApiClient.enc(newName), (c, j, e) -> {
                    if (c == 200 && j != null) {
                        String updated = j.optString("title", newName);
                        title = updated;
                        if (titleTv != null) titleTv.setText(updated);
                    }
                });
            })
            .setNegativeButton(Strings.get(this, "cancel"), null)
            .show();
    }

    private void confirmClear() {
        ThemeManager.alert(this)
            .setMessage(Strings.get(this, "clear_history_q"))
            .setPositiveButton(Strings.get(this, "yes"), (d, w) -> ApiClient.getJson(this, "/clear_history?id=" + ApiClient.enc(cid), (c, j, e) ->
                Toast.makeText(this, Strings.get(this, "history_cleared"), Toast.LENGTH_SHORT).show()))
            .setNegativeButton(Strings.get(this, "cancel"), null)
            .show();
    }

    private TextView makeMoreMenuItem(String label, final Runnable action) {
        TextView tv = new TextView(this);
        tv.setText(label.toLowerCase(java.util.Locale.getDefault()));
        tv.setTextSize(ThemeManager.sp(this, 22));
        tv.setTypeface(ThemeManager.lightTypeface());
        tv.setTextColor(ThemeManager.textColor(this));
        tv.setPadding(0, ThemeManager.dp(this, 10), 0, ThemeManager.dp(this, 10));
        tv.setOnClickListener(v -> {
            if (action != null) action.run();
        });
        return tv;
    }

    private int rootWidthSafe() {
        return getResources().getDisplayMetrics().widthPixels;
    }

    private void toggleMoreMenu() {
        if (moreOpen) closeMoreMenu();
        else openMoreMenu();
    }

    private void openMoreMenu() {
        if (bottomBar == null || moreDrawer == null || moreOpen) return;
        moreOpen = true;
        int h = moreDrawer.getHeight() > 0 ? moreDrawer.getHeight() : moreDrawerHeight;
        if (h > 0) moreDrawerHeight = h;
        if (moreBackdrop != null) {
            moreBackdrop.animate().cancel();
            moreBackdrop.setAlpha(0f);
            moreBackdrop.setVisibility(View.VISIBLE);
            moreBackdrop.animate().alpha(1f).setDuration(180).start();
        }
        bottomBar.bringToFront();
        bottomBar.animate().cancel();
        bottomBar.animate()
            .translationY(0f)
            .setDuration(240)
            .setInterpolator(com.metrogram.app.ui.MetroTurnstile.BROCKMANN_OUT_EXPO)
            .start();
    }

    private void closeMoreMenu() {
        if (bottomBar == null || moreDrawer == null || !moreOpen) return;
        moreOpen = false;
        int h = moreDrawer.getHeight() > 0 ? moreDrawer.getHeight() : moreDrawerHeight;
        if (moreBackdrop != null) {
            moreBackdrop.animate().cancel();
            moreBackdrop.animate().alpha(0f).setDuration(150).withEndAction(() -> {
                if (!moreOpen) moreBackdrop.setVisibility(View.GONE);
            }).start();
        }
        bottomBar.animate().cancel();
        bottomBar.animate()
            .translationY(h)
            .setDuration(180)
            .setInterpolator(com.metrogram.app.ui.MetroTurnstile.BROCKMANN_IN_EXPO)
            .start();
    }

    private void confirmBlockChat() {
        boolean en = Strings.isEn(this);
        ThemeManager.alert(this)
            .setMessage(en ? "Block this user?" : "Заблокировать пользователя?")
            .setPositiveButton(Strings.get(this, "yes"), (d, w) -> {
                ApiClient.getJson(this, "/block_user?cid=" + ApiClient.enc(cid), (c, j, e) -> {
                    android.widget.Toast.makeText(this,
                        c == 200 ? (en ? "Blocked" : "Заблокировано") : (en ? "Failed to block" : "Не удалось заблокировать"),
                        android.widget.Toast.LENGTH_SHORT).show();
                });
            })
            .setNegativeButton(Strings.get(this, "cancel"), null)
            .show();
    }

    private void confirmReportSpam() {
        boolean en = Strings.isEn(this);
        ThemeManager.alert(this)
            .setMessage(en ? "Report spam for this chat?" : "Пожаловаться на спам в этом чате?")
            .setPositiveButton(Strings.get(this, "yes"), (d, w) -> {
                android.widget.Toast.makeText(this,
                    en ? "Spam report sent" : "Жалоба на спам отправлена",
                    android.widget.Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton(Strings.get(this, "cancel"), null)
            .show();
    }

    @Override
    public void onBackPressed() {
        if (moreOpen) {
            closeMoreMenu();
            return;
        }
        super.onBackPressed();
    }

    private void confirmDeleteChat() {
        ThemeManager.alert(this)
            .setMessage(Strings.get(this, "delete_chat_q"))
            .setPositiveButton(Strings.get(this, "yes"), (d, w) -> ApiClient.getJson(this, "/delete_chat?id=" + ApiClient.enc(cid), (c, j, e) -> finish()))
            .setNegativeButton(Strings.get(this, "cancel"), null)
            .show();
    }
}
