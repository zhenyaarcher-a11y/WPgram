package com.metrogram.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.RelativeLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.metrogram.app.model.ChatItem;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.ui.MetroCircleButton;
import com.metrogram.app.ui.MetroPivotView;
import com.metrogram.app.ui.Win10DotsLoaderView;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.ThemeManager;
import com.metrogram.app.util.WpSoundHelper;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {
    private MetroPivotView pivotView;
    private HorizontalScrollView pivotHeaderScroll;
    private LinearLayout pivotHeaderRow;
    private String lastHomeSignature = "";
    private String lastThemeKey = "";
    private LinearLayout profTabContent;
    private Win10DotsLoaderView homeLoader;
    private final TextView[] profTabBtns = new TextView[3];
    private int activeProfTab = 0;
    private String myUid = "";
    private MetroCircleButton.IconType lastDynamicIcon = MetroCircleButton.IconType.SELECT;
    private final TextView[] tabHeaders = new TextView[5];
    private final List<ChatItem> chatsList = new ArrayList<>();
    private final List<ChatItem> groupsList = new ArrayList<>();
    private final List<ChatItem> channelsList = new ArrayList<>();
    private ChatListAdapter chatsAdapter, groupsAdapter, channelsAdapter;

    private LinearLayout selectionBar;
    private TextView selCountTv;
    private boolean selectMode = false;
    private final Set<String> selectedIds = new HashSet<>();

    private MetroCircleButton btnSearch, btnActionDynamic;
    private int currentPage = 0;

    // Profile views
    private ImageView myProfAvatar;
    private TextView myProfName, myProfSub, myProfBio;
    private boolean profLoaded = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable pollTask = new Runnable() {
        @Override
        public void run() {
            loadHomeData();
            boolean empty = chatsList.isEmpty() && groupsList.isEmpty() && channelsList.isEmpty();
            handler.postDelayed(this, empty ? 800 : 3500);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        com.metrogram.app.net.TdLibEngine.isEnglish = Strings.isEn(this);
        lastThemeKey = ThemeManager.isLight(this) + ":" + ThemeManager.getAccentHex(this) + ":" + ThemeManager.getLang(this) + ":" + ThemeManager.getUiScale(this);
        buildUi();
        requestRuntimePermissions();
        try { if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(new Intent(this, MetrogramNotifyService.class)); else startService(new Intent(this, MetrogramNotifyService.class)); } catch (Exception ignored) {}
    }

    private void requestRuntimePermissions() {
        if (android.os.Build.VERSION.SDK_INT < 23) return;
        java.util.List<String> need = new java.util.ArrayList<>();
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            String[] p33 = {
                "android.permission.POST_NOTIFICATIONS",
                "android.permission.READ_MEDIA_IMAGES",
                "android.permission.READ_MEDIA_VIDEO",
                "android.permission.READ_MEDIA_AUDIO"
            };
            for (String p : p33) if (checkSelfPermission(p) != android.content.pm.PackageManager.PERMISSION_GRANTED) need.add(p);
        } else {
            String[] p23 = {
                android.Manifest.permission.READ_EXTERNAL_STORAGE,
                android.Manifest.permission.WRITE_EXTERNAL_STORAGE
            };
            for (String p : p23) if (checkSelfPermission(p) != android.content.pm.PackageManager.PERMISSION_GRANTED) need.add(p);
        }
        if (!need.isEmpty()) {
            requestPermissions(need.toArray(new String[0]), 200);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        String curKey = ThemeManager.isLight(this) + ":" + ThemeManager.getAccentHex(this) + ":" + ThemeManager.getLang(this) + ":" + ThemeManager.getUiScale(this);
        if (!curKey.equals(lastThemeKey)) {
            recreate();
            return;
        }
        ThemeManager.applyWindowBars(this);
        applyThemeAndLabels();
        loadCachedHome();
        loadHomeData();
        handler.removeCallbacks(pollTask);
        boolean empty = chatsList.isEmpty() && groupsList.isEmpty() && channelsList.isEmpty();
        handler.postDelayed(pollTask, empty ? 800 : 3500);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(pollTask);
        super.onPause();
    }

    private void buildUi() {
        RelativeLayout root = new RelativeLayout(this);
        root.setId(ThemeManager.genId());
        root.setBackgroundColor(ThemeManager.bgColor(this));

        // Шапка (95dp)
        LinearLayout header = new LinearLayout(this);
        header.setId(ThemeManager.genId());
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(ThemeManager.dp(this, 16), ThemeManager.dp(this, 10), ThemeManager.dp(this, 12), 0);

        TextView appTitle = new TextView(this);
        appTitle.setText("TELEGRAM");
        appTitle.setTextSize(12);
        if (android.os.Build.VERSION.SDK_INT >= 21) appTitle.setLetterSpacing(0.18f);
        appTitle.setTextColor(ThemeManager.subTextColor(this));
        header.addView(appTitle);

        // Панель мультивыбора
        selectionBar = new LinearLayout(this);
        selectionBar.setOrientation(LinearLayout.HORIZONTAL);
        selectionBar.setGravity(Gravity.CENTER_VERTICAL);
        selectionBar.setVisibility(View.GONE);
        selectionBar.setPadding(0, ThemeManager.dp(this, 6), 0, 0);

        selCountTv = new TextView(this);
        selCountTv.setTextSize(22);
        selCountTv.setTextColor(ThemeManager.getAccentColor(this));
        selectionBar.addView(selCountTv, new LinearLayout.LayoutParams(0, -2, 1f));

        selectionBar.addView(makeSelBtn("PIN", v -> batchAction("/batch_pin_chats")));
        selectionBar.addView(makeSelBtn("✓✓", v -> batchAction("/batch_read_chats")));
        selectionBar.addView(makeSelBtn("DEL", v -> confirmDeleteBatch()));
        selectionBar.addView(makeSelBtn("✕", v -> exitSelectMode()));
        header.addView(selectionBar);

        pivotHeaderScroll = new HorizontalScrollView(this);
        pivotHeaderScroll.setHorizontalScrollBarEnabled(false);
        pivotHeaderScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);

        pivotHeaderRow = new LinearLayout(this);
        pivotHeaderRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] keys = {"chats", "groups", "channels", "profile", "settings"};
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            TextView tv = new TextView(this);
            tv.setText(Strings.get(this, keys[i]));
            tv.setTextSize(32);
            tv.setSingleLine(true);
            tv.setMaxLines(1);
            tv.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
            tv.setPadding(0, 0, ThemeManager.dp(this, 20), 0);
            tv.setOnClickListener(v -> pivotView.setCurrentPage(idx, true));
            tabHeaders[i] = tv;
            pivotHeaderRow.addView(tv, new LinearLayout.LayoutParams(-2, -2));
        }
        View tailSpacer = new View(this);
        int sw = getResources().getDisplayMetrics().widthPixels;
        pivotHeaderRow.addView(tailSpacer, new LinearLayout.LayoutParams(sw, 1));
        pivotHeaderScroll.addView(pivotHeaderRow, new ViewGroup.LayoutParams(-2, -2));
        header.addView(pivotHeaderScroll, new LinearLayout.LayoutParams(-1, -2));

        RelativeLayout.LayoutParams hlp = new RelativeLayout.LayoutParams(-1, ThemeManager.dp(this, 92));
        hlp.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        root.addView(header, hlp);

        // Нижняя серая панель WP8 AppBar (44dp)
        LinearLayout bottomBar = new LinearLayout(this);
        bottomBar.setId(ThemeManager.genId());
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER);
        bottomBar.setBackgroundColor(ThemeManager.barColor(this));

        int bSz = ThemeManager.dp(this, 32);
        btnSearch = new MetroCircleButton(this, MetroCircleButton.IconType.SEARCH);
        btnSearch.setOnClickListener(v -> startActivity(new Intent(this, GlobalSearchActivity.class)));
        LinearLayout.LayoutParams blp1 = new LinearLayout.LayoutParams(bSz, bSz);
        blp1.leftMargin = ThemeManager.dp(this, 12);
        blp1.rightMargin = ThemeManager.dp(this, 12);

        btnActionDynamic = new MetroCircleButton(this, MetroCircleButton.IconType.SELECT);
        btnActionDynamic.setOnClickListener(v -> onDynamicBottomClick());
        LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(bSz, bSz);
        blp2.leftMargin = ThemeManager.dp(this, 12);
        blp2.rightMargin = ThemeManager.dp(this, 12);

        bottomBar.addView(btnSearch, blp1);
        bottomBar.addView(btnActionDynamic, blp2);

        RelativeLayout.LayoutParams bblp = new RelativeLayout.LayoutParams(-1, ThemeManager.dp(this, 44));
        bblp.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
        root.addView(bottomBar, bblp);

        // Pivot контент
        pivotView = new MetroPivotView(this);
        chatsAdapter = new ChatListAdapter(chatsList);
        groupsAdapter = new ChatListAdapter(groupsList);
        channelsAdapter = new ChatListAdapter(channelsList);

        pivotView.addView(makeChatListView(chatsAdapter));
        pivotView.addView(makeChatListView(groupsAdapter));
        pivotView.addView(makeChatListView(channelsAdapter));
        pivotView.addView(buildProfileTab());
        pivotView.addView(buildSettingsTab());

        pivotView.setOnPageChangeListener(new MetroPivotView.OnPageChangeListener() {
            @Override
            public void onPageScrolled(float pos) {
                int idx = Math.min(4, Math.max(0, (int) Math.floor(pos)));
                int next = Math.min(4, idx + 1);
                float frac = pos - idx;
                float x0 = tabHeaders[idx].getLeft();
                float x1 = tabHeaders[next].getLeft();
                pivotHeaderScroll.scrollTo(Math.round(x0 + (x1 - x0) * frac), 0);
            }

            @Override
            public void onPageSelected(int position) {
                currentPage = position;
                updateTabHeaders();
                updateDynamicBottomButton();
                if (position == 3 && !profLoaded) loadMyProfile();
            }
        });

        RelativeLayout.LayoutParams plp = new RelativeLayout.LayoutParams(-1, -1);
        plp.addRule(RelativeLayout.BELOW, header.getId());
        plp.addRule(RelativeLayout.ABOVE, bottomBar.getId());
        root.addView(pivotView, plp);

        homeLoader = new Win10DotsLoaderView(this);
        RelativeLayout.LayoutParams hldlp = new RelativeLayout.LayoutParams(ThemeManager.dp(this, 36), ThemeManager.dp(this, 36));
        hldlp.addRule(RelativeLayout.CENTER_IN_PARENT);
        root.addView(homeLoader, hldlp);
        setContentView(root);
    }

    private TextView makeSelBtn(String txt, View.OnClickListener l) {
        TextView b = new TextView(this);
        b.setText(txt);
        b.setTextSize(13);
        b.setTextColor(ThemeManager.textColor(this));
        b.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 6), ThemeManager.dp(this, 10), ThemeManager.dp(this, 6));
        b.setOnClickListener(l);
        return b;
    }

    private ListView makeChatListView(ChatListAdapter ad) {
        ListView lv = new ListView(this);
        lv.setAdapter(ad);
        lv.setDivider(null);
        lv.setDividerHeight(0);
        lv.setCacheColorHint(Color.TRANSPARENT);
        lv.setSelector(android.R.color.transparent);
        lv.setPadding(ThemeManager.dp(this, 14), ThemeManager.dp(this, 6), ThemeManager.dp(this, 14), ThemeManager.dp(this, 6));
        lv.setClipToPadding(false);
        lv.setOnItemClickListener((parent, view, pos, id) -> {
            ChatItem it = (ChatItem) ad.getItem(pos);
            if (selectMode) {
                if (selectedIds.contains(it.cid)) selectedIds.remove(it.cid);
                else selectedIds.add(it.cid);
                updateSelectionUi();
                ad.notifyDataSetChanged();
            } else {
                ThemeManager.captureBackdrop(this);
                Intent intent = new Intent(this, ChatActivity.class);
                intent.putExtra("cid", it.cid);
                intent.putExtra("title", it.title);
                intent.putExtra("type", it.type);
                startActivity(intent);
            }
        });
        lv.setOnItemLongClickListener((parent, view, pos, id) -> {
            ChatItem it = (ChatItem) ad.getItem(pos);
            selectMode = true;
            selectedIds.add(it.cid);
            updateSelectionUi();
            ad.notifyDataSetChanged();
            return true;
        });
        return lv;
    }

    private View buildProfileTab() {
        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = ThemeManager.dp(this, 16);
        box.setPadding(p, p, p, p);

        myProfAvatar = new ImageView(this);
        myProfAvatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
        myProfAvatar.setBackgroundColor(ThemeManager.getAccentColor(this));
        int sz = ThemeManager.dp(this, 96);
        box.addView(myProfAvatar, new LinearLayout.LayoutParams(sz, sz));

        myProfName = new TextView(this);
        myProfName.setText("...");
        myProfName.setTextSize(22);
        myProfName.setTextColor(ThemeManager.textColor(this));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
        nlp.topMargin = ThemeManager.dp(this, 12);
        box.addView(myProfName, nlp);

        myProfSub = new TextView(this);
        myProfSub.setTextSize(14);
        myProfSub.setTextColor(ThemeManager.getAccentColor(this));
        box.addView(myProfSub);

        myProfBio = new TextView(this);
        myProfBio.setTextSize(14);
        myProfBio.setTextColor(ThemeManager.subTextColor(this));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, -2);
        blp.topMargin = ThemeManager.dp(this, 14);
        blp.bottomMargin = ThemeManager.dp(this, 18);
        box.addView(myProfBio, blp);

        LinearLayout pTabsRow = new LinearLayout(this);
        pTabsRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] pLabels = {Strings.get(this, "stories"), Strings.get(this, "posts"), Strings.get(this, "gifts")};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView tv = new TextView(this);
            tv.setText(pLabels[i]);
            tv.setTextSize(14);
            tv.setSingleLine(true);
            tv.setPadding(0, ThemeManager.dp(this, 8), ThemeManager.dp(this, 18), ThemeManager.dp(this, 10));
            tv.setOnClickListener(v -> selectProfileTab(idx));
            profTabBtns[i] = tv;
            pTabsRow.addView(tv);
        }
        box.addView(pTabsRow);

        profTabContent = new LinearLayout(this);
        profTabContent.setOrientation(LinearLayout.VERTICAL);
        box.addView(profTabContent);

        sv.addView(box);
        return sv;
    }

    private View buildSettingsTab() {
        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(ThemeManager.dp(this, 16), ThemeManager.dp(this, 6), ThemeManager.dp(this, 16), ThemeManager.dp(this, 16));

        box.addView(makeSettingRow(Strings.get(this, "chat_settings"), Strings.get(this, "chat_settings_sub"),
            v -> startActivity(new Intent(this, ChatSettingsActivity.class))));
        box.addView(makeSettingRow(Strings.get(this, "notifications"), WpSoundHelper.getSelectedSoundLabel(this),
            v -> startActivity(new Intent(this, NotificationsActivity.class))));
        box.addView(makeSettingRow(Strings.get(this, "language"), "en".equals(ThemeManager.getLang(this)) ? "English" : "Русский",
            v -> startActivity(new Intent(this, WelcomeLangActivity.class))));
        box.addView(makeSettingRow(Strings.get(this, "storage"), Strings.get(this, "storage_sub"),
            v -> startActivity(new Intent(this, StorageActivity.class))));
        box.addView(makeSettingRow(Strings.get(this, "accounts"), Strings.get(this, "accounts_sub"),
            v -> startActivity(new Intent(this, AuthActivity.class))));

        box.addView(makeSettingRow(Strings.get(this, "logout"), Strings.get(this, "logout_sub"), v -> {
            ThemeManager.alert(this)
                .setMessage(Strings.get(this, "logout_confirm"))
                .setPositiveButton(Strings.get(this, "yes"), (d, w) -> ApiClient.getJson(this, "/logout", (c, j, e) -> {
                    getSharedPreferences("metrogram_cache", MODE_PRIVATE).edit().clear().apply();
                    startActivity(new Intent(this, AuthActivity.class));
                    finish();
                }))
                .setNegativeButton(Strings.get(this, "cancel"), null)
                .show();
        }));

        sv.addView(box);
        return sv;
    }

    private View makeSettingRow(String title, String sub, View.OnClickListener l) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, ThemeManager.dp(this, 12), 0, ThemeManager.dp(this, 12));
        TextView t1 = new TextView(this);
        t1.setText(title);
        t1.setTextSize(24);
        t1.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        t1.setTextColor(ThemeManager.textColor(this));

        TextView t2 = new TextView(this);
        t2.setText(sub);
        t2.setTextSize(13);
        t2.setTextColor(ThemeManager.getAccentColor(this));

        row.addView(t1);
        row.addView(t2);
        row.setOnClickListener(l);
        return row;
    }

    private void onDynamicBottomClick() {
        if (currentPage <= 2) {
            if (selectMode) exitSelectMode();
            else {
                selectMode = true;
                updateSelectionUi();
            }
        } else if (currentPage == 3) {
            startActivity(new Intent(this, EditProfileActivity.class));
        } else {
            pivotView.setCurrentPage(0, true);
        }
    }

    private void updateDynamicBottomButton() {
        MetroCircleButton.IconType target = currentPage <= 2
            ? MetroCircleButton.IconType.SELECT
            : (currentPage == 3 ? MetroCircleButton.IconType.EDIT : MetroCircleButton.IconType.BACK);
        if (target == lastDynamicIcon) return;
        lastDynamicIcon = target;
        btnActionDynamic.animate().cancel();
        btnActionDynamic.animate()
            .translationY(ThemeManager.dp(this, 36))
            .alpha(0f)
            .setDuration(110)
            .withEndAction(() -> {
                btnActionDynamic.setIcon(target);
                btnActionDynamic.setTranslationY(ThemeManager.dp(this, 36));
                btnActionDynamic.animate()
                    .translationY(0f)
                    .alpha(1f)
                    .setDuration(160)
                    .start();
            }).start();
    }

    private void updateSelectionUi() {
        if (selectMode) {
            selectionBar.setVisibility(View.VISIBLE);
            pivotHeaderRow.setVisibility(View.GONE);
            selCountTv.setText(String.valueOf(selectedIds.size()));
        } else {
            selectionBar.setVisibility(View.GONE);
            pivotHeaderRow.setVisibility(View.VISIBLE);
        }
    }

    private void exitSelectMode() {
        selectMode = false;
        selectedIds.clear();
        updateSelectionUi();
        chatsAdapter.notifyDataSetChanged();
        groupsAdapter.notifyDataSetChanged();
        channelsAdapter.notifyDataSetChanged();
        if (homeLoader != null) {
            boolean empty = chatsList.isEmpty() && groupsList.isEmpty() && channelsList.isEmpty();
            homeLoader.setVisibility(empty ? View.VISIBLE : View.GONE);
        }
    }

    private void confirmDeleteBatch() {
        if (selectedIds.isEmpty()) return;
        ThemeManager.alert(this)
            .setMessage(Strings.get(this, "delete_selected_chats"))
            .setPositiveButton(Strings.get(this, "yes"), (d, w) -> batchAction("/batch_delete_chats"))
            .setNegativeButton(Strings.get(this, "cancel"), null)
            .show();
    }

    private void batchAction(String endpoint) {
        if (selectedIds.isEmpty()) return;
        try {
            JSONObject body = new JSONObject();
            body.put("cids", new JSONArray(selectedIds));
            ApiClient.postJson(this, endpoint, body.toString(), (c, j, e) -> {
                exitSelectMode();
                loadHomeData();
            });
        } catch (Exception ignored) {}
    }

    private void updateTabHeaders() {
        int active = ThemeManager.textColor(this);
        int dim = ThemeManager.isLight(this) ? 0x55000000 : 0x55FFFFFF;
        for (int i = 0; i < 5; i++) {
            tabHeaders[i].setTextColor(i == currentPage ? active : dim);
        }
    }

    private void applyThemeAndLabels() {
        findViewById(android.R.id.content).setBackgroundColor(ThemeManager.bgColor(this));
        String[] keys = {"chats", "groups", "channels", "profile", "settings"};
        for (int i = 0; i < 5; i++) tabHeaders[i].setText(Strings.get(this, keys[i]));
        updateTabHeaders();
        btnSearch.refreshTheme();
        btnActionDynamic.refreshTheme();
        chatsAdapter.notifyDataSetChanged();
        groupsAdapter.notifyDataSetChanged();
        channelsAdapter.notifyDataSetChanged();
    }

    private void loadCachedHome() {
        if (!chatsList.isEmpty() || !groupsList.isEmpty() || !channelsList.isEmpty()) return;
        String cached = getSharedPreferences("metrogram_cache", MODE_PRIVATE).getString("home_json", null);
        if (cached != null) {
            try { applyHomeJson(new JSONObject(cached)); } catch (Exception ignored) {}
        }
    }

    private void applyHomeJson(JSONObject json) {
        String sig = json.toString();
        if (sig.equals(lastHomeSignature)) return;
        lastHomeSignature = sig;
        parseChatArray(json.optJSONArray("chats"), chatsList);
        parseChatArray(json.optJSONArray("groups"), groupsList);
        parseChatArray(json.optJSONArray("channels"), channelsList);
        chatsAdapter.notifyDataSetChanged();
        groupsAdapter.notifyDataSetChanged();
        channelsAdapter.notifyDataSetChanged();
    }

    private void loadHomeData() {
        ApiClient.getJson(this, "/get_home_json", (code, json, err) -> {
            if (code == 200 && json != null) {
                getSharedPreferences("metrogram_cache", MODE_PRIVATE).edit().putString("home_json", json.toString()).apply();
                applyHomeJson(json);
                if (homeLoader != null) homeLoader.setVisibility(View.GONE);
            }
        });
    }

    private void parseChatArray(JSONArray arr, List<ChatItem> dst) {
        dst.clear();
        if (arr == null) return;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            ChatItem it = new ChatItem();
            it.cid = o.optString("cid");
            it.title = o.optString("title", "Чат");
            it.preview = o.optString("preview", "");
            it.type = o.optString("type", "private");
            it.unreadCount = o.optInt("unread_count", 0);
            it.mentionsCount = o.optInt("mentions_count", 0);
            it.pinned = o.optBoolean("pinned", false);
            it.muted = o.optBoolean("muted", false);
            dst.add(it);
        }
    }

    private void loadMyProfile() {
        ApiClient.getJson(this, "/get_my_profile", (code, json, err) -> {
            if (code == 200 && json != null) {
                profLoaded = true;
                String fn = json.optString("first_name", "");
                String ln = json.optString("last_name", "");
                String un = json.optString("username", "");
                String bio = json.optString("bio", "");
                String uid = json.optString("id", "");
                myUid = uid;
                myProfName.setText((fn + " " + ln).trim());
                myProfSub.setText(!un.isEmpty() ? "@" + un : "ID: " + uid);
                myProfBio.setText(bio.isEmpty() ? "—" : bio);
                if (!uid.isEmpty()) {
                    ApiClient.loadImage(this, "/avatar?id=" + ApiClient.enc(uid), true, bmp -> {
                        if (bmp != null) myProfAvatar.setImageBitmap(bmp);
                    });
                }
                selectProfileTab(activeProfTab);
            }
        });
    }

    private void selectProfileTab(int idx) {
        activeProfTab = idx;
        int acc = ThemeManager.getAccentColor(this);
        int sub = ThemeManager.subTextColor(this);
        for (int i = 0; i < 3; i++) {
            if (profTabBtns[i] != null) {
                profTabBtns[i].setTextColor(i == idx ? acc : sub);
                profTabBtns[i].setTypeface(i == idx ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            }
        }
        if (profTabContent == null) return;
        profTabContent.removeAllViews();
        Win10DotsLoaderView ld = new Win10DotsLoaderView(this);
        LinearLayout.LayoutParams pldlp = new LinearLayout.LayoutParams(ThemeManager.dp(this, 32), ThemeManager.dp(this, 32));
        pldlp.gravity = Gravity.CENTER_HORIZONTAL;
        pldlp.topMargin = ThemeManager.dp(this, 16);
        profTabContent.addView(ld, pldlp);
        String[] tabs = {"stories", "posts", "gifts"};
        ApiClient.getJson(this, "/get_chat_media_gifts?id=me&tab=" + tabs[idx], (c, j, e) -> {
            profTabContent.removeAllViews();
            JSONArray items = (c == 200 && j != null) ? j.optJSONArray("items") : null;
            if (items == null || items.length() == 0) {
                TextView emp = new TextView(this);
                emp.setText(Strings.get(this, "empty"));
                emp.setTextColor(sub);
                emp.setPadding(0, ThemeManager.dp(this, 8), 0, 0);
                profTabContent.addView(emp);
                return;
            }
            for (int i = 0; i < items.length(); i++) {
                JSONObject it = items.optJSONObject(i);
                if (it == null) continue;
                TextView row = new TextView(this);
                String t = it.optString("title", "Элемент");
                String dt = it.optString("date", "");
                int stars = it.optInt("stars", 0);
                row.setText(t + (stars > 0 ? " (" + stars + " ★)" : "") + (!dt.isEmpty() ? "  •  " + dt : ""));
                row.setTextSize(14);
                row.setTextColor(ThemeManager.textColor(this));
                row.setPadding(0, ThemeManager.dp(this, 8), 0, ThemeManager.dp(this, 8));
                profTabContent.addView(row);
            }
        });
    }

    @Override
    public void onBackPressed() {
        if (selectMode) {
            exitSelectMode();
        } else if (currentPage > 0) {
            pivotView.setCurrentPage(0, true);
        } else {
            super.onBackPressed();
        }
    }

    private class ChatListAdapter extends BaseAdapter {
        private final List<ChatItem> data;
        ChatListAdapter(List<ChatItem> data) { this.data = data; }
        @Override public int getCount() { return data.size(); }
        @Override public Object getItem(int pos) { return data.get(pos); }
        @Override public long getItemId(int pos) { return pos; }

        @Override
        public View getView(int pos, View convertView, ViewGroup parent) {
            ViewHolder h;
            if (convertView == null) {
                LinearLayout row = new LinearLayout(MainActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(ThemeManager.dp(MainActivity.this, 4), ThemeManager.dp(MainActivity.this, 8),
                               ThemeManager.dp(MainActivity.this, 4), ThemeManager.dp(MainActivity.this, 8));

                ImageView av = new ImageView(MainActivity.this);
                av.setScaleType(ImageView.ScaleType.CENTER_CROP);
                int avSz = ThemeManager.dp(MainActivity.this, 50);
                LinearLayout.LayoutParams avlp = new LinearLayout.LayoutParams(avSz, avSz);
                avlp.rightMargin = ThemeManager.dp(MainActivity.this, 12);
                row.addView(av, avlp);

                LinearLayout mid = new LinearLayout(MainActivity.this);
                mid.setOrientation(LinearLayout.VERTICAL);
                TextView tTv = new TextView(MainActivity.this);
                tTv.setTextSize(20);
                tTv.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
                tTv.setSingleLine(true);
                tTv.setEllipsize(TextUtils.TruncateAt.END);

                TextView pTv = new TextView(MainActivity.this);
                pTv.setTextSize(13);
                pTv.setSingleLine(true);
                pTv.setEllipsize(TextUtils.TruncateAt.END);
                mid.addView(tTv);
                mid.addView(pTv);
                row.addView(mid, new LinearLayout.LayoutParams(0, -2, 1f));

                TextView uTv = new TextView(MainActivity.this);
                uTv.setTextSize(15);
                uTv.setPadding(ThemeManager.dp(MainActivity.this, 8), 0, 0, 0);
                row.addView(uTv);

                h = new ViewHolder();
                h.row = row; h.av = av; h.title = tTv; h.prev = pTv; h.unread = uTv;
                row.setTag(h);
                convertView = row;
            } else {
                h = (ViewHolder) convertView.getTag();
            }

            ChatItem it = data.get(pos);
            int accent = ThemeManager.getAccentColor(MainActivity.this);
            h.title.setText(it.title);
            h.title.setTextColor(ThemeManager.textColor(MainActivity.this));
            h.prev.setText(it.preview);
            h.prev.setTextColor(accent);
            h.av.setBackgroundColor(accent);
            if (!it.cid.equals(h.av.getTag())) {
                h.av.setImageBitmap(null);
                h.av.setTag(it.cid);
            }

            if (selectMode && selectedIds.contains(it.cid)) {
                h.row.setBackgroundColor(0x330050B3);
            } else {
                h.row.setBackgroundColor(Color.TRANSPARENT);
            }

            if (it.mentionsCount > 0 || it.unreadCount > 0) {
                h.unread.setVisibility(View.VISIBLE);
                String badge = (it.mentionsCount > 0 ? "@ " : "") + (it.unreadCount > 0 ? String.valueOf(it.unreadCount) : "");
                h.unread.setText(badge.trim());
                h.unread.setTextColor(accent);
            } else {
                h.unread.setVisibility(View.GONE);
            }

            h.av.setOnClickListener(v -> {
                Intent infoIt = new Intent(MainActivity.this, ChatInfoActivity.class);
                infoIt.putExtra("cid", it.cid);
                infoIt.putExtra("title", it.title);
                infoIt.putExtra("type", it.type);
                startActivity(infoIt);
            });
            final String cidSnap = it.cid;
            ApiClient.loadImage(MainActivity.this, "/avatar?id=" + ApiClient.enc(cidSnap), true, bmp -> {
                if (bmp != null && cidSnap.equals(h.av.getTag())) {
                    h.av.setImageBitmap(bmp);
                }
            });
            return convertView;
        }
    }

    static class ViewHolder {
        LinearLayout row;
        ImageView av;
        TextView title, prev, unread;
    }
}
