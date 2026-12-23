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
import com.metrogram.app.util.NicknameFontHelper;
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
    private TextView appTitleTv;
    private RelativeLayout rootView;
    private LinearLayout headerView;
    private TextView activeGhostTitle;
    private boolean pendingContinuumReturn = false;
    private boolean continuumReturnActive = false;
    private String lastContinuumCid = "";
    private String lastContinuumTitle = "";
    private float lastContinuumTitleX = -1f;
    private float lastContinuumTitleY = -1f;
    private boolean headerInitTurnstileDone = false;
    private String lastHomeSignature = "";
    private boolean initialHomeTurnstileDone = false;
    private String lastThemeKey = "";
    private LinearLayout profTabContent;
    private LinearLayout profileTabBox, settingsTabBox;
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
    private ListView chatsListView, groupsListView, channelsListView;
    private boolean homeTurnstilePlayed = false;

    private LinearLayout selectionBar;
    private TextView selCountTv;
    private boolean selectMode = false;
    private final Set<String> selectedIds = new HashSet<>();

    private MetroCircleButton btnSearch, btnActionDynamic, btnCreate, btnArchive;
    private LinearLayout bottomBar, bottomNormalRow, bottomSelectRow;
    private boolean launchingChild = false;
    private boolean lastSelectModeUi = false;
    private int currentPage = 0;
    private boolean isTabletMode = false;
    private String activeSplitTitle = "", activeSplitType = "private";
    private android.app.LocalActivityManager localActMgr;
    private android.widget.FrameLayout tabletChatPane;
    private String activeSplitCid = "";
    private View splitLeftPane, splitDivider;
    private boolean isChatFullscreen = false;
    private int splitLeftWidth = 0;
    private android.animation.ValueAnimator fullscreenAnim;
    public static String pendingSplitCid = "", pendingSplitTitle = "", pendingSplitType = "private";

    private String pendingShareText = "";
    private final ArrayList<String> pendingSharePaths = new ArrayList<>();
    private final ArrayList<String> pendingShareMimes = new ArrayList<>();
    private final ArrayList<String> pendingShareNames = new ArrayList<>();
    private boolean sharePreparing = false;
    private LinearLayout shareBanner;
    private TextView shareBannerTv;

    // Profile views
    private ImageView myProfAvatar;
    private TextView myProfName, myProfSub, myProfBio;
    private boolean profLoaded = false;

    private final com.metrogram.app.net.TdLibEngine.ConnectionStateListener connListener = state -> runOnUiThread(this::updateHomeConnTitle);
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
        isTabletMode = ThemeManager.isSplitScreen(this);
        localActMgr = new android.app.LocalActivityManager(this, true);
        localActMgr.dispatchCreate(savedInstanceState);
        if (!ThemeManager.isTablet(this)) {
            setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        }
        Strings.init(this);
        com.metrogram.app.net.TdLibEngine.isEnglish = Strings.isEn(this);
        lastThemeKey = ThemeManager.isLight(this) + ":" + ThemeManager.getAccentHex(this) + ":" + ThemeManager.getLang(this) + ":" + ThemeManager.getCustomLangId(this) + ":" + ThemeManager.getUiScale(this);
        com.metrogram.app.net.LocalServerManager.ensureStarted(this);
        buildUi();
        handleIncomingShareIntent(getIntent());
        requestRuntimePermissions();
        handler.postDelayed(() -> com.metrogram.app.util.UpdateChecker.check(this, false), 1200);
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
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncomingShareIntent(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        String curKey = ThemeManager.isLight(this) + ":" + ThemeManager.getAccentHex(this) + ":" + ThemeManager.getLang(this) + ":" + ThemeManager.getCustomLangId(this) + ":" + ThemeManager.getUiScale(this);
        if (!curKey.equals(lastThemeKey)) {
            recreate();
            return;
        }
        launchingChild = false;
        cleanupChatOpenTransition();
        ThemeManager.applyWindowBars(this);
        com.metrogram.app.net.TdLibEngine td = com.metrogram.app.net.TdLibEngine.getIfCreated();
        if (td != null) td.addConnectionListener(connListener);
        updateHomeConnTitle();
        com.metrogram.app.util.UpdateChecker.onResume(this);
        boolean fromSwipe = ThemeManager.returningFromSwipe;
        ThemeManager.returningFromSwipe = false;
        if (bottomBar != null && !isTabletMode) {
            if (!ThemeManager.lastScreenHadBottomBar) {
                com.metrogram.app.ui.MetroTurnstile.animateBarSlideIn(bottomBar);
            } else if (fromSwipe) {
                com.metrogram.app.ui.MetroTurnstile.resetBarImmediate(bottomBar);
            } else {
                com.metrogram.app.ui.MetroTurnstile.animateBarButtonsIn(bottomBar);
            }
            ThemeManager.lastScreenHadBottomBar = true;
        }
        if (pendingContinuumReturn) {
            pendingContinuumReturn = false;
            if (!fromSwipe && !ThemeManager.isLegacyAnimations(this) && rootView != null && lastContinuumTitleX >= 0f) {
                ThemeManager.pendingResumeTurnstile = false;
                playContinuumReturnThenTurnstile();
            } else if (ThemeManager.pendingResumeTurnstile && !ThemeManager.isLegacyAnimations(this)) {
                ThemeManager.pendingResumeTurnstile = false;
                playHomeTurnstile();
            }
        } else if (ThemeManager.pendingResumeTurnstile && !ThemeManager.isLegacyAnimations(this)) {
            ThemeManager.pendingResumeTurnstile = false;
            playHomeTurnstile();
        }
        boolean nextSplit = ThemeManager.isSplitScreen(this);
        if (nextSplit != isTabletMode) {
            isTabletMode = nextSplit;
            isChatFullscreen = false;
            isChatFullscreen = false;
            if (!isTabletMode && localActMgr != null && localActMgr.getCurrentActivity() != null) {
                try { localActMgr.destroyActivity("active_chat", true); } catch (Exception ignored) {}
            }
            activeSplitCid = "";
            buildUi();
            applyThemeAndLabels();
        }
        if (isTabletMode && !pendingSplitCid.isEmpty()) {
            String pCid = pendingSplitCid, pTitle = pendingSplitTitle, pType = pendingSplitType;
            pendingSplitCid = "";
            openChatInSplitPane(pCid, pTitle, pType);
        }
        if (localActMgr != null) {
            try { localActMgr.dispatchResume(); } catch (Exception ignored) {}
        }
        applyThemeAndLabels();
        loadCachedHome();
        loadHomeData();
        handler.removeCallbacks(pollTask);
        boolean empty = chatsList.isEmpty() && groupsList.isEmpty() && channelsList.isEmpty();
        handler.postDelayed(pollTask, empty ? 800 : 3500);
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        boolean nextSplit = ThemeManager.isSplitScreen(this);
        if (nextSplit != isTabletMode) {
            isTabletMode = nextSplit;
            if (!isTabletMode && localActMgr != null && localActMgr.getCurrentActivity() != null) {
                try { localActMgr.destroyActivity("active_chat", true); } catch (Exception ignored) {}
            }
            String prevCid = activeSplitCid;
            activeSplitCid = "";
            buildUi();
            applyThemeAndLabels();
            if (isTabletMode && !prevCid.isEmpty()) {
                openChatInSplitPane(prevCid, activeSplitTitle, activeSplitType);
            }
        }
    }

    @Override
    protected void onPause() {
        com.metrogram.app.net.TdLibEngine td = com.metrogram.app.net.TdLibEngine.getIfCreated();
        if (td != null) td.removeConnectionListener(connListener);
        handler.removeCallbacks(pollTask);
        if (localActMgr != null) {
            try { localActMgr.dispatchPause(isFinishing()); } catch (Exception ignored) {}
        }
        super.onPause();
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        try { com.metrogram.app.util.DiskCacheManager.get(this).clearMemCache(); } catch (Throwable ignored) {}
        try { ThemeManager.clearBackdrops(); } catch (Throwable ignored) {}
    }

    @Override
    protected void onDestroy() {
        if (localActMgr != null) {
            try { localActMgr.dispatchDestroy(isFinishing()); } catch (Exception ignored) {}
        }
        super.onDestroy();
    }

    @Override
    public void startActivityForResult(Intent intent, int requestCode, Bundle options) {
        String cls = (intent != null && intent.getComponent() != null) ? intent.getComponent().getClassName() : "";
        boolean internal = intent != null && intent.getComponent() != null && getPackageName().equals(intent.getComponent().getPackageName());
        boolean targetHasBar = cls.endsWith(".ChatActivity") || cls.endsWith(".ChatInfoActivity") || cls.endsWith(".MediaViewerActivity") || cls.endsWith(".ReportBugActivity");
        if (internal && bottomBar != null && !isTabletMode && !ThemeManager.isLegacyAnimations(this) && !launchingChild) {
            launchingChild = true;
            ThemeManager.captureBackdrop(this);
            ThemeManager.lastScreenHadBottomBar = targetHasBar;
            Runnable launch = () -> {
                MainActivity.super.startActivityForResult(intent, requestCode, options);
                overridePendingTransition(0, 0);
            };
            if (targetHasBar) {
                com.metrogram.app.ui.MetroTurnstile.animateBarButtonsOut(bottomBar, launch);
            } else {
                com.metrogram.app.ui.MetroTurnstile.animateBarSlideOut(bottomBar, launch);
            }
            return;
        }
        ThemeManager.captureBackdrop(this);
        if (internal) ThemeManager.lastScreenHadBottomBar = targetHasBar;
        super.startActivityForResult(intent, requestCode, options);
        if (internal) {
            overridePendingTransition(0, 0);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (localActMgr != null) {
            Activity cur = localActMgr.getCurrentActivity();
            if (cur instanceof ChatActivity) {
                ((ChatActivity) cur).onActivityResult(requestCode, resultCode, data);
                return;
            }
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    private void buildUi() {
        RelativeLayout root = new RelativeLayout(this);
        rootView = root;
        root.setId(ThemeManager.genId());
        root.setBackgroundColor(ThemeManager.bgColor(this));

        // Шапка (95dp)
        LinearLayout header = new LinearLayout(this);
        headerView = header;
        header.setId(ThemeManager.genId());
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(0, ThemeManager.dp(this, 10), 0, 0);

        TextView appTitle = new TextView(this);
        appTitleTv = appTitle;
        appTitle.setText("TELEGRAM");
        appTitle.setTextSize(ThemeManager.sp(this, 13));
        appTitle.setTypeface(ThemeManager.semiboldTypeface());
        if (android.os.Build.VERSION.SDK_INT >= 21) appTitle.setLetterSpacing(0f);
        appTitle.setTextColor(ThemeManager.subTextColor(this));
        appTitle.setPadding(ThemeManager.dp(this, 16), 0, ThemeManager.dp(this, 12), 0);
        header.addView(appTitle);
        updateHomeConnTitle();

        // Панель мультивыбора
        selectionBar = new LinearLayout(this);
        selectionBar.setOrientation(LinearLayout.HORIZONTAL);
        selectionBar.setGravity(Gravity.CENTER_VERTICAL);
        selectionBar.setVisibility(View.GONE);
        selectionBar.setPadding(ThemeManager.dp(this, 16), ThemeManager.dp(this, 6), ThemeManager.dp(this, 12), 0);

        selCountTv = new TextView(this);
        selCountTv.setTextSize(ThemeManager.sp(this, 22));
        selCountTv.setTextColor(ThemeManager.getAccentColor(this));
        selectionBar.addView(selCountTv, new LinearLayout.LayoutParams(0, -2, 1f));
        header.addView(selectionBar);

        shareBanner = new LinearLayout(this);
        shareBanner.setOrientation(LinearLayout.HORIZONTAL);
        shareBanner.setGravity(Gravity.CENTER_VERTICAL);
        shareBanner.setBackgroundColor(ThemeManager.getAccentColor(this));
        int sbp = ThemeManager.dp(this, 8);
        shareBanner.setPadding(sbp, sbp, sbp, sbp);
        shareBanner.setVisibility(View.GONE);
        shareBannerTv = new TextView(this);
        shareBannerTv.setTextColor(0xFFFFFFFF);
        shareBannerTv.setTextSize(ThemeManager.sp(this, 13));
        shareBannerTv.setSingleLine(true);
        shareBannerTv.setEllipsize(TextUtils.TruncateAt.END);
        shareBanner.addView(shareBannerTv, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView shareCancelTv = new TextView(this);
        shareCancelTv.setText("✕");
        shareCancelTv.setTextColor(0xFFFFFFFF);
        shareCancelTv.setTextSize(ThemeManager.sp(this, 15));
        shareCancelTv.setPadding(ThemeManager.dp(this, 10), 0, ThemeManager.dp(this, 4), 0);
        shareCancelTv.setOnClickListener(v -> clearPendingShare());
        shareBanner.addView(shareCancelTv);
        LinearLayout.LayoutParams sblp = new LinearLayout.LayoutParams(-1, -2);
        sblp.topMargin = ThemeManager.dp(this, 6);
        sblp.leftMargin = ThemeManager.dp(this, 16);
        sblp.rightMargin = ThemeManager.dp(this, 12);
        header.addView(shareBanner, sblp);

        pivotHeaderScroll = new HorizontalScrollView(this);
        pivotHeaderScroll.setHorizontalScrollBarEnabled(false);
        pivotHeaderScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        pivotHeaderScroll.setClipToPadding(false);
        pivotHeaderScroll.setPadding(ThemeManager.dp(this, 16), 0, ThemeManager.dp(this, 12), 0);

        pivotHeaderRow = new LinearLayout(this);
        pivotHeaderRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] keys = {"chats", "groups", "channels", "profile", "settings"};
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            TextView tv = new TextView(this);
            tv.setText(Strings.get(this, keys[i]));
            tv.setTextSize(ThemeManager.sp(this, 42));
            tv.setSingleLine(true);
            tv.setMaxLines(1);
            tv.setTypeface(ThemeManager.lightTypeface());
            tv.setPadding(0, 0, ThemeManager.dp(this, 15), 0);
            tv.setOnClickListener(v -> pivotView.setCurrentPage(idx, true));
            tabHeaders[i] = tv;
            pivotHeaderRow.addView(tv, new LinearLayout.LayoutParams(-2, -2));
        }
        View tailSpacer = new View(this);
        int sw = getResources().getDisplayMetrics().widthPixels;
        pivotHeaderRow.addView(tailSpacer, new LinearLayout.LayoutParams(sw, 1));
        pivotHeaderScroll.addView(pivotHeaderRow, new ViewGroup.LayoutParams(-2, -2));
        LinearLayout.LayoutParams phlp = new LinearLayout.LayoutParams(-1, -2);
        phlp.topMargin = ThemeManager.dp(this, 6);
        header.addView(pivotHeaderScroll, phlp);

        header.setPadding(0, ThemeManager.dp(this, 10), 0, ThemeManager.dp(this, 12));
        RelativeLayout.LayoutParams hlp = new RelativeLayout.LayoutParams(-1, -2);
        hlp.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        root.addView(header, hlp);

        // Нижняя серая панель WP8 AppBar (44dp)
        bottomBar = new LinearLayout(this);
        bottomBar.setId(ThemeManager.genId());
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER);
        bottomBar.setBackgroundColor(ThemeManager.barColor(this));

        bottomNormalRow = new LinearLayout(this);
        bottomNormalRow.setOrientation(LinearLayout.HORIZONTAL);
        bottomNormalRow.setGravity(Gravity.CENTER);

        int bSz = ThemeManager.dp(this, 32);
        btnSearch = new MetroCircleButton(this, MetroCircleButton.IconType.SEARCH);
        btnSearch.setOnClickListener(v -> startActivity(new Intent(this, GlobalSearchActivity.class)));
        LinearLayout.LayoutParams blp1 = new LinearLayout.LayoutParams(bSz, bSz);
        blp1.leftMargin = ThemeManager.dp(this, 10);
        blp1.rightMargin = ThemeManager.dp(this, 10);

        btnCreate = new MetroCircleButton(this, MetroCircleButton.IconType.ADD);
        btnCreate.setOnClickListener(v -> startActivity(new Intent(this, CreateChatActivity.class)));
        LinearLayout.LayoutParams blp3 = new LinearLayout.LayoutParams(bSz, bSz);
        blp3.leftMargin = ThemeManager.dp(this, 10);
        blp3.rightMargin = ThemeManager.dp(this, 10);

        btnArchive = new MetroCircleButton(this, MetroCircleButton.IconType.ARCHIVE);
        btnArchive.setOnClickListener(v -> startActivity(new Intent(this, ArchiveActivity.class)));
        LinearLayout.LayoutParams blp4 = new LinearLayout.LayoutParams(bSz, bSz);
        blp4.leftMargin = ThemeManager.dp(this, 10);
        blp4.rightMargin = ThemeManager.dp(this, 10);

        btnActionDynamic = new MetroCircleButton(this, MetroCircleButton.IconType.SELECT);
        btnActionDynamic.setOnClickListener(v -> onDynamicBottomClick());
        LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(bSz, bSz);
        blp2.leftMargin = ThemeManager.dp(this, 10);
        blp2.rightMargin = ThemeManager.dp(this, 10);

        bottomNormalRow.addView(btnSearch, blp1);
        bottomNormalRow.addView(btnCreate, blp3);
        bottomNormalRow.addView(btnArchive, blp4);
        bottomNormalRow.addView(btnActionDynamic, blp2);
        bottomBar.addView(bottomNormalRow, new LinearLayout.LayoutParams(-1, -1));

        bottomSelectRow = new LinearLayout(this);
        bottomSelectRow.setOrientation(LinearLayout.HORIZONTAL);
        bottomSelectRow.setGravity(Gravity.CENTER);
        bottomSelectRow.setVisibility(View.GONE);
        bottomSelectRow.addView(makeSelIconBtn(MetroCircleButton.IconType.PIN, v -> batchAction("/batch_pin_chats")));
        bottomSelectRow.addView(makeSelIconBtn(MetroCircleButton.IconType.ARCHIVE, v -> batchAction("/batch_archive_chats")));
        bottomSelectRow.addView(makeSelIconBtn(MetroCircleButton.IconType.MARK_READ, v -> batchAction("/batch_read_chats")));
        bottomSelectRow.addView(makeSelIconBtn(MetroCircleButton.IconType.DELETE, v -> confirmDeleteBatch()));
        bottomSelectRow.addView(makeSelIconBtn(MetroCircleButton.IconType.CLOSE, v -> exitSelectMode()));
        bottomBar.addView(bottomSelectRow, new LinearLayout.LayoutParams(-1, -1));

        RelativeLayout.LayoutParams bblp = new RelativeLayout.LayoutParams(-1, ThemeManager.dp(this, 44));
        bblp.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
        root.addView(bottomBar, bblp);

        // Pivot контент
        pivotView = new MetroPivotView(this);
        chatsAdapter = new ChatListAdapter(chatsList);
        groupsAdapter = new ChatListAdapter(groupsList);
        channelsAdapter = new ChatListAdapter(channelsList);

        chatsListView = makeChatListView(chatsAdapter);
        groupsListView = makeChatListView(groupsAdapter);
        channelsListView = makeChatListView(channelsAdapter);
        pivotView.addView(chatsListView);
        pivotView.addView(groupsListView);
        pivotView.addView(channelsListView);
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
                if (!continuumReturnActive) {
                    ViewGroup vg = getActiveTabContainer();
                    if (vg != null) {
                        vg.setAlpha(1f);
                        for (int ci = 0; ci < vg.getChildCount(); ci++) {
                            View rc = vg.getChildAt(ci);
                            if (rc != null && rc.getAlpha() < 0.05f) {
                                rc.setAlpha(1f);
                                rc.setRotationY(0f);
                                rc.setTranslationX(0f);
                            }
                        }
                    }
                }
                updateTabHeaders();
                updateDynamicBottomButton();
                if (position == 3 && !profLoaded) loadMyProfile();
            }
        });

        RelativeLayout.LayoutParams plp = new RelativeLayout.LayoutParams(-1, -1);
        plp.addRule(RelativeLayout.BELOW, header.getId());
        plp.addRule(RelativeLayout.ABOVE, bottomBar.getId());
        root.addView(pivotView, plp);
        if (bottomBar != null) bottomBar.bringToFront();

        if (!ThemeManager.isLegacyAnimations(this)) {
            header.setAlpha(0f);
            header.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
                @Override
                public void onGlobalLayout() {
                    if (header.getHeight() <= 0) return;
                    header.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                    if (!headerInitTurnstileDone) {
                        headerInitTurnstileDone = true;
                        header.setAlpha(1f);
                        com.metrogram.app.ui.MetroTurnstile.playEnter(
                            java.util.Collections.singletonList((View) headerView), 10, 0);
                    }
                }
            });
        }
        homeLoader = new Win10DotsLoaderView(this);
        RelativeLayout.LayoutParams hldlp = new RelativeLayout.LayoutParams(ThemeManager.dp(this, 36), ThemeManager.dp(this, 36));
        hldlp.addRule(RelativeLayout.CENTER_IN_PARENT);
        root.addView(homeLoader, hldlp);
        if (isTabletMode) {
            LinearLayout split = new LinearLayout(this);
            split.setOrientation(LinearLayout.HORIZONTAL);
            split.setBackgroundColor(ThemeManager.bgColor(this));
            int scrW = getResources().getDisplayMetrics().widthPixels;
            int scrH = getResources().getDisplayMetrics().heightPixels;
            int minSide = Math.max(scrW, scrH);
            int leftW = Math.max(ThemeManager.dp(this, 310), Math.min(ThemeManager.dp(this, 410), Math.round(minSide * 0.34f)));
            splitLeftPane = root;
            splitLeftWidth = leftW;
            split.addView(root, new LinearLayout.LayoutParams(leftW, -1));

            View div = new View(this);
            div.setBackgroundColor(ThemeManager.borderColor(this));
            splitDivider = div;
            split.addView(div, new LinearLayout.LayoutParams(Math.max(1, ThemeManager.dp(this, 1)), -1));

            tabletChatPane = new android.widget.FrameLayout(this);
            tabletChatPane.setBackgroundColor(ThemeManager.bgColor(this));
            showTabletEmptyState();
            split.addView(tabletChatPane, new LinearLayout.LayoutParams(0, -1, 1f));
            setContentView(split);
        } else {
            setContentView(root);
        }
    }

    public boolean isChatFullscreen() {
        return isChatFullscreen;
    }

    public void toggleChatFullscreen() {
        if (!isTabletMode || splitLeftPane == null || splitDivider == null) return;
        isChatFullscreen = !isChatFullscreen;
        if (fullscreenAnim != null) { fullscreenAnim.cancel(); fullscreenAnim = null; }
        final int targetW = splitLeftWidth > 0 ? splitLeftWidth : ThemeManager.dp(this, 340);
        if (ThemeManager.isLegacyAnimations(this)) {
            splitLeftPane.getLayoutParams().width = isChatFullscreen ? 0 : targetW;
            splitLeftPane.setAlpha(isChatFullscreen ? 0f : 1f);
            splitLeftPane.setVisibility(isChatFullscreen ? View.GONE : View.VISIBLE);
            splitDivider.setVisibility(isChatFullscreen ? View.GONE : View.VISIBLE);
            splitLeftPane.requestLayout();
            return;
        }
        final int startW = Math.max(0, splitLeftPane.getLayoutParams().width);
        final int endW = isChatFullscreen ? 0 : targetW;
        if (!isChatFullscreen) {
            splitLeftPane.getLayoutParams().width = 0;
            splitLeftPane.setAlpha(0f);
            splitLeftPane.setVisibility(View.VISIBLE);
            splitDivider.setVisibility(View.VISIBLE);
        }
        fullscreenAnim = android.animation.ValueAnimator.ofInt(startW, endW);
        fullscreenAnim.setDuration(360);
        fullscreenAnim.setInterpolator(com.metrogram.app.ui.MetroTurnstile.EASE_OUT_QUINT);
        fullscreenAnim.addUpdateListener(anim -> {
            int w = (Integer) anim.getAnimatedValue();
            android.view.ViewGroup.LayoutParams lp = splitLeftPane.getLayoutParams();
            if (lp != null) {
                lp.width = w;
                splitLeftPane.setLayoutParams(lp);
            }
            float frac = targetW > 0 ? Math.max(0f, Math.min(1f, w / (float) targetW)) : 1f;
            splitLeftPane.setAlpha(frac);
        });
        fullscreenAnim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) {
                if (isChatFullscreen) {
                    splitLeftPane.setVisibility(View.GONE);
                    splitDivider.setVisibility(View.GONE);
                } else {
                    splitLeftPane.setAlpha(1f);
                }
                fullscreenAnim = null;
            }
        });
        fullscreenAnim.start();
    }

    private void showTabletEmptyState() {
        if (tabletChatPane == null) return;
        tabletChatPane.removeAllViews();
        LinearLayout emptyBox = new LinearLayout(this);
        emptyBox.setOrientation(LinearLayout.VERTICAL);
        emptyBox.setGravity(Gravity.CENTER);
        TextView t1 = new TextView(this);
        t1.setText("WPGRAM");
        t1.setTextSize(26);
        t1.setTypeface(ThemeManager.lightTypeface());
        t1.setTextColor(ThemeManager.getAccentColor(this));
        t1.setGravity(Gravity.CENTER);
        TextView t2 = new TextView(this);
        t2.setText(Strings.get(this, "select_chat_hint"));
        t2.setTextSize(15);
        t2.setTextColor(ThemeManager.subTextColor(this));
        t2.setGravity(Gravity.CENTER);
        t2.setPadding(0, ThemeManager.dp(this, 8), 0, 0);
        emptyBox.addView(t1);
        emptyBox.addView(t2);
        tabletChatPane.addView(emptyBox, new android.widget.FrameLayout.LayoutParams(-1, -1));
    }

    private void openChatInSplitPane(String cid, String title, String type) {
        if (tabletChatPane == null || localActMgr == null) return;
        if (cid.equals(activeSplitCid) && tabletChatPane.getChildCount() > 0 && localActMgr.getCurrentActivity() instanceof ChatActivity) {
            return;
        }
        activeSplitCid = cid;
        activeSplitTitle = title;
        activeSplitType = type;
        try {
            if (localActMgr.getCurrentActivity() != null) {
                localActMgr.destroyActivity("active_chat", true);
            }
            tabletChatPane.removeAllViews();
            Intent intent = new Intent(this, ChatActivity.class);
            intent.putExtra("cid", cid);
            intent.putExtra("title", title);
            intent.putExtra("type", type);
            intent.putExtra("embedded", true);
            attachPendingShareExtras(intent);
            android.view.Window w = localActMgr.startActivity("active_chat", intent);
            if (w != null) {
                View decor = w.getDecorView();
                if (decor.getParent() instanceof ViewGroup) ((ViewGroup) decor.getParent()).removeView(decor);
                tabletChatPane.addView(decor, new android.widget.FrameLayout.LayoutParams(-1, -1));
            }
        } catch (Exception ignored) {
            Intent intent = new Intent(this, ChatActivity.class);
            intent.putExtra("cid", cid);
            intent.putExtra("title", title);
            intent.putExtra("type", type);
            startActivity(intent);
        }
    }

    private MetroCircleButton makeSelIconBtn(MetroCircleButton.IconType icon, View.OnClickListener l) {
        MetroCircleButton b = new MetroCircleButton(this, icon);
        int sz = ThemeManager.dp(this, 32);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sz, sz);
        lp.leftMargin = ThemeManager.dp(this, 12);
        lp.rightMargin = ThemeManager.dp(this, 12);
        b.setLayoutParams(lp);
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
            } else if (sharePreparing) {
                android.widget.Toast.makeText(this, Strings.isEn(this) ? "Preparing shared files..." : "Подготовка файлов...", android.widget.Toast.LENGTH_SHORT).show();
            } else if (isTabletMode) {
                if (hasPendingShare()) activeSplitCid = "";
                openChatInSplitPane(it.cid, it.title, it.type);
            } else {
                Intent intent = new Intent(this, ChatActivity.class);
                intent.putExtra("cid", it.cid);
                intent.putExtra("title", it.title);
                intent.putExtra("type", it.type);
                attachPendingShareExtras(intent);
                openChatWithContinuum(lv, view, it, intent);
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
        profileTabBox = box;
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
        settingsTabBox = box;
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(ThemeManager.dp(this, 16), ThemeManager.dp(this, 6), ThemeManager.dp(this, 16), ThemeManager.dp(this, 16));

        box.addView(makeSettingRow(Strings.get(this, "chat_settings"), Strings.get(this, "chat_settings_sub"),
            v -> startActivity(new Intent(this, ChatSettingsActivity.class))));
        box.addView(makeSettingRow(Strings.get(this, "notifications"), WpSoundHelper.getSelectedSoundLabel(this),
            v -> startActivity(new Intent(this, NotificationsActivity.class))));
        box.addView(makeSettingRow(Strings.get(this, "language"), ThemeManager.getLangDisplayName(this),
            v -> startActivity(new Intent(this, LanguageActivity.class))));
        box.addView(makeSettingRow(Strings.get(this, "storage"), Strings.get(this, "storage_sub"),
            v -> startActivity(new Intent(this, StorageActivity.class))));
        box.addView(makeSettingRow(Strings.get(this, "accounts"), Strings.get(this, "accounts_sub"),
            v -> startActivity(new Intent(this, AuthActivity.class))));

        box.addView(makeSettingRow(Strings.get(this, "check_updates"), (com.metrogram.app.BuildConfig.SELF_UPDATE_ENABLED ? "GitHub • v" : "F-Droid • v") + com.metrogram.app.util.UpdateChecker.getCurrentVersion(this), v -> com.metrogram.app.util.UpdateChecker.check(this, true)));
        box.addView(makeSettingRow(Strings.get(this, "report_bug"), Strings.get(this, "report_bug_sub"),
            v -> startActivity(new Intent(this, ReportBugActivity.class))));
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

        TextView secretWpTv = new TextView(this);
        secretWpTv.setText("WPgram");
        secretWpTv.setTextSize(14);
        secretWpTv.setGravity(Gravity.CENTER_HORIZONTAL);
        secretWpTv.setTextColor(ThemeManager.isLight(this) ? 0xFF888888 : 0xFF555555);
        secretWpTv.setPadding(0, ThemeManager.dp(this, 24), 0, ThemeManager.dp(this, 18));
        final int[] wpTaps = {0};
        final long[] wpLastTap = {0L};
        secretWpTv.setOnClickListener(v -> {
            long now = android.os.SystemClock.uptimeMillis();
            if (now - wpLastTap[0] > 2500L) wpTaps[0] = 0;
            wpLastTap[0] = now;
            wpTaps[0]++;
            if (wpTaps[0] >= 10) {
                wpTaps[0] = 0;
                showSecretSettingsDialog();
            }
        });
        LinearLayout.LayoutParams swlp = new LinearLayout.LayoutParams(-1, -2);
        swlp.topMargin = ThemeManager.dp(this, 12);
        box.addView(secretWpTv, swlp);

        sv.addView(box);
        return sv;
    }

    private void showSecretSettingsDialog() {
        boolean en = Strings.isEn(this);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(ThemeManager.dp(this, 16), ThemeManager.dp(this, 10), ThemeManager.dp(this, 16), ThemeManager.dp(this, 10));

        com.metrogram.app.ui.MetroToggleSwitch demoToggle = new com.metrogram.app.ui.MetroToggleSwitch(
            this, en ? "Demo mode" : "Демо-режим");
        demoToggle.setTextSize(17);
        demoToggle.setChecked(ThemeManager.isDemoMode(this));
        demoToggle.setOnCheckedChangeListener((b, checked) -> {
            ThemeManager.setDemoMode(this, checked);
            lastHomeSignature = "";
            profLoaded = false;
            chatsList.clear();
            groupsList.clear();
            channelsList.clear();
            loadCachedHome();
            loadHomeData();
            loadMyProfile();
            if (isTabletMode) showTabletEmptyState();
        });
        wrap.addView(demoToggle);

        TextView hint = new TextView(this);
        hint.setText(en
            ? "Hides personal chats and profile, showing sample Metro conversations instead."
            : "Скрывает личные переписки и профиль, показывая демонстрационные чаты.");
        hint.setTextSize(13);
        hint.setTextColor(ThemeManager.subTextColor(this));
        hint.setPadding(0, ThemeManager.dp(this, 6), 0, ThemeManager.dp(this, 14));
        wrap.addView(hint);

        com.metrogram.app.ui.MetroToggleSwitch tabToggle = new com.metrogram.app.ui.MetroToggleSwitch(
            this, en ? "Tablet mode on phone" : "Режим планшета");
        tabToggle.setTextSize(17);
        tabToggle.setChecked(ThemeManager.isForceTabletMode(this));
        tabToggle.setOnCheckedChangeListener((b, checked) -> {
            ThemeManager.setForceTabletMode(this, checked);
            setRequestedOrientation(ThemeManager.isTablet(this)
                ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            boolean nextSplit = ThemeManager.isSplitScreen(this);
            if (nextSplit != isTabletMode) {
                isTabletMode = nextSplit;
                isChatFullscreen = false;
                if (!isTabletMode && localActMgr != null && localActMgr.getCurrentActivity() != null) {
                    try { localActMgr.destroyActivity("active_chat", true); } catch (Exception ignored) {}
                }
                activeSplitCid = "";
                buildUi();
                applyThemeAndLabels();
            }
        });
        wrap.addView(tabToggle);

        TextView tabHint = new TextView(this);
        tabHint.setText(en
            ? "Allows landscape rotation and two-pane tablet layout on phones."
            : "Разрешает поворот экрана и двухпанельный интерфейс планшета в горизонтальном режиме на телефонах.");
        tabHint.setTextSize(13);
        tabHint.setTextColor(ThemeManager.subTextColor(this));
        tabHint.setPadding(0, ThemeManager.dp(this, 6), 0, ThemeManager.dp(this, 14));
        wrap.addView(tabHint);

        com.metrogram.app.ui.MetroToggleSwitch preToggle = new com.metrogram.app.ui.MetroToggleSwitch(
            this, en ? "Pre-release updates" : "Pre-release обновления");
        preToggle.setTextSize(17);
        preToggle.setChecked(ThemeManager.isIncludePrereleaseUpdates(this));
        preToggle.setOnCheckedChangeListener((b, checked) -> {
            ThemeManager.setIncludePrereleaseUpdates(this, checked);
            com.metrogram.app.util.UpdateChecker.resetAutoCheckCooldown();
        });
        wrap.addView(preToggle);

        TextView preHint = new TextView(this);
        preHint.setText(en
            ? "Check and download pre-release versions from GitHub."
            : "Проверять и скачивать pre-release версии с GitHub.");
        preHint.setTextSize(13);
        preHint.setTextColor(ThemeManager.subTextColor(this));
        preHint.setPadding(0, ThemeManager.dp(this, 6), 0, 0);
        wrap.addView(preHint);

        ThemeManager.alert(this)
            .setTitle(en ? "Secret Settings" : "Секретные настройки")
            .setView(wrap)
            .setPositiveButton(Strings.get(this, "close"), null)
            .show();
    }

    private void applyDemoHome() {
        if ("__demo__".equals(lastHomeSignature) && !chatsList.isEmpty()) return;
        lastHomeSignature = "__demo__";
        boolean en = Strings.isEn(this);
        chatsList.clear();
        groupsList.clear();
        channelsList.clear();

        chatsList.add(makeDemoChat("demo_saved", en ? "Saved Messages" : "Избранное",
            en ? "Notes, links and ideas" : "Заметки, ссылки и идеи", "12:40", "private", 0, true));
        chatsList.add(makeDemoChat("demo_1", en ? "Alex Mercer" : "Алексей Воронцов",
            en ? "Checked out the Metro UI? Feels like Lumia!" : "Оценил новый дизайн Metro? Выглядит как Lumia!", "14:22", "private", 2, false));
        chatsList.add(makeDemoChat("demo_2", en ? "Maria Vance" : "Мария Соколова",
            en ? "Let's meet at 6 PM near the coffee shop" : "Встречаемся в 18:00 у кофейни", "13:05", "private", 0, false));
        chatsList.add(makeDemoChat("demo_3", "WPgram Support",
            en ? "Build 1.8.56 is ready for testing" : "Сборка 1.8.56 готова к тесту", en ? "Yesterday" : "Вчера", "private", 1, false));
        chatsList.add(makeDemoChat("demo_4", en ? "Daniel Brooks" : "Дмитрий Орлов",
            en ? "Sent tile mockups for the start screen" : "Скинул макеты плиток для главного экрана", en ? "Mon" : "Пн", "private", 0, false));

        groupsList.add(makeDemoChat("demo_g1", "Windows Phone Club",
            en ? "Max: Lumia 930 is still iconic" : "Максим: Lumia 930 до сих пор топ", "14:10", "supergroup", 5, false));
        groupsList.add(makeDemoChat("demo_g2", en ? "Design & UI" : "Дизайн и UI",
            en ? "Elena: Updated Segoe / sans-serif-light" : "Елена: Обновили шрифты sans-serif-light", "11:30", "group", 0, false));

        channelsList.add(makeDemoChat("demo_c1", "WPgram Dev Blog",
            en ? "New release with Turnstile animations & Demo Mode" : "Новый релиз с анимациями Turnstile и демо-режимом", "12:00", "channel", 1, false));
        channelsList.add(makeDemoChat("demo_c2", "Metro Minimalism",
            en ? "WP8 accent color palette showcase" : "Подборка цветовых акцентов WP8", en ? "Yesterday" : "Вчера", "channel", 0, false));

        chatsAdapter.notifyDataSetChanged();
        groupsAdapter.notifyDataSetChanged();
        channelsAdapter.notifyDataSetChanged();
        if (homeLoader != null) homeLoader.setVisibility(View.GONE);
    }

    private ChatItem makeDemoChat(String cid, String title, String preview, String time, String type, int unread, boolean isSaved) {
        ChatItem it = new ChatItem();
        it.cid = cid;
        it.title = title;
        it.preview = preview;
        it.lastTs = System.currentTimeMillis() / 1000L;
        it.type = type;
        it.unreadCount = unread;
        it.isSaved = isSaved;
        return it;
    }

    private View makeSettingRow(String title, String sub, View.OnClickListener l) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, ThemeManager.dp(this, 12), 0, ThemeManager.dp(this, 12));
        TextView t1 = new TextView(this);
        t1.setText(title);
        t1.setTextSize(ThemeManager.sp(this, 22));
        t1.setTypeface(ThemeManager.lightTypeface());
        t1.setTextColor(ThemeManager.textColor(this));

        TextView t2 = new TextView(this);
        t2.setText(sub);
        t2.setTextSize(ThemeManager.sp(this, 13));
        t2.setTextColor(ThemeManager.subTextColor(this));

        row.addView(t1);
        row.addView(t2);
        row.setOnClickListener(l);
        com.metrogram.app.ui.MetroTilt.attach(row);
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

    private void showCreateChatDialog() {
        String[] opts = {
            Strings.get(this, "new_group"),
            Strings.get(this, "new_channel")
        };
        ThemeManager.alert(this)
            .setTitle(Strings.get(this, "create_word"))
            .setItems(opts, (d, which) -> {
                final boolean isChan = (which == 1);
                LinearLayout box = new LinearLayout(this);
                box.setOrientation(LinearLayout.VERTICAL);
                int p = ThemeManager.dp(this, 16);
                box.setPadding(p, p, p, p);
                final android.widget.EditText titleInp = new android.widget.EditText(this);
                titleInp.setHint(isChan ? (Strings.isEn(this) ? "Channel name" : "Название канала") : (Strings.isEn(this) ? "Group name" : "Название группы"));
                box.addView(titleInp);
                final android.widget.EditText descInp = new android.widget.EditText(this);
                descInp.setHint(Strings.isEn(this) ? "Description (optional)" : "Описание (необязательно)");
                box.addView(descInp);
                ThemeManager.alert(this)
                    .setTitle(opts[which])
                    .setView(box)
                    .setPositiveButton(Strings.get(this, "create_word"), (d2, w2) -> {
                        String t = titleInp.getText().toString().trim();
                        String desc = descInp.getText().toString().trim();
                        if (t.isEmpty()) return;
                        ApiClient.getJson(this, "/create_chat?title=" + ApiClient.enc(t) + "&desc=" + ApiClient.enc(desc) + "&channel=" + (isChan ? "1" : "0"), (c, j, e) -> {
                            if (c == 200 && j != null && !j.optString("cid", "").isEmpty()) {
                                Intent it = new Intent(this, ChatActivity.class);
                                it.putExtra("cid", j.optString("cid"));
                                it.putExtra("title", j.optString("title", t));
                                it.putExtra("type", j.optString("type", isChan ? "channel" : "supergroup"));
                                startActivity(it);
                            } else {
                                android.widget.Toast.makeText(this, (Strings.isEn(this) ? "Failed to create" : "Не удалось создать"), android.widget.Toast.LENGTH_SHORT).show();
                            }
                        });
                    })
                    .setNegativeButton(Strings.get(this, "cancel"), null)
                    .show();
            })
            .show();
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
            selCountTv.setText(String.valueOf(selectedIds.size()));
        }
        if (selectMode == lastSelectModeUi) return;
        lastSelectModeUi = selectMode;
        final float slide = ThemeManager.dp(this, 44);
        if (selectMode) {
            selectionBar.setAlpha(0f);
            selectionBar.setVisibility(View.VISIBLE);
            selectionBar.animate().alpha(1f).setDuration(150).start();
            pivotHeaderRow.setVisibility(View.GONE);
            if (bottomNormalRow != null && bottomSelectRow != null) {
                bottomNormalRow.animate().cancel();
                bottomSelectRow.animate().cancel();
                bottomNormalRow.animate().translationY(slide).alpha(0f).setDuration(130).withEndAction(() -> {
                    bottomNormalRow.setVisibility(View.GONE);
                    bottomNormalRow.setTranslationY(0f);
                    bottomNormalRow.setAlpha(1f);
                }).start();
                bottomSelectRow.setVisibility(View.VISIBLE);
                bottomSelectRow.setTranslationY(slide);
                bottomSelectRow.setAlpha(0f);
                bottomSelectRow.animate().translationY(0f).alpha(1f).setDuration(180).start();
            }
        } else {
            selectionBar.setVisibility(View.GONE);
            pivotHeaderRow.setAlpha(0f);
            pivotHeaderRow.setVisibility(View.VISIBLE);
            pivotHeaderRow.animate().alpha(1f).setDuration(150).start();
            if (bottomNormalRow != null && bottomSelectRow != null) {
                bottomNormalRow.animate().cancel();
                bottomSelectRow.animate().cancel();
                bottomSelectRow.animate().translationY(slide).alpha(0f).setDuration(130).withEndAction(() -> {
                    bottomSelectRow.setVisibility(View.GONE);
                    bottomSelectRow.setTranslationY(0f);
                    bottomSelectRow.setAlpha(1f);
                }).start();
                bottomNormalRow.setVisibility(View.VISIBLE);
                bottomNormalRow.setTranslationY(slide);
                bottomNormalRow.setAlpha(0f);
                bottomNormalRow.animate().translationY(0f).alpha(1f).setDuration(180).start();
            }
        }
    }

    private void exitSelectMode() {
        selectMode = false;
        selectedIds.clear();
        updateSelectionUi();
        chatsAdapter.notifyDataSetChanged();
        groupsAdapter.notifyDataSetChanged();
        channelsAdapter.notifyDataSetChanged();
        if (!homeTurnstilePlayed && !chatsList.isEmpty() && chatsListView != null) {
            homeTurnstilePlayed = true;
            com.metrogram.app.ui.MetroTurnstile.playListRowsEnter(chatsListView, 60);
        }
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
                lastHomeSignature = "";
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
        if (bottomBar != null) bottomBar.setBackgroundColor(ThemeManager.barColor(this));
        btnSearch.refreshTheme();
        if (btnCreate != null) btnCreate.refreshTheme();
        if (btnArchive != null) btnArchive.refreshTheme();
        btnActionDynamic.refreshTheme();
        if (bottomSelectRow != null) {
            for (int i = 0; i < bottomSelectRow.getChildCount(); i++) {
                View ch = bottomSelectRow.getChildAt(i);
                if (ch instanceof MetroCircleButton) ((MetroCircleButton) ch).refreshTheme();
            }
        }
        chatsAdapter.notifyDataSetChanged();
        groupsAdapter.notifyDataSetChanged();
        channelsAdapter.notifyDataSetChanged();
    }

    private void loadCachedHome() {
        if (ThemeManager.isDemoMode(this)) { applyDemoHome(); return; }
        if (!chatsList.isEmpty() || !groupsList.isEmpty() || !channelsList.isEmpty()) return;
        String cached = getSharedPreferences("metrogram_cache", MODE_PRIVATE).getString("home_json", null);
        if (cached != null) {
            try { applyHomeJson(new JSONObject(cached)); } catch (Exception ignored) {}
        }
    }

    private void updateHomeConnTitle() {
        if (appTitleTv == null) return;
        if (ThemeManager.isDemoMode(this)) {
            appTitleTv.setText("TELEGRAM");
            appTitleTv.setTextColor(ThemeManager.subTextColor(this));
            return;
        }
        com.metrogram.app.net.TdLibEngine td = com.metrogram.app.net.TdLibEngine.getIfCreated();
        String st = td != null ? td.getConnectionStatusText(true) : "";
        if (!st.isEmpty()) {
            appTitleTv.setText(st);
            appTitleTv.setTextColor(ThemeManager.getAccentColor(this));
        } else {
            appTitleTv.setText("TELEGRAM");
            appTitleTv.setTextColor(ThemeManager.subTextColor(this));
        }
    }

    private void applyHomeJson(JSONObject json) {
        updateHomeConnTitle();
        String sig = json.toString();
        if (sig.equals(lastHomeSignature)) return;
        lastHomeSignature = sig;
        parseChatArray(json.optJSONArray("chats"), chatsList);
        parseChatArray(json.optJSONArray("groups"), groupsList);
        parseChatArray(json.optJSONArray("channels"), channelsList);
        chatsAdapter.notifyDataSetChanged();
        groupsAdapter.notifyDataSetChanged();
        channelsAdapter.notifyDataSetChanged();
        if (!initialHomeTurnstileDone && (!chatsList.isEmpty() || !groupsList.isEmpty() || !channelsList.isEmpty())) {
            initialHomeTurnstileDone = true;
            if (!ThemeManager.isLegacyAnimations(this)) {
                playHomeTurnstile();
            }
        }
    }

    private void cleanupChatOpenTransition() {
        if (activeGhostTitle != null) {
            if (activeGhostTitle.getParent() instanceof ViewGroup) {
                ((ViewGroup) activeGhostTitle.getParent()).removeView(activeGhostTitle);
            }
            activeGhostTitle = null;
        }
        continuumReturnActive = false;
        if (headerView != null) {
            headerView.animate().cancel();
            headerView.setAlpha(1f);
            headerView.setRotationY(0f);
            headerView.setTranslationX(0f);
        }
        ViewGroup[] ctrs = {chatsListView, groupsListView, channelsListView, profileTabBox, settingsTabBox};
        for (ViewGroup cg : ctrs) {
            if (cg != null) cg.setAlpha(1f);
        }
        ListView[] lvs = {chatsListView, groupsListView, channelsListView};
        for (ListView lv : lvs) {
            if (lv == null) continue;
            for (int i = 0; i < lv.getChildCount(); i++) {
                View ch = lv.getChildAt(i);
                if (ch == null) continue;
                ch.animate().cancel();
                ch.setAlpha(1f);
                ch.setRotationY(0f);
                ch.setTranslationX(0f);
                Object tag = ch.getTag();
                if (tag instanceof ViewHolder) {
                    ViewHolder vh = (ViewHolder) tag;
                    if (vh.av != null) { vh.av.animate().cancel(); vh.av.setAlpha(1f); }
                    if (vh.title != null) { vh.title.animate().cancel(); vh.title.setAlpha(1f); }
                    if (vh.prev != null) { vh.prev.animate().cancel(); vh.prev.setAlpha(1f); }
                    if (vh.pin != null) { vh.pin.animate().cancel(); vh.pin.setAlpha(1f); }
                    if (vh.unread != null) { vh.unread.animate().cancel(); vh.unread.setAlpha(1f); }
                }
            }
        }
    }

    private void openChatWithContinuum(ListView lv, View tappedRow, ChatItem it, Intent intent) {
        if (launchingChild) return;
        if (ThemeManager.isLegacyAnimations(this) || rootView == null || tappedRow == null || !(tappedRow.getTag() instanceof ViewHolder)) {
            startActivity(intent);
            return;
        }
        launchingChild = true;
        ThemeManager.captureBackdrop(MainActivity.this);
        final ViewHolder vh = (ViewHolder) tappedRow.getTag();

        // 1. Measure start position of the tapped chat title in rootView coordinates
        int[] rootLoc = new int[2];
        int[] titleLoc = new int[2];
        rootView.getLocationOnScreen(rootLoc);
        vh.title.getLocationOnScreen(titleLoc);
        final float startX = titleLoc[0] - rootLoc[0];
        final float startY = titleLoc[1] - rootLoc[1];
        pendingContinuumReturn = true;
        lastContinuumCid = it.cid;
        lastContinuumTitle = it.title;
        lastContinuumTitleX = startX;
        lastContinuumTitleY = startY;
        final float targetX = ThemeManager.dp(this, 16);
        final float targetY = ThemeManager.dp(this, 18);
        // Curved/circular Bezier arc sweeping gently outward on the way up to the header
        final float ctrlX = Math.max(startX, targetX) + ThemeManager.dp(this, 56);
        final float ctrlY = startY * 0.30f + targetY * 0.70f;

        // 2. Spawn floating title ghost view inside rootView
        cleanupChatOpenTransition();
        final TextView ghost = new TextView(this);
        ghost.setText(vh.title.getText());
        ghost.setTextSize(ThemeManager.sp(this, 20));
        ghost.setTypeface(ThemeManager.lightTypeface());
        ghost.setTextColor(ThemeManager.textColor(this));
        ghost.setSingleLine(true);
        ghost.setEllipsize(TextUtils.TruncateAt.END);
        ghost.setX(startX);
        ghost.setY(startY);
        int maxW = Math.max(ThemeManager.dp(this, 120), rootView.getWidth() - ThemeManager.dp(this, 32));
        RelativeLayout.LayoutParams glp = new RelativeLayout.LayoutParams(maxW, -2);
        rootView.addView(ghost, glp);
        activeGhostTitle = ghost;

        // Hide original title; fade out avatar, last message preview, pin & unread badge
        vh.title.setAlpha(0f);
        if (vh.av != null) vh.av.animate().alpha(0f).setDuration(200).start();
        if (vh.prev != null) vh.prev.animate().alpha(0f).setDuration(180).start();
        if (vh.pin != null) vh.pin.animate().alpha(0f).setDuration(160).start();
        if (vh.unread != null) vh.unread.animate().alpha(0f).setDuration(160).start();

        // 3. Turnstile exit header + all OTHER visible chat rows (tapped row stays!)
        java.util.List<View> exitTargets = new java.util.ArrayList<>();
        if (headerView != null && headerView.getVisibility() == View.VISIBLE) {
            exitTargets.add(headerView);
        }
        for (int i = 0; i < lv.getChildCount(); i++) {
            View ch = lv.getChildAt(i);
            if (ch != null && ch != tappedRow && ch.getVisibility() == View.VISIBLE) {
                exitTargets.add(ch);
            }
        }
        if (bottomBar != null && !isTabletMode) {
            com.metrogram.app.ui.MetroTurnstile.animateBarButtonsOut(bottomBar, null);
        }
        if (!exitTargets.isEmpty()) {
            com.metrogram.app.ui.MetroTurnstile.playExit(exitTargets, null);
        }

        // 4. Two-phase circular arc:
        //    Phase 1: original list-style title sweeps off the screen edge along a curved arc.
        //    Phase 2: transformed WP8 Messaging header title (UPPERCASE, semibold, 19sp) arcs back in and lands on headerTitleTv spot.
        // Enter chat: sweep RIGHT & UP off the edge, then back in from LEFT onto header
        final float outCtrlX = startX + ThemeManager.dp(this, 72);
        final float outCtrlY = Math.max(ThemeManager.dp(this, 8), startY * 0.45f);
        final float outEndX = rootView.getWidth() + ThemeManager.dp(this, 40);
        final float outEndY = -ThemeManager.dp(this, 42);

        final float inStartX = -ThemeManager.dp(this, 90);
        final float inStartY = -ThemeManager.dp(this, 24);
        final float inCtrlX = ThemeManager.dp(this, 46);
        final float inCtrlY = ThemeManager.dp(this, 26);
        final float finalTargetX = ThemeManager.dp(this, 16);
        final float finalTargetY = ThemeManager.dp(this, 16);

        android.animation.ValueAnimator exitArc = android.animation.ValueAnimator.ofFloat(0f, 1f);
        exitArc.setDuration(310);
        exitArc.setInterpolator(com.metrogram.app.ui.MetroTurnstile.BROCKMANN_IN_EXPO);
        exitArc.addUpdateListener(anim -> {
            float t = (Float) anim.getAnimatedValue();
            float inv = 1f - t;
            float x = inv * inv * startX + 2f * inv * t * outCtrlX + t * t * outEndX;
            float y = inv * inv * startY + 2f * inv * t * outCtrlY + t * t * outEndY;
            ghost.setX(x);
            ghost.setY(y);
            ghost.setAlpha(1f - Math.max(0f, (t - 0.55f) / 0.45f));
        });
        exitArc.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (isFinishing() || isDestroyed() || activeGhostTitle != ghost) return;
                // Swap to exact ChatActivity WP8 Messaging header typography before re-entering
                com.metrogram.app.util.AppleEmojiCatalog.applyEmojiSpans(
                    MainActivity.this,
                    ghost,
                    it.title.toUpperCase(java.util.Locale.getDefault()),
                    ThemeManager.dp(MainActivity.this, 20),
                    ChatActivity.getTgEmojiMap()
                );
                ghost.setTextSize(ThemeManager.sp(MainActivity.this, 20));
                ghost.setTypeface(ThemeManager.lightTypeface());
                ghost.setIncludeFontPadding(false);
                if (android.os.Build.VERSION.SDK_INT >= 21) ghost.setLetterSpacing(0f);
                ghost.setX(inStartX);
                ghost.setY(inStartY);
                ghost.setAlpha(0f);

                android.animation.ValueAnimator enterArc = android.animation.ValueAnimator.ofFloat(0f, 1f);
                enterArc.setDuration(360);
                enterArc.setInterpolator(com.metrogram.app.ui.MetroTurnstile.BROCKMANN_OUT_EXPO);
                enterArc.addUpdateListener(anim2 -> {
                    float t = (Float) anim2.getAnimatedValue();
                    float inv = 1f - t;
                    float x = inv * inv * inStartX + 2f * inv * t * inCtrlX + t * t * finalTargetX;
                    float y = inv * inv * inStartY + 2f * inv * t * inCtrlY + t * t * finalTargetY;
                    ghost.setX(x);
                    ghost.setY(y);
                    ghost.setAlpha(Math.min(1f, t * 2.2f));
                });
                enterArc.addListener(new android.animation.AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(android.animation.Animator anim2) {
                        if (isFinishing() || isDestroyed()) return;
                        intent.putExtra("from_continuum", true);
                        ThemeManager.lastScreenHadBottomBar = true;
                        MainActivity.super.startActivityForResult(intent, -1, null);
                        overridePendingTransition(0, 0);
                    }
                });
                enterArc.start();
            }
        });
        exitArc.start();
    }

    private void playContinuumReturnThenTurnstile() {
        if (activeGhostTitle != null) return;
        final ViewGroup activeContainer = getActiveTabContainer();
        continuumReturnActive = true;
        if (headerView != null) {
            headerView.animate().cancel();
            headerView.setAlpha(0f);
        }
        if (activeContainer != null) {
            activeContainer.setAlpha(0f);
            for (int i = 0; i < activeContainer.getChildCount(); i++) {
                View ch = activeContainer.getChildAt(i);
                if (ch != null) {
                    ch.animate().cancel();
                    ch.setAlpha(0f);
                }
            }
        }

        // Re-measure target row title if still visible; fallback to saved coordinates
        float destX = lastContinuumTitleX;
        float destY = lastContinuumTitleY;
        if (activeContainer instanceof ListView && lastContinuumCid != null && !lastContinuumCid.isEmpty()) {
            ListView lv = (ListView) activeContainer;
            int[] rootLoc = new int[2];
            int[] tLoc = new int[2];
            rootView.getLocationOnScreen(rootLoc);
            for (int i = 0; i < lv.getChildCount(); i++) {
                View ch = lv.getChildAt(i);
                if (ch != null && ch.getTag() instanceof ViewHolder) {
                    ViewHolder vh = (ViewHolder) ch.getTag();
                    if (vh.av != null && lastContinuumCid.equals(vh.av.getTag()) && vh.title != null) {
                        vh.title.getLocationOnScreen(tLoc);
                        destX = tLoc[0] - rootLoc[0];
                        destY = tLoc[1] - rootLoc[1];
                        break;
                    }
                }
            }
        }
        final float finalDestX = destX;
        final float finalDestY = destY;

        final int scrW = rootView.getWidth() > 0 ? rootView.getWidth() : getResources().getDisplayMetrics().widthPixels;
        final float startX = ThemeManager.dp(this, 16);
        final float startY = ThemeManager.dp(this, 16);
        // Exit chat: ONE continuous curve LEFT & DOWN from header onto its row (never vanishes/reappears!)
        final float ctrlX = Math.min(startX, finalDestX) - ThemeManager.dp(this, 36);
        final float ctrlY = startY * 0.40f + finalDestY * 0.60f;

        final TextView ghost = new TextView(this);
        com.metrogram.app.util.AppleEmojiCatalog.applyEmojiSpans(
            this,
            ghost,
            lastContinuumTitle.toUpperCase(java.util.Locale.getDefault()),
            ThemeManager.dp(this, 20),
            ChatActivity.getTgEmojiMap()
        );
        ghost.setTextSize(ThemeManager.sp(this, 20));
        ghost.setTypeface(ThemeManager.lightTypeface());
        ghost.setIncludeFontPadding(false);
        if (android.os.Build.VERSION.SDK_INT >= 21) ghost.setLetterSpacing(0f);
        ghost.setTextColor(ThemeManager.textColor(this));
        ghost.setSingleLine(true);
        ghost.setEllipsize(TextUtils.TruncateAt.END);
        ghost.setX(startX);
        ghost.setY(startY);
        ghost.setAlpha(1f);
        int maxW = Math.max(ThemeManager.dp(this, 120), scrW - ThemeManager.dp(this, 32));
        rootView.addView(ghost, new RelativeLayout.LayoutParams(maxW, -2));
        activeGhostTitle = ghost;

        final boolean[] swappedToListCase = {false};
        android.animation.ValueAnimator returnArc = android.animation.ValueAnimator.ofFloat(0f, 1f);
        returnArc.setDuration(380);
        returnArc.setInterpolator(com.metrogram.app.ui.MetroTurnstile.BROCKMANN_OUT_EXPO);
        returnArc.addUpdateListener(anim -> {
            float t = (Float) anim.getAnimatedValue();
            float inv = 1f - t;
            float x = inv * inv * startX + 2f * inv * t * ctrlX + t * t * finalDestX;
            float y = inv * inv * startY + 2f * inv * t * ctrlY + t * t * finalDestY;
            ghost.setX(x);
            ghost.setY(y);
            if (!swappedToListCase[0] && t >= 0.45f) {
                swappedToListCase[0] = true;
                com.metrogram.app.util.AppleEmojiCatalog.applyEmojiSpans(
                    MainActivity.this,
                    ghost,
                    NicknameFontHelper.format(MainActivity.this, lastContinuumTitle),
                    ThemeManager.dp(MainActivity.this, 18),
                    ChatActivity.getTgEmojiMap()
                );
            }
        });
        returnArc.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator anim2) {
                if (isFinishing() || isDestroyed()) return;
                if (activeGhostTitle == ghost) {
                    if (ghost.getParent() instanceof ViewGroup) {
                        ((ViewGroup) ghost.getParent()).removeView(ghost);
                    }
                    activeGhostTitle = null;
                }
                continuumReturnActive = false;
                ViewGroup[] allCtrs = {chatsListView, groupsListView, channelsListView, profileTabBox, settingsTabBox};
                for (ViewGroup cg : allCtrs) {
                    if (cg == null) continue;
                    cg.setAlpha(1f);
                    if (cg != activeContainer) {
                        for (int ci = 0; ci < cg.getChildCount(); ci++) {
                            View rc = cg.getChildAt(ci);
                            if (rc != null) {
                                rc.animate().cancel();
                                rc.setAlpha(1f);
                                rc.setRotationY(0f);
                                rc.setTranslationX(0f);
                            }
                        }
                    }
                }
                java.util.List<View> targets = new java.util.ArrayList<>();
                if (headerView != null && headerView.getHeight() > 0) {
                    targets.add(headerView);
                }
                if (activeContainer != null && activeContainer.getChildCount() > 0) {
                    int cnt = Math.min(32, activeContainer.getChildCount());
                    for (int i = 0; i < cnt; i++) {
                        View ch = activeContainer.getChildAt(i);
                        if (ch != null && ch.getVisibility() == View.VISIBLE) targets.add(ch);
                    }
                }
                if (activeContainer instanceof ListView && lastContinuumCid != null && !lastContinuumCid.isEmpty()) {
                    ListView lv = (ListView) activeContainer;
                    for (int i = 0; i < lv.getChildCount(); i++) {
                        View ch = lv.getChildAt(i);
                        if (ch != null && ch.getTag() instanceof ViewHolder) {
                            ViewHolder vh = (ViewHolder) ch.getTag();
                            if (vh.av != null && lastContinuumCid.equals(vh.av.getTag())) {
                                targets.remove(ch);
                                ch.setAlpha(1f);
                                ch.setRotationY(0f);
                                ch.setTranslationX(0f);
                                if (vh.title != null) vh.title.setAlpha(1f);
                                if (vh.av != null) vh.av.animate().alpha(1f).setDuration(180).start();
                                if (vh.prev != null) vh.prev.animate().alpha(1f).setDuration(180).start();
                                if (vh.pin != null) vh.pin.animate().alpha(1f).setDuration(180).start();
                                if (vh.unread != null) vh.unread.animate().alpha(1f).setDuration(180).start();
                                break;
                            }
                        }
                    }
                }
                if (!targets.isEmpty()) {
                    com.metrogram.app.ui.MetroTurnstile.playEnter(targets, 0, 28);
                }
            }
        });
        returnArc.start();
    }

    private ViewGroup getActiveTabContainer() {
        if (currentPage == 1) return groupsListView;
        if (currentPage == 2) return channelsListView;
        if (currentPage == 3) return profileTabBox;
        if (currentPage == 4) return settingsTabBox;
        return chatsListView;
    }

    private void playHomeTurnstile() {
        headerInitTurnstileDone = true;
        final ViewGroup activeContainer = getActiveTabContainer();
        if (headerView != null) {
            headerView.animate().cancel();
            headerView.setAlpha(0f);
        }
        if (activeContainer != null) {
            for (int i = 0; i < activeContainer.getChildCount(); i++) {
                View ch = activeContainer.getChildAt(i);
                if (ch != null) {
                    ch.animate().cancel();
                    ch.setAlpha(0f);
                }
            }
        }
        // Delay slightly so the transition settles, then animate header + visible tab items
        // (chats, groups, channels, profile, settings) in a single synchronized playEnter() call.
        handler.postDelayed(() -> {
            if (isFinishing() || isDestroyed()) return;
            java.util.List<View> targets = new java.util.ArrayList<>();
            if (headerView != null && headerView.getHeight() > 0) {
                targets.add(headerView);
            }
            if (activeContainer != null && activeContainer.getChildCount() > 0 && activeContainer.getHeight() > 0) {
                int cnt = Math.min(32, activeContainer.getChildCount());
                for (int i = 0; i < cnt; i++) {
                    View ch = activeContainer.getChildAt(i);
                    if (ch != null && ch.getVisibility() == View.VISIBLE) targets.add(ch);
                }
                if (!targets.isEmpty()) {
                    com.metrogram.app.ui.MetroTurnstile.playEnter(targets, 0, 28);
                }
            } else {
                if (!targets.isEmpty()) {
                    com.metrogram.app.ui.MetroTurnstile.playEnter(targets, 0, 0);
                }
                if (activeContainer instanceof ListView) {
                    com.metrogram.app.ui.MetroTurnstile.playListRowsEnter((ListView) activeContainer, 40);
                }
            }
        }, 70);
    }

    private void loadHomeData() {
        if (ThemeManager.isDemoMode(this)) { applyDemoHome(); return; }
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
            it.isSaved = o.optBoolean("is_saved", false);
            if (it.isSaved) {
                it.title = Strings.get(this, "saved_messages");
                if (it.preview == null || it.preview.isEmpty()) {
                    it.preview = Strings.isEn(this) ? "Saved messages" : "Сохранённые сообщения";
                }
            }
            dst.add(it);
        }
    }

    private void loadMyProfile() {
        if (ThemeManager.isDemoMode(this)) {
            profLoaded = true;
            myUid = "demo_me";
            myProfName.setText("WPgram Demo");
            myProfSub.setText("@wpgram_demo");
            myProfBio.setText(Strings.isEn(this) ? "Windows Phone 8 Metro Client" : "Клиент в стиле Windows Phone 8");
            myProfAvatar.setImageDrawable(null);
            selectProfileTab(activeProfTab);
            return;
        }
        ApiClient.getJson(this, "/get_my_profile", (code, json, err) -> {
            if (code == 200 && json != null) {
                profLoaded = true;
                String fn = json.optString("first_name", "");
                String ln = json.optString("last_name", "");
                String un = json.optString("username", "");
                String bio = json.optString("bio", "");
                String uid = json.optString("id", "");
                myUid = uid;
                String fullNm = (fn + " " + ln).trim();
                com.metrogram.app.util.AppleEmojiCatalog.applyEmojiSpans(this, myProfName, NicknameFontHelper.format(this, fullNm), ThemeManager.dp(this, 22), ChatActivity.getTgEmojiMap());
                myProfAvatar.setImageBitmap(ThemeManager.makeInitialAvatarBitmap(this, uid, fullNm, 84));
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
                String t = it.optString("title", (Strings.isEn(this) ? "Item" : "Элемент"));
                String dt = it.optString("date", "");
                String thumb = it.optString("thumb", "");
                int stars = it.optInt("stars", 0);
                LinearLayout rowWrap = new LinearLayout(this);
                rowWrap.setOrientation(LinearLayout.HORIZONTAL);
                rowWrap.setGravity(Gravity.CENTER_VERTICAL);
                rowWrap.setPadding(0, ThemeManager.dp(this, 8), 0, ThemeManager.dp(this, 8));
                if (!thumb.isEmpty()) {
                    ImageView tiv = new ImageView(this);
                    tiv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    int tsz = ThemeManager.dp(this, 42);
                    LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(tsz, tsz);
                    tlp.rightMargin = ThemeManager.dp(this, 10);
                    ApiClient.loadImage(this, thumb, true, bmp -> { if (bmp != null) tiv.setImageBitmap(bmp); });
                    rowWrap.addView(tiv, tlp);
                }
                TextView row = new TextView(this);
                row.setText(t + (stars > 0 ? " (" + stars + " ★)" : "") + (!dt.isEmpty() ? "  •  " + dt : ""));
                row.setTextSize(14);
                row.setTextColor(ThemeManager.textColor(this));
                rowWrap.addView(row, new LinearLayout.LayoutParams(0, -2, 1f));
                profTabContent.addView(rowWrap);
            }
        });
    }

    @Override
    public void onBackPressed() {
        if (isTabletMode && localActMgr != null) {
            Activity cur = localActMgr.getCurrentActivity();
            if (cur instanceof ChatActivity) {
                ChatActivity ca = (ChatActivity) cur;
                if (ca.handleEmbeddedBack()) return;
            }
        }
        if (isTabletMode && isChatFullscreen) {
            toggleChatFullscreen();
        } else if (selectMode) {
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
                int avSz = ThemeManager.dp(MainActivity.this, 52);
                LinearLayout.LayoutParams avlp = new LinearLayout.LayoutParams(avSz, avSz);
                avlp.rightMargin = ThemeManager.dp(MainActivity.this, 12);
                row.addView(av, avlp);

                LinearLayout mid = new LinearLayout(MainActivity.this);
                mid.setOrientation(LinearLayout.VERTICAL);
                TextView tTv = new TextView(MainActivity.this);
                tTv.setTextSize(ThemeManager.sp(MainActivity.this, 20));
                tTv.setTypeface(ThemeManager.lightTypeface());
                tTv.setSingleLine(true);
                tTv.setEllipsize(TextUtils.TruncateAt.END);

                TextView pTv = new TextView(MainActivity.this);
                pTv.setTextSize(ThemeManager.sp(MainActivity.this, 13.5f));
                pTv.setSingleLine(true);
                pTv.setEllipsize(TextUtils.TruncateAt.END);
                mid.addView(tTv);
                mid.addView(pTv);
                row.addView(mid, new LinearLayout.LayoutParams(0, -2, 1f));

                LinearLayout rightCol = new LinearLayout(MainActivity.this);
                rightCol.setOrientation(LinearLayout.HORIZONTAL);
                rightCol.setGravity(Gravity.CENTER_VERTICAL);
                rightCol.setPadding(ThemeManager.dp(MainActivity.this, 8), 0, 0, 0);

                PinBadgeView pinIv = new PinBadgeView(MainActivity.this);
                int pSz = ThemeManager.dp(MainActivity.this, 14);
                LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(pSz, pSz);
                plp.rightMargin = ThemeManager.dp(MainActivity.this, 6);
                rightCol.addView(pinIv, plp);

                TextView uTv = new TextView(MainActivity.this);
                uTv.setTextSize(15);
                rightCol.addView(uTv);
                row.addView(rightCol);

                h = new ViewHolder();
                h.row = row; h.av = av; h.title = tTv; h.prev = pTv; h.unread = uTv; h.pin = pinIv;
                row.setTag(h);
                com.metrogram.app.ui.MetroTilt.attach(row);
                convertView = row;
            } else {
                h = (ViewHolder) convertView.getTag();
            }

            h.row.setAlpha((continuumReturnActive && parent == getActiveTabContainer()) ? 0f : 1f);
            h.row.setRotationX(0f);
            h.row.setRotationY(0f);
            h.row.setScaleX(1f);
            h.row.setScaleY(1f);
            h.row.setTranslationX(0f);
            h.av.setAlpha(1f);
            h.title.setAlpha(1f);
            h.prev.setAlpha(1f);
            h.pin.setAlpha(1f);
            h.unread.setAlpha(1f);

            ChatItem it = data.get(pos);
            int accent = ThemeManager.getAccentColor(MainActivity.this);
            com.metrogram.app.util.AppleEmojiCatalog.applyEmojiSpans(MainActivity.this, h.title, NicknameFontHelper.format(MainActivity.this, it.title), ThemeManager.dp(MainActivity.this, 18), ChatActivity.getTgEmojiMap());
            h.title.setTextColor(ThemeManager.textColor(MainActivity.this));
            com.metrogram.app.util.AppleEmojiCatalog.applyEmojiSpans(MainActivity.this, h.prev, it.preview, ThemeManager.dp(MainActivity.this, 15), ChatActivity.getTgEmojiMap());
            boolean hasUnread = (it.unreadCount > 0 || it.mentionsCount > 0);
            h.prev.setTextColor(hasUnread ? accent : ThemeManager.subTextColor(MainActivity.this));
            h.av.setBackgroundColor(accent);
            if (!it.cid.equals(h.av.getTag())) {
                h.av.setImageBitmap(ThemeManager.makeInitialAvatarBitmap(MainActivity.this, it.cid, it.title, 50));
                h.av.setTag(it.cid);
            }

            if (selectMode && selectedIds.contains(it.cid)) {
                h.row.setBackgroundColor(0x330050B3);
            } else {
                h.row.setBackgroundColor(Color.TRANSPARENT);
            }

            if (it.pinned) {
                h.pin.setVisibility(View.VISIBLE);
                h.pin.setPinColor((it.unreadCount > 0 || it.mentionsCount > 0) ? accent : 0xFF888888);
            } else {
                h.pin.setVisibility(View.GONE);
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
            if (it.isSaved) {
                h.av.setImageBitmap(getSavedBookmarkBitmap(ThemeManager.dp(MainActivity.this, 50)));
            } else if (it.cid != null && it.cid.startsWith("demo_")) {
                h.av.setImageBitmap(ThemeManager.makeInitialAvatarBitmap(MainActivity.this, it.cid, it.title, 50));
            } else {
                final String cidSnap = it.cid;
                ApiClient.loadImage(MainActivity.this, "/avatar?id=" + ApiClient.enc(cidSnap), true, bmp -> {
                    if (bmp != null && cidSnap.equals(h.av.getTag())) {
                        h.av.setImageBitmap(bmp);
                    }
                });
            }
            return convertView;
        }
    }

    private android.graphics.Bitmap savedBookmarkBmp;
    private android.graphics.Bitmap getSavedBookmarkBitmap(int sz) {
        if (savedBookmarkBmp != null && !savedBookmarkBmp.isRecycled()) return savedBookmarkBmp;
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(sz, sz, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c = new android.graphics.Canvas(b);
        android.graphics.Paint pt = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        pt.setColor(0xFFFFFFFF);
        pt.setStyle(android.graphics.Paint.Style.STROKE);
        pt.setStrokeWidth(Math.max(2f, sz * 0.06f));
        pt.setStrokeJoin(android.graphics.Paint.Join.MITER);
        android.graphics.Path path = new android.graphics.Path();
        float l = sz * 0.32f, r = sz * 0.68f, t = sz * 0.24f, bot = sz * 0.78f, mid = sz * 0.50f, notch = sz * 0.63f;
        path.moveTo(l, t);
        path.lineTo(r, t);
        path.lineTo(r, bot);
        path.lineTo(mid, notch);
        path.lineTo(l, bot);
        path.close();
        c.drawPath(path, pt);
        savedBookmarkBmp = b;
        return b;
    }

    static class ViewHolder {
        LinearLayout row;
        ImageView av;
        TextView title, prev, unread;
        PinBadgeView pin;
    }

    static class PinBadgeView extends View {
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

        PinBadgeView(android.content.Context ctx) {
            super(ctx);
            paint.setStyle(android.graphics.Paint.Style.STROKE);
            paint.setStrokeWidth(ThemeManager.dp(ctx, 1.5f));
            paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            paint.setColor(0xFF888888);
        }

        void setPinColor(int color) {
            paint.setColor(color);
            invalidate();
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            super.onDraw(c);
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float cx = w / 2f, cy = h / 2f;
            float d = Math.min(w, h) * 0.42f;
            c.save();
            c.rotate(45f, cx, cy);
            c.drawLine(cx - d * 0.45f, cy - d * 0.72f, cx + d * 0.45f, cy - d * 0.72f, paint);
            c.drawLine(cx - d * 0.30f, cy - d * 0.72f, cx - d * 0.35f, cy - d * 0.05f, paint);
            c.drawLine(cx + d * 0.30f, cy - d * 0.72f, cx + d * 0.35f, cy - d * 0.05f, paint);
            c.drawLine(cx - d * 0.65f, cy - d * 0.05f, cx + d * 0.65f, cy - d * 0.05f, paint);
            c.drawLine(cx, cy - d * 0.05f, cx, cy + d * 0.85f, paint);
            c.restore();
        }
    }

    private boolean hasPendingShare() {
        return !pendingShareText.isEmpty() || !pendingSharePaths.isEmpty();
    }

    private void clearPendingShare() {
        pendingShareText = "";
        pendingSharePaths.clear();
        pendingShareMimes.clear();
        pendingShareNames.clear();
        sharePreparing = false;
        updateShareBanner();
    }

    private void attachPendingShareExtras(Intent intent) {
        if (!hasPendingShare()) return;
        if (!pendingShareText.isEmpty()) intent.putExtra("share_text", pendingShareText);
        if (!pendingSharePaths.isEmpty()) {
            intent.putStringArrayListExtra("share_paths", new ArrayList<>(pendingSharePaths));
            intent.putStringArrayListExtra("share_mimes", new ArrayList<>(pendingShareMimes));
            intent.putStringArrayListExtra("share_names", new ArrayList<>(pendingShareNames));
        }
        clearPendingShare();
    }

    private void updateShareBanner() {
        if (shareBanner == null || shareBannerTv == null) return;
        boolean en = Strings.isEn(this);
        if (sharePreparing) {
            shareBannerTv.setText(en ? "Preparing shared files..." : "Подготовка файлов...");
            shareBanner.setVisibility(View.VISIBLE);
        } else if (hasPendingShare()) {
            int cnt = pendingSharePaths.size();
            String msg = cnt > 0
                ? (en ? ("Select a chat to share (" + cnt + ")") : ("Выберите чат для отправки (" + cnt + ")"))
                : (en ? "Select a chat to share text" : "Выберите чат для отправки текста");
            shareBannerTv.setText(msg);
            shareBanner.setVisibility(View.VISIBLE);
        } else {
            shareBanner.setVisibility(View.GONE);
        }
    }

    private void handleIncomingShareIntent(Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (Intent.ACTION_VIEW.equals(action)) {
            String url = intent.getDataString();
            if (url != null && !url.isEmpty() && com.metrogram.app.util.DeepLinkHelper.isTelegramLink(url)) {
                intent.setData(null);
                com.metrogram.app.util.DeepLinkHelper.openTelegramLink(this, url, false);
            }
            return;
        }
        if (!Intent.ACTION_SEND.equals(action) && !Intent.ACTION_SEND_MULTIPLE.equals(action)) return;
        clearPendingShare();
        String txt = intent.getStringExtra(Intent.EXTRA_TEXT);
        if (txt == null) txt = intent.getStringExtra(Intent.EXTRA_SUBJECT);
        if (txt != null) pendingShareText = txt;

        final List<android.net.Uri> uris = new ArrayList<>();
        if (Intent.ACTION_SEND.equals(action)) {
            android.net.Uri u = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (u != null) uris.add(u);
        } else {
            ArrayList<android.net.Uri> list = intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
            if (list != null) uris.addAll(list);
        }
        if (uris.isEmpty()) {
            updateShareBanner();
            return;
        }
        sharePreparing = true;
        updateShareBanner();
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
                pendingSharePaths.clear();
                pendingShareMimes.clear();
                pendingShareNames.clear();
                pendingSharePaths.addAll(paths);
                pendingShareMimes.addAll(mimes);
                pendingShareNames.addAll(names);
                sharePreparing = false;
                updateShareBanner();
            });
        }).start();
    }

}
