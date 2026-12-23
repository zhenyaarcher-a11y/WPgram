package com.metrogram.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Html;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.TranslateAnimation;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupWindow;
import android.widget.RelativeLayout;
import android.widget.TextView;
import com.metrogram.app.model.MessageItem;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.ui.MetroBubbleLayout;
import com.metrogram.app.ui.MetroAudioPlayerView;
import com.metrogram.app.ui.MetroVideoNoteView;
import com.metrogram.app.ui.MetroCircleButton;
import com.metrogram.app.ui.MetroGlyphView;
import com.metrogram.app.ui.Win10DotsLoaderView;
import com.metrogram.app.util.MetroAudioManager;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.NicknameFontHelper;
import com.metrogram.app.util.ThemeManager;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ChatActivity extends com.metrogram.app.ui.SwipeBackActivity implements MetroAudioManager.Listener {
    private static final int REQ_PICK_MEDIA = 101;
    private static final int REQ_MEDIA_REPLY = 102;
    private static final int REQ_GALLERY_PICK = 103;
    private static final int REQ_CHAT_INFO = 104;
    private static final int REQ_CAMERA = 105;
    private static final int REQ_VIDEO_NOTE = 106;
    private static final int REQ_DATE_JUMP = 109;
    private Uri cameraOutputUri = null;
    private String chatId, chatTitle, chatType;
    private boolean isEmbedded = false;
    private final List<MessageItem> messages = new ArrayList<>();
    private final Set<Long> seenIds = new HashSet<>();
    private final Set<Long> animatedIds = new HashSet<>();
    private final Set<Long> animatingUpdateIds = new HashSet<>();
    private final Set<Long> turnstileEnterIds = new HashSet<>();
    private final Set<Long> animatePollMsgIds = new HashSet<>();
    private final java.util.Map<Long, Integer> turnstileOldHeights = new java.util.HashMap<>();
    private boolean initialLoadDone = false;
    private MessageAdapter adapter;
    private ListView listView;
    private Win10DotsLoaderView chatLoader;

    private boolean msgSelectMode = false;
    private final java.util.Set<Long> selectedMsgIds = new java.util.LinkedHashSet<>();
    private LinearLayout msgSelectBar;
    private TextView msgSelCountTv;
    private LinearLayout titleWrap, topActionsWrap, replyBar, searchNavBar, normalFormBar, channelBottomBar, joinBottomBar, emojiPanel, attachMenu, stickerGridBox, emojiGridBox;
    private TextView btnJoinChat;
    private boolean isChatMember = true;
    private boolean isBotChat = false;
    private String pendingBotStartParam = "";
    private boolean botStartTriggered = false;
    private TextView tabEmojiBtn, tabStickerBtn;
    private LinearLayout mentionPopup, mentionList, stickerCatRow, emojiCatRow;
    private android.widget.GridView emojiGridView, stickerGridView;
    private android.widget.BaseAdapter emojiGridAdapter, stickerGridAdapter;
    private final java.util.List<JSONObject> emojiAdapterData = new java.util.ArrayList<>();
    private static JSONArray cachedEmojiPacksClient = null;
    private final java.util.List<String[]> stickerAdapterData = new java.util.ArrayList<>();
    private TextView emojiStatusTv, stickerStatusTv, stickerPackTitleTv;
    private final List<String[]> chatMembers = new ArrayList<>();
    private final List<String> galPaths = new ArrayList<>();
    private final List<Boolean> galIsVid = new ArrayList<>();
    private final List<Integer> galSelectedIdx = new ArrayList<>();
    private final android.util.LruCache<String, android.graphics.Bitmap> galThumbs = new android.util.LruCache<String, android.graphics.Bitmap>(android.os.Build.VERSION.SDK_INT <= 22 ? 2048 : 6144) {
        @Override protected int sizeOf(String k, android.graphics.Bitmap v) { return Math.max(1, v.getByteCount() / 1024); }
    };
    private final java.util.concurrent.ExecutorService galPool = java.util.concurrent.Executors.newFixedThreadPool(4);
    private android.widget.GridView inlineGalGrid;
    private android.widget.BaseAdapter inlineGalAdapter;
    private android.widget.FrameLayout inlineGalDoneBtn;
    private boolean inlineGalLoaded = false;
    private boolean membersLoaded = false;
    private boolean membersLoading = false;
    private MetroCircleButton btnAttach, btnEmoji;
    private boolean emojiMode = false;
    private TextView headerTitleTv, typingStatusTv, pinTitleTv, pinBarTv, replyInfoTv, searchCountTv;
    private String lastNormalChatStatus = "";
    private final com.metrogram.app.net.TdLibEngine.ConnectionStateListener connListener = state -> runOnUiThread(this::updateChatConnStatus);
    private LinearLayout topBannerSlot, pinBarWrap, audioPlayerBar;
    private TextView audioTitleTv, audioTimeTv;
    private MetroCircleButton audioPlayBtn;
    private View audioProgressFill;
    private final List<JSONObject> pinnedItems = new ArrayList<>();
    private int pinnedIdx = 0;
    private EditText msgInput;
    private MetroBubbleLayout inputBubble;
    private LinearLayout wmInputRow;
    private LinearLayout wmFooterWrap;
    private LinearLayout bottomDockRef;
    private MetroCircleButton btnMore, btnScrollDown, btnMentions, btnDiscuss, btnSend;
    private boolean recordVideoNoteMode = false;
    private boolean recordingActive = false;
    private boolean canCreateTopic = false;
    private boolean recordingLocked = false;
    private boolean recordingIsVideo = false;
    private boolean useFrontCamera = false;
    private float recStartX, recStartY;
    private long recStartMs = 0;
    private android.media.MediaRecorder mediaRec = null;
    private com.metrogram.app.util.SquareCameraRecorder squareRec = null;
    private java.io.File recFile = null;
    @SuppressWarnings("deprecation")
    private android.hardware.Camera recCamera = null;
    private LinearLayout recordBar;
    private TextView recTimerTv, recHintTv, recCancelBtn;
    private MetroCircleButton recSendBtn;
    private android.widget.FrameLayout videoNoteOverlay, vnCircle;
    private android.view.TextureView videoNotePreview;
    private View vnRingView, recWaveView;
    private MetroCircleButton flipCamBtn;
    private final float[] recAmps = new float[]{0.2f, 0.45f, 0.3f, 0.6f, 0.35f, 0.5f, 0.25f};
    private float vnPulseAmp = 0f;
    private final Runnable recAmpTick = new Runnable() {
        @Override
        public void run() {
            if (!recordingActive) return;
            float norm = 0.15f;
            if (squareRec != null) {
                norm = Math.min(1f, Math.max(0.12f, squareRec.getMaxAmplitude() / 16000f));
            } else if (mediaRec != null) {
                try {
                    int maxA = mediaRec.getMaxAmplitude();
                    norm = Math.min(1f, Math.max(0.12f, maxA / 16000f));
                } catch (Exception ignored) {}
            }
            vnPulseAmp = vnPulseAmp * 0.55f + norm * 0.45f;
            for (int i = recAmps.length - 1; i > 0; i--) recAmps[i] = recAmps[i - 1];
            recAmps[0] = norm;
            if (recWaveView != null) recWaveView.invalidate();
            if (vnRingView != null && recordingIsVideo) vnRingView.invalidate();
            handler.postDelayed(this, 65);
        }
    };
    private final Runnable recTimerTick = new Runnable() {
        @Override
        public void run() {
            if (!recordingActive) return;
            int sec = (int) ((System.currentTimeMillis() - recStartMs) / 1000L);
            if (recTimerTv != null) {
                boolean blink = ((System.currentTimeMillis() / 450) % 2) == 0;
                recTimerTv.setText((blink ? "● " : "○ ") + (sec / 60) + ":" + (sec % 60 < 10 ? "0" : "") + (sec % 60));
            }
            handler.postDelayed(this, 500);
        }
    };

    private long replyToId = 0;
    private long animateReactionMsgId = 0;
    private String animateReactionEmoji = "";
    private int animateReactionKind = 0;
    private long pendingReactionMsgId = 0;
    private long pendingReactionUntilMs = 0;
    private long editingMsgId = 0;
    private boolean isSearchMode = false;
    private final List<Long> searchMatches = new ArrayList<>();
    private int searchIdx = -1;
    private final List<Long> unreadMentions = new ArrayList<>();
    private String linkedChatId = "", linkedChatTitle = "";
    private String activeThreadId = "0";
    private boolean isCommentThread = false;
    private long pendingJumpMsgId = 0;
    private android.widget.HorizontalScrollView forumTopicsBar;
    private LinearLayout forumTopicsRow;
    private android.widget.ScrollView botKeyboardScroll;
    private android.widget.FrameLayout stickerPreviewOverlay;
    private LinearLayout bottomBar, stickerPackSheet;
    private int lastKeyboardHeight = 0;
    private static final java.util.Map<String, String> tgEmojiMap = new java.util.concurrent.ConcurrentHashMap<>();
    public static java.util.Map<String, String> getTgEmojiMap() { return tgEmojiMap; }
    private static final java.util.concurrent.ExecutorService TGS_POOL = java.util.concurrent.Executors.newFixedThreadPool(2);
    private ImageView stickerPreviewImg;
    private LinearLayout botKeyboardBox;
    private MetroGlyphView btnBotKb;
    private String lastBotKbJson = "";
    private boolean botKbUserHidden = false;
    private final java.util.Map<Long, TextView> uploadMbViews = new java.util.HashMap<>();
    private final Runnable uploadProgressTick = new Runnable() {
        @Override
        public void run() {
            boolean hasUp = false;
            for (MessageItem mi : messages) {
                if (mi.uploading) { hasUp = true; break; }
            }
            if (!hasUp) return;
            ApiClient.getJson(ChatActivity.this, "/upload_progress?id=" + ApiClient.enc(chatId), (c, j, e) -> {
                if (c == 200 && j != null) {
                    org.json.JSONArray arr = j.optJSONArray("items");
                    boolean anyDone = false;
                    if (arr != null) {
                        for (int i = 0; i < arr.length(); i++) {
                            org.json.JSONObject it = arr.optJSONObject(i);
                            if (it == null) continue;
                            long mid = it.optLong("id", 0);
                            long up = it.optLong("uploaded", 0);
                            long tot = it.optLong("total", 0);
                            boolean stillUp = it.optBoolean("uploading", true);
                            if (!stillUp) anyDone = true;
                            for (MessageItem mi : messages) {
                                if (mi.id == mid) {
                                    mi.uploadedBytes = up;
                                    if (tot > 0) mi.totalBytes = tot;
                                    break;
                                }
                            }
                            TextView tv = uploadMbViews.get(mid);
                            if (tv != null) tv.setText(formatUploadBytes(up, tot));
                        }
                    }
                    if (anyDone) fetchMessages(false);
                }
                handler.postDelayed(uploadProgressTick, 120);
            });
        }
    };
    private int emptyHistoryRetries = 0;
    private boolean loadingOlder = false;
    private boolean hasMoreOlder = true;
    private boolean userScrolled = false;
    private boolean scrollDownVisible = false;
    private String lastSendTxt = "";
    private long lastSendAt = 0;

    public static volatile long activeChatId = 0L;
    private long chatEnterAnimUntilMs = 0L;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable pollTask = new Runnable() {
        @Override
        public void run() {
            fetchMessages(false);
            boolean up = false; for (MessageItem mi : messages) if (mi.uploading) { up = true; break; }
            handler.postDelayed(this, up ? 1000 : 2200);
        }
    };

    @Override
    protected boolean isSwipeBackEnabled() {
        return !isEmbedded && !recordingActive;
    }

    @Override
    protected android.view.ViewGroup getPersistentBottomBar() {
        return bottomBar;
    }

    @Override
    protected void onSwipeBackStart() {
        hideKeyboard();
    }

    private void hideKeyboard() {
        try {
            android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null && msgInput != null) imm.hideSoftInputFromWindow(msgInput.getWindowToken(), 0);
        } catch (Exception ignored) {}
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        isEmbedded = getIntent().getBooleanExtra("embedded", false);
        if (!isEmbedded && !ThemeManager.isTablet(this)) {
            setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        }
        if (!isEmbedded) ThemeManager.applyWindowBars(this);
        updateAudioBarUi();
        chatId = getIntent().getStringExtra("cid");
        chatTitle = getIntent().getStringExtra("title");
        chatType = getIntent().getStringExtra("type");
        String initTid = getIntent().getStringExtra("thread_id");
        if (initTid != null && !initTid.isEmpty()) activeThreadId = initTid;
        isCommentThread = getIntent().getBooleanExtra("is_comment_thread", false);
        pendingJumpMsgId = getIntent().getLongExtra("jump_msg_id", 0);
        String initStart = getIntent().getStringExtra("start_param");
        if (initStart != null && !initStart.trim().isEmpty()) {
            pendingBotStartParam = initStart.trim();
            isBotChat = true;
        }
        if (chatTitle == null) chatTitle = (Strings.isEn(this) ? "CHAT" : "ЧАТ");
        lastKeyboardHeight = getSharedPreferences("metrogram_prefs", MODE_PRIVATE).getInt("kb_height", ThemeManager.dp(this, 260));
        buildUi();
        handleIncomingSharePayload(getIntent());
        loadTelegramEmojiMap();
        attachKeyboardHeightWatcher();
        fetchMessages(true);
        if (!isCommentThread) loadPinned();
        loadMentions();
        loadMeta();
        if ("group".equals(chatType) || "supergroup".equals(chatType)) preloadMembers();
        MetroAudioManager.addListener(this);
        updateAudioBarUi();
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        try { galThumbs.evictAll(); } catch (Throwable ignored) {}
        try { com.metrogram.app.util.DiskCacheManager.get(this).clearMemCache(); } catch (Throwable ignored) {}
        try { ThemeManager.clearBackdrops(); } catch (Throwable ignored) {}
    }

    @Override
    protected void onDestroy() {
        try { galThumbs.evictAll(); } catch (Throwable ignored) {}
        MetroAudioManager.removeListener(this);
        try { galThumbs.evictAll(); } catch (Exception ignored) {}
        super.onDestroy();
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (!isEmbedded && ThemeManager.isSplitScreen(this)) {
            MainActivity.pendingSplitCid = chatId != null ? chatId : "";
            MainActivity.pendingSplitTitle = chatTitle != null ? chatTitle : "";
            MainActivity.pendingSplitType = chatType != null ? chatType : "private";
            finish();
            overridePendingTransition(0, 0);
            return;
        }
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    @Override
    protected void onResume() {
        super.onResume();
        applySendOnEnterSetting();
        applyInputButtonsMode();
        applyChatStyle();
        setupInputFormattingMenu();
        if (!isEmbedded) ThemeManager.applyWindowBars(this);
        try { activeChatId = Long.parseLong(chatId); } catch (Exception ignored) { activeChatId = 0L; }
        MetrogramNotifyService.cancelChatNotification(this, chatId);
        if (initialLoadDone) { loadMeta(); if (adapter != null) adapter.notifyDataSetChanged(); }
        com.metrogram.app.net.TdLibEngine td = com.metrogram.app.net.TdLibEngine.getIfCreated();
        if (td != null) {
            td.addConnectionListener(connListener);
            String connTxt = td.getConnectionStatusText(false);
            if (!connTxt.isEmpty() && !ThemeManager.isDemoMode(this)) {
                applyTypingOrConnStatus(connTxt);
            }
        }
        handler.removeCallbacks(pollTask);
        handler.removeCallbacks(uploadProgressTick);
        handler.postDelayed(pollTask, 2500);
    }

    @Override
    protected void onPause() {
        com.metrogram.app.net.TdLibEngine td = com.metrogram.app.net.TdLibEngine.getIfCreated();
        if (td != null) td.removeConnectionListener(connListener);
        if (recordingActive) stopAndFinishRecording(false);
        activeChatId = 0L;
        ApiClient.getJson(this, "/close_chat?id=" + ApiClient.enc(chatId), null);
        handler.removeCallbacks(pollTask);
        handler.removeCallbacks(uploadProgressTick);
        super.onPause();
    }

    private void applyTypingOrConnStatus(String typ) {
        if (typingStatusTv == null) return;
        if (typ != null && !typ.isEmpty()) {
            boolean activeSt = "в сети".equals(typ) || "online".equals(typ) || typ.endsWith("...");
            typingStatusTv.setTextColor(activeSt ? ThemeManager.getAccentColor(ChatActivity.this) : ThemeManager.subTextColor(ChatActivity.this));
            typingStatusTv.setText(typ);
            typingStatusTv.setVisibility(View.VISIBLE);
        } else {
            typingStatusTv.setVisibility(View.GONE);
        }
    }

    private void updateChatConnStatus() {
        if (isFinishing() || ThemeManager.isDemoMode(this)) return;
        com.metrogram.app.net.TdLibEngine td = com.metrogram.app.net.TdLibEngine.getIfCreated();
        String connTxt = td != null ? td.getConnectionStatusText(false) : "";
        if (!connTxt.isEmpty()) {
            applyTypingOrConnStatus(connTxt);
        } else {
            applyTypingOrConnStatus(lastNormalChatStatus);
            if (initialLoadDone) fetchMessages(false);
        }
    }

    private void updateBotReplyKeyboard(JSONArray rkb) {
        if (botKeyboardScroll == null || botKeyboardBox == null || btnBotKb == null) return;
        String raw = rkb != null ? rkb.toString() : "";
        if (rkb == null || rkb.length() == 0) {
            lastBotKbJson = "";
            btnBotKb.setVisibility(View.GONE);
            botKeyboardScroll.setVisibility(View.GONE);
            return;
        }
        btnBotKb.setVisibility(View.VISIBLE);
        if (raw.equals(lastBotKbJson)) return;
        lastBotKbJson = raw;
        botKeyboardBox.removeAllViews();
        for (int r = 0; r < rkb.length(); r++) {
            JSONArray rowArr = rkb.optJSONArray(r);
            if (rowArr == null) continue;
            LinearLayout rBox = new LinearLayout(this);
            rBox.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < rowArr.length(); c++) {
                JSONObject btn = rowArr.optJSONObject(c);
                if (btn == null) continue;
                final String bTxt = btn.optString("text", "");
                final boolean oneTime = btn.optBoolean("one_time", false);
                TextView tv = new TextView(this);
                tv.setText(bTxt);
                tv.setTextSize(14);
                tv.setGravity(Gravity.CENTER);
                tv.setTextColor(ThemeManager.textColor(this));
                tv.setBackgroundColor(ThemeManager.isLight(this) ? 0x22000000 : 0x33FFFFFF);
                tv.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 10), ThemeManager.dp(this, 8), ThemeManager.dp(this, 10));
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, -2, 1f);
                blp.setMargins(ThemeManager.dp(this, 3), ThemeManager.dp(this, 3), ThemeManager.dp(this, 3), ThemeManager.dp(this, 3));
                tv.setOnClickListener(v -> {
                    if (bTxt.isEmpty()) return;
                    if (oneTime) {
                        botKbUserHidden = true;
                        botKeyboardScroll.setVisibility(View.GONE);
                    }
                    ApiClient.getJson(this, "/send?id=" + ApiClient.enc(chatId)
                        + "&thread_id=" + ApiClient.enc(activeThreadId)
                        + "&text=" + ApiClient.enc(bTxt), (sc, sj, se) -> fetchMessages(true));
                });
                rBox.addView(tv, blp);
            }
            botKeyboardBox.addView(rBox);
        }
        if (!botKbUserHidden) {
            botKeyboardScroll.setVisibility(View.VISIBLE);
        }
    }

    private void applyInputButtonsMode() {
        if (btnEmoji == null || btnAttach == null) return;
        if (ThemeManager.isSeparateAttachBtn(this)) {
            btnAttach.setVisibility(View.VISIBLE);
            btnEmoji.setIcon(MetroCircleButton.IconType.EMOJI);
            btnEmoji.setOnClickListener(v -> toggleEmojiPanel());
            btnEmoji.setOnLongClickListener(null);
            btnAttach.setOnClickListener(v -> toggleAttachMenu());
        } else {
            btnAttach.setVisibility(View.GONE);
            btnEmoji.setIcon(emojiMode ? MetroCircleButton.IconType.EMOJI : MetroCircleButton.IconType.ATTACH);
            btnEmoji.setOnClickListener(v -> {
                if (emojiMode) toggleEmojiPanel();
                else toggleAttachMenu();
            });
            btnEmoji.setOnLongClickListener(v -> {
                v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                emojiMode = !emojiMode;
                btnEmoji.setIcon(emojiMode ? MetroCircleButton.IconType.EMOJI : MetroCircleButton.IconType.ATTACH);
                if (!emojiMode) hideEmojiPanel();
                btnEmoji.animate().scaleX(0.8f).scaleY(0.8f).setDuration(90).withEndAction(() ->
                    btnEmoji.animate().scaleX(1f).scaleY(1f).setDuration(140).start()).start();
                return true;
            });
        }
    }

    private void syncWmInputRowVisibility() {
        if (wmInputRow == null || normalFormBar == null) return;
        boolean show = ThemeManager.isWindowsMobileChatStyle(this)
            && normalFormBar.getVisibility() == View.VISIBLE;
        wmInputRow.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void applyChatStyle() {
        if (inputBubble == null || msgInput == null || normalFormBar == null || wmInputRow == null) return;
        boolean wm = ThemeManager.isWindowsMobileChatStyle(this);
        if (inputBubble.getParent() instanceof ViewGroup) {
            ((ViewGroup) inputBubble.getParent()).removeView(inputBubble);
        }
        int btnSz = ThemeManager.dp(this, 32);
        if (wm) {
            boolean light = ThemeManager.isLight(this);
            int wmBubbleBg = light ? ThemeManager.barColor(this) : 0xFFFFFFFF;
            inputBubble.setOrientation(LinearLayout.VERTICAL);
            inputBubble.setBubbleStyle(wmBubbleBg, MetroBubbleLayout.TailMode.OUT_BOTTOM_RIGHT);
            int pH = ThemeManager.dp(this, 9);
            int pV = ThemeManager.dp(this, 5);
            int tail = ThemeManager.dp(this, 7);
            inputBubble.setPadding(pH, pV, pH, pV + tail);
            msgInput.setBackgroundColor(0x00000000);
            msgInput.setMinHeight(ThemeManager.dp(this, 26));
            msgInput.setTextSize(ThemeManager.sp(this, 14));
            msgInput.setLineSpacing(0f, 0.92f);
            msgInput.setPadding(0, 0, 0, 0);
            if (replyBar != null) {
                if (replyBar.getParent() instanceof ViewGroup) {
                    ((ViewGroup) replyBar.getParent()).removeView(replyBar);
                }
                replyBar.setBackgroundColor(0x00000000);
                replyBar.setPadding(0, ThemeManager.dp(this, 1), 0, ThemeManager.dp(this, 3));
                if (replyInfoTv != null) replyInfoTv.setTextColor(0xFF333333);
                inputBubble.addView(replyBar, 0, new LinearLayout.LayoutParams(-1, -2));
            }
            wmInputRow.addView(inputBubble, new LinearLayout.LayoutParams(-1, -2));

            normalFormBar.setGravity(Gravity.CENTER);
            normalFormBar.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 6), ThemeManager.dp(this, 12), ThemeManager.dp(this, 6));
            int gap = ThemeManager.dp(this, 12);
            if (btnEmoji != null) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(btnSz, btnSz);
                lp.leftMargin = gap;
                lp.rightMargin = gap;
                btnEmoji.setLayoutParams(lp);
            }
            if (btnBotKb != null) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(btnSz, btnSz);
                lp.leftMargin = gap;
                lp.rightMargin = gap;
                btnBotKb.setLayoutParams(lp);
            }
            if (btnAttach != null) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(btnSz, btnSz);
                lp.leftMargin = gap;
                lp.rightMargin = gap;
                btnAttach.setLayoutParams(lp);
            }
            if (btnSend != null) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(btnSz, btnSz);
                lp.leftMargin = gap;
                lp.rightMargin = gap;
                btnSend.setLayoutParams(lp);
            }
        } else {
            inputBubble.setOrientation(LinearLayout.VERTICAL);
            inputBubble.setBubbleStyle(0x00000000, MetroBubbleLayout.TailMode.NONE);
            inputBubble.setPadding(0, 0, 0, 0);
            msgInput.setBackgroundColor(0xFFFFFFFF);
            msgInput.setMinHeight(ThemeManager.dp(this, 34));
            msgInput.setTextSize(ThemeManager.sp(this, 15));
            msgInput.setLineSpacing(0f, 1.0f);
            msgInput.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 4), ThemeManager.dp(this, 8), ThemeManager.dp(this, 4));
            if (replyBar != null && bottomDockRef != null) {
                if (replyBar.getParent() instanceof ViewGroup) {
                    ((ViewGroup) replyBar.getParent()).removeView(replyBar);
                }
                replyBar.setBackgroundColor(ThemeManager.barColor(this));
                replyBar.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 6), ThemeManager.dp(this, 12), ThemeManager.dp(this, 6));
                if (replyInfoTv != null) replyInfoTv.setTextColor(ThemeManager.textColor(this));
                bottomDockRef.addView(replyBar, 0, new LinearLayout.LayoutParams(-1, -2));
            }
            LinearLayout.LayoutParams inlp = new LinearLayout.LayoutParams(0, -2, 1f);
            inlp.rightMargin = ThemeManager.dp(this, 6);
            int idx = Math.min(1, normalFormBar.getChildCount());
            normalFormBar.addView(inputBubble, idx, inlp);

            normalFormBar.setGravity(Gravity.CENTER_VERTICAL);
            normalFormBar.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 5), ThemeManager.dp(this, 8), ThemeManager.dp(this, 5));
            if (btnEmoji != null) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(btnSz, btnSz);
                lp.rightMargin = ThemeManager.dp(this, 6);
                btnEmoji.setLayoutParams(lp);
            }
            if (btnBotKb != null) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(btnSz, btnSz);
                lp.rightMargin = ThemeManager.dp(this, 6);
                btnBotKb.setLayoutParams(lp);
            }
            if (btnAttach != null) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(btnSz, btnSz);
                lp.rightMargin = ThemeManager.dp(this, 6);
                btnAttach.setLayoutParams(lp);
            }
            if (btnSend != null) {
                btnSend.setLayoutParams(new LinearLayout.LayoutParams(btnSz, btnSz));
            }
        }
        syncWmInputRowVisibility();
    }

    private void applySendOnEnterSetting() {
        if (msgInput == null) return;
        if (ThemeManager.isSendOnEnter(this)) {
            msgInput.setSingleLine(true);
            msgInput.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEND);
            msgInput.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEND ||
                    (event != null && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER && event.getAction() == android.view.KeyEvent.ACTION_DOWN)) {
                    onSendOrSearchClick();
                    return true;
                }
                return false;
            });
            msgInput.setOnKeyListener((v, keyCode, event) -> {
                if (keyCode == android.view.KeyEvent.KEYCODE_ENTER && event != null && event.getAction() == android.view.KeyEvent.ACTION_DOWN) {
                    onSendOrSearchClick();
                    return true;
                }
                return false;
            });
        } else {
            msgInput.setSingleLine(false);
            msgInput.setMaxLines(4);
            msgInput.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_NONE);
            msgInput.setOnEditorActionListener(null);
            msgInput.setOnKeyListener(null);
        }
    }

    private void buildUi() {
        RelativeLayout root = new RelativeLayout(this);
        root.setBackgroundColor(ThemeManager.bgColor(this));
        root.setFocusable(true);
        root.setFocusableInTouchMode(false);

        // 1. Верхняя панель в стиле Windows Phone Messaging (без кнопки назад)
        RelativeLayout topBar = new RelativeLayout(this);
        topBar.setId(ThemeManager.genId());
        topBar.setBackgroundColor(ThemeManager.bgColor(this));
        topBar.setPadding(ThemeManager.dp(this, 16), ThemeManager.dp(this, 10), ThemeManager.dp(this, 12), ThemeManager.dp(this, 8));
        topBar.setMinimumHeight(ThemeManager.dp(this, 52));

        btnMore = new MetroCircleButton(this, MetroCircleButton.IconType.MORE);
        btnMore.setId(ThemeManager.genId());
        btnMore.setOnClickListener(v -> openTopActions());
        RelativeLayout.LayoutParams mrlp = new RelativeLayout.LayoutParams(ThemeManager.dp(this, 30), ThemeManager.dp(this, 30));
        mrlp.addRule(RelativeLayout.ALIGN_PARENT_RIGHT);
        mrlp.addRule(RelativeLayout.CENTER_VERTICAL);
        topBar.addView(btnMore, mrlp);

        int titleRightAnchorId = btnMore.getId();
        if (isEmbedded) {
            final MetroCircleButton btnFull = new MetroCircleButton(this,
                (getParent() instanceof MainActivity && ((MainActivity) getParent()).isChatFullscreen())
                    ? MetroCircleButton.IconType.COLLAPSE : MetroCircleButton.IconType.EXPAND);
            btnFull.setId(ThemeManager.genId());
            btnFull.setOnClickListener(v -> {
                if (getParent() instanceof MainActivity) {
                    MainActivity ma = (MainActivity) getParent();
                    ma.toggleChatFullscreen();
                    btnFull.setIcon(ma.isChatFullscreen() ? MetroCircleButton.IconType.COLLAPSE : MetroCircleButton.IconType.EXPAND);
                }
            });
            RelativeLayout.LayoutParams flp = new RelativeLayout.LayoutParams(ThemeManager.dp(this, 30), ThemeManager.dp(this, 30));
            flp.addRule(RelativeLayout.LEFT_OF, btnMore.getId());
            flp.addRule(RelativeLayout.CENTER_VERTICAL);
            flp.rightMargin = ThemeManager.dp(this, 8);
            topBar.addView(btnFull, flp);
            titleRightAnchorId = btnFull.getId();
        }

        titleWrap = new LinearLayout(this);
        titleWrap.setOrientation(LinearLayout.VERTICAL);
        titleWrap.setOnClickListener(v -> {
            Intent it = new Intent(this, ChatInfoActivity.class);
            it.putExtra("cid", chatId);
        it.putExtra("thread_id", activeThreadId);
            it.putExtra("title", chatTitle);
            it.putExtra("type", chatType);
            (getParent() != null ? getParent() : this).startActivityForResult(it, REQ_CHAT_INFO);
        });
        headerTitleTv = new TextView(this);
        com.metrogram.app.util.AppleEmojiCatalog.applyEmojiSpans(this, headerTitleTv, chatTitle.toUpperCase(java.util.Locale.getDefault()), ThemeManager.dp(this, 20), tgEmojiMap);
        headerTitleTv.setTextSize(ThemeManager.sp(this, 20));
        headerTitleTv.setIncludeFontPadding(false);
        headerTitleTv.setTypeface(ThemeManager.lightTypeface());
        if (android.os.Build.VERSION.SDK_INT >= 21) headerTitleTv.setLetterSpacing(0f);
        headerTitleTv.setTextColor(ThemeManager.textColor(this));
        headerTitleTv.setSingleLine(true);
        headerTitleTv.setEllipsize(TextUtils.TruncateAt.END);

        typingStatusTv = new TextView(this);
        typingStatusTv.setTextSize(ThemeManager.sp(this, 12.5f));
        typingStatusTv.setTypeface(ThemeManager.lightTypeface());
        typingStatusTv.setIncludeFontPadding(false);
        typingStatusTv.setPadding(0, ThemeManager.dp(this, 1), 0, 0);
        typingStatusTv.setSingleLine(true);
        typingStatusTv.setEllipsize(TextUtils.TruncateAt.END);
        typingStatusTv.setTextColor(ThemeManager.getAccentColor(this));
        typingStatusTv.setVisibility(View.GONE);
        titleWrap.addView(headerTitleTv);
        titleWrap.addView(typingStatusTv);

        RelativeLayout.LayoutParams twlp = new RelativeLayout.LayoutParams(-1, -2);
        twlp.addRule(RelativeLayout.ALIGN_PARENT_LEFT);
        twlp.addRule(RelativeLayout.LEFT_OF, titleRightAnchorId);
        twlp.addRule(RelativeLayout.CENTER_VERTICAL);
        twlp.rightMargin = ThemeManager.dp(this, 8);
        topBar.addView(titleWrap, twlp);

        // Кнопки 3 точек
        topActionsWrap = new LinearLayout(this);
        topActionsWrap.setOrientation(LinearLayout.HORIZONTAL);
        topActionsWrap.setVisibility(View.GONE);
        int acSz = ThemeManager.dp(this, 28);
        MetroCircleButton bSearchTop = new MetroCircleButton(this, MetroCircleButton.IconType.SEARCH);
        bSearchTop.setOnClickListener(v -> enterSearchMode());
        MetroCircleButton bStartTop = new MetroCircleButton(this, MetroCircleButton.IconType.TO_START);
        bStartTop.setOnClickListener(v -> jumpToStart());
        MetroCircleButton bCloseTop = new MetroCircleButton(this, MetroCircleButton.IconType.CLOSE);
        bCloseTop.setOnClickListener(v -> closeTopActions());
        LinearLayout.LayoutParams aclp = new LinearLayout.LayoutParams(acSz, acSz);
        aclp.leftMargin = ThemeManager.dp(this, 10);
        topActionsWrap.addView(bSearchTop, aclp);
        topActionsWrap.addView(bStartTop, aclp);
        topActionsWrap.addView(bCloseTop, aclp);

        RelativeLayout.LayoutParams talp = new RelativeLayout.LayoutParams(-2, -2);
        talp.addRule(RelativeLayout.ALIGN_PARENT_RIGHT);
        talp.addRule(RelativeLayout.CENTER_VERTICAL);
        topBar.addView(topActionsWrap, talp);

        msgSelectBar = new LinearLayout(this);
        msgSelectBar.setOrientation(LinearLayout.HORIZONTAL);
        msgSelectBar.setGravity(Gravity.CENTER_VERTICAL);
        msgSelectBar.setVisibility(View.GONE);

        msgSelCountTv = new TextView(this);
        msgSelCountTv.setTextSize(19);
        msgSelCountTv.setTextColor(ThemeManager.getAccentColor(this));
        msgSelCountTv.setTypeface(Typeface.DEFAULT_BOLD);
        msgSelectBar.addView(msgSelCountTv, new LinearLayout.LayoutParams(0, -2, 1f));

        int msSz = ThemeManager.dp(this, 30);
        MetroCircleButton bMsCopy = new MetroCircleButton(this, MetroCircleButton.IconType.COPY);
        bMsCopy.setOnClickListener(v -> copySelectedMessages());
        MetroCircleButton bMsFwd = new MetroCircleButton(this, MetroCircleButton.IconType.FORWARD);
        bMsFwd.setOnClickListener(v -> forwardSelectedMessages());
        MetroCircleButton bMsDel = new MetroCircleButton(this, MetroCircleButton.IconType.DELETE);
        bMsDel.setOnClickListener(v -> confirmDeleteSelectedMessages());
        MetroCircleButton bMsClose = new MetroCircleButton(this, MetroCircleButton.IconType.CLOSE);
        bMsClose.setOnClickListener(v -> exitMsgSelectMode());

        LinearLayout.LayoutParams mslp = new LinearLayout.LayoutParams(msSz, msSz);
        mslp.leftMargin = ThemeManager.dp(this, 10);
        msgSelectBar.addView(bMsCopy, mslp);
        msgSelectBar.addView(bMsFwd, mslp);
        msgSelectBar.addView(bMsDel, mslp);
        msgSelectBar.addView(bMsClose, mslp);

        RelativeLayout.LayoutParams mblp = new RelativeLayout.LayoutParams(-1, -2);
        mblp.addRule(RelativeLayout.ALIGN_PARENT_LEFT);
        mblp.addRule(RelativeLayout.ALIGN_PARENT_RIGHT);
        mblp.addRule(RelativeLayout.CENTER_VERTICAL);
        topBar.addView(msgSelectBar, mblp);

        RelativeLayout.LayoutParams tplp = new RelativeLayout.LayoutParams(-1, -2);
        tplp.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        root.addView(topBar, tplp);

        // 1.5 Панель тем супергруппы (Forum Topics)
        forumTopicsBar = new android.widget.HorizontalScrollView(this);
        forumTopicsBar.setId(ThemeManager.genId());
        forumTopicsBar.setHorizontalScrollBarEnabled(false);
        forumTopicsBar.setBackgroundColor(ThemeManager.barColor(this));
        forumTopicsBar.setVisibility(View.GONE);
        forumTopicsRow = new LinearLayout(this);
        forumTopicsRow.setOrientation(LinearLayout.HORIZONTAL);
        forumTopicsRow.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 4), ThemeManager.dp(this, 8), ThemeManager.dp(this, 4));
        forumTopicsBar.addView(forumTopicsRow);
        RelativeLayout.LayoutParams ftblp = new RelativeLayout.LayoutParams(-1, -2);
        ftblp.addRule(RelativeLayout.BELOW, topBar.getId());
        root.addView(forumTopicsBar, ftblp);

        // 2. Пин-бар (структура Telegram в стиле WP8 Metro)
        pinBarWrap = new LinearLayout(this);
        pinBarWrap.setId(ThemeManager.genId());
        pinBarWrap.setOrientation(LinearLayout.HORIZONTAL);
        pinBarWrap.setGravity(Gravity.CENTER_VERTICAL);
        pinBarWrap.setBackgroundColor(ThemeManager.isLight(this) ? 0xFFF4F4F4 : 0xFF141414);
        pinBarWrap.setVisibility(View.GONE);

        View pinAccent = new View(this);
        pinAccent.setBackgroundColor(ThemeManager.getAccentColor(this));
        pinBarWrap.addView(pinAccent, new LinearLayout.LayoutParams(ThemeManager.dp(this, 3), ThemeManager.dp(this, 42)));

        LinearLayout pinTextCol = new LinearLayout(this);
        pinTextCol.setOrientation(LinearLayout.VERTICAL);
        pinTextCol.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 4), ThemeManager.dp(this, 8), ThemeManager.dp(this, 4));
        pinTitleTv = new TextView(this);
        pinTitleTv.setText(Strings.get(this, "pinned_msg"));
        pinTitleTv.setTextSize(11.5f);
        pinTitleTv.setTypeface(Typeface.DEFAULT_BOLD);
        pinTitleTv.setTextColor(ThemeManager.getAccentColor(this));
        pinBarTv = new TextView(this);
        pinBarTv.setTextSize(13);
        pinBarTv.setSingleLine(true);
        pinBarTv.setEllipsize(TextUtils.TruncateAt.END);
        pinBarTv.setTextColor(ThemeManager.textColor(this));
        pinTextCol.addView(pinTitleTv);
        pinTextCol.addView(pinBarTv);
        pinBarWrap.addView(pinTextCol, new LinearLayout.LayoutParams(0, -2, 1f));

        MetroGlyphView pinListBtn = new MetroGlyphView(this, MetroGlyphView.Glyph.MENU, ThemeManager.subTextColor(this), 1.8f);
        int plSz = ThemeManager.dp(this, 26);
        LinearLayout.LayoutParams plLp = new LinearLayout.LayoutParams(plSz, plSz);
        plLp.leftMargin = ThemeManager.dp(this, 8);
        plLp.rightMargin = ThemeManager.dp(this, 4);
        pinListBtn.setOnClickListener(v -> showAllPinnedDialog());
        pinBarWrap.addView(pinListBtn, plLp);

        pinBarWrap.setOnClickListener(v -> {
            if (pinnedItems.isEmpty()) return;
            JSONObject cur = pinnedItems.get(pinnedIdx % pinnedItems.size());
            long pid = cur.optLong("id", 0);
            if (pid > 0) jumpToMsgIdOrFetch(pid);
            if (pinnedItems.size() > 1) {
                pinnedIdx = (pinnedIdx + 1) % pinnedItems.size();
                updatePinBarUi();
            }
        });

        topBannerSlot = new LinearLayout(this);
        topBannerSlot.setId(ThemeManager.genId());
        topBannerSlot.setOrientation(LinearLayout.VERTICAL);
        topBannerSlot.addView(pinBarWrap, new LinearLayout.LayoutParams(-1, -2));

        // 2б. Верхняя строка аудиоплеера (заменяет закреплённое сообщение во время воспроизведения)
        audioPlayerBar = new LinearLayout(this);
        audioPlayerBar.setOrientation(LinearLayout.VERTICAL);
        audioPlayerBar.setBackgroundColor(ThemeManager.isLight(this) ? 0xFFF4F4F4 : 0xFF141414);
        audioPlayerBar.setVisibility(View.GONE);

        LinearLayout audioRow = new LinearLayout(this);
        audioRow.setOrientation(LinearLayout.HORIZONTAL);
        audioRow.setGravity(Gravity.CENTER_VERTICAL);

        View audioAccent = new View(this);
        audioAccent.setBackgroundColor(ThemeManager.getAccentColor(this));
        audioRow.addView(audioAccent, new LinearLayout.LayoutParams(ThemeManager.dp(this, 3), ThemeManager.dp(this, 44)));

        int abSz = ThemeManager.dp(this, 26);
        MetroCircleButton audioPrevBtn = new MetroCircleButton(this, MetroCircleButton.IconType.PREV);
        audioPrevBtn.setOnClickListener(v -> MetroAudioManager.prev(this));
        LinearLayout.LayoutParams apLp = new LinearLayout.LayoutParams(abSz, abSz);
        apLp.leftMargin = ThemeManager.dp(this, 8);
        apLp.rightMargin = ThemeManager.dp(this, 6);
        audioRow.addView(audioPrevBtn, apLp);

        audioPlayBtn = new MetroCircleButton(this, MetroCircleButton.IconType.PLAY);
        audioPlayBtn.setOnClickListener(v -> MetroAudioManager.togglePlayPause(this));
        LinearLayout.LayoutParams aplLp = new LinearLayout.LayoutParams(ThemeManager.dp(this, 30), ThemeManager.dp(this, 30));
        aplLp.rightMargin = ThemeManager.dp(this, 6);
        audioRow.addView(audioPlayBtn, aplLp);

        MetroCircleButton audioNextBtn = new MetroCircleButton(this, MetroCircleButton.IconType.NEXT);
        audioNextBtn.setOnClickListener(v -> MetroAudioManager.next(this));
        LinearLayout.LayoutParams anLp = new LinearLayout.LayoutParams(abSz, abSz);
        anLp.rightMargin = ThemeManager.dp(this, 10);
        audioRow.addView(audioNextBtn, anLp);

        LinearLayout audioTextCol = new LinearLayout(this);
        audioTextCol.setOrientation(LinearLayout.VERTICAL);
        audioTextCol.setPadding(ThemeManager.dp(this, 2), ThemeManager.dp(this, 4), ThemeManager.dp(this, 4), ThemeManager.dp(this, 4));
        audioTitleTv = new TextView(this);
        audioTitleTv.setTextSize(12.5f);
        audioTitleTv.setTypeface(Typeface.DEFAULT_BOLD);
        audioTitleTv.setSingleLine(true);
        audioTitleTv.setEllipsize(TextUtils.TruncateAt.END);
        audioTitleTv.setTextColor(ThemeManager.textColor(this));
        audioTimeTv = new TextView(this);
        audioTimeTv.setTextSize(11);
        audioTimeTv.setSingleLine(true);
        audioTimeTv.setTextColor(ThemeManager.getAccentColor(this));
        audioTextCol.addView(audioTitleTv);
        audioTextCol.addView(audioTimeTv);
        audioTextCol.setOnClickListener(v -> { ThemeManager.captureBackdrop(this); startActivity(new Intent(this, AudioPlayerActivity.class)); });
        audioRow.addView(audioTextCol, new LinearLayout.LayoutParams(0, -2, 1f));

        MetroCircleButton audioCloseBtn = new MetroCircleButton(this, MetroCircleButton.IconType.CLOSE);
        audioCloseBtn.setOnClickListener(v -> MetroAudioManager.stop(this));
        LinearLayout.LayoutParams acLp = new LinearLayout.LayoutParams(abSz, abSz);
        acLp.leftMargin = ThemeManager.dp(this, 6);
        acLp.rightMargin = ThemeManager.dp(this, 10);
        audioRow.addView(audioCloseBtn, acLp);

        audioPlayerBar.setOnClickListener(v -> { ThemeManager.captureBackdrop(this); startActivity(new Intent(this, AudioPlayerActivity.class)); });

        audioPlayerBar.addView(audioRow, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout audioProgTrack = new LinearLayout(this);
        audioProgTrack.setOrientation(LinearLayout.HORIZONTAL);
        audioProgTrack.setBackgroundColor(ThemeManager.borderColor(this));
        audioProgressFill = new View(this);
        audioProgressFill.setBackgroundColor(ThemeManager.getAccentColor(this));
        audioProgTrack.addView(audioProgressFill, new LinearLayout.LayoutParams(0, -1));
        audioPlayerBar.addView(audioProgTrack, new LinearLayout.LayoutParams(-1, ThemeManager.dp(this, 2)));

        topBannerSlot.addView(audioPlayerBar, new LinearLayout.LayoutParams(-1, -2));

        RelativeLayout.LayoutParams pblp = new RelativeLayout.LayoutParams(-1, -2);
        pblp.addRule(RelativeLayout.BELOW, forumTopicsBar.getId());
        root.addView(topBannerSlot, pblp);

        // 3. Нижняя серая панель 44dp (поверх плавающих кнопок)
        bottomBar = new LinearLayout(this);
        bottomBar.setId(ThemeManager.genId());
        bottomBar.setOrientation(LinearLayout.VERTICAL);
        bottomBar.setBackgroundColor(ThemeManager.barColor(this));
        bottomBar.setElevation(ThemeManager.dp(this, 6));

        normalFormBar = new LinearLayout(this);
        normalFormBar.setOrientation(LinearLayout.HORIZONTAL);
        normalFormBar.setGravity(Gravity.CENTER_VERTICAL);
        normalFormBar.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 5), ThemeManager.dp(this, 8), ThemeManager.dp(this, 5));

        int btnSz = ThemeManager.dp(this, 32);
        btnEmoji = new MetroCircleButton(this, MetroCircleButton.IconType.EMOJI);
        LinearLayout.LayoutParams emlp = new LinearLayout.LayoutParams(btnSz, btnSz);
        emlp.rightMargin = ThemeManager.dp(this, 6);
        normalFormBar.addView(btnEmoji, emlp);

        msgInput = new EditText(this);
        msgInput.setFocusable(true);
        msgInput.setFocusableInTouchMode(true);
        msgInput.setOnTouchListener((v, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_UP && ThemeManager.isWindowsMobileChatStyle(ChatActivity.this)) {
                v.requestFocus();
                v.postDelayed(() -> {
                    if (msgInput == null) return;
                    if (!msgInput.hasFocus()) msgInput.requestFocus();
                    try {
                        android.view.inputmethod.InputMethodManager imm =
                            (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                        if (imm != null) {
                            imm.showSoftInput(msgInput, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
                        }
                    } catch (Exception ignored) {}
                }, 80);
            }
            return false;
        });
        msgInput.setHint(Strings.get(this, "write_msg"));
        msgInput.setBackgroundColor(0xFFFFFFFF);
        msgInput.setTextColor(0xFF000000);
        msgInput.setHintTextColor(0xFF888888);
        msgInput.setTextSize(ThemeManager.sp(this, 15));
        msgInput.setSingleLine(false);
        msgInput.setMinLines(1);
        msgInput.setMaxLines(3);
        msgInput.setVerticalScrollBarEnabled(true);
        msgInput.setMinHeight(ThemeManager.dp(this, 34));
        msgInput.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 4), ThemeManager.dp(this, 8), ThemeManager.dp(this, 4));
        applySendOnEnterSetting();
        applyInputButtonsMode();
        LinearLayout.LayoutParams inlp = new LinearLayout.LayoutParams(0, -2, 1f);
        inlp.rightMargin = ThemeManager.dp(this, 6);
        msgInput.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            private boolean applyingEm = false;
            @Override public void afterTextChanged(android.text.Editable s) {
                if (!applyingEm) {
                    applyingEm = true;
                    applyTelegramEmojiSpansToEditable(s);
                    applyingEm = false;
                }
                onInputChangedForMention(s.toString());
                updateSendBtnIcon();
            }
        });
        msgInput.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                hideAttachMenu();
                hideEmojiPanel();
                if (botKeyboardScroll != null) botKeyboardScroll.setVisibility(View.GONE);
            }
        });
        msgInput.setOnClickListener(v -> {
            hideAttachMenu();
            hideEmojiPanel();
        });
        inputBubble = new MetroBubbleLayout(this);
        inputBubble.addView(msgInput, new LinearLayout.LayoutParams(-1, -2));
        normalFormBar.addView(inputBubble, inlp);

        btnSend = new MetroCircleButton(this, MetroCircleButton.IconType.MIC);
        btnSend.setOnClickListener(v -> {
            if (isSearchMode || editingMsgId != 0 || !msgInput.getText().toString().trim().isEmpty()) {
                onSendOrSearchClick();
            } else if (!recordingActive) {
                recordVideoNoteMode = !recordVideoNoteMode;
                updateSendBtnIcon();
            }
        });
        btnSend.setOnLongClickListener(v -> {
            if (!recordingActive && !isSearchMode && editingMsgId == 0 && msgInput.getText().toString().trim().isEmpty()) {
                v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                startActiveRecording(recordVideoNoteMode);
                return true;
            }
            return false;
        });
        btnSend.setOnTouchListener((v, ev) -> {
            int act = ev.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN) {
                recStartX = ev.getRawX();
                recStartY = ev.getRawY();
            } else if (recordingActive && !recordingLocked) {
                if (act == MotionEvent.ACTION_MOVE) {
                    float dx = ev.getRawX() - recStartX;
                    float dy = ev.getRawY() - recStartY;
                    if (dx < -ThemeManager.dp(this, 65)) {
                        stopAndFinishRecording(false);
                        return true;
                    }
                    if (dy < -ThemeManager.dp(this, 65)) {
                        lockActiveRecording();
                        return true;
                    }
                } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                    stopAndFinishRecording(act == MotionEvent.ACTION_UP);
                    return true;
                }
            }
            return false;
        });
        btnBotKb = new MetroGlyphView(this, MetroGlyphView.Glyph.BOT_KB, ThemeManager.textColor(this), 1.6f);
        btnBotKb.setBackgroundColor(0x22888888);
        btnBotKb.setVisibility(View.GONE);
        btnBotKb.setOnClickListener(v -> {
            if (botKeyboardScroll == null) return;
            if (botKeyboardScroll.getVisibility() == View.VISIBLE) {
                botKbUserHidden = true;
                botKeyboardScroll.setVisibility(View.GONE);
            } else {
                botKbUserHidden = false;
                hideKeyboard();
                hideAttachMenu();
                hideEmojiPanel();
                botKeyboardScroll.setVisibility(View.VISIBLE);
            }
        });
        LinearLayout.LayoutParams botKbLp = new LinearLayout.LayoutParams(btnSz, btnSz);
        botKbLp.rightMargin = ThemeManager.dp(this, 6);
        normalFormBar.addView(btnBotKb, botKbLp);

        btnAttach = new MetroCircleButton(this, MetroCircleButton.IconType.ATTACH);
        btnAttach.setOnClickListener(v -> toggleAttachMenu());
        LinearLayout.LayoutParams atlp = new LinearLayout.LayoutParams(btnSz, btnSz);
        atlp.rightMargin = ThemeManager.dp(this, 6);
        normalFormBar.addView(btnAttach, atlp);

        normalFormBar.addView(btnSend, new LinearLayout.LayoutParams(btnSz, btnSz));

        // Панель записи голосового / кружка
        recordBar = new LinearLayout(this);
        recordBar.setOrientation(LinearLayout.HORIZONTAL);
        recordBar.setGravity(Gravity.CENTER_VERTICAL);
        recordBar.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 5), ThemeManager.dp(this, 8), ThemeManager.dp(this, 5));
        recordBar.setVisibility(View.GONE);

        recTimerTv = new TextView(this);
        recTimerTv.setText("● 0:00");
        recTimerTv.setTextSize(14);
        recTimerTv.setTypeface(Typeface.DEFAULT_BOLD);
        recTimerTv.setTextColor(0xFFFF4444);
        recordBar.addView(recTimerTv);

        recWaveView = new View(this) {
            private final android.graphics.Paint wp = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override
            protected void onDraw(android.graphics.Canvas c) {
                super.onDraw(c);
                int w = getWidth(), h = getHeight();
                if (w <= 0 || h <= 0) return;
                wp.setColor(ThemeManager.getAccentColor(ChatActivity.this));
                int n = recAmps.length;
                float gap = ThemeManager.dp(ChatActivity.this, 2);
                float bw = Math.max(ThemeManager.dp(ChatActivity.this, 2.5f), (w - gap * (n - 1)) / (float) n);
                for (int i = 0; i < n; i++) {
                    float bh = Math.max(ThemeManager.dp(ChatActivity.this, 4), h * (0.22f + 0.78f * recAmps[i]));
                    float x = i * (bw + gap);
                    float y = (h - bh) / 2f;
                    c.drawRect(x, y, x + bw, y + bh, wp);
                }
            }
        };
        LinearLayout.LayoutParams rwl = new LinearLayout.LayoutParams(ThemeManager.dp(this, 36), ThemeManager.dp(this, 20));
        rwl.leftMargin = ThemeManager.dp(this, 8);
        rwl.rightMargin = ThemeManager.dp(this, 6);
        recordBar.addView(recWaveView, rwl);

        recHintTv = new TextView(this);
        recHintTv.setText(Strings.get(this, "rec_hint"));
        recHintTv.setTextSize(12);
        recHintTv.setTextColor(ThemeManager.subTextColor(this));
        recHintTv.setSingleLine(true);
        recHintTv.setEllipsize(TextUtils.TruncateAt.END);
        recordBar.addView(recHintTv, new LinearLayout.LayoutParams(0, -2, 1f));

        recCancelBtn = new TextView(this);
        recCancelBtn.setText(Strings.get(this, "delete_upper"));
        recCancelBtn.setTextSize(12);
        recCancelBtn.setTypeface(Typeface.DEFAULT_BOLD);
        recCancelBtn.setTextColor(0xFFFF4444);
        recCancelBtn.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 6), ThemeManager.dp(this, 10), ThemeManager.dp(this, 6));
        recCancelBtn.setVisibility(View.GONE);
        recCancelBtn.setOnClickListener(v -> stopAndFinishRecording(false));
        recordBar.addView(recCancelBtn);

        recSendBtn = new MetroCircleButton(this, MetroCircleButton.IconType.SEND);
        recSendBtn.setVisibility(View.GONE);
        recSendBtn.setOnClickListener(v -> stopAndFinishRecording(true));
        recordBar.addView(recSendBtn, new LinearLayout.LayoutParams(btnSz, btnSz));

        bottomBar.addView(recordBar);

        // Спец-панель для каналов
        channelBottomBar = new LinearLayout(this);
        channelBottomBar.setOrientation(LinearLayout.HORIZONTAL);
        channelBottomBar.setGravity(Gravity.CENTER_VERTICAL);
        channelBottomBar.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 6), ThemeManager.dp(this, 12), ThemeManager.dp(this, 6));
        channelBottomBar.setVisibility(View.GONE);
        MetroCircleButton btnChanSearch = new MetroCircleButton(this, MetroCircleButton.IconType.SEARCH);
        btnChanSearch.setOnClickListener(v -> enterSearchMode());
        btnDiscuss = new MetroCircleButton(this, MetroCircleButton.IconType.CHAT);
        btnDiscuss.setOnClickListener(v -> openDiscussion());
        channelBottomBar.addView(btnChanSearch, new LinearLayout.LayoutParams(btnSz, btnSz));
        channelBottomBar.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        channelBottomBar.addView(btnDiscuss, new LinearLayout.LayoutParams(btnSz, btnSz));

        joinBottomBar = new LinearLayout(this);
        joinBottomBar.setOrientation(LinearLayout.HORIZONTAL);
        joinBottomBar.setGravity(Gravity.CENTER);
        joinBottomBar.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 6), ThemeManager.dp(this, 12), ThemeManager.dp(this, 6));
        joinBottomBar.setVisibility(View.GONE);
        btnJoinChat = new TextView(this);
        btnJoinChat.setTextSize(15);
        btnJoinChat.setTypeface(Typeface.DEFAULT_BOLD);
        btnJoinChat.setTextColor(0xFFFFFFFF);
        btnJoinChat.setGravity(Gravity.CENTER);
        btnJoinChat.setBackgroundColor(ThemeManager.getAccentColor(this));
        btnJoinChat.setPadding(ThemeManager.dp(this, 24), ThemeManager.dp(this, 10), ThemeManager.dp(this, 24), ThemeManager.dp(this, 10));
        btnJoinChat.setText("channel".equals(chatType) ? (Strings.isEn(this) ? "FOLLOW" : "ПОДПИСАТЬСЯ") : (Strings.isEn(this) ? "JOIN" : "ВСТУПИТЬ"));
        btnJoinChat.setOnClickListener(v -> performJoinChat());
        joinBottomBar.addView(btnJoinChat, new LinearLayout.LayoutParams(-1, -2));

        bottomBar.addView(normalFormBar);
        bottomBar.addView(channelBottomBar);
        bottomBar.addView(joinBottomBar);
        updateBottomJoinState();

        wmInputRow = new LinearLayout(this);
        wmInputRow.setOrientation(LinearLayout.HORIZONTAL);
        wmInputRow.setGravity(Gravity.END);
        wmInputRow.setBackgroundColor(Color.TRANSPARENT);
        wmInputRow.setPadding(ThemeManager.dp(this, 76), ThemeManager.dp(this, 4), 0, ThemeManager.dp(this, 4));
        wmInputRow.setVisibility(View.GONE);
        wmFooterWrap = new LinearLayout(this);
        wmFooterWrap.setOrientation(LinearLayout.VERTICAL);
        wmFooterWrap.setBackgroundColor(Color.TRANSPARENT);
        wmFooterWrap.addView(wmInputRow, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout bottomDock = new LinearLayout(this);
        bottomDockRef = bottomDock;
        bottomDock.setId(ThemeManager.genId());
        bottomDock.setOrientation(LinearLayout.VERTICAL);
        bottomBar.setMinimumHeight(ThemeManager.dp(this, 44));
        bottomDock.addView(bottomBar, new LinearLayout.LayoutParams(-1, -2));

        botKeyboardScroll = new android.widget.ScrollView(this) {
            @Override
            protected void onMeasure(int wSpec, int hSpec) {
                int maxH = ThemeManager.dp(ChatActivity.this, 200);
                super.onMeasure(wSpec, MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST));
            }
        };
        botKeyboardScroll.setBackgroundColor(ThemeManager.barColor(this));
        botKeyboardScroll.setVisibility(View.GONE);
        botKeyboardBox = new LinearLayout(this);
        botKeyboardBox.setOrientation(LinearLayout.VERTICAL);
        botKeyboardBox.setPadding(ThemeManager.dp(this, 6), ThemeManager.dp(this, 6), ThemeManager.dp(this, 6), ThemeManager.dp(this, 6));
        botKeyboardScroll.addView(botKeyboardBox);
        bottomDock.addView(botKeyboardScroll, new LinearLayout.LayoutParams(-1, -2));
        RelativeLayout.LayoutParams bblp = new RelativeLayout.LayoutParams(-1, -2);
        bblp.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
        root.addView(bottomDock, bblp);

        // 4. Панель ответа и панель поиска над нижней панелью
        replyBar = new LinearLayout(this);
        replyBar.setId(ThemeManager.genId());
        replyBar.setOrientation(LinearLayout.HORIZONTAL);
        replyBar.setBackgroundColor(ThemeManager.barColor(this));
        replyBar.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 6), ThemeManager.dp(this, 12), ThemeManager.dp(this, 6));
        replyBar.setVisibility(View.GONE);
        replyInfoTv = new TextView(this);
        replyInfoTv.setTextColor(ThemeManager.textColor(this));
        replyInfoTv.setTextSize(13);
        MetroGlyphView cancelReply = new MetroGlyphView(this, MetroGlyphView.Glyph.CLOSE, 0xFFFF4444, 1.8f);
        int crSz = ThemeManager.dp(this, 22);
        cancelReply.setOnClickListener(v -> cancelReplyOrEdit());
        replyBar.addView(replyInfoTv, new LinearLayout.LayoutParams(0, -2, 1f));
        replyBar.addView(cancelReply, new LinearLayout.LayoutParams(crSz, crSz));
        mentionPopup = new LinearLayout(this);
        mentionPopup.setOrientation(LinearLayout.VERTICAL);
        mentionPopup.setBackgroundColor(ThemeManager.barColor(this));
        mentionPopup.setVisibility(View.GONE);
        View mTopDiv = new View(this);
        mTopDiv.setBackgroundColor(ThemeManager.borderColor(this));
        mentionPopup.addView(mTopDiv, new LinearLayout.LayoutParams(-1, Math.max(1, ThemeManager.dp(this, 1))));
        final int maxMentionH = ThemeManager.dp(this, 165);
        android.widget.ScrollView mScroll = new android.widget.ScrollView(this) {
            @Override
            protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
                super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(maxMentionH, MeasureSpec.AT_MOST));
            }
        };
        mentionList = new LinearLayout(this);
        mentionList.setOrientation(LinearLayout.VERTICAL);
        mScroll.addView(mentionList);
        mentionPopup.addView(mScroll, new LinearLayout.LayoutParams(-1, -2));
        bottomDock.addView(mentionPopup, 0, new LinearLayout.LayoutParams(-1, -2));

        bottomDock.addView(replyBar, 0, new LinearLayout.LayoutParams(-1, -2));
        applyChatStyle();

        searchNavBar = new LinearLayout(this);
        searchNavBar.setId(ThemeManager.genId());
        searchNavBar.setOrientation(LinearLayout.HORIZONTAL);
        searchNavBar.setGravity(Gravity.CENTER_VERTICAL);
        searchNavBar.setBackgroundColor(ThemeManager.barColor(this));
        searchNavBar.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 4), ThemeManager.dp(this, 12), ThemeManager.dp(this, 4));
        searchNavBar.setVisibility(View.GONE);
        searchCountTv = new TextView(this);
        searchCountTv.setTextColor(ThemeManager.subTextColor(this));
        searchNavBar.addView(searchCountTv, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView bPrev = makeSmallNavBtn("▲", v -> stepSearch(-1));
        TextView bNext = makeSmallNavBtn("▼", v -> stepSearch(1));
        MetroGlyphView bExit = new MetroGlyphView(this, MetroGlyphView.Glyph.CLOSE, ThemeManager.textColor(this), 1.8f);
        int exSz = ThemeManager.dp(this, 24);
        bExit.setOnClickListener(v -> exitSearchMode());
        searchNavBar.addView(bPrev);
        searchNavBar.addView(bNext);
        searchNavBar.addView(bExit, new LinearLayout.LayoutParams(exSz, exSz));
        bottomDock.addView(searchNavBar, 0, new LinearLayout.LayoutParams(-1, -2));

        // Встроенная галерея ПОД строкой ввода (вертикальный скролл всех фото/видео + мультивыбор + ✓)
        attachMenu = new LinearLayout(this);
        attachMenu.setOrientation(LinearLayout.VERTICAL);
        attachMenu.setBackgroundColor(ThemeManager.barColor(this));
        attachMenu.setVisibility(View.GONE);

        android.widget.HorizontalScrollView galScroll = new android.widget.HorizontalScrollView(this);
        galScroll.setHorizontalScrollBarEnabled(false);
        galScroll.setFillViewport(true);
        LinearLayout galTop = new LinearLayout(this);
        galTop.setOrientation(LinearLayout.HORIZONTAL);
        galTop.setGravity(Gravity.CENTER_VERTICAL);
        galTop.setPadding(ThemeManager.dp(this, 4), ThemeManager.dp(this, 4), ThemeManager.dp(this, 4), ThemeManager.dp(this, 4));

        boolean enAttach = Strings.isEn(this);
        String[] attLabels = new String[]{
            enAttach ? "Media" : "Фото/Видео",
            Strings.get(this, "file"),
            enAttach ? "Location" : "Гео",
            enAttach ? "Contact" : "Контакт",
            enAttach ? "Poll" : "Опрос"
        };
        final TextView[] attBtns = new TextView[attLabels.length];
        final int selBgColor = ThemeManager.isLight(this) ? 0x22000000 : 0x2AFFFFFF;
        for (int ai = 0; ai < attLabels.length; ai++) {
            final int idx = ai;
            TextView attBtn = new TextView(this);
            attBtns[ai] = attBtn;
            attBtn.setText(attLabels[ai]);
            attBtn.setTextSize(12);
            attBtn.setSingleLine(true);
            attBtn.setTypeface(Typeface.DEFAULT_BOLD);
            attBtn.setGravity(Gravity.CENTER);
            attBtn.setIncludeFontPadding(false);
            attBtn.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 6), ThemeManager.dp(this, 8), ThemeManager.dp(this, 6));
            if (ai == 0) {
                attBtn.setTextColor(ThemeManager.textColor(this));
                attBtn.setBackgroundColor(selBgColor);
            } else {
                attBtn.setTextColor(ThemeManager.subTextColor(this));
                attBtn.setBackgroundColor(android.graphics.Color.TRANSPARENT);
            }
            attBtn.setOnClickListener(v -> {
                for (int j = 0; j < attBtns.length; j++) {
                    if (attBtns[j] == null) continue;
                    if (j == idx) {
                        attBtns[j].setTextColor(ThemeManager.textColor(this));
                        attBtns[j].setBackgroundColor(selBgColor);
                    } else {
                        attBtns[j].setTextColor(ThemeManager.subTextColor(this));
                        attBtns[j].setBackgroundColor(android.graphics.Color.TRANSPARENT);
                    }
                }
                if (idx == 0) {
                    if (inlineGalGrid != null) inlineGalGrid.smoothScrollToPosition(0);
                } else if (idx == 1) {
                    hideAttachMenu();
                    pickMediaType("*/*");
                } else if (idx == 2 || idx == 3) {
                    android.widget.Toast.makeText(this, enAttach ? "Coming soon" : "Скоро", android.widget.Toast.LENGTH_SHORT).show();
                } else if (idx == 4) {
                    hideAttachMenu();
                    showCreatePollDialog();
                }
            });
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-2, -2, 1f);
            if (ai < attLabels.length - 1) alp.rightMargin = ThemeManager.dp(this, 4);
            galTop.addView(attBtn, alp);
        }
        galScroll.addView(galTop, new android.widget.FrameLayout.LayoutParams(-1, -2));
        attachMenu.addView(galScroll, new LinearLayout.LayoutParams(-1, -2));

        android.widget.FrameLayout galFrame = new android.widget.FrameLayout(this);
        inlineGalGrid = new android.widget.GridView(this);
        inlineGalGrid.setNumColumns(3);
        inlineGalGrid.setHorizontalSpacing(ThemeManager.dp(this, 3));
        inlineGalGrid.setVerticalSpacing(ThemeManager.dp(this, 3));
        inlineGalAdapter = new android.widget.BaseAdapter() {
            @Override public int getCount() { return galPaths.size() + 1; }
            @Override public Object getItem(int p) { return p == 0 ? "CAMERA" : galPaths.get(p - 1); }
            @Override public long getItemId(int p) { return p; }
            @Override public int getViewTypeCount() { return 2; }
            @Override public int getItemViewType(int p) { return p == 0 ? 0 : 1; }
            @Override public View getView(int pos, View cv, ViewGroup parent) {
                int cellSz = getResources().getDisplayMetrics().widthPixels / 3 - ThemeManager.dp(ChatActivity.this, 2);
                if (pos == 0) {
                    LinearLayout camTile;
                    if (cv instanceof LinearLayout) {
                        camTile = (LinearLayout) cv;
                    } else {
                        camTile = new LinearLayout(ChatActivity.this);
                        camTile.setOrientation(LinearLayout.VERTICAL);
                        camTile.setGravity(Gravity.CENTER);
                        camTile.setLayoutParams(new android.widget.GridView.LayoutParams(cellSz, cellSz));
                        camTile.setBackgroundColor(ThemeManager.getAccentColor(ChatActivity.this));
                        MetroCircleButton camIcon = new MetroCircleButton(ChatActivity.this, MetroCircleButton.IconType.CAMERA);
                        camIcon.setFixedColor(0xFFFFFFFF);
                        camIcon.setClickable(false);
                        camIcon.setFocusable(false);
                        int ciSz = ThemeManager.dp(ChatActivity.this, 42);
                        camTile.addView(camIcon, new LinearLayout.LayoutParams(ciSz, ciSz));
                        TextView camLbl = new TextView(ChatActivity.this);
                        camLbl.setText(Strings.get(ChatActivity.this, "camera"));
                        camLbl.setTextSize(11);
                        camLbl.setTypeface(Typeface.DEFAULT_BOLD);
                        camLbl.setTextColor(0xFFFFFFFF);
                        camLbl.setGravity(Gravity.CENTER);
                        camLbl.setPadding(0, ThemeManager.dp(ChatActivity.this, 4), 0, 0);
                        camTile.addView(camLbl);
                    }
                    camTile.setBackgroundColor(ThemeManager.getAccentColor(ChatActivity.this));
                    return camTile;
                }
                final int gPos = pos - 1;
                android.widget.FrameLayout cell;
                ImageView iv;
                TextView vb, nb;
                if (cv == null || !(cv instanceof android.widget.FrameLayout)) {
                    cell = new android.widget.FrameLayout(ChatActivity.this);
                    cell.setLayoutParams(new android.widget.GridView.LayoutParams(cellSz, cellSz));
                    iv = new ImageView(ChatActivity.this);
                    iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    cell.addView(iv, new android.widget.FrameLayout.LayoutParams(-1, -1));

                    vb = new TextView(ChatActivity.this);
                    vb.setText(Strings.get(ChatActivity.this, "video_badge"));
                    vb.setTextSize(9.5f);
                    vb.setTextColor(0xFFFFFFFF);
                    vb.setBackgroundColor(0x99000000);
                    vb.setPadding(4, 2, 4, 2);
                    android.widget.FrameLayout.LayoutParams vlp = new android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START);
                    vlp.setMargins(4, 0, 0, 4);
                    cell.addView(vb, vlp);

                    nb = new TextView(ChatActivity.this);
                    nb.setTextSize(11.5f);
                    nb.setTextColor(0xFFFFFFFF);
                    nb.setGravity(Gravity.CENTER);
                    int bSz = ThemeManager.dp(ChatActivity.this, 22);
                    android.widget.FrameLayout.LayoutParams nlp = new android.widget.FrameLayout.LayoutParams(bSz, bSz, Gravity.TOP | Gravity.END);
                    nlp.setMargins(0, 4, 4, 0);
                    cell.addView(nb, nlp);
                } else {
                    cell = (android.widget.FrameLayout) cv;
                    iv = (ImageView) cell.getChildAt(0);
                    vb = (TextView) cell.getChildAt(1);
                    nb = (TextView) cell.getChildAt(2);
                }
                final String p = galPaths.get(gPos);
                final boolean isV = galIsVid.get(gPos);
                vb.setVisibility(isV ? View.VISIBLE : View.GONE);
                int sIdx = galSelectedIdx.indexOf(gPos);
                if (sIdx >= 0) {
                    nb.setText(String.valueOf(sIdx + 1));
                    nb.setBackgroundColor(ThemeManager.getAccentColor(ChatActivity.this));
                } else {
                    nb.setText("");
                    nb.setBackgroundColor(0x55000000);
                }
                iv.setTag(p);
                android.graphics.Bitmap cached = galThumbs.get(p);
                if (cached != null) {
                    iv.setImageBitmap(cached);
                } else {
                    iv.setImageBitmap(null);
                    iv.setBackgroundColor(ThemeManager.bgColor(ChatActivity.this));
                    galPool.execute(() -> {
                        android.graphics.Bitmap b = null;
                        try {
                            if (isV) {
                                b = android.media.ThumbnailUtils.createVideoThumbnail(p, android.provider.MediaStore.Images.Thumbnails.MINI_KIND);
                            } else {
                                b = GalleryPickerActivity.decodeOrientedThumb(p, 4);
                            }
                        } catch (Exception ignored) {}
                        if (b != null) {
                            galThumbs.put(p, b);
                            final android.graphics.Bitmap fb = b;
                            iv.post(() -> { if (p.equals(iv.getTag())) iv.setImageBitmap(fb); });
                        }
                    });
                }
                return cell;
            }
        };
        inlineGalGrid.setAdapter(inlineGalAdapter);
        inlineGalGrid.setOnItemClickListener((p, v, pos, id) -> {
            if (pos == 0) {
                openCameraCapture();
                return;
            }
            int gPos = pos - 1;
            if (galSelectedIdx.contains(Integer.valueOf(gPos))) galSelectedIdx.remove(Integer.valueOf(gPos));
            else galSelectedIdx.add(gPos);
            inlineGalDoneBtn.setVisibility(galSelectedIdx.isEmpty() ? View.GONE : View.VISIBLE);
            inlineGalAdapter.notifyDataSetChanged();
        });
        galFrame.addView(inlineGalGrid, new android.widget.FrameLayout.LayoutParams(-1, -1));

        inlineGalDoneBtn = new android.widget.FrameLayout(this);
        inlineGalDoneBtn.setBackgroundColor(ThemeManager.getAccentColor(this));
        MetroGlyphView igChk = new MetroGlyphView(this, MetroGlyphView.Glyph.CHECK, 0xFFFFFFFF, 2.3f);
        int igcSz = ThemeManager.dp(this, 24);
        inlineGalDoneBtn.addView(igChk, new android.widget.FrameLayout.LayoutParams(igcSz, igcSz, Gravity.CENTER));
        inlineGalDoneBtn.setVisibility(View.GONE);
        inlineGalDoneBtn.setOnClickListener(v -> openSelectedPreview());
        int gdSz = ThemeManager.dp(this, 48);
        android.widget.FrameLayout.LayoutParams gdlp = new android.widget.FrameLayout.LayoutParams(gdSz, gdSz, Gravity.BOTTOM | Gravity.END);
        gdlp.setMargins(0, 0, ThemeManager.dp(this, 12), ThemeManager.dp(this, 12));
        galFrame.addView(inlineGalDoneBtn, gdlp);

        attachMenu.addView(galFrame, new LinearLayout.LayoutParams(-1, 0, 1f));
        bottomDock.addView(attachMenu, new LinearLayout.LayoutParams(-1, lastKeyboardHeight));

        // Панель смайлов и стикеров
        emojiPanel = new LinearLayout(this);
        emojiPanel.setId(ThemeManager.genId());
        emojiPanel.setOrientation(LinearLayout.VERTICAL);
        emojiPanel.setBackgroundColor(ThemeManager.barColor(this));
        emojiPanel.setElevation(ThemeManager.dp(this, 8));
        emojiPanel.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 6), ThemeManager.dp(this, 8), ThemeManager.dp(this, 8));
        emojiPanel.setVisibility(View.GONE);

        LinearLayout esTabs = new LinearLayout(this);
        esTabs.setOrientation(LinearLayout.HORIZONTAL);
        tabEmojiBtn = new TextView(this);
        tabEmojiBtn.setText(Strings.get(this, "emoji_tab"));
        tabEmojiBtn.setTextSize(13);
        tabEmojiBtn.setTypeface(Typeface.DEFAULT_BOLD);
        tabEmojiBtn.setTextColor(ThemeManager.getAccentColor(this));
        tabEmojiBtn.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 6), ThemeManager.dp(this, 16), ThemeManager.dp(this, 6));
        tabEmojiBtn.setOnClickListener(v -> showEmojiSubTab(true));

        tabStickerBtn = new TextView(this);
        tabStickerBtn.setText(Strings.get(this, "stickers_tab"));
        tabStickerBtn.setTextSize(13);
        tabStickerBtn.setTextColor(ThemeManager.subTextColor(this));
        tabStickerBtn.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 6), ThemeManager.dp(this, 16), ThemeManager.dp(this, 6));
        tabStickerBtn.setOnClickListener(v -> showEmojiSubTab(false));

        esTabs.addView(tabEmojiBtn);
        esTabs.addView(tabStickerBtn);
        emojiPanel.addView(esTabs);

        emojiGridBox = new LinearLayout(this);
        emojiGridBox.setOrientation(LinearLayout.VERTICAL);

        android.widget.HorizontalScrollView ecScroll = new android.widget.HorizontalScrollView(this);
        ecScroll.setHorizontalScrollBarEnabled(false);
        emojiCatRow = new LinearLayout(this);
        emojiCatRow.setOrientation(LinearLayout.HORIZONTAL);
        ecScroll.addView(emojiCatRow);
        emojiGridBox.addView(ecScroll);

        emojiStatusTv = new TextView(this);
        emojiStatusTv.setTextSize(13);
        emojiStatusTv.setTextColor(ThemeManager.subTextColor(this));
        emojiStatusTv.setGravity(Gravity.CENTER);
        emojiStatusTv.setPadding(0, ThemeManager.dp(this, 16), 0, ThemeManager.dp(this, 8));
        emojiStatusTv.setVisibility(View.GONE);
        emojiGridBox.addView(emojiStatusTv);

        boolean tabMode = ThemeManager.isTablet(this);
        int emCols = isEmbedded ? 11 : (tabMode ? 10 : 7);
        emojiGridView = new android.widget.GridView(this);
        emojiGridView.setNumColumns(emCols);
        emojiGridView.setStretchMode(android.widget.GridView.STRETCH_COLUMN_WIDTH);
        emojiGridView.setHorizontalSpacing(ThemeManager.dp(this, 2));
        emojiGridView.setVerticalSpacing(ThemeManager.dp(this, 2));
        emojiGridView.setCacheColorHint(Color.TRANSPARENT);
        emojiGridView.setSelector(android.R.color.transparent);
        final int emCellSz = ThemeManager.dp(this, tabMode ? 34 : 38);
        emojiGridAdapter = new android.widget.BaseAdapter() {
            @Override public int getCount() { return emojiAdapterData.size(); }
            @Override public Object getItem(int pos) { return emojiAdapterData.get(pos); }
            @Override public long getItemId(int pos) { return pos; }
            @Override public View getView(int pos, View cv, ViewGroup parent) {
                android.widget.FrameLayout cell;
                ImageView iv;
                TextView tv;
                if (cv instanceof android.widget.FrameLayout && ((android.widget.FrameLayout) cv).getChildCount() >= 2) {
                    cell = (android.widget.FrameLayout) cv;
                    tv = (TextView) cell.getChildAt(0);
                    iv = (ImageView) cell.getChildAt(1);
                } else {
                    cell = new android.widget.FrameLayout(ChatActivity.this);
                    cell.setLayoutParams(new android.widget.AbsListView.LayoutParams(-1, emCellSz));
                    tv = new TextView(ChatActivity.this);
                    tv.setGravity(Gravity.CENTER);
                    tv.setTextSize(21f);
                    tv.setTextColor(ThemeManager.textColor(ChatActivity.this));
                    cell.addView(tv, new android.widget.FrameLayout.LayoutParams(-1, -1));
                    iv = new ImageView(ChatActivity.this);
                    iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    int pad = ThemeManager.dp(ChatActivity.this, 4);
                    iv.setPadding(pad, pad, pad, pad);
                    cell.addView(iv, new android.widget.FrameLayout.LayoutParams(-1, -1));
                }
                JSONObject it = emojiAdapterData.get(pos);
                final String em = it.optString("emoji", "");
                String rawTh = it.optString("thumb", "");
                boolean rawTgs = it.optBoolean("tgs", false);
                if (!em.isEmpty() && rawTh.startsWith("https://")) {
                    String mapped = tgEmojiMap.get(em);
                    if (mapped == null) mapped = tgEmojiMap.get(em.replace("\uFE0F", "").trim());
                    if (mapped != null && !mapped.isEmpty()) {
                        if (mapped.startsWith("tgs:")) {
                            rawTh = mapped.substring(4);
                            rawTgs = true;
                        } else {
                            rawTh = mapped;
                            rawTgs = false;
                        }
                    }
                }
                final String th = rawTh;
                final boolean isTgs = rawTgs;
                tv.setText(em);
                tv.setVisibility(View.GONE);
                if (!th.equals(iv.getTag())) {
                    iv.setImageBitmap(null);
                    iv.setTag(th);
                }
                if (!th.isEmpty()) {
                    if (isTgs) {
                        android.graphics.Bitmap cached = com.metrogram.app.util.DiskCacheManager.get(ChatActivity.this).getMem("tgs_frame_" + th);
                        if (cached != null) {
                            iv.setImageBitmap(cached);
                            tv.setVisibility(View.GONE);
                        } else {
                            ApiClient.downloadToCache(ChatActivity.this, th, ".tgs", f -> {
                                if (f == null || !f.exists()) return;
                                TGS_POOL.execute(() -> {
                                    try (java.util.zip.GZIPInputStream gz = new java.util.zip.GZIPInputStream(new java.io.FileInputStream(f))) {
                                        com.airbnb.lottie.LottieResult<com.airbnb.lottie.LottieComposition> lr =
                                            com.airbnb.lottie.LottieCompositionFactory.fromJsonInputStreamSync(gz, th);
                                        if (lr != null && lr.getValue() != null) {
                                            com.airbnb.lottie.LottieDrawable ld = new com.airbnb.lottie.LottieDrawable();
                                            ld.setComposition(lr.getValue());
                                            int sz = 96;
                                            ld.setBounds(0, 0, sz, sz);
                                            android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(sz, sz, android.graphics.Bitmap.Config.ARGB_8888);
                                            android.graphics.Canvas c = new android.graphics.Canvas(bmp);
                                            ld.draw(c);
                                            com.metrogram.app.util.DiskCacheManager.get(ChatActivity.this).putMem("tgs_frame_" + th, bmp);
                                            runOnUiThread(() -> {
                                                if (th.equals(iv.getTag())) {
                                                    iv.setImageBitmap(bmp);
                                                    tv.setVisibility(View.GONE);
                                                }
                                            });
                                        }
                                    } catch (Throwable ignored) {}
                                });
                            });
                        }
                    } else {
                        ApiClient.loadImage(ChatActivity.this, th, true, bmp -> {
                            if (!th.equals(iv.getTag())) return;
                            if (bmp != null) {
                                iv.setImageBitmap(bmp);
                                tv.setVisibility(View.GONE);
                            } else if (th.contains("-fe0f")) {
                                final String fb = th.replace("-fe0f", "");
                                ApiClient.loadImage(ChatActivity.this, fb, true, bmp2 -> {
                                    if (!th.equals(iv.getTag())) return;
                                    if (bmp2 != null) {
                                        iv.setImageBitmap(bmp2);
                                        tv.setVisibility(View.GONE);
                                    } else if (android.os.Build.VERSION.SDK_INT >= 23 && !em.isEmpty() && tv.getPaint().hasGlyph(em)) {
                                        tv.setVisibility(View.VISIBLE);
                                    }
                                });
                            } else if (android.os.Build.VERSION.SDK_INT >= 23 && !em.isEmpty() && tv.getPaint().hasGlyph(em)) {
                                tv.setVisibility(View.VISIBLE);
                            }
                        });
                    }
                }
                return cell;
            }
        };
        emojiGridView.setAdapter(emojiGridAdapter);
        emojiGridView.setOnItemClickListener((parent, view, pos, id) -> {
            if (pos >= 0 && pos < emojiAdapterData.size()) {
                String em = emojiAdapterData.get(pos).optString("emoji", "");
                if (!em.isEmpty()) {
                    msgInput.append(em);
                    com.metrogram.app.util.AppleEmojiCatalog.addRecent(ChatActivity.this, em);
                }
            }
        });
        emojiGridView.setClipToPadding(false);
        emojiGridView.setPadding(0, 0, 0, ThemeManager.dp(this, 44));

        android.widget.FrameLayout emojiGridWrap = new android.widget.FrameLayout(this);
        emojiGridWrap.addView(emojiGridView, new android.widget.FrameLayout.LayoutParams(-1, -1));

        android.widget.FrameLayout emojiBsWrap = new android.widget.FrameLayout(this);
        emojiBsWrap.setBackgroundColor(ThemeManager.isLight(this) ? 0xE6E6E6E6 : 0xE6262626);
        if (android.os.Build.VERSION.SDK_INT >= 21) emojiBsWrap.setElevation(ThemeManager.dp(this, 4));
        MetroGlyphView emojiBsBtn = new MetroGlyphView(this, MetroGlyphView.Glyph.BACKSPACE, ThemeManager.textColor(this), 1.8f);
        int bsPad = ThemeManager.dp(this, 8);
        emojiBsBtn.setPadding(bsPad, bsPad, bsPad, bsPad);
        emojiBsWrap.addView(emojiBsBtn, new android.widget.FrameLayout.LayoutParams(-1, -1));
        emojiBsWrap.setOnClickListener(v -> {
            if (msgInput != null) {
                if (msgInput.getSelectionStart() < 0) msgInput.setSelection(msgInput.getText().length());
                msgInput.dispatchKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_DEL));
                msgInput.dispatchKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_DEL));
            }
        });
        android.widget.FrameLayout.LayoutParams bsLp = new android.widget.FrameLayout.LayoutParams(
            ThemeManager.dp(this, 46), ThemeManager.dp(this, 40), Gravity.BOTTOM | Gravity.RIGHT);
        bsLp.setMargins(0, 0, ThemeManager.dp(this, 4), ThemeManager.dp(this, 4));
        emojiGridWrap.addView(emojiBsWrap, bsLp);
        emojiGridBox.addView(emojiGridWrap, new LinearLayout.LayoutParams(-1, 0, 1f));
        initEmojiCategories();
        emojiPanel.addView(emojiGridBox, new LinearLayout.LayoutParams(-1, 0, 1f));

        stickerGridBox = new LinearLayout(this);
        stickerGridBox.setOrientation(LinearLayout.VERTICAL);
        stickerGridBox.setVisibility(View.GONE);

        android.widget.HorizontalScrollView scScroll = new android.widget.HorizontalScrollView(this);
        scScroll.setHorizontalScrollBarEnabled(false);
        stickerCatRow = new LinearLayout(this);
        stickerCatRow.setOrientation(LinearLayout.HORIZONTAL);
        scScroll.addView(stickerCatRow);
        stickerGridBox.addView(scScroll);

        stickerPackTitleTv = new TextView(this);
        stickerPackTitleTv.setTextSize(12);
        stickerPackTitleTv.setTypeface(Typeface.DEFAULT_BOLD);
        stickerPackTitleTv.setTextColor(ThemeManager.subTextColor(this));
        stickerPackTitleTv.setSingleLine(true);
        stickerPackTitleTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        stickerPackTitleTv.setPadding(ThemeManager.dp(this, 6), ThemeManager.dp(this, 4), ThemeManager.dp(this, 6), ThemeManager.dp(this, 4));
        stickerPackTitleTv.setVisibility(View.GONE);
        stickerGridBox.addView(stickerPackTitleTv);

        stickerStatusTv = new TextView(this);
        stickerStatusTv.setTextSize(13);
        stickerStatusTv.setTextColor(ThemeManager.subTextColor(this));
        stickerStatusTv.setGravity(Gravity.CENTER);
        stickerStatusTv.setPadding(0, ThemeManager.dp(this, 16), 0, ThemeManager.dp(this, 8));
        stickerStatusTv.setVisibility(View.GONE);
        stickerGridBox.addView(stickerStatusTv);

        int stCols = isEmbedded ? 7 : (tabMode ? 6 : 4);
        stickerGridView = new android.widget.GridView(this);
        stickerGridView.setNumColumns(stCols);
        stickerGridView.setStretchMode(android.widget.GridView.STRETCH_COLUMN_WIDTH);
        stickerGridView.setHorizontalSpacing(ThemeManager.dp(this, 3));
        stickerGridView.setVerticalSpacing(ThemeManager.dp(this, 3));
        stickerGridView.setCacheColorHint(Color.TRANSPARENT);
        stickerGridView.setSelector(android.R.color.transparent);
        final int stCellSz = ThemeManager.dp(this, tabMode ? 58 : 68);
        stickerGridAdapter = new android.widget.BaseAdapter() {
            @Override public int getCount() { return stickerAdapterData.size(); }
            @Override public Object getItem(int pos) { return stickerAdapterData.get(pos); }
            @Override public long getItemId(int pos) { return pos; }
            @Override public View getView(int pos, View cv, ViewGroup parent) {
                ImageView siv = (cv instanceof ImageView) ? (ImageView) cv : new ImageView(ChatActivity.this);
                if (cv == null) {
                    siv.setLayoutParams(new android.widget.AbsListView.LayoutParams(-1, stCellSz));
                    siv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    int pad = ThemeManager.dp(ChatActivity.this, 3);
                    siv.setPadding(pad, pad, pad, pad);
                }
                String[] pair = stickerAdapterData.get(pos);
                final String thumbUrl = pair[0];
                if (!thumbUrl.equals(siv.getTag())) {
                    siv.setImageBitmap(null);
                    siv.setTag(thumbUrl);
                }
                ApiClient.loadImage(ChatActivity.this, thumbUrl, true, bmp -> {
                    if (bmp != null && thumbUrl.equals(siv.getTag())) siv.setImageBitmap(bmp);
                });
                return siv;
            }
        };
        stickerGridView.setAdapter(stickerGridAdapter);
        stickerGridView.setOnItemClickListener((parent, view, pos, id) -> {
            if (stickerDragPreview || pos < 0 || pos >= stickerAdapterData.size()) return;
            String docId = stickerAdapterData.get(pos)[1];
            hideEmojiPanel();
            ApiClient.getJson(this, "/send_sticker?id=" + ApiClient.enc(chatId) + "&thread_id=" + ApiClient.enc(activeThreadId) + "&doc_id=" + ApiClient.enc(docId),
                (sc, sj, se) -> fetchMessages(true));
        });
        stickerGridView.setOnItemLongClickListener((parent, view, pos, id) -> {
            if (pos < 0 || pos >= stickerAdapterData.size()) return false;
            view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
            stickerDragPreview = true;
            stickerGridView.requestDisallowInterceptTouchEvent(true);
            showStickerPreviewAt(stickerAdapterData.get(pos)[0]);
            return true;
        });
        stickerGridView.setOnTouchListener((v, ev) -> {
            if (!stickerDragPreview) return false;
            int act = ev.getActionMasked();
            if (act == MotionEvent.ACTION_MOVE) {
                int pIdx = stickerGridView.pointToPosition((int) ev.getX(), (int) ev.getY());
                if (pIdx >= 0 && pIdx < stickerAdapterData.size()) {
                    showStickerPreviewAt(stickerAdapterData.get(pIdx)[0]);
                }
                return true;
            } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                hideStickerPreview();
                return true;
            }
            return false;
        });
        stickerGridBox.addView(stickerGridView, new LinearLayout.LayoutParams(-1, 0, 1f));
        emojiPanel.addView(stickerGridBox, new LinearLayout.LayoutParams(-1, 0, 1f));

        bottomDock.addView(emojiPanel, new LinearLayout.LayoutParams(-1, lastKeyboardHeight));

        stickerPackSheet = new LinearLayout(this);
        stickerPackSheet.setOrientation(LinearLayout.VERTICAL);
        stickerPackSheet.setVisibility(View.GONE);
        if (android.os.Build.VERSION.SDK_INT >= 21) stickerPackSheet.setElevation(ThemeManager.dp(this, 8));
        bottomDock.addView(stickerPackSheet, new LinearLayout.LayoutParams(-1, -2));

        // 5. Лента сообщений ListView
        listView = new ListView(this);
        listView.setDivider(null);
        listView.setDividerHeight(0);
        listView.setCacheColorHint(Color.TRANSPARENT);
        listView.setSelector(android.R.color.transparent);
        listView.setItemsCanFocus(true);
        listView.setFocusable(false);
        listView.setFocusableInTouchMode(false);
        listView.setDescendantFocusability(ViewGroup.FOCUS_BEFORE_DESCENDANTS);
        listView.setTranscriptMode(AbsListView.TRANSCRIPT_MODE_DISABLED);
        listView.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 8), ThemeManager.dp(this, 8), ThemeManager.dp(this, 8));
        listView.setClipToPadding(false);
        if (wmFooterWrap != null) {
            listView.addFooterView(wmFooterWrap, null, false);
        }
        adapter = new MessageAdapter();
        listView.setAdapter(adapter);
        listView.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (ThemeManager.isWindowsMobileChatStyle(ChatActivity.this)
                    && ob > 0 && (ob - b) > ThemeManager.dp(ChatActivity.this, 100)
                    && msgInput != null && msgInput.getVisibility() == View.VISIBLE && msgInput.hasFocus()) {
                listView.post(() -> {
                    if (msgInput != null) {
                        if (!msgInput.hasFocus()) msgInput.requestFocus();
                        int last = Math.max(0, listView.getCount() - 1);
                        listView.setSelection(last);
                    }
                });
            }
        });
        listView.setVisibility(View.INVISIBLE);
        listView.setOnScrollListener(new AbsListView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(AbsListView view, int scrollState) {
                if (scrollState == AbsListView.OnScrollListener.SCROLL_STATE_TOUCH_SCROLL) { userScrolled = true; }
            }
            @Override
            public void onScroll(AbsListView view, int firstVisible, int visibleCount, int totalCount) {
                boolean nearBottom = (totalCount == 0) || (firstVisible + visibleCount >= totalCount - 1);
                if (nearBottom) userScrolled = false;
                setScrollDownVisible(!nearBottom);
                if (userScrolled && firstVisible <= 1 && totalCount > 0 && !loadingOlder && hasMoreOlder) {
                    loadOlderHistory();
                }
            }
        });

        RelativeLayout.LayoutParams lvlp = new RelativeLayout.LayoutParams(-1, -1);
        lvlp.addRule(RelativeLayout.BELOW, topBannerSlot.getId());
        lvlp.addRule(RelativeLayout.ABOVE, bottomDock.getId());
        listView.setClipChildren(true);
        listView.setClipToPadding(true);
        root.addView(listView, lvlp);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            float topElev = ThemeManager.dp(this, 6);
            topBar.setElevation(topElev);
            forumTopicsBar.setElevation(topElev);
            topBannerSlot.setElevation(topElev);
        }
        topBannerSlot.bringToFront();
        forumTopicsBar.bringToFront();
        topBar.bringToFront();

        // 6. Плавающие кнопки ↓ и @ (выезжают из-под серой панели)
        int fSz = ThemeManager.dp(this, 38);
        btnScrollDown = new MetroCircleButton(this, MetroCircleButton.IconType.SCROLL_BOTTOM);
        btnScrollDown.setVisibility(View.INVISIBLE);
        btnScrollDown.setOnClickListener(v -> {
            if (!messages.isEmpty()) listView.smoothScrollToPosition(messages.size() - 1);
        });
        RelativeLayout.LayoutParams sdl = new RelativeLayout.LayoutParams(fSz, fSz);
        sdl.addRule(RelativeLayout.ALIGN_PARENT_RIGHT);
        sdl.addRule(RelativeLayout.ABOVE, bottomDock.getId());
        sdl.rightMargin = ThemeManager.dp(this, 14);
        sdl.bottomMargin = ThemeManager.dp(this, 10);
        root.addView(btnScrollDown, sdl);

        btnMentions = new MetroCircleButton(this, MetroCircleButton.IconType.MENTIONS);
        btnMentions.setVisibility(View.INVISIBLE);
        btnMentions.setOnClickListener(v -> jumpToNextMention());
        RelativeLayout.LayoutParams mnl = new RelativeLayout.LayoutParams(fSz, fSz);
        mnl.addRule(RelativeLayout.ALIGN_PARENT_RIGHT);
        mnl.addRule(RelativeLayout.ABOVE, bottomDock.getId());
        mnl.rightMargin = ThemeManager.dp(this, 14);
        mnl.bottomMargin = ThemeManager.dp(this, 10);
        root.addView(btnMentions, mnl);

        videoNoteOverlay = new android.widget.FrameLayout(this);
        videoNoteOverlay.setBackgroundColor(0x88000000);
        videoNoteOverlay.setVisibility(View.GONE);
        final int vnSz = ThemeManager.dp(this, 230);
        final int ringSz = vnSz + ThemeManager.dp(this, 26);
        vnRingView = new View(this) {
            private final android.graphics.Paint trackP = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            private final android.graphics.Paint arcP = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            private final android.graphics.Paint glowP = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            private final android.graphics.RectF oval = new android.graphics.RectF();
            @Override
            protected void onDraw(android.graphics.Canvas c) {
                super.onDraw(c);
                float cx = getWidth() / 2f, cy = getHeight() / 2f;
                float baseR = vnSz / 2f + ThemeManager.dp(ChatActivity.this, 5);
                int acc = ThemeManager.getAccentColor(ChatActivity.this);
                glowP.setStyle(android.graphics.Paint.Style.STROKE);
                glowP.setStrokeWidth(ThemeManager.dp(ChatActivity.this, 2.5f + 5f * vnPulseAmp));
                glowP.setColor((acc & 0x00FFFFFF) | 0x55000000);
                c.drawCircle(cx, cy, baseR + ThemeManager.dp(ChatActivity.this, 3f + 5f * vnPulseAmp), glowP);

                trackP.setStyle(android.graphics.Paint.Style.STROKE);
                trackP.setStrokeWidth(ThemeManager.dp(ChatActivity.this, 3.5f));
                trackP.setColor(0x44FFFFFF);
                c.drawCircle(cx, cy, baseR, trackP);

                float elapsed = Math.min(60000f, Math.max(0f, System.currentTimeMillis() - recStartMs));
                float sweep = (elapsed / 60000f) * 360f;
                arcP.setStyle(android.graphics.Paint.Style.STROKE);
                arcP.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                arcP.setStrokeWidth(ThemeManager.dp(ChatActivity.this, 4f));
                arcP.setColor(acc);
                oval.set(cx - baseR, cy - baseR, cx + baseR, cy + baseR);
                c.drawArc(oval, -90f, sweep, false, arcP);
            }
        };
        videoNoteOverlay.addView(vnRingView, new android.widget.FrameLayout.LayoutParams(ringSz, ringSz, Gravity.CENTER));

        vnCircle = new android.widget.FrameLayout(this);
        vnCircle.setBackgroundColor(0xFF000000);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            vnCircle.setClipToOutline(true);
            vnCircle.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override
                public void getOutline(View view, android.graphics.Outline outline) {
                    outline.setOval(0, 0, view.getWidth(), view.getHeight());
                }
            });
        }
        videoNotePreview = new android.view.TextureView(this);
        vnCircle.addView(videoNotePreview, new android.widget.FrameLayout.LayoutParams(-1, -1));
        videoNoteOverlay.addView(vnCircle, new android.widget.FrameLayout.LayoutParams(vnSz, vnSz, Gravity.CENTER));

        flipCamBtn = new MetroCircleButton(this, MetroCircleButton.IconType.FLIP_CAM);
        flipCamBtn.setFixedColor(0xFFFFFFFF);
        int flSz = ThemeManager.dp(this, 44);
        android.widget.FrameLayout.LayoutParams flLp = new android.widget.FrameLayout.LayoutParams(flSz, flSz, Gravity.BOTTOM | Gravity.END);
        flLp.setMargins(0, 0, ThemeManager.dp(this, 20), ThemeManager.dp(this, 20));
        flipCamBtn.setOnClickListener(v -> flipVideoNoteCamera());
        videoNoteOverlay.addView(flipCamBtn, flLp);
        RelativeLayout.LayoutParams vnoLp = new RelativeLayout.LayoutParams(-1, -1);
        vnoLp.addRule(RelativeLayout.ABOVE, bottomDock.getId());
        root.addView(videoNoteOverlay, vnoLp);

        stickerPreviewOverlay = new android.widget.FrameLayout(this);
        stickerPreviewOverlay.setBackgroundColor(0xDD111111);
        stickerPreviewOverlay.setVisibility(View.GONE);
        int spSz = ThemeManager.dp(this, 190);
        stickerPreviewImg = new ImageView(this);
        stickerPreviewImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
        stickerPreviewOverlay.addView(stickerPreviewImg, new android.widget.FrameLayout.LayoutParams(spSz, spSz, Gravity.CENTER));
        RelativeLayout.LayoutParams splp = new RelativeLayout.LayoutParams(ThemeManager.dp(this, 220), ThemeManager.dp(this, 220));
        splp.addRule(RelativeLayout.CENTER_IN_PARENT);
        root.addView(stickerPreviewOverlay, splp);

        chatLoader = new Win10DotsLoaderView(this);
        RelativeLayout.LayoutParams cldlp = new RelativeLayout.LayoutParams(ThemeManager.dp(this, 36), ThemeManager.dp(this, 36));
        cldlp.addRule(RelativeLayout.CENTER_IN_PARENT);
        root.addView(chatLoader, cldlp);
        setContentView(root);
    }

    private TextView makeSmallNavBtn(String t, View.OnClickListener l) {
        TextView b = new TextView(this);
        b.setText(t);
        b.setTextColor(ThemeManager.textColor(this));
        b.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 4), ThemeManager.dp(this, 10), ThemeManager.dp(this, 4));
        b.setOnClickListener(l);
        return b;
    }

    private void setScrollDownVisible(boolean vis) {
        if (vis == scrollDownVisible) return;
        scrollDownVisible = vis;
        if (vis) {
            btnScrollDown.setVisibility(View.VISIBLE);
            btnScrollDown.setTranslationY(ThemeManager.dp(this, 50));
            btnScrollDown.setAlpha(0f);
            btnScrollDown.animate().translationY(0).alpha(1f).setDuration(220).start();
        } else {
            btnScrollDown.animate().translationY(ThemeManager.dp(this, 50)).alpha(0f).setDuration(180)
                .withEndAction(() -> btnScrollDown.setVisibility(View.INVISIBLE)).start();
        }
        updateMentionsPosition();
    }

    private void updateMentionsPosition() {
        if (unreadMentions.isEmpty()) {
            btnMentions.setVisibility(View.INVISIBLE);
            return;
        }
        btnMentions.setVisibility(View.VISIBLE);
        btnMentions.setBadgeText(String.valueOf(unreadMentions.size()));
        float targetY = scrollDownVisible ? -ThemeManager.dp(this, 46) : 0f;
        btnMentions.animate().translationY(targetY).alpha(1f).setDuration(220).start();
    }

    private View makeAttachTile(String label, String mime, View.OnClickListener l) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(ThemeManager.sp(ChatActivity.this, 15));
        tv.setGravity(Gravity.CENTER);
        tv.setTextColor(0xFFFFFFFF);
        tv.setBackgroundColor(ThemeManager.getAccentColor(this));
        tv.setPadding(0, ThemeManager.dp(this, 12), 0, ThemeManager.dp(this, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.leftMargin = ThemeManager.dp(this, 4);
        lp.rightMargin = ThemeManager.dp(this, 4);
        tv.setLayoutParams(lp);
        tv.setOnClickListener(l);
        return tv;
    }

    private void pickMediaType(String mime) {
        Intent it = new Intent(Intent.ACTION_GET_CONTENT);
        it.setType(mime);
        startActivityForResult(Intent.createChooser(it, (Strings.isEn(this) ? "Select" : "Выбрать")), REQ_PICK_MEDIA);
    }

    private void attachKeyboardHeightWatcher() {
        final View decor = getWindow() != null ? getWindow().getDecorView() : null;
        if (decor == null) return;
        decor.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
            android.graphics.Rect r = new android.graphics.Rect();
            decor.getWindowVisibleDisplayFrame(r);
            int rootH = decor.getHeight();
            int diff = rootH - r.bottom;
            if (rootH > 0 && diff > rootH * 0.15f && diff != lastKeyboardHeight) {
                lastKeyboardHeight = diff;
                getSharedPreferences("metrogram_prefs", MODE_PRIVATE).edit().putInt("kb_height", diff).apply();
                applyPanelHeights();
            }
        });
    }

    private void applyPanelHeights() {
        if (emojiPanel != null && emojiPanel.getLayoutParams() != null) {
            emojiPanel.getLayoutParams().height = lastKeyboardHeight;
            emojiPanel.requestLayout();
        }
        if (attachMenu != null && attachMenu.getLayoutParams() != null) {
            attachMenu.getLayoutParams().height = lastKeyboardHeight;
            attachMenu.requestLayout();
        }
    }

    private void setSoftInputAdjustNothing(boolean nothing) {
        try {
            if (getWindow() != null) {
                getWindow().setSoftInputMode(nothing
                    ? android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
                    : android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            }
        } catch (Exception ignored) {}
    }

    private void runAfterKeyboardHidden(final Runnable action) {
        final View decor = getWindow() != null ? getWindow().getDecorView() : null;
        if (decor == null) { action.run(); return; }
        android.graphics.Rect r = new android.graphics.Rect();
        decor.getWindowVisibleDisplayFrame(r);
        int rootH = decor.getHeight();
        if (rootH <= 0 || (rootH - r.bottom) <= rootH * 0.12f) {
            setSoftInputAdjustNothing(false);
            action.run();
            return;
        }
        setSoftInputAdjustNothing(true);
        action.run();
        hideKeyboard();
        handler.postDelayed(() -> setSoftInputAdjustNothing(false), 260);
        if (true) return;
        final boolean[] done = new boolean[]{false};
        final android.view.ViewTreeObserver.OnGlobalLayoutListener[] ref = new android.view.ViewTreeObserver.OnGlobalLayoutListener[1];
        final Runnable fallback = () -> {
            if (done[0]) return;
            done[0] = true;
            if (ref[0] != null) decor.getViewTreeObserver().removeOnGlobalLayoutListener(ref[0]);
            action.run();
        };
        ref[0] = () -> {
            if (done[0]) return;
            android.graphics.Rect nr = new android.graphics.Rect();
            decor.getWindowVisibleDisplayFrame(nr);
            int curRootH = decor.getHeight();
            if (curRootH <= 0 || (curRootH - nr.bottom) <= curRootH * 0.12f) {
                done[0] = true;
                handler.removeCallbacks(fallback);
                decor.getViewTreeObserver().removeOnGlobalLayoutListener(ref[0]);
                decor.post(action);
            }
        };
        decor.getViewTreeObserver().addOnGlobalLayoutListener(ref[0]);
        handler.postDelayed(fallback, 320);
    }

    private void toggleAttachMenu() {
        if (attachMenu == null) return;
        if (attachMenu.getVisibility() == View.VISIBLE) {
            hideAttachMenu();
            return;
        }
        runAfterKeyboardHidden(() -> {
            boolean switchingFromEmoji = (emojiPanel != null && emojiPanel.getVisibility() == View.VISIBLE);
            if (switchingFromEmoji) {
                emojiPanel.animate().cancel();
                emojiPanel.setVisibility(View.GONE);
                emojiPanel.setTranslationY(0f);
                emojiPanel.setAlpha(1f);
            }
            loadInAppGallery();
            attachMenu.animate().cancel();
            attachMenu.setVisibility(View.VISIBLE);
            attachMenu.setTranslationY(switchingFromEmoji ? 0f : ThemeManager.dp(this, 60));
            attachMenu.setAlpha(0f);
            attachMenu.animate().translationY(0f).alpha(1f).setDuration(switchingFromEmoji ? 220 : 290)
                .setInterpolator(com.metrogram.app.ui.MetroTurnstile.EASE_OUT_QUINT).withLayer().start();
        });
    }

    private void loadInAppGallery() {
        if (inlineGalLoaded) return;
        inlineGalLoaded = true;
        new Thread(() -> {
            final java.util.List<Object[]> all = new java.util.ArrayList<>();
            queryGalleryStore(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, false, all);
            queryGalleryStore(android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, all);
            java.util.Collections.sort(all, (a, b) -> Long.compare((Long) b[1], (Long) a[1]));
            runOnUiThread(() -> {
                galPaths.clear();
                galIsVid.clear();
                for (Object[] it : all) {
                    galPaths.add((String) it[0]);
                    galIsVid.add((Boolean) it[2]);
                }
                inlineGalAdapter.notifyDataSetChanged();
            });
        }).start();
    }

    private void queryGalleryStore(Uri uri, boolean isVid, java.util.List<Object[]> dst) {
        try (android.database.Cursor cur = getContentResolver().query(uri,
            new String[]{android.provider.MediaStore.MediaColumns.DATA, android.provider.MediaStore.MediaColumns.DATE_ADDED},
            null, null, android.provider.MediaStore.MediaColumns.DATE_ADDED + " DESC")) {
            if (cur == null) return;
            int pi = cur.getColumnIndexOrThrow(android.provider.MediaStore.MediaColumns.DATA);
            int di = cur.getColumnIndexOrThrow(android.provider.MediaStore.MediaColumns.DATE_ADDED);
            while (cur.moveToNext()) {
                String p = cur.getString(pi);
                if (p != null && !p.isEmpty()) dst.add(new Object[]{p, cur.getLong(di), isVid});
            }
        } catch (Exception ignored) {}
    }

    private void openSelectedPreview() {
        if (galSelectedIdx.isEmpty()) return;
        ArrayList<String> paths = new ArrayList<>();
        boolean[] vids = new boolean[galSelectedIdx.size()];
        for (int i = 0; i < galSelectedIdx.size(); i++) {
            int idx = galSelectedIdx.get(i);
            paths.add(galPaths.get(idx));
            vids[i] = galIsVid.get(idx);
        }
        Intent it = new Intent(this, GalleryPickerActivity.class);
        it.putExtra("cid", chatId);
        it.putExtra("thread_id", activeThreadId);
        if (replyToId > 0) it.putExtra("reply_to_id", replyToId);
        it.putStringArrayListExtra("pre_paths", paths);
        it.putExtra("pre_videos", vids);
        (getParent() != null ? getParent() : this).startActivityForResult(it, REQ_GALLERY_PICK);
    }

    private void uploadLocalFile(final String filePath, final String kind) {
        new Thread(() -> {
            try {
                java.io.File f = new java.io.File(filePath);
                java.io.FileInputStream fis = new java.io.FileInputStream(f);
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = fis.read(buf)) > 0) bos.write(buf, 0, n);
                fis.close();
                String ep = "video".equals(kind) ? "/upload_video" : "/upload_photo";
                String fld = "video".equals(kind) ? "video" : "photo";
                final long rId = replyToId;
                ApiClient.uploadBytes(this, ep + "?id=" + ApiClient.enc(chatId) + "&thread_id=" + ApiClient.enc(activeThreadId)
                    + (rId > 0 ? ("&reply_to_id=" + rId) : ""), fld, f.getName(), bos.toByteArray(),
                    (c, j, e) -> {
                        if (rId > 0 && replyToId == rId) {
                            replyToId = 0;
                            if (replyBar != null) replyBar.setVisibility(View.GONE);
                        }
                        fetchMessages(true);
                    });
            } catch (Exception ignored) {}
        }).start();
    }

    private void hideAttachMenu() {
        if (attachMenu != null && attachMenu.getVisibility() == View.VISIBLE) {
            attachMenu.animate().cancel();
            attachMenu.animate().translationY(ThemeManager.dp(this, 70)).alpha(0f).setDuration(180)
                .setInterpolator(com.metrogram.app.ui.MetroTurnstile.EASE_OUT_QUINT).withLayer()
                .withEndAction(() -> {
                    attachMenu.setVisibility(View.GONE);
                    attachMenu.setTranslationY(0f);
                    attachMenu.setAlpha(1f);
                }).start();
        }
    }

    private void hideEmojiPanel() {
        if (emojiPanel != null && emojiPanel.getVisibility() == View.VISIBLE) {
            emojiPanel.animate().cancel();
            emojiPanel.animate().translationY(ThemeManager.dp(this, 70)).alpha(0f).setDuration(180)
                .setInterpolator(com.metrogram.app.ui.MetroTurnstile.EASE_OUT_QUINT).withLayer()
                .withEndAction(() -> {
                    emojiPanel.setVisibility(View.GONE);
                    emojiPanel.setTranslationY(0f);
                    emojiPanel.setAlpha(1f);
                }).start();
        }
    }

    private void toggleEmojiPanel() {
        if (emojiPanel == null) return;
        if (emojiPanel.getVisibility() == View.VISIBLE) {
            hideEmojiPanel();
            return;
        }
        runAfterKeyboardHidden(() -> {
            boolean switchingFromAttach = (attachMenu != null && attachMenu.getVisibility() == View.VISIBLE);
            if (switchingFromAttach) {
                attachMenu.animate().cancel();
                attachMenu.setVisibility(View.GONE);
                attachMenu.setTranslationY(0f);
                attachMenu.setAlpha(1f);
            }
            emojiPanel.animate().cancel();
            emojiPanel.setVisibility(View.VISIBLE);
            emojiPanel.setTranslationY(switchingFromAttach ? 0f : ThemeManager.dp(this, 80));
            emojiPanel.setAlpha(0f);
            emojiPanel.animate().translationY(0f).alpha(1f).setDuration(switchingFromAttach ? 220 : 290)
                .setInterpolator(com.metrogram.app.ui.MetroTurnstile.EASE_OUT_QUINT).withLayer().start();
        });
    }

    private void showEmojiSubTab(boolean isEmoji) {
        emojiGridBox.setVisibility(isEmoji ? View.VISIBLE : View.GONE);
        stickerGridBox.setVisibility(isEmoji ? View.GONE : View.VISIBLE);
        tabEmojiBtn.setTextColor(isEmoji ? ThemeManager.getAccentColor(this) : ThemeManager.subTextColor(this));
        tabStickerBtn.setTextColor(!isEmoji ? ThemeManager.getAccentColor(this) : ThemeManager.subTextColor(this));
        if (!isEmoji && stickerCatRow.getChildCount() == 0) {
            loadStickersDrawer();
        }
    }

    private void initEmojiCategories() {
        emojiCatRow.removeAllViews();
        if (emojiStatusTv != null) emojiStatusTv.setVisibility(View.GONE);
        final JSONArray allPacks = com.metrogram.app.util.AppleEmojiCatalog.buildStandardPacks(this, Strings.isEn(this));
        if (cachedEmojiPacksClient != null) {
            for (int c = 0; c < cachedEmojiPacksClient.length(); c++) {
                JSONObject sp = cachedEmojiPacksClient.optJSONObject(c);
                if (sp != null) allPacks.put(sp);
            }
            populateTelegramEmojiTabs(allPacks, 1);
            return;
        }
        populateTelegramEmojiTabs(allPacks, 1);

        ApiClient.getJson(this, "/get_emoji_packs", (code, json, err) -> {
            JSONArray serverPacks = (code == 200 && json != null) ? json.optJSONArray("packs") : null;
            if (serverPacks != null) {
                cachedEmojiPacksClient = serverPacks;
                if (serverPacks.length() > 0) {
                    int curSel = 1;
                    for (int i = 0; i < emojiCatRow.getChildCount(); i++) {
                        if (Boolean.TRUE.equals(emojiCatRow.getChildAt(i).getTag())) { curSel = i; break; }
                    }
                    for (int c = 0; c < serverPacks.length(); c++) {
                        JSONObject sp = serverPacks.optJSONObject(c);
                        if (sp != null) allPacks.put(sp);
                    }
                    populateTelegramEmojiTabs(allPacks, curSel);
                }
            }
        });
    }

    private void populateTelegramEmojiTabs(final JSONArray packs, int selectIdx) {
        emojiCatRow.removeAllViews();
        for (int c = 0; c < packs.length(); c++) {
            final int idx = c;
            final JSONObject pk = packs.optJSONObject(c);
            if (pk == null) continue;
            String th = pk.optString("thumb", "");
            ImageView tab = new ImageView(this);
            tab.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int tSz = ThemeManager.dp(this, 28);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(tSz + ThemeManager.dp(this, 10), tSz + ThemeManager.dp(this, 6));
            tab.setPadding(ThemeManager.dp(this, 5), ThemeManager.dp(this, 3), ThemeManager.dp(this, 5), ThemeManager.dp(this, 3));
            if (!th.isEmpty()) {
                tab.setTag(th); ApiClient.loadImage(this, th, true, bmp -> { if (bmp != null && th.equals(tab.getTag())) tab.setImageBitmap(bmp); });
            }
            tab.setOnClickListener(v -> showTelegramEmojiPack(packs, idx));
            emojiCatRow.addView(tab, tlp);
        }
        int safeIdx = (selectIdx >= 0 && selectIdx < packs.length()) ? selectIdx : 0;
        if (packs.length() > 0) showTelegramEmojiPack(packs, safeIdx);
    }

    private void showTelegramEmojiPack(JSONArray packs, int idx) {
        for (int i = 0; i < emojiCatRow.getChildCount(); i++) {
            View ch = emojiCatRow.getChildAt(i);
            ch.setBackgroundColor(i == idx ? ThemeManager.getAccentColor(this) : 0x00000000);
            ch.setTag(i == idx);
        }
        JSONObject pk = packs.optJSONObject(idx);
        if (pk == null) return;
        if (pk.optBoolean("is_recent", false)) {
            JSONArray freshRec = new JSONArray();
            for (String em : com.metrogram.app.util.AppleEmojiCatalog.getRecent(this)) {
                try {
                    freshRec.put(new JSONObject().put("emoji", em).put("thumb", com.metrogram.app.util.AppleEmojiCatalog.toAppleUrl(em)));
                } catch (Exception ignored) {}
            }
            renderTelegramEmojiItems(freshRec);
            return;
        }
        JSONArray items = pk.optJSONArray("items");
        if (items != null && items.length() > 0) {
            renderTelegramEmojiItems(items);
            return;
        }
        emojiAdapterData.clear();
        if (emojiGridAdapter != null) emojiGridAdapter.notifyDataSetChanged();
        if (emojiStatusTv != null) {
            emojiStatusTv.setText((Strings.isEn(this) ? "Loading..." : "Загрузка..."));
            emojiStatusTv.setVisibility(View.VISIBLE);
        }
        final String pid = pk.optString("id", "");
        ApiClient.getJson(this, "/get_emoji_pack_items?id=" + ApiClient.enc(pid), (c, j, e) -> {
            if (emojiStatusTv != null) emojiStatusTv.setVisibility(View.GONE);
            if (c == 200 && j != null) {
                JSONArray arr = j.optJSONArray("items");
                try { pk.put("items", arr); } catch (Exception ignored) {}
                if (arr != null) renderTelegramEmojiItems(arr);
            }
        });
    }

    private void renderTelegramEmojiItems(JSONArray items) {
        if (emojiStatusTv != null) emojiStatusTv.setVisibility(View.GONE);
        emojiAdapterData.clear();
        for (int k = 0; k < items.length(); k++) {
            JSONObject it = items.optJSONObject(k);
            if (it != null) emojiAdapterData.add(it);
        }
        if (emojiGridAdapter != null) emojiGridAdapter.notifyDataSetChanged();
        if (emojiGridView != null) emojiGridView.setSelection(0);
    }

    private void loadTgsThumbInto(String thumbUrl, ImageView target, Runnable onLoaded) {
        if (thumbUrl == null || thumbUrl.isEmpty() || target == null) return;
        android.graphics.Bitmap cached = com.metrogram.app.util.DiskCacheManager.get(this).getMem("tgs_frame_" + thumbUrl);
        if (cached != null) {
            target.setImageBitmap(cached);
            if (onLoaded != null) onLoaded.run();
            return;
        }
        ApiClient.downloadToCache(this, thumbUrl, ".tgs", f -> {
            if (f == null || !f.exists()) return;
            TGS_POOL.execute(() -> {
                try (java.util.zip.GZIPInputStream gz = new java.util.zip.GZIPInputStream(new java.io.FileInputStream(f))) {
                    com.airbnb.lottie.LottieResult<com.airbnb.lottie.LottieComposition> lr =
                        com.airbnb.lottie.LottieCompositionFactory.fromJsonInputStreamSync(gz, thumbUrl);
                    if (lr != null && lr.getValue() != null) {
                        com.airbnb.lottie.LottieDrawable ld = new com.airbnb.lottie.LottieDrawable();
                        ld.setComposition(lr.getValue());
                        int sz = 96;
                        ld.setBounds(0, 0, sz, sz);
                        android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(sz, sz, android.graphics.Bitmap.Config.ARGB_8888);
                        android.graphics.Canvas c = new android.graphics.Canvas(bmp);
                        ld.draw(c);
                        com.metrogram.app.util.DiskCacheManager.get(ChatActivity.this).putMem("tgs_frame_" + thumbUrl, bmp);
                        runOnUiThread(() -> {
                            if (thumbUrl.equals(target.getTag())) {
                                target.setImageBitmap(bmp);
                                if (onLoaded != null) onLoaded.run();
                            }
                        });
                    }
                } catch (Throwable ignored) {}
            });
        });
    }

    private void loadStickersDrawer() {
        stickerAdapterData.clear();
        if (stickerGridAdapter != null) stickerGridAdapter.notifyDataSetChanged();
        if (stickerPackTitleTv != null) stickerPackTitleTv.setVisibility(View.GONE);
        if (stickerStatusTv != null) {
            stickerStatusTv.setText((Strings.isEn(this) ? "Loading stickers..." : "Загрузка стикеров..."));
            stickerStatusTv.setVisibility(View.VISIBLE);
        }
        ApiClient.getJson(this, "/get_stickers", (c, j, e) -> {
            if (stickerStatusTv != null) stickerStatusTv.setVisibility(View.GONE);
            stickerCatRow.removeAllViews();
            final JSONArray packs = (c == 200 && j != null) ? j.optJSONArray("items") : null;
            if (packs == null || packs.length() == 0) {
                if (stickerStatusTv != null) {
                    stickerStatusTv.setText((Strings.isEn(this) ? "No stickers found" : "Стикеры не найдены"));
                    stickerStatusTv.setVisibility(View.VISIBLE);
                }
                return;
            }
            int tSz = ThemeManager.dp(this, 30);
            for (int i = 0; i < packs.length(); i++) {
                final int idx = i;
                JSONObject pk = packs.optJSONObject(i);
                if (pk == null) continue;
                String title = pk.optString("title", (Strings.isEn(this) ? "Stickers" : "Стикеры"));
                String th = pk.optString("thumb", "");
                boolean isTgs = pk.optBoolean("tgs", false);
                if (!th.isEmpty() && !th.startsWith("/")) {
                    th = "/sticker_pack_thumb?id=" + ApiClient.enc(th);
                }

                android.widget.FrameLayout tab = new android.widget.FrameLayout(this);
                int padH = ThemeManager.dp(this, 6);
                int padV = ThemeManager.dp(this, 3);
                tab.setPadding(padH, padV, padH, padV);

                TextView labelTv = new TextView(this);
                labelTv.setText(title);
                labelTv.setTextSize(11);
                labelTv.setTextColor(ThemeManager.textColor(this));
                labelTv.setSingleLine(true);
                labelTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
                labelTv.setMaxWidth(ThemeManager.dp(this, 72));
                labelTv.setGravity(Gravity.CENTER);
                tab.addView(labelTv, new android.widget.FrameLayout.LayoutParams(-2, tSz, Gravity.CENTER));

                ImageView iconIv = new ImageView(this);
                iconIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                tab.addView(iconIv, new android.widget.FrameLayout.LayoutParams(tSz, tSz, Gravity.CENTER));

                if (!th.isEmpty()) {
                    iconIv.setTag(th);
                    final String fTh = th;
                    if (isTgs) {
                        loadTgsThumbInto(fTh, iconIv, () -> labelTv.setVisibility(View.GONE));
                    } else {
                        ApiClient.loadImage(this, fTh, true, bmp -> {
                            if (bmp != null && fTh.equals(iconIv.getTag())) {
                                iconIv.setImageBitmap(bmp);
                                labelTv.setVisibility(View.GONE);
                            }
                        });
                    }
                }

                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                    th.isEmpty() ? LinearLayout.LayoutParams.WRAP_CONTENT : (tSz + padH * 2),
                    tSz + padV * 2);
                tab.setOnClickListener(v -> showStickerSet(packs, idx));
                stickerCatRow.addView(tab, tlp);
            }
            showStickerSet(packs, 0);
        });
    }

    private void showStickerSet(JSONArray packs, int idx) {
        for (int i = 0; i < stickerCatRow.getChildCount(); i++) {
            stickerCatRow.getChildAt(i).setBackgroundColor(i == idx ? ThemeManager.getAccentColor(this) : 0x00000000);
        }
        JSONObject pk = packs.optJSONObject(idx);
        if (pk == null) return;
        String pTitle = pk.optString("title", "");
        if (stickerPackTitleTv != null) {
            if (!pTitle.isEmpty()) {
                stickerPackTitleTv.setText(pTitle);
                stickerPackTitleTv.setVisibility(View.VISIBLE);
            } else {
                stickerPackTitleTv.setVisibility(View.GONE);
            }
        }
        JSONArray stIds = pk.optJSONArray("stickers");
        if (stIds != null && stIds.length() > 0) {
            renderStickerIds(stIds);
            return;
        }
        stickerAdapterData.clear();
        if (stickerGridAdapter != null) stickerGridAdapter.notifyDataSetChanged();
        if (stickerStatusTv != null) {
            stickerStatusTv.setText((Strings.isEn(this) ? "Loading..." : "Загрузка..."));
            stickerStatusTv.setVisibility(View.VISIBLE);
        }
        String sid = pk.optString("id", "");
        ApiClient.getJson(this, "/get_sticker_set_info?id=" + ApiClient.enc(sid), (c, j, e) -> {
            if (stickerStatusTv != null) stickerStatusTv.setVisibility(View.GONE);
            if (c == 200 && j != null) {
                String fetchedTitle = j.optString("title", "");
                if (!fetchedTitle.isEmpty()) {
                    try { pk.put("title", fetchedTitle); } catch (Exception ignored) {}
                    if (stickerPackTitleTv != null) {
                        stickerPackTitleTv.setText(fetchedTitle);
                        stickerPackTitleTv.setVisibility(View.VISIBLE);
                    }
                }
                JSONArray arr = j.optJSONArray("stickers");
                try { pk.put("stickers", arr); } catch (Exception ignored) {}
                if (arr != null && arr.length() > 0) {
                    renderStickerIds(arr);
                } else if (stickerStatusTv != null) {
                    stickerStatusTv.setText((Strings.isEn(this) ? "Pack is empty" : "Набор пуст"));
                    stickerStatusTv.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    private String activePreviewThumbUrl = "";
    private boolean stickerDragPreview = false;
    private final java.util.List<ImageView> activeStickerCells = new java.util.ArrayList<>();

    private void showStickerPreviewAt(String thumbUrl) {
        if (stickerPreviewOverlay == null || stickerPreviewImg == null || thumbUrl == null) return;
        if (thumbUrl.equals(activePreviewThumbUrl) && stickerPreviewOverlay.getVisibility() == View.VISIBLE) return;
        activePreviewThumbUrl = thumbUrl;
        if (stickerPreviewOverlay.getVisibility() != View.VISIBLE) {
            stickerPreviewOverlay.setVisibility(View.VISIBLE);
            stickerPreviewOverlay.setScaleX(0.75f);
            stickerPreviewOverlay.setScaleY(0.75f);
            stickerPreviewOverlay.setAlpha(0f);
            stickerPreviewOverlay.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(120).start();
        }
        ApiClient.loadImage(this, thumbUrl, true, bmp -> {
            if (bmp != null && thumbUrl.equals(activePreviewThumbUrl)) stickerPreviewImg.setImageBitmap(bmp);
        });
    }

    private void hideStickerPreview() {
        stickerDragPreview = false;
        activePreviewThumbUrl = "";
        if (stickerGridView != null) stickerGridView.requestDisallowInterceptTouchEvent(false);
        if (msgSelectMode) {
            exitMsgSelectMode();
            return;
        }
        if (stickerPreviewOverlay != null && stickerPreviewOverlay.getVisibility() == View.VISIBLE) {
            stickerPreviewOverlay.animate().alpha(0f).scaleX(0.85f).scaleY(0.85f).setDuration(110)
                .withEndAction(() -> stickerPreviewOverlay.setVisibility(View.GONE)).start();
        }
    }

    private void closeStickerSetSheet() {
        if (stickerPackSheet == null || stickerPackSheet.getVisibility() != View.VISIBLE) return;
        final float slideOut = ThemeManager.dp(this, 280);
        stickerPackSheet.animate().cancel();
        stickerPackSheet.animate().translationY(slideOut).alpha(0f).setDuration(160).withEndAction(() -> {
            stickerPackSheet.setVisibility(View.GONE);
            stickerPackSheet.setTranslationY(0f);
            stickerPackSheet.setAlpha(1f);
        }).start();
        if (bottomBar != null) {
            bottomBar.animate().cancel();
            bottomBar.setVisibility(View.VISIBLE);
            bottomBar.setTranslationY(ThemeManager.dp(this, 44));
            bottomBar.setAlpha(0f);
            bottomBar.animate().translationY(0f).alpha(1f).setDuration(180).start();
        }
    }

    public boolean handleEmbeddedBack() {
        if (msgSelectMode) { exitMsgSelectMode(); return true; }
        if (stickerPreviewOverlay != null && stickerPreviewOverlay.getVisibility() == View.VISIBLE) { hideStickerPreview(); return true; }
        if (stickerPackSheet != null && stickerPackSheet.getVisibility() == View.VISIBLE) { closeStickerSetSheet(); return true; }
        if (emojiPanel != null && emojiPanel.getVisibility() == View.VISIBLE) { hideEmojiPanel(); return true; }
        if (attachMenu != null && attachMenu.getVisibility() == View.VISIBLE) { hideAttachMenu(); return true; }
        if (isSearchMode) { exitSearchMode(); return true; }
        return false;
    }

    @Override
    public void onBackPressed() {
        if (stickerPreviewOverlay != null && stickerPreviewOverlay.getVisibility() == View.VISIBLE) {
            hideStickerPreview();
            return;
        }
        if (stickerPackSheet != null && stickerPackSheet.getVisibility() == View.VISIBLE) {
            closeStickerSetSheet();
            return;
        }
        if (emojiPanel != null && emojiPanel.getVisibility() == View.VISIBLE) {
            hideEmojiPanel();
            return;
        }
        if (attachMenu != null && attachMenu.getVisibility() == View.VISIBLE) {
            hideAttachMenu();
            return;
        }
        if (isSearchMode) {
            exitSearchMode();
            return;
        }
        super.onBackPressed();
    }

    private void openStickerSetDialog(final String setId) {
        if (setId == null || setId.isEmpty() || stickerPackSheet == null) return;
        hideKeyboard();
        if (emojiPanel != null) emojiPanel.setVisibility(View.GONE);
        if (attachMenu != null) attachMenu.setVisibility(View.GONE);
        if (botKeyboardScroll != null) botKeyboardScroll.setVisibility(View.GONE);

        stickerPackSheet.removeAllViews();
        stickerPackSheet.setBackgroundColor(ThemeManager.barColor(this));
        int p = ThemeManager.dp(this, 12);
        stickerPackSheet.setPadding(p, p, p, p);

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        topRow.setPadding(0, 0, 0, ThemeManager.dp(this, 8));

        final TextView titleTv = new TextView(this);
        titleTv.setText((Strings.isEn(this) ? "Loading sticker pack..." : "Загрузка стикерпака..."));
        titleTv.setTextSize(17);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setTextColor(ThemeManager.textColor(this));
        topRow.addView(titleTv, new LinearLayout.LayoutParams(0, -2, 1f));

        MetroCircleButton closeBtn = new MetroCircleButton(this, MetroCircleButton.IconType.CLOSE);
        closeBtn.setOnClickListener(v -> closeStickerSetSheet());
        int cBtnSz = ThemeManager.dp(this, 28);
        topRow.addView(closeBtn, new LinearLayout.LayoutParams(cBtnSz, cBtnSz));
        stickerPackSheet.addView(topRow);

        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        final LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        sv.addView(grid);
        stickerPackSheet.addView(sv, new LinearLayout.LayoutParams(-1, ThemeManager.dp(this, 210)));

        final TextView actionBtn = new TextView(this);
        actionBtn.setTextSize(14);
        actionBtn.setTypeface(Typeface.DEFAULT_BOLD);
        actionBtn.setGravity(Gravity.CENTER);
        actionBtn.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 10), ThemeManager.dp(this, 12), ThemeManager.dp(this, 10));
        actionBtn.setVisibility(View.GONE);
        LinearLayout.LayoutParams ablp = new LinearLayout.LayoutParams(-1, -2);
        ablp.topMargin = ThemeManager.dp(this, 10);
        stickerPackSheet.addView(actionBtn, ablp);

        if (bottomBar != null && bottomBar.getVisibility() == View.VISIBLE) {
            bottomBar.animate().cancel();
            bottomBar.animate().translationY(ThemeManager.dp(this, 44)).alpha(0f).setDuration(120).withEndAction(() -> {
                bottomBar.setVisibility(View.GONE);
                bottomBar.setTranslationY(0f);
                bottomBar.setAlpha(1f);
            }).start();
        }
        stickerPackSheet.animate().cancel();
        stickerPackSheet.setVisibility(View.VISIBLE);
        stickerPackSheet.setTranslationY(ThemeManager.dp(this, 280));
        stickerPackSheet.setAlpha(0f);
        stickerPackSheet.animate().translationY(0f).alpha(1f).setDuration(220).start();

        ApiClient.getJson(this, "/get_sticker_set_info?id=" + ApiClient.enc(setId), (c, j, e) -> {
            if (c != 200 || j == null) { titleTv.setText((Strings.isEn(this) ? "Failed to load" : "Не удалось загрузить")); return; }
            titleTv.setText(j.optString("title", (Strings.isEn(this) ? "Sticker pack" : "Стикерпак")));
            final boolean[] installed = new boolean[]{j.optBoolean("is_installed", false)};
            actionBtn.setVisibility(View.VISIBLE);
            Runnable syncBtn = () -> {
                actionBtn.setText(installed[0] ? (Strings.isEn(this) ? "Remove sticker pack" : "Удалить стикерпак") : (Strings.isEn(this) ? "Add sticker pack" : "Добавить стикерпак"));
                actionBtn.setTextColor(0xFFFFFFFF);
                actionBtn.setBackgroundColor(installed[0] ? 0xFFCC3333 : ThemeManager.getAccentColor(this));
            };
            syncBtn.run();
            actionBtn.setOnClickListener(v -> {
                boolean next = !installed[0];
                installed[0] = next;
                syncBtn.run();
                ApiClient.getJson(this, "/toggle_sticker_set?id=" + ApiClient.enc(setId) + "&install=" + (next ? "1" : "0"), (tc, tj, te) -> {
                    stickerCatRow.removeAllViews();
                    loadStickersDrawer();
                });
            });

            JSONArray stIds = j.optJSONArray("stickers");
            if (stIds != null) {
                LinearLayout row = null;
                int cSz = ThemeManager.dp(this, 62);
                for (int s = 0; s < stIds.length(); s++) {
                    if (s % 4 == 0) {
                        row = new LinearLayout(this);
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        grid.addView(row);
                    }
                    String rawSt = stIds.optString(s);
                    String[] parts = rawSt.split("\\|");
                    final String thumbId = parts.length > 0 ? parts[0] : rawSt;
                    final String docId = parts.length > 1 ? parts[1] : rawSt;
                    final String uniq = parts.length > 2 ? parts[2] : docId;
                    String thumbUrl = "/sticker_pack_thumb?id=" + ApiClient.enc(thumbId) + "&u=" + ApiClient.enc(uniq);
                    ImageView siv = new ImageView(this);
                    siv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    ApiClient.loadImage(this, thumbUrl, true, bmp -> { if (bmp != null) siv.setImageBitmap(bmp); });
                    siv.setOnClickListener(v -> {
                        closeStickerSetSheet();
                        ApiClient.getJson(this, "/send_sticker?id=" + ApiClient.enc(chatId)
                            + "&thread_id=" + ApiClient.enc(activeThreadId) + "&doc_id=" + ApiClient.enc(docId),
                            (sc, sj, se) -> fetchMessages(true));
                    });
                    LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, cSz, 1f);
                    slp.setMargins(ThemeManager.dp(this, 2), ThemeManager.dp(this, 2), ThemeManager.dp(this, 2), ThemeManager.dp(this, 2));
                    row.addView(siv, slp);
                }
            }
        });
    }

    private void renderStickerIds(JSONArray stIds) {
        if (stickerStatusTv != null) stickerStatusTv.setVisibility(View.GONE);
        stickerAdapterData.clear();
        for (int sIdx = 0; sIdx < stIds.length(); sIdx++) {
            String rawSt = stIds.optString(sIdx);
            String[] stParts = rawSt.split("\\|");
            String thumbId = stParts.length > 0 ? stParts[0] : rawSt;
            String docId = stParts.length > 1 ? stParts[1] : rawSt;
            String uniq = stParts.length > 2 ? stParts[2] : docId;
            String thumbUrl = "/sticker_pack_thumb?id=" + ApiClient.enc(thumbId) + "&u=" + ApiClient.enc(uniq);
            stickerAdapterData.add(new String[]{thumbUrl, docId});
        }
        if (stickerGridAdapter != null) stickerGridAdapter.notifyDataSetChanged();
        if (stickerGridView != null) stickerGridView.setSelection(0);
    }

    private void preloadMembers() {
        if (membersLoaded || membersLoading) return;
        membersLoading = true;
        ApiClient.getJson(this, "/get_chat_info_json?id=" + ApiClient.enc(chatId), (c, j, e) -> {
            membersLoading = false;
            if (c == 200 && j != null) {
                membersLoaded = true;
                JSONArray arr = j.optJSONArray("members");
                if (arr != null) {
                    chatMembers.clear();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject mo = arr.optJSONObject(i);
                        if (mo == null) continue;
                        chatMembers.add(new String[]{
                            mo.optString("user_id", ""),
                            mo.optString("name", ""),
                            mo.optString("username", "")
                        });
                    }
                    if (msgInput != null) onInputChangedForMention(msgInput.getText().toString());
                }
            }
        });
    }

    private Runnable inlineBotTask;
    private String lastInlineBotKey = "";
    private final java.util.List<String[]> recentInlineBots = new java.util.ArrayList<>();
    private boolean recentBotsLoaded = false;

    private void preloadRecentInlineBots() {
        if (recentBotsLoaded) return;
        recentBotsLoaded = true;
        loadLocalRecentBots();
        ApiClient.getJson(this, "/recent_inline_bots", (c, j, e) -> {
            if (c == 200 && j != null) {
                org.json.JSONArray arr = j.optJSONArray("bots");
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        org.json.JSONObject bo = arr.optJSONObject(i);
                        if (bo == null) continue;
                        addRecentBotEntry(bo.optString("cid", ""), bo.optString("title", ""), bo.optString("username", ""), false);
                    }
                    saveLocalRecentBots();
                }
            }
        });
    }

    private void loadLocalRecentBots() {
        try {
            String raw = getSharedPreferences("metrogram_cache", MODE_PRIVATE).getString("recent_inline_bots", "[]");
            org.json.JSONArray arr = new org.json.JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                org.json.JSONObject o = arr.optJSONObject(i);
                if (o != null) addRecentBotEntry(o.optString("cid", ""), o.optString("title", ""), o.optString("username", ""), false);
            }
        } catch (Exception ignored) {}
    }

    private void saveLocalRecentBots() {
        try {
            org.json.JSONArray arr = new org.json.JSONArray();
            for (int i = 0; i < Math.min(20, recentInlineBots.size()); i++) {
                String[] b = recentInlineBots.get(i);
                org.json.JSONObject o = new org.json.JSONObject();
                o.put("cid", b[0]); o.put("title", b[1]); o.put("username", b[2]);
                arr.put(o);
            }
            getSharedPreferences("metrogram_cache", MODE_PRIVATE).edit().putString("recent_inline_bots", arr.toString()).apply();
        } catch (Exception ignored) {}
    }

    private void addRecentBotEntry(String cid, String title, String uname, boolean moveToTop) {
        if (uname == null || uname.isEmpty()) return;
        String low = uname.toLowerCase(java.util.Locale.US);
        for (int i = 0; i < recentInlineBots.size(); i++) {
            if (recentInlineBots.get(i)[2].equalsIgnoreCase(low)) {
                if (moveToTop) {
                    String[] ex = recentInlineBots.remove(i);
                    recentInlineBots.add(0, ex);
                    saveLocalRecentBots();
                }
                return;
            }
        }
        String[] entry = new String[]{cid != null ? cid : "", (title != null && !title.isEmpty()) ? title : ("@" + uname), uname};
        if (moveToTop) {
            recentInlineBots.add(0, entry);
            saveLocalRecentBots();
        } else {
            recentInlineBots.add(entry);
        }
    }

    private void queryInlineBotDebounced(final String botName, final String query) {
        final String key = botName.toLowerCase(java.util.Locale.US) + "|" + query;
        if (key.equals(lastInlineBotKey)) return;
        lastInlineBotKey = key;
        if (inlineBotTask != null) handler.removeCallbacks(inlineBotTask);
        inlineBotTask = () -> {
            mentionList.removeAllViews();
            Win10DotsLoaderView ld = new Win10DotsLoaderView(this);
            LinearLayout.LayoutParams ldp = new LinearLayout.LayoutParams(ThemeManager.dp(this, 26), ThemeManager.dp(this, 26));
            ldp.gravity = Gravity.CENTER_HORIZONTAL;
            ldp.topMargin = ThemeManager.dp(this, 8);
            ldp.bottomMargin = ThemeManager.dp(this, 8);
            mentionList.addView(ld, ldp);
            mentionPopup.setVisibility(View.VISIBLE);
            ApiClient.getJson(this, "/inline_bot_query?cid=" + ApiClient.enc(chatId)
                + "&bot=" + ApiClient.enc(botName) + "&q=" + ApiClient.enc(query), (c, j, e) -> {
                if (!key.equals(lastInlineBotKey)) return;
                mentionList.removeAllViews();
                if (c != 200 || j == null) {
                    lastInlineBotKey = "";
                    mentionPopup.setVisibility(View.GONE);
                    return;
                }
                final String qid = j.optString("query_id", "");
                final String resBotId = j.optString("bot_id", "");
                if (!qid.isEmpty()) addRecentBotEntry(resBotId, "@" + botName, botName, true);
                JSONArray resArr = j.optJSONArray("results");
                if (qid.isEmpty() || resArr == null || resArr.length() == 0) {
                    lastInlineBotKey = "";
                    mentionPopup.setVisibility(View.GONE);
                    return;
                }
                boolean allSquareMedia = true;
                for (int i = 0; i < resArr.length(); i++) {
                    JSONObject r = resArr.optJSONObject(i);
                    if (r == null) continue;
                    String th = r.optString("thumb", "");
                    String ds = r.optString("description", "").trim();
                    String tt = r.optString("title", "").trim();
                    boolean genericTitle = tt.isEmpty() || "Photo".equalsIgnoreCase(tt) || "Gif".equalsIgnoreCase(tt)
                        || "Animation".equalsIgnoreCase(tt) || "Sticker".equalsIgnoreCase(tt) || (Strings.isEn(this) ? "Result" : "Результат").equals(tt);
                    if (th.isEmpty() || !ds.isEmpty() || !genericTitle) {
                        allSquareMedia = false;
                        break;
                    }
                }
                if (allSquareMedia) {
                    int cellSz = (getResources().getDisplayMetrics().widthPixels - ThemeManager.dp(this, 24)) / 3;
                    LinearLayout sqRow = null;
                    for (int i = 0; i < resArr.length(); i++) {
                        JSONObject r = resArr.optJSONObject(i);
                        if (r == null) continue;
                        final String rid = r.optString("id", "");
                        final String thumb = r.optString("thumb", "");
                        if (i % 3 == 0) {
                            sqRow = new LinearLayout(this);
                            sqRow.setOrientation(LinearLayout.HORIZONTAL);
                            mentionList.addView(sqRow);
                        }
                        ImageView sqIv = new ImageView(this);
                        sqIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                        sqIv.setBackgroundColor(0x22888888);
                        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(cellSz, cellSz);
                        slp.setMargins(ThemeManager.dp(this, 2), ThemeManager.dp(this, 2), ThemeManager.dp(this, 2), ThemeManager.dp(this, 2));
                        ApiClient.loadImage(this, thumb, true, bmp -> { if (bmp != null) sqIv.setImageBitmap(bmp); });
                        sqIv.setOnClickListener(v -> {
                            mentionPopup.setVisibility(View.GONE);
                            lastInlineBotKey = "";
                            msgInput.setText("");
                            ApiClient.getJson(this, "/send_inline_result?cid=" + ApiClient.enc(chatId)
                                + "&thread_id=" + ApiClient.enc(activeThreadId)
                                + "&qid=" + ApiClient.enc(qid) + "&rid=" + ApiClient.enc(rid),
                                (sc, sj, se) -> fetchMessages(true));
                        });
                        sqIv.setOnLongClickListener(v -> {
                            v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                            Intent mv = new Intent(this, MediaViewerActivity.class);
                            mv.putExtra("kind", "photo");
                            mv.putExtra("url", thumb);
                            startActivity(mv);
                            return true;
                        });
                        sqRow.addView(sqIv, slp);
                    }
                } else {
                    for (int i = 0; i < resArr.length(); i++) {
                        JSONObject r = resArr.optJSONObject(i);
                        if (r == null) continue;
                        final String rid = r.optString("id", "");
                        final String title = r.optString("title", (Strings.isEn(this) ? "Result" : "Результат"));
                        final String desc = r.optString("description", "");
                        final String thumb = r.optString("thumb", "");
                        if (i > 0) {
                            View div = new View(this);
                            div.setBackgroundColor(ThemeManager.borderColor(this));
                            mentionList.addView(div, new LinearLayout.LayoutParams(-1, 1));
                        }
                        LinearLayout row = new LinearLayout(this);
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        row.setGravity(Gravity.CENTER_VERTICAL);
                        row.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 7), ThemeManager.dp(this, 10), ThemeManager.dp(this, 7));
                        if (!thumb.isEmpty()) {
                            ImageView tiv = new ImageView(this);
                            tiv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                            tiv.setBackgroundColor(0x22888888);
                            int tsz = ThemeManager.dp(this, 38);
                            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(tsz, tsz);
                            tlp.rightMargin = ThemeManager.dp(this, 10);
                            ApiClient.loadImage(this, thumb, true, bmp -> { if (bmp != null) tiv.setImageBitmap(bmp); });
                            row.addView(tiv, tlp);
                        }
                        LinearLayout txtCol = new LinearLayout(this);
                        txtCol.setOrientation(LinearLayout.VERTICAL);
                        TextView t1 = new TextView(this);
                        t1.setText(title);
                        t1.setTextSize(14);
                        t1.setTypeface(Typeface.DEFAULT_BOLD);
                        t1.setSingleLine(true);
                        t1.setEllipsize(TextUtils.TruncateAt.END);
                        t1.setTextColor(ThemeManager.textColor(this));
                        txtCol.addView(t1);
                        if (!desc.isEmpty()) {
                            TextView t2 = new TextView(this);
                            t2.setText(desc);
                            t2.setTextSize(12);
                            t2.setSingleLine(true);
                            t2.setEllipsize(TextUtils.TruncateAt.END);
                            t2.setTextColor(ThemeManager.subTextColor(this));
                            txtCol.addView(t2);
                        }
                        row.addView(txtCol, new LinearLayout.LayoutParams(0, -2, 1f));
                        row.setOnClickListener(v -> {
                            mentionPopup.setVisibility(View.GONE);
                            lastInlineBotKey = "";
                            msgInput.setText("");
                            ApiClient.getJson(this, "/send_inline_result?cid=" + ApiClient.enc(chatId)
                                + "&thread_id=" + ApiClient.enc(activeThreadId)
                                + "&qid=" + ApiClient.enc(qid) + "&rid=" + ApiClient.enc(rid),
                                (sc, sj, se) -> fetchMessages(true));
                        });
                        if (!thumb.isEmpty()) {
                            row.setOnLongClickListener(v -> {
                                v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                                Intent mv = new Intent(this, MediaViewerActivity.class);
                                mv.putExtra("kind", "photo");
                                mv.putExtra("url", thumb);
                                startActivity(mv);
                                return true;
                            });
                        }
                        mentionList.addView(row);
                    }
                }
                mentionPopup.setVisibility(View.VISIBLE);
            });
        };
        handler.postDelayed(inlineBotTask, 280);
    }

    private static boolean isValidMentionBoundary(String before, int atIdx) {
        if (atIdx < 0) return false;
        if (atIdx == 0) return true;
        char prev = before.charAt(atIdx - 1);
        return !Character.isLetterOrDigit(prev) && prev != '@' && prev != '_';
    }

    private static boolean isAlreadyMentioned(String otherLower, String tagLower) {
        if (otherLower == null || tagLower == null || tagLower.length() <= 1) return false;
        int idx = 0;
        while ((idx = otherLower.indexOf(tagLower, idx)) >= 0) {
            boolean leftOk = idx == 0 || (!Character.isLetterOrDigit(otherLower.charAt(idx - 1)) && otherLower.charAt(idx - 1) != '_');
            int end = idx + tagLower.length();
            boolean rightOk = end >= otherLower.length() || (!Character.isLetterOrDigit(otherLower.charAt(end)) && otherLower.charAt(end) != '_');
            if (leftOk && rightOk) return true;
            idx = end;
        }
        return false;
    }

    private void onInputChangedForMention(String fullText) {
        if (isSearchMode || fullText == null) {
            lastInlineBotKey = "";
            if (inlineBotTask != null) handler.removeCallbacks(inlineBotTask);
            mentionPopup.setVisibility(View.GONE);
            return;
        }
        int cursor = msgInput.getSelectionEnd();
        if (cursor < 0 || cursor > fullText.length()) cursor = fullText.length();
        String before = fullText.substring(0, cursor);
        int atIdx = before.lastIndexOf('@');
        String query = atIdx >= 0 ? before.substring(atIdx + 1) : "";
        boolean activeMentionAtCursor = isValidMentionBoundary(before, atIdx)
                && !query.contains(" ") && !query.contains("\n");

        if (!(activeMentionAtCursor && atIdx > 0) && fullText.startsWith("@")) {
            int sp = fullText.indexOf(' ');
            if (sp > 1) {
                String botName = fullText.substring(1, sp).trim();
                if (botName.matches("[a-zA-Z0-9_]{3,}")) {
                    queryInlineBotDebounced(botName, fullText.substring(sp + 1));
                    return;
                }
            }
        }
        lastInlineBotKey = "";
        if (inlineBotTask != null) handler.removeCallbacks(inlineBotTask);
        if (!recentBotsLoaded) preloadRecentInlineBots();
        if (!activeMentionAtCursor) {
            mentionPopup.setVisibility(View.GONE);
            return;
        }
        if ("group".equals(chatType) || "supergroup".equals(chatType)) {
            if (!membersLoaded) {
                preloadMembers();
            }
        }
        renderMentionMatches(query.toLowerCase(), atIdx, cursor);
    }

    private void renderMentionMatches(String q, final int atIdx, final int cursor) {
        mentionList.removeAllViews();
        String curText = msgInput.getText() != null ? msgInput.getText().toString() : "";
        int safeCursor = Math.min(cursor, curText.length());
        int safeAt = Math.min(atIdx, safeCursor);
        String otherLower = (curText.substring(0, safeAt) + " " + curText.substring(safeCursor)).toLowerCase();
        int count = 0;
        for (final String[] b : recentInlineBots) {
            String bcid = b[0], btitle = b[1], buname = b[2];
            if (!buname.isEmpty() && isAlreadyMentioned(otherLower, "@" + buname.toLowerCase())) continue;
            if (!q.isEmpty() && !btitle.toLowerCase().contains(q) && !buname.toLowerCase().contains(q)) continue;
            if (count > 0) {
                View div = new View(this);
                div.setBackgroundColor(ThemeManager.borderColor(this));
                mentionList.addView(div, new LinearLayout.LayoutParams(-1, 1));
            }
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 7), ThemeManager.dp(this, 10), ThemeManager.dp(this, 7));
            ImageView av = new ImageView(this);
            av.setScaleType(ImageView.ScaleType.CENTER_CROP);
            av.setBackgroundColor(ThemeManager.getAccentColor(this));
            int sz = ThemeManager.dp(this, 30);
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(sz, sz);
            alp.rightMargin = ThemeManager.dp(this, 10);
            av.setImageBitmap(ThemeManager.makeInitialAvatarBitmap(this, bcid, btitle, 30));
            if (!bcid.isEmpty()) ApiClient.loadImage(this, "/avatar?id=" + ApiClient.enc(bcid), true, bmp -> { if (bmp != null) av.setImageBitmap(bmp); });
            row.addView(av, alp);
            TextView tv = new TextView(this);
            tv.setText("@" + buname + "  •  " + btitle);
            tv.setTextSize(14);
            tv.setTextColor(ThemeManager.getAccentColor(this));
            row.addView(tv);
            row.setOnClickListener(v -> {
                String cur = msgInput.getText().toString();
                int safeEnd = Math.min(cursor, cur.length());
                int safeStart = Math.min(atIdx, safeEnd);
                String ins = "@" + buname + " ";
                String updated = cur.substring(0, safeStart) + ins + cur.substring(safeEnd);
                lastInlineBotKey = "";
                msgInput.setText(updated);
                msgInput.setSelection(safeStart + ins.length());
                mentionPopup.setVisibility(View.GONE);
            });
            mentionList.addView(row);
            count++;
            if (count >= 6) break;
        }
        for (final String[] m : chatMembers) {
            String uid = m[0], name = m[1], uname = m[2];
            String tag = !uname.isEmpty() ? ("@" + uname.toLowerCase()) : ("@" + name.toLowerCase());
            if (isAlreadyMentioned(otherLower, tag)) continue;
            if (!q.isEmpty() && !name.toLowerCase().contains(q) && !uname.toLowerCase().contains(q)) continue;
            if (count > 0) {
                View div = new View(this);
                div.setBackgroundColor(ThemeManager.borderColor(this));
                mentionList.addView(div, new LinearLayout.LayoutParams(-1, 1));
            }
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 7), ThemeManager.dp(this, 10), ThemeManager.dp(this, 7));
            ImageView av = new ImageView(this);
            av.setScaleType(ImageView.ScaleType.CENTER_CROP);
            av.setBackgroundColor(ThemeManager.getAccentColor(this));
            int sz = ThemeManager.dp(this, 30);
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(sz, sz);
            alp.rightMargin = ThemeManager.dp(this, 10);
            av.setImageBitmap(ThemeManager.makeInitialAvatarBitmap(this, uid, name, 30));
            if (!uid.isEmpty()) ApiClient.loadImage(this, "/avatar?id=" + ApiClient.enc(uid), true, bmp -> { if (bmp != null) av.setImageBitmap(bmp); });
            row.addView(av, alp);

            TextView tv = new TextView(this);
            tv.setText(name + (!uname.isEmpty() ? "  @" + uname : ""));
            tv.setTextSize(14);
            tv.setTextColor(ThemeManager.textColor(this));
            row.addView(tv);
            row.setOnClickListener(v -> {
                String insert = !uname.isEmpty() ? ("@" + uname + " ") : ("@" + name + " ");
                String cur = msgInput.getText().toString();
                int safeEnd = Math.min(cursor, cur.length());
                int safeStart = Math.min(atIdx, safeEnd);
                String next = cur.substring(0, safeStart) + insert + cur.substring(safeEnd);
                msgInput.setText(next);
                msgInput.setSelection(safeStart + insert.length());
                mentionPopup.setVisibility(View.GONE);
            });
            mentionList.addView(row);
            if (++count >= 20) break;
        }
        mentionPopup.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
    }

    private long nextDemoMsgId = 900100L;

    private void loadDemoMessages() {
        if (!messages.isEmpty()) return;
        boolean en = Strings.isEn(this);
        long baseTs = (System.currentTimeMillis() / 1000L) - 3600;
        addDemoMsg(900001L, en ? "Hey! How is WPgram running on your phone?" : "Привет! Как WPgram работает на телефоне?", false, "14:15", baseTs, chatTitle, "");
        addDemoMsg(900002L, en ? "Super smooth! Love the 3D Turnstile transitions." : "Очень плавно! 3D-анимации Turnstile как на настоящей Lumia.", true, "14:17", baseTs + 120, "", "");
        addDemoMsg(900003L, en ? "Try double-tapping a message or swiping back." : "Попробуй дабл-тап по сообщению или свайп назад.", false, "14:19", baseTs + 240, chatTitle, "👍 2");
        addDemoMsg(900004L, en ? "And the bottom bar stays pinned while switching screens." : "И нижняя серая панель остаётся на месте при переходах.", true, "14:22", baseTs + 420, "", "");
        mergeAlbums();
        adapter.notifyDataSetChanged();
        if (listView != null) {
            listView.setSelection(Math.max(0, messages.size() - 1));
            if (listView.getVisibility() != View.VISIBLE) {
                listView.setVisibility(View.VISIBLE);
                if (!ThemeManager.isLegacyAnimations(this)) {
                    com.metrogram.app.ui.MetroTurnstile.playListRowsEnter(listView, 15);
                }
            }
        }
        initialLoadDone = true;
        if (chatLoader != null) chatLoader.setVisibility(View.GONE);
    }

    private void addDemoMsg(long id, String text, boolean out, String time, long ts, String sender, String rxStr) {
        MessageItem mi = new MessageItem();
        mi.id = id;
        mi.text = text;
        mi.out = out;
        mi.time = time;
        mi.ts = ts;
        mi.sender = sender;
        if (rxStr != null && !rxStr.isEmpty()) {
            mi.reactions.add(rxStr);
        }
        seenIds.add(id);
        messages.add(mi);
    }

    private View findVisibleRowForMsg(long msgId) {
        if (listView == null) return null;
        int first = listView.getFirstVisiblePosition();
        int count = listView.getChildCount();
        for (int i = 0; i < count; i++) {
            int pos = first + i - listView.getHeaderViewsCount();
            if (pos >= 0 && pos < messages.size() && messages.get(pos).id == msgId) {
                return listView.getChildAt(i);
            }
        }
        return null;
    }

    private void applyUpdatedMsgFields(MessageItem ex, MessageItem updated, boolean mediaChanged) {
        if (ex.id != pendingReactionMsgId || System.currentTimeMillis() > pendingReactionUntilMs) {
            ex.reactions.clear();
            ex.reactions.addAll(updated.reactions);
            ex.chosenReactions.clear();
            ex.chosenReactions.addAll(updated.chosenReactions);
        }
        ex.text = updated.text;
        ex.html = updated.html;
        ex.edited = updated.edited;
        if (!updated.senderRole.isEmpty()) ex.senderRole = updated.senderRole;
        if (!updated.senderTitle.isEmpty()) ex.senderTitle = updated.senderTitle;
        ex.read = updated.read;
        ex.pending = updated.pending;
        ex.failed = updated.failed;
        ex.uploading = updated.uploading;
        ex.uploadedBytes = updated.uploadedBytes;
        ex.totalBytes = updated.totalBytes;
        if (mediaChanged) {
            int oldIdx = ex.albumUrls.indexOf(ex.mediaUrl);
            if (oldIdx >= 0) ex.albumUrls.set(oldIdx, updated.mediaUrl);
            ex.mediaUrl = updated.mediaUrl;
        }
        if (ex.videoUrl.isEmpty()) ex.videoUrl = updated.videoUrl;
        if (updated.pollJson != null) ex.pollJson = updated.pollJson;
        ex.inlineButtons = updated.inlineButtons;
        ex.richBlocks = updated.richBlocks;
        ex.hasComments = updated.hasComments;
        ex.replyCount = updated.replyCount;
        ex.hasSpoiler = updated.hasSpoiler;
        ex.isService = updated.isService;
        ex.pinMsgId = updated.pinMsgId;
    }

    private void fetchMessages(final boolean scrollBottom) {
        if (ThemeManager.isDemoMode(this) || (chatId != null && chatId.startsWith("demo_"))) {
            loadDemoMessages();
            return;
        }
        final String reqThreadId = activeThreadId;
        if (isCommentThread && ("0".equals(reqThreadId) || reqThreadId == null || reqThreadId.isEmpty())) {
            if (chatLoader != null) chatLoader.setVisibility(View.GONE);
            if (listView != null) listView.setVisibility(View.VISIBLE);
            return;
        }
        final String cacheKey = "chat_v2_" + chatId + "_" + reqThreadId;
        if (messages.isEmpty()) {
            String cached = getSharedPreferences("metrogram_cache", MODE_PRIVATE).getString(cacheKey, null);
            if (cached != null) {
                try {
                    JSONArray arr = new JSONArray(cached);
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o == null) continue;
                        long mid = o.optLong("id", 0);
                        if (mid > 0 && seenIds.contains(mid)) continue;
                        if (mid > 0) seenIds.add(mid);
                        messages.add(parseMsg(o));
                    }
                    if (!messages.isEmpty()) {
                        java.util.Collections.sort(messages, (a, b) -> Long.compare(a.id, b.id));
                        mergeAlbums();
                        adapter.notifyDataSetChanged();
                        listView.setSelection(Math.max(0, listView.getCount() - 1));
                    }
                } catch (Exception ignored) {}
            }
        }
        ApiClient.getJson(this, "/get_messages?id=" + ApiClient.enc(chatId) + "&thread_id=" + ApiClient.enc(reqThreadId) + (isCommentThread ? "&comment_thread=1" : ""), (c, j, e) -> {
            if (!reqThreadId.equals(activeThreadId)) return;
            final boolean firstReveal = (listView != null && listView.getVisibility() != View.VISIBLE);
            if (c == 200 && j != null && j.optJSONArray("messages") != null) {
                getSharedPreferences("metrogram_cache", MODE_PRIVATE).edit().remove("chat_" + chatId).putString(cacheKey, j.optJSONArray("messages").toString()).apply();
            }
            if (c == 200 && j != null) {
                JSONArray arr = j.optJSONArray("messages");
                if (arr == null) return;
                JSONArray rkb = j.optJSONArray("reply_keyboard");
                updateBotReplyKeyboard(rkb);
                String typ = j.optString("typing", "");
                com.metrogram.app.net.TdLibEngine td = com.metrogram.app.net.TdLibEngine.getIfCreated();
                String connTxt = td != null ? td.getConnectionStatusText(false) : "";
                if (connTxt.isEmpty() && !ThemeManager.isDemoMode(ChatActivity.this)) {
                    lastNormalChatStatus = typ;
                }
                applyTypingOrConnStatus(connTxt.isEmpty() ? typ : connTxt);
                boolean addedNew = false;
                java.util.Set<Long> arrIds = new java.util.HashSet<>();
                long minArrId = Long.MAX_VALUE;
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o != null) {
                        long aid = o.optLong("id", 0);
                        if (aid > 0) {
                            arrIds.add(aid);
                            if (aid < minArrId) minArrId = aid;
                        }
                    }
                }
                boolean wasNearBottom = messages.isEmpty() || (listView != null && listView.getLastVisiblePosition() >= messages.size() - 4);
                boolean hasNewIn = false;
                boolean hasNewOut = false;
                int removedPendingOut = 0;
                if (!arrIds.isEmpty()) {
                    for (int k = messages.size() - 1; k >= 0; k--) {
                        MessageItem ex = messages.get(k);
                        boolean isTdPending = (ex.id % 1048576L != 0) || ex.uploading || ex.pending;
                        if (!arrIds.contains(ex.id) && isTdPending) {
                            if (ex.out && animatedIds.contains(ex.id)) removedPendingOut++;
                            seenIds.remove(ex.id);
                            messages.remove(k);
                            addedNew = true;
                        }
                    }
                }
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    long mid = o.optLong("id", 0);
                    if (mid > 0 && seenIds.contains(mid)) {
                        MessageItem updated = parseMsg(o);
                        boolean matched = false;
                        for (MessageItem ex : messages) {
                            if (ex.id == mid) {
                                matched = true;
                                boolean mediaChanged = !updated.mediaUrl.isEmpty() && !updated.mediaUrl.equals(ex.mediaUrl);
                                String exBtns = ex.inlineButtons != null ? ex.inlineButtons.toString() : "";
                                String upBtns = updated.inlineButtons != null ? updated.inlineButtons.toString() : "";
                                String exRich = ex.richBlocks != null ? ex.richBlocks.toString() : "";
                                String upRich = updated.richBlocks != null ? updated.richBlocks.toString() : "";
                                boolean pollChanged = (updated.pollJson != null && !updated.pollJson.toString().equals(ex.pollJson != null ? ex.pollJson.toString() : ""));
                                boolean contentChanged = mediaChanged || !exBtns.equals(upBtns) || !exRich.equals(upRich) || !ex.text.equals(updated.text) || !ex.html.equals(updated.html);
                                boolean structChanged = contentChanged || pollChanged || ex.edited != updated.edited || (!ex.reactions.equals(updated.reactions) || !ex.chosenReactions.equals(updated.chosenReactions)) || ex.read != updated.read || ex.pending != updated.pending || ex.failed != updated.failed || ex.uploading != updated.uploading;
                                if (structChanged) {
                                    View visRow = (contentChanged && initialLoadDone && android.os.SystemClock.uptimeMillis() >= chatEnterAnimUntilMs && !ThemeManager.isLegacyAnimations(ChatActivity.this) && !animatingUpdateIds.contains(ex.id))
                                        ? findVisibleRowForMsg(ex.id) : null;
                                    if (visRow != null) {
                                        final MessageItem fEx = ex;
                                        final MessageItem fUp = updated;
                                        final boolean fMediaChanged = mediaChanged;
                                        animatingUpdateIds.add(fEx.id);
                                        float camDist = 2800f * getResources().getDisplayMetrics().density;
                                        float shiftX = ThemeManager.dp(ChatActivity.this, 14);
                                        visRow.animate().cancel();
                                        visRow.setPivotX(fEx.out ? Math.max(1f, visRow.getWidth()) : 0f);
                                        visRow.setPivotY(Math.max(1f, visRow.getHeight() * 0.5f));
                                        visRow.setCameraDistance(camDist);
                                        visRow.animate()
                                            .rotationY(fEx.out ? -50f : 50f)
                                            .alpha(0f)
                                            .translationX(fEx.out ? shiftX : -shiftX)
                                            .setDuration(250)
                                            .setInterpolator(com.metrogram.app.ui.MetroTurnstile.BROCKMANN_IN_EXPO)
                                            .start();
                                        final int oldH = visRow.getHeight();
                                        visRow.postDelayed(() -> {
                                            animatingUpdateIds.remove(fEx.id);
                                            if (isFinishing()) return;
                                            applyUpdatedMsgFields(fEx, fUp, fMediaChanged);
                                            turnstileOldHeights.put(fEx.id, oldH);
                                            turnstileEnterIds.add(fEx.id);
                                            if (adapter != null) adapter.notifyDataSetChanged();
                                        }, 255L);
                                    } else if (!animatingUpdateIds.contains(ex.id)) {
                                        applyUpdatedMsgFields(ex, updated, mediaChanged);
                                        addedNew = true;
                                    }
                                } else if (ex.uploadedBytes != updated.uploadedBytes || ex.totalBytes != updated.totalBytes) {
                                    ex.uploadedBytes = updated.uploadedBytes;
                                    ex.totalBytes = updated.totalBytes;
                                    TextView mbTv = uploadMbViews.get(ex.id);
                                    if (mbTv != null) mbTv.setText(formatUploadBytes(ex.uploadedBytes, ex.totalBytes));
                                }
                                break;
                            }
                        }
                        if (!matched && updated.albumId != 0 && !updated.mediaUrl.isEmpty()) {
                            for (MessageItem ex : messages) {
                                if (ex.albumId == updated.albumId) {
                                    int aIdx = ex.albumMsgIds.indexOf(mid);
                                    if (aIdx >= 0) {
                                        if (!updated.mediaUrl.equals(ex.albumUrls.get(aIdx))) {
                                            ex.albumUrls.set(aIdx, updated.mediaUrl);
                                            addedNew = true;
                                        }
                                    } else if (!ex.albumUrls.contains(updated.mediaUrl)) {
                                        ex.albumMsgIds.add(mid);
                                        ex.albumUrls.add(updated.mediaUrl);
                                        addedNew = true;
                                    }
                                    if (updated.uploading && !ex.uploading) {
                                        ex.uploading = true;
                                        addedNew = true;
                                    }
                                    break;
                                }
                            }
                        }
                        continue;
                    }
                    MessageItem m = parseMsg(o);
                    if (mid > 0) seenIds.add(mid);
                    boolean isReplacedPending = false;
                    if (initialLoadDone && m.out && (m.id % 1048576L == 0) && removedPendingOut > 0) {
                        animatedIds.add(m.id);
                        removedPendingOut--;
                        isReplacedPending = true;
                    }
                    if (initialLoadDone && !isReplacedPending) {
                        if (m.out) hasNewOut = true;
                        else hasNewIn = true;
                    }
                    messages.add(m);
                    addedNew = true;
                }
                if (!initialLoadDone) {
                    for (MessageItem mi : messages) animatedIds.add(mi.id);
                    initialLoadDone = true;
                    updateBottomJoinState();
                }
                if (addedNew) {
                    java.util.Collections.sort(messages, (a, b) -> Long.compare(a.id, b.id));
                    mergeAlbums();
                    adapter.notifyDataSetChanged();
                    if (!messages.isEmpty()) {
                        final int targetPos = messages.size() - 1;
                        if (scrollBottom || firstReveal) {
                            listView.setSelection(targetPos);
                        } else if (hasNewOut || (hasNewIn && wasNearBottom)) {
                            listView.post(() -> listView.smoothScrollToPosition(targetPos));
                        }
                    }
                    if (hasNewOut) {
                        com.metrogram.app.util.WpSoundHelper.playInChatOutgoing(ChatActivity.this);
                    } else if (hasNewIn) {
                        com.metrogram.app.util.WpSoundHelper.playInChatIncoming(ChatActivity.this);
                    }
                }
                boolean anyUpNow = false;
                for (MessageItem mi : messages) if (mi.uploading) { anyUpNow = true; break; }
                handler.removeCallbacks(uploadProgressTick);
                if (anyUpNow) handler.postDelayed(uploadProgressTick, 120);
                if (firstReveal) {
                    if (chatLoader != null && chatLoader.getVisibility() == View.VISIBLE) {
                        chatLoader.animate().alpha(0f).setDuration(150).withEndAction(() -> chatLoader.setVisibility(View.GONE)).start();
                    }
                    listView.post(() -> {
                        if (pendingJumpMsgId > 0) {
                            long jId = pendingJumpMsgId;
                            pendingJumpMsgId = 0;
                            jumpToMsgIdOrFetch(jId);
                        } else if (!messages.isEmpty()) {
                            listView.setSelection(Math.max(0, listView.getCount() - 1));
                        }
                        listView.setAlpha(1f);
                        listView.setVisibility(View.VISIBLE);
                        if (initialLoadDone && !messages.isEmpty() && !ThemeManager.isLegacyAnimations(ChatActivity.this)) {
                            chatEnterAnimUntilMs = android.os.SystemClock.uptimeMillis() + 650L;
                            handler.removeCallbacks(pollTask);
                            handler.postDelayed(pollTask, 2500);
                            com.metrogram.app.ui.MetroTurnstile.playListRowsEnter(listView, 15);
                        }
                    });
                }
            } else if (firstReveal) {
                if (chatLoader != null) chatLoader.setVisibility(View.GONE);
                listView.setVisibility(View.VISIBLE);
                // Do not play entrance animation until real loading completes (initialLoadDone)
                if (initialLoadDone && !messages.isEmpty() && !ThemeManager.isLegacyAnimations(ChatActivity.this)) {
                    chatEnterAnimUntilMs = android.os.SystemClock.uptimeMillis() + 650L;
                    com.metrogram.app.ui.MetroTurnstile.playListRowsEnter(listView, 15);
                }
            }
        });
    }

    private void loadOlderHistory() {
        if (messages.isEmpty() || loadingOlder || !hasMoreOlder) return;
        long oldestId = messages.get(0).id;
        if (oldestId <= 1) { hasMoreOlder = false; return; }
        loadingOlder = true;
        final String reqThreadId = activeThreadId;
        if (isCommentThread && ("0".equals(reqThreadId) || reqThreadId == null || reqThreadId.isEmpty())) {
            loadingOlder = false;
            return;
        }
        ApiClient.getJson(this, "/fetch_more_history?id=" + ApiClient.enc(chatId) + "&thread_id=" + ApiClient.enc(reqThreadId) + (isCommentThread ? "&comment_thread=1" : "") + "&before_id=" + oldestId, (c, j, e) -> {
            loadingOlder = false;
            if (!reqThreadId.equals(activeThreadId)) return;
            if (c == 200 && j != null) {
                JSONArray arr = j.optJSONArray("messages");
                if (arr == null || arr.length() == 0) {
                    if (emptyHistoryRetries < 2) {
                        emptyHistoryRetries++;
                        handler.postDelayed(this::loadOlderHistory, 350);
                    } else {
                        hasMoreOlder = false;
                    }
                    return;
                }
                emptyHistoryRetries = 0;
                List<MessageItem> prep = new ArrayList<>();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    long mid = o.optLong("id", 0);
                    if (mid > 0 && seenIds.contains(mid)) continue;
                    if (mid > 0) seenIds.add(mid);
                    prep.add(parseMsg(o));
                }
                if (!prep.isEmpty()) {
                    View firstChild = listView.getChildAt(0);
                    int topOffset = firstChild != null ? firstChild.getTop() : 0;
                    int oldPos = listView.getFirstVisiblePosition();
                    long anchorId = (oldPos >= 0 && oldPos < messages.size()) ? messages.get(oldPos).id : 0;
                    messages.addAll(0, prep);
                    java.util.Collections.sort(messages, (a, b) -> Long.compare(a.id, b.id));
                    mergeAlbums();
                    adapter.notifyDataSetChanged();
                    int newPos = prep.size();
                    if (anchorId != 0) {
                        for (int k = 0; k < messages.size(); k++) {
                            if (messages.get(k).id == anchorId) { newPos = k; break; }
                        }
                    }
                    listView.setSelectionFromTop(newPos, topOffset);
                } else {
                    hasMoreOlder = false;
                }
            }
        });
    }

    private static String cleanMediaCaption(String t) {
        if (t == null) return "";
        String s = t.replaceFirst("^\\s*[^\\w\\[]*\\[(Фото|Видео|Стикер|Кружок|Голосовое|Аудио|Photo|Video|Sticker|Voice|Audio|GIF|Медиа)\\]\\s*", "").trim();
        String low = s.toLowerCase();
        if (low.equals("фото") || low.equals("видео") || low.equals("кружок") || low.equals("стикер")
            || low.equals("голосовое") || low.equals("голосовое сообщение") || low.equals("аудио")) {
            return "";
        }
        return s;
    }

    private void mergeAlbums() {
        for (int i = 0; i < messages.size(); i++) {
            MessageItem cur = messages.get(i);
            if (cur.albumId == 0 || cur.mediaUrl.isEmpty()) continue;
            if (cur.albumUrls.isEmpty()) {
                cur.albumUrls.add(cur.mediaUrl);
                cur.albumMsgIds.add(cur.id);
            } else if (cur.albumMsgIds.isEmpty()) {
                cur.albumMsgIds.add(cur.id);
            }
            int j = i + 1;
            while (j < messages.size() && messages.get(j).albumId == cur.albumId && !messages.get(j).mediaUrl.isEmpty()) {
                MessageItem nx = messages.get(j);
                String u = nx.mediaUrl;
                int existingIdx = cur.albumMsgIds.indexOf(nx.id);
                if (existingIdx >= 0) {
                    if (!u.equals(cur.albumUrls.get(existingIdx))) cur.albumUrls.set(existingIdx, u);
                } else if (!cur.albumUrls.contains(u)) {
                    cur.albumMsgIds.add(nx.id);
                    cur.albumUrls.add(u);
                }
                if (nx.uploading) cur.uploading = true;
                if (nx.hasSpoiler) cur.hasSpoiler = true;
                cur.uploadedBytes += nx.uploadedBytes;
                cur.totalBytes += nx.totalBytes;
                if (cur.text.isEmpty() && !nx.text.isEmpty()) {
                    cur.text = nx.text;
                    cur.html = nx.html;
                }
                if (nx.hasComments) {
                    if (!cur.hasComments) cur.commentPostId = nx.commentPostId > 0 ? nx.commentPostId : nx.id;
                    cur.hasComments = true;
                }
                if (nx.replyCount > cur.replyCount) {
                    cur.replyCount = nx.replyCount;
                    if (nx.commentPostId > 0 || nx.id > 0) cur.commentPostId = nx.commentPostId > 0 ? nx.commentPostId : nx.id;
                }
                messages.remove(j);
            }
        }
    }

    private MessageItem parseMsg(JSONObject o) {
        MessageItem m = new MessageItem();
        m.id = o.optLong("id", 0);
        m.text = o.optString("text", "");
        m.html = o.optString("html", "");
        m.sender = o.optString("sender", "");
        m.userId = o.optString("user_id", "");
        m.senderRole = o.optString("sender_role", "");
        m.senderTitle = o.optString("sender_title", "");
        m.time = o.optString("time", "");
        m.ts = o.optLong("date_ts", 0L);
        m.out = o.optBoolean("out", false);
        m.read = o.optBoolean("read", false);
        m.pending = o.optBoolean("pending", false) || (m.id % 1048576L != 0);
        m.failed = o.optBoolean("failed", false);
        m.edited = o.optBoolean("edited", false);
        m.isSecret = o.optBoolean("is_secret", false);
        m.hasSpoiler = o.optBoolean("has_spoiler", false);
        m.ttl = o.optInt("ttl", 0);
        m.miniThumb = o.optString("mini_thumb", "");
        m.mediaW = o.optInt("media_w", 0);
        m.mediaH = o.optInt("media_h", 0);
        m.fileSize = o.optLong("file_size", 0L);
        m.fileName = o.optString("file_name", "");
        m.replySender = o.optString("reply_sender", "");
        m.replyText = o.optString("reply_text", "");
        m.stickerUrl = o.optString("sticker_url", "");
        m.stickerTgsUrl = o.optString("sticker_tgs_url", "");
        m.stickerVideoUrl = o.optString("sticker_video_url", "");
        m.stickerSetId = o.optString("sticker_set_id", "");
        m.mediaUrl = o.optString("media_url", "");
        m.audioUrl = o.optString("audio_url", "");
        m.videoUrl = o.optString("video_url", "");
        m.isVideoNote = o.optBoolean("is_video_note", false);
        m.isGif = o.optBoolean("is_gif", false);
        m.forwardFrom = o.optString("forward_from", "");
        m.hasComments = o.optBoolean("has_comments", false);
        m.replyCount = o.optInt("reply_count", 0);
        m.isService = o.optBoolean("is_service", false);
        m.pinMsgId = o.optLong("pin_msg_id", 0L);
        m.fileUrl = o.optString("file_url", "");
        m.fileThumbUrl = o.optString("file_thumb_url", "");
        try { m.albumId = Long.parseLong(o.optString("album_id", "0")); } catch (Exception ignored) {}
        m.uploading = o.optBoolean("uploading", false);
        m.uploadedBytes = o.optLong("uploaded_bytes", 0);
        m.totalBytes = o.optLong("total_bytes", 0);
        if (m.mediaUrl.isEmpty() && !m.html.isEmpty()) {
            java.util.regex.Matcher pm = java.util.regex.Pattern.compile("src=[\"'](/photo\\?[^\"']+)[\"']").matcher(m.html);
            if (pm.find()) m.mediaUrl = pm.group(1);
        }
        if (m.stickerUrl.isEmpty() && !m.html.isEmpty()) {
            java.util.regex.Matcher sm = java.util.regex.Pattern.compile("src=[\"'](/sticker[^\"']+)[\"']").matcher(m.html);
            if (sm.find()) m.stickerUrl = sm.group(1);
        }
        if (m.audioUrl.isEmpty() && !m.html.isEmpty()) {
            java.util.regex.Matcher am = java.util.regex.Pattern.compile("(/audio\\?[^\"'<> ]+)").matcher(m.html);
            if (am.find()) m.audioUrl = am.group(1);
        }
        if (m.videoUrl.isEmpty() && !m.html.isEmpty()) {
            java.util.regex.Matcher vm = java.util.regex.Pattern.compile("(/video\\?[^\"'<> ]+)").matcher(m.html);
            if (vm.find()) m.videoUrl = vm.group(1);
        }
        if (!m.isVideoNote && !m.html.isEmpty() && m.html.contains("video-note-player")) {
            m.isVideoNote = true;
        }
        if (!m.videoUrl.isEmpty() && m.mediaUrl.isEmpty() && !m.html.isEmpty()) {
            java.util.regex.Matcher tm = java.util.regex.Pattern.compile("(/video_thumb\\?[^\"'<> ]+)").matcher(m.html);
            if (tm.find()) m.mediaUrl = tm.group(1);
        }
        m.replyToId = o.optLong("reply_to_id", 0);
        if (m.replyToId == 0 && !m.html.isEmpty() && m.html.contains("data-reply-id")) {
            java.util.regex.Matcher rdm = java.util.regex.Pattern.compile("data-reply-id=[\"'](\\d+)[\"']").matcher(m.html);
            if (rdm.find()) {
                try { m.replyToId = Long.parseLong(rdm.group(1)); } catch (Exception ignored) {}
            }
        }
        if (m.replyText.isEmpty() && !m.html.isEmpty() && m.html.contains("reply-quote")) {
            java.util.regex.Matcher rm = java.util.regex.Pattern.compile(
                "<b[^>]*class=[\"']reply-sender[\"'][^>]*>(.*?)</b><br[^>]*>(.*?)</div>",
                java.util.regex.Pattern.DOTALL
            ).matcher(m.html);
            if (rm.find()) {
                m.replySender = android.text.Html.fromHtml(rm.group(1)).toString().trim();
                m.replyText = android.text.Html.fromHtml(rm.group(2)).toString().trim();
            }
        }
        m.pollJson = o.optJSONObject("poll");
        m.linkPreview = o.optJSONObject("link_preview");
        m.inlineButtons = o.optJSONArray("inline_buttons");
        m.richBlocks = o.optJSONArray("rich_blocks");
        if (m.inlineButtons == null) m.inlineButtons = o.optJSONArray("buttons");
        JSONArray rx = o.optJSONArray("reactions");
        if (rx != null) {
            for (int i = 0; i < rx.length(); i++) {
                JSONObject ro = rx.optJSONObject(i);
                if (ro != null) {
                    String rEmo = ro.optString("emoji");
                    m.reactions.add(rEmo + " " + ro.optInt("count", 1));
                    if (ro.optBoolean("chosen", false)) m.chosenReactions.add(rEmo.replace("\uFE0F", ""));
                }
            }
        }
        return m;
    }

    private void updateSendBtnIcon() {
        if (btnSend == null) return;
        if (isSearchMode) {
            btnSend.setIcon(MetroCircleButton.IconType.SEARCH);
        } else if (editingMsgId == 0 && (msgInput == null || msgInput.getText().toString().trim().isEmpty())) {
            btnSend.setIcon(recordVideoNoteMode ? MetroCircleButton.IconType.VIDEO_NOTE : MetroCircleButton.IconType.MIC);
        } else {
            btnSend.setIcon(MetroCircleButton.IconType.SEND);
        }
    }

    private void startActiveRecording(boolean isVideo) {
        if (android.os.Build.VERSION.SDK_INT >= 23) {
            java.util.List<String> need = new java.util.ArrayList<>();
            if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                need.add(android.Manifest.permission.RECORD_AUDIO);
            }
            if (isVideo && checkSelfPermission(android.Manifest.permission.CAMERA) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                need.add(android.Manifest.permission.CAMERA);
            }
            if (!need.isEmpty()) {
                requestPermissions(need.toArray(new String[0]), 301);
                return;
            }
        }
        recordingIsVideo = isVideo;
        recordingLocked = false;
        recordingActive = true;
        recStartMs = System.currentTimeMillis();
        normalFormBar.setVisibility(View.GONE);
        syncWmInputRowVisibility();
        recordBar.animate().cancel();
        recordBar.setVisibility(View.VISIBLE);
        recordBar.setAlpha(0f);
        recordBar.setTranslationY(ThemeManager.dp(this, 14));
        recordBar.animate().alpha(1f).translationY(0f).setDuration(170).setInterpolator(new DecelerateInterpolator()).start();
        recCancelBtn.setVisibility(View.GONE);
        recSendBtn.setVisibility(View.GONE);
        recHintTv.setText(Strings.get(this, "rec_hint"));
        recTimerTv.setText("● 0:00");
        handler.post(recTimerTick);
        handler.removeCallbacks(recAmpTick);
        handler.post(recAmpTick);

        if (isVideo) {
            useFrontCamera = !ThemeManager.isStartVideoRearCamera(this);
            videoNoteOverlay.animate().cancel();
            videoNoteOverlay.setVisibility(View.VISIBLE);
            videoNoteOverlay.setAlpha(0f);
            videoNoteOverlay.animate().alpha(1f).setDuration(200).start();
            if (vnCircle != null) {
                vnCircle.animate().cancel();
                vnCircle.setScaleX(0.55f);
                vnCircle.setScaleY(0.55f);
                vnCircle.setAlpha(0f);
                vnCircle.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(250)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(1.25f)).start();
            }
            if (vnRingView != null) {
                vnRingView.animate().cancel();
                vnRingView.setScaleX(0.6f);
                vnRingView.setScaleY(0.6f);
                vnRingView.animate().scaleX(1f).scaleY(1f).setDuration(260)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(1.15f)).start();
            }
            if (videoNotePreview.isAvailable()) {
                startCircularVideoRecorder(videoNotePreview.getSurfaceTexture());
            } else {
                videoNotePreview.setSurfaceTextureListener(new android.view.TextureView.SurfaceTextureListener() {
                    @Override public void onSurfaceTextureAvailable(android.graphics.SurfaceTexture st, int w, int h) {
                        if (recordingActive && recordingIsVideo) startCircularVideoRecorder(st);
                    }
                    @Override public void onSurfaceTextureSizeChanged(android.graphics.SurfaceTexture st, int w, int h) {}
                    @Override public boolean onSurfaceTextureDestroyed(android.graphics.SurfaceTexture st) { return true; }
                    @Override public void onSurfaceTextureUpdated(android.graphics.SurfaceTexture st) {}
                });
            }
        } else {
            startVoiceRecorderOnly();
        }
    }

    private void lockActiveRecording() {
        if (!recordingActive || recordingLocked) return;
        recordingLocked = true;
        recHintTv.setText(Strings.get(this, "rec_locked"));
        recCancelBtn.setVisibility(View.VISIBLE);
        recSendBtn.setVisibility(View.VISIBLE);
    }

    private void startVoiceRecorderOnly() {
        try {
            recFile = new java.io.File(getCacheDir(), "voice_" + System.currentTimeMillis() + ".m4a");
            mediaRec = new android.media.MediaRecorder();
            try {
                mediaRec.setAudioSource(android.media.MediaRecorder.AudioSource.MIC);
                mediaRec.setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4);
                mediaRec.setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC);
                mediaRec.setAudioSamplingRate(44100);
                mediaRec.setAudioEncodingBitRate(96000);
                mediaRec.setOutputFile(recFile.getAbsolutePath());
                mediaRec.prepare();
            } catch (Exception e1) {
                try {
                    mediaRec.reset();
                    mediaRec.setAudioSource(android.media.MediaRecorder.AudioSource.MIC);
                    mediaRec.setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4);
                    mediaRec.setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC);
                    mediaRec.setOutputFile(recFile.getAbsolutePath());
                    mediaRec.prepare();
                } catch (Exception e2) {
                    mediaRec.reset();
                    recFile = new java.io.File(getCacheDir(), "voice_" + System.currentTimeMillis() + ".3gp");
                    mediaRec.setAudioSource(android.media.MediaRecorder.AudioSource.MIC);
                    mediaRec.setOutputFormat(android.media.MediaRecorder.OutputFormat.THREE_GPP);
                    mediaRec.setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AMR_NB);
                    mediaRec.setOutputFile(recFile.getAbsolutePath());
                    mediaRec.prepare();
                }
            }
            mediaRec.start();
        } catch (Exception ex) {
            stopAndFinishRecording(false);
            android.widget.Toast.makeText(this, Strings.isEn(this) ? "Failed to start recording" : "Не удалось начать запись", android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    @SuppressWarnings("deprecation")
    private void flipVideoNoteCamera() {
        useFrontCamera = !useFrontCamera;
        if (flipCamBtn != null) {
            flipCamBtn.animate().rotationBy(180f).setDuration(240).setInterpolator(new DecelerateInterpolator()).start();
        }
        if (vnCircle != null) {
            vnCircle.animate().cancel();
            vnCircle.animate().rotationY(90f).setDuration(110).withEndAction(() -> {
                vnCircle.setRotationY(-90f);
                vnCircle.animate().rotationY(0f).setDuration(140).setInterpolator(new DecelerateInterpolator()).start();
            }).start();
        }
        if (!recordingActive || !recordingIsVideo) return;
        try {
            if (squareRec != null) {
                try { squareRec.stopAndRelease(); } catch (Exception ignored) {}
                squareRec = null;
                recCamera = null;
            }
            if (mediaRec != null) {
                try { mediaRec.stop(); } catch (Exception ignored) {}
                try { mediaRec.release(); } catch (Exception ignored) {}
                mediaRec = null;
            }
            if (recCamera != null) {
                try { recCamera.lock(); } catch (Exception ignored) {}
                try { recCamera.stopPreview(); } catch (Exception ignored) {}
                try { recCamera.release(); } catch (Exception ignored) {}
                recCamera = null;
            }
            if (recFile != null && recFile.exists()) {
                try { recFile.delete(); } catch (Exception ignored) {}
            }
            recStartMs = System.currentTimeMillis();
            if (videoNotePreview != null && videoNotePreview.isAvailable()) {
                startCircularVideoRecorder(videoNotePreview.getSurfaceTexture());
            }
        } catch (Exception ignored) {}
    }

    private final Object recCamLock = new Object();

    @SuppressWarnings("deprecation")
    private void startCircularVideoRecorder(final android.graphics.SurfaceTexture st) {
        new Thread(() -> {
          synchronized (recCamLock) {
            if (!recordingActive || !recordingIsVideo) return;
            try {
            int targetFacing = useFrontCamera
                ? android.hardware.Camera.CameraInfo.CAMERA_FACING_FRONT
                : android.hardware.Camera.CameraInfo.CAMERA_FACING_BACK;
            int camId = 0;
            int camOrientation = 90;
            int count = android.hardware.Camera.getNumberOfCameras();
            for (int i = 0; i < count; i++) {
                android.hardware.Camera.CameraInfo info = new android.hardware.Camera.CameraInfo();
                android.hardware.Camera.getCameraInfo(i, info);
                if (info.facing == targetFacing) {
                    camId = i;
                    camOrientation = info.orientation;
                    break;
                }
            }
            try {
                recCamera = android.hardware.Camera.open(camId);
            } catch (Exception ce) {
                recCamera = android.hardware.Camera.open();
            }
            android.hardware.Camera.Parameters params = recCamera.getParameters();
            int vidW = 640, vidH = 480;
            int bestSq = 0;
            java.util.List<android.hardware.Camera.Size> sizes = params.getSupportedVideoSizes();
            if (sizes == null || sizes.isEmpty()) sizes = params.getSupportedPreviewSizes();
            if (sizes != null && !sizes.isEmpty()) {
                for (android.hardware.Camera.Size sz : sizes) {
                    if (sz.width == sz.height && sz.width >= 320 && sz.width <= 640) {
                        if (bestSq == 0 || Math.abs(sz.width - 480) < Math.abs(bestSq - 480)) {
                            bestSq = sz.width;
                        }
                    }
                }
                if (bestSq > 0) {
                    vidW = bestSq;
                    vidH = bestSq;
                } else {
                    android.hardware.Camera.Size bestRect = null;
                    int bestDiff = Integer.MAX_VALUE;
                    for (android.hardware.Camera.Size sz : sizes) {
                        if (sz.width <= 1280 && sz.height <= 720) {
                            int diff = Math.abs(sz.width - 640) + Math.abs(sz.height - 480);
                            if (diff < bestDiff) { bestDiff = diff; bestRect = sz; }
                        }
                    }
                    if (bestRect == null) bestRect = sizes.get(0);
                    vidW = bestRect.width;
                    vidH = bestRect.height;
                }
            }
            int prevW = vidW, prevH = vidH;
            try {
                java.util.List<android.hardware.Camera.Size> pSizes = params.getSupportedPreviewSizes();
                if (pSizes != null && !pSizes.isEmpty()) {
                    android.hardware.Camera.Size bestPrev = pSizes.get(0);
                    int bestP = Integer.MAX_VALUE;
                    for (android.hardware.Camera.Size psz : pSizes) {
                        int d = Math.abs(psz.width - vidW) + Math.abs(psz.height - vidH);
                        if (d < bestP) { bestP = d; bestPrev = psz; }
                    }
                    prevW = bestPrev.width;
                    prevH = bestPrev.height;
                    params.setPreviewSize(prevW, prevH);
                    recCamera.setParameters(params);
                }
            } catch (Exception ignored) {}

            recFile = new java.io.File(getCacheDir(), "vnote_" + System.currentTimeMillis() + ".mp4");
            if (bestSq == 0) {
                final int dispW = videoNotePreview != null ? videoNotePreview.getWidth() : 480;
                final int dispH = videoNotePreview != null ? videoNotePreview.getHeight() : 480;
                squareRec = new com.metrogram.app.util.SquareCameraRecorder();
                squareRec.start(recCamera, camOrientation, useFrontCamera, prevW, prevH, st, dispW, dispH, recFile, () -> runOnUiThread(() -> {
                    stopAndFinishRecording(false);
                    android.widget.Toast.makeText(ChatActivity.this, Strings.isEn(ChatActivity.this) ? "Failed to start video note camera" : "Не удалось запустить камеру кружка", android.widget.Toast.LENGTH_SHORT).show();
                }));
                return;
            }

            try { recCamera.setDisplayOrientation(90); } catch (Exception ignored) {}
            recCamera.setPreviewTexture(st);
            recCamera.startPreview();
            recCamera.unlock();

            mediaRec = new android.media.MediaRecorder();
            try {
                mediaRec.setCamera(recCamera);
                mediaRec.setAudioSource(android.media.MediaRecorder.AudioSource.MIC);
                mediaRec.setVideoSource(android.media.MediaRecorder.VideoSource.CAMERA);
                mediaRec.setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4);
                mediaRec.setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC);
                mediaRec.setAudioSamplingRate(44100);
                mediaRec.setAudioEncodingBitRate(96000);
                mediaRec.setVideoEncoder(android.media.MediaRecorder.VideoEncoder.H264);
                mediaRec.setVideoSize(vidW, vidH);
                mediaRec.setVideoEncodingBitRate(1000000);
                mediaRec.setOrientationHint(camOrientation);
                mediaRec.setOutputFile(recFile.getAbsolutePath());
                mediaRec.prepare();
            } catch (Exception sqEx) {
                mediaRec.reset();
                mediaRec.setCamera(recCamera);
                mediaRec.setAudioSource(android.media.MediaRecorder.AudioSource.CAMCORDER);
                mediaRec.setVideoSource(android.media.MediaRecorder.VideoSource.CAMERA);
                mediaRec.setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4);
                mediaRec.setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC);
                mediaRec.setAudioSamplingRate(44100);
                mediaRec.setAudioEncodingBitRate(96000);
                mediaRec.setVideoEncoder(android.media.MediaRecorder.VideoEncoder.H264);
                mediaRec.setVideoSize(vidW, vidH);
                mediaRec.setOrientationHint(camOrientation);
                mediaRec.setOutputFile(recFile.getAbsolutePath());
                mediaRec.prepare();
            }
            if (!recordingActive || !recordingIsVideo) {
                try { mediaRec.release(); } catch (Exception ignored) {}
                mediaRec = null;
                try { recCamera.lock(); recCamera.stopPreview(); recCamera.release(); } catch (Exception ignored) {}
                recCamera = null;
                return;
            }
            mediaRec.start();
        } catch (Exception ex) {
            runOnUiThread(() -> {
                stopAndFinishRecording(false);
                android.widget.Toast.makeText(ChatActivity.this, Strings.isEn(ChatActivity.this) ? "Failed to start video note camera" : "Не удалось запустить камеру кружка", android.widget.Toast.LENGTH_SHORT).show();
            });
        }
          }
        }).start();
    }

    @SuppressWarnings("deprecation")
    private void stopAndFinishRecording(boolean send) {
        if (!recordingActive) return;
        recordingActive = false;
        recordingLocked = false;
        handler.removeCallbacks(recTimerTick);
        handler.removeCallbacks(recAmpTick);
        recordBar.setVisibility(View.GONE);
        normalFormBar.setVisibility(View.VISIBLE);
        syncWmInputRowVisibility();
        if (videoNoteOverlay.getVisibility() == View.VISIBLE) {
            videoNoteOverlay.animate().cancel();
            if (vnCircle != null) {
                vnCircle.animate().scaleX(0.75f).scaleY(0.75f).alpha(0f).setDuration(150).start();
            }
            videoNoteOverlay.animate().alpha(0f).setDuration(160).withEndAction(() -> {
                videoNoteOverlay.setVisibility(View.GONE);
                videoNoteOverlay.setAlpha(1f);
                if (vnCircle != null) { vnCircle.setScaleX(1f); vnCircle.setScaleY(1f); vnCircle.setAlpha(1f); }
            }).start();
        }

        if (squareRec != null) {
            try { squareRec.stopAndRelease(); } catch (Exception ignored) {}
            squareRec = null;
            recCamera = null;
        }
        try {
            if (mediaRec != null) {
                mediaRec.stop();
                mediaRec.release();
            }
        } catch (Exception ignored) {
            send = false;
        }
        mediaRec = null;

        if (recCamera != null) {
            try { recCamera.lock(); } catch (Exception ignored) {}
            try { recCamera.stopPreview(); } catch (Exception ignored) {}
            try { recCamera.release(); } catch (Exception ignored) {}
            recCamera = null;
        }

        final java.io.File outF = recFile;
        final boolean wasVid = recordingIsVideo;
        final int durSec = Math.max(1, (int) ((System.currentTimeMillis() - recStartMs) / 1000L));
        recFile = null;

        if (send && outF != null && outF.exists() && outF.length() > 1024) {
            new Thread(() -> {
                try (java.io.FileInputStream fis = new java.io.FileInputStream(outF)) {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = fis.read(buf)) > 0) bos.write(buf, 0, n);
                    String ep = wasVid ? "/upload_video_note" : "/upload_voice";
                    String fld = wasVid ? "video_note" : "voice";
                    ApiClient.uploadBytes(this, ep + "?id=" + ApiClient.enc(chatId) + "&thread_id=" + ApiClient.enc(activeThreadId) + "&dur=" + durSec, fld, outF.getName(), bos.toByteArray(),
                        (c, j, e) -> fetchMessages(true));
                } catch (Exception ignored) {}
            }).start();
        } else if (outF != null && outF.exists()) {
            try { outF.delete(); } catch (Exception ignored) {}
        }
    }

    private String getMessagePreviewLabel(MessageItem m) {
        if (m == null) return "";
        if (m.text != null && !m.text.trim().isEmpty()) return m.text;
        if (!m.stickerUrl.isEmpty() || !m.stickerTgsUrl.isEmpty() || !m.stickerVideoUrl.isEmpty()) return Strings.get(this, "sticker");
        if (m.isVideoNote) return Strings.get(this, "video_note");
        if (m.isGif) return "GIF";
        if (!m.videoUrl.isEmpty()) return Strings.get(this, "video");
        if (!m.audioUrl.isEmpty()) return Strings.get(this, "voice_audio");
        if (!m.mediaUrl.isEmpty() || !m.albumUrls.isEmpty()) return Strings.get(this, "photo");
        if (!m.fileUrl.isEmpty()) return Strings.get(this, "file_word");
        return Strings.isEn(this) ? "Message" : "Сообщение";
    }

    private void onSendOrSearchClick() {
        String txt = msgInput.getText().toString().trim();
        if (txt.isEmpty()) return;
        if (isSearchMode) {
            ApiClient.getJson(this, "/search_in_chat?id=" + ApiClient.enc(chatId) + "&q=" + ApiClient.enc(txt), (c, j, e) -> {
                searchMatches.clear();
                if (c == 200 && j != null) {
                    JSONArray arr = j.optJSONArray("matches");
                    if (arr != null) for (int i = 0; i < arr.length(); i++) searchMatches.add(arr.optLong(i));
                }
                searchIdx = searchMatches.isEmpty() ? -1 : 0;
                updateSearchCount();
                if (searchIdx >= 0) jumpToMsgIdOrFetch(searchMatches.get(searchIdx));
            });
            return;
        }
        long now = System.currentTimeMillis();
        if (txt.equals(lastSendTxt) && (now - lastSendAt) < 600) return;
        lastSendTxt = txt;
        lastSendAt = now;
        final String entsJson = extractInputEntitiesJson(msgInput.getText(), txt);
        msgInput.setText("");

        if (editingMsgId > 0) {
            long eid = editingMsgId;
            cancelReplyOrEdit();
            String eq = "/edit_message?id=" + ApiClient.enc(chatId) + "&msg_id=" + eid + "&text=" + ApiClient.enc(txt);
            if (!entsJson.isEmpty()) eq += "&entities=" + ApiClient.enc(entsJson);
            ApiClient.getJson(this, eq,
                (c, j, e) -> { seenIds.clear(); messages.clear(); fetchMessages(true); });
            return;
        }

        if (ThemeManager.isDemoMode(this) || (chatId != null && chatId.startsWith("demo_"))) {
            cancelReplyOrEdit();
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault());
            addDemoMsg(nextDemoMsgId++, txt, true, sdf.format(new java.util.Date()), System.currentTimeMillis() / 1000L, "", "");
            adapter.notifyDataSetChanged();
            if (listView != null) listView.setSelection(Math.max(0, messages.size() - 1));
            return;
        }
        String q = "/send?id=" + ApiClient.enc(chatId) + "&thread_id=" + ApiClient.enc(activeThreadId) + "&text=" + ApiClient.enc(txt);
        if (!entsJson.isEmpty()) q += "&entities=" + ApiClient.enc(entsJson);
        if (replyToId > 0) q += "&reply_to=" + replyToId;
        cancelReplyOrEdit();
        ApiClient.getJson(this, q, (c, j, e) -> fetchMessages(true));
    }

    private void cancelReplyOrEdit() {
        replyToId = 0;
        editingMsgId = 0;
        replyBar.setVisibility(View.GONE);
    }

    private void setReplyBarText(String txt) {
        if (replyInfoTv == null) return;
        String t = txt != null ? txt : "";
        if (hasEmojiChars(t)) {
            replyInfoTv.setText(renderRichHtml(android.text.TextUtils.htmlEncode(t), replyInfoTv));
        } else {
            replyInfoTv.setText(t);
        }
    }

    private void updateMsgSelectUi() {
        if (msgSelectMode) {
            if (selectedMsgIds.isEmpty()) {
                exitMsgSelectMode();
                return;
            }
            titleWrap.setVisibility(View.GONE);
            btnMore.setVisibility(View.GONE);
            topActionsWrap.setVisibility(View.GONE);
            msgSelectBar.setVisibility(View.VISIBLE);
            msgSelCountTv.setText(String.valueOf(selectedMsgIds.size()));
        } else {
            msgSelectBar.setVisibility(View.GONE);
            titleWrap.setVisibility(View.VISIBLE);
            titleWrap.setAlpha(1f);
            titleWrap.setTranslationX(0);
            btnMore.setVisibility(View.VISIBLE);
        }
    }

    private static android.text.style.ClickableSpan findClickableSpanAt(TextView tv, View row, MotionEvent e) {
        if (tv == null || !(tv.getText() instanceof android.text.Spanned) || tv.getLayout() == null) return null;
        int[] tvLoc = new int[2];
        int[] rowLoc = new int[2];
        tv.getLocationOnScreen(tvLoc);
        row.getLocationOnScreen(rowLoc);
        int x = Math.round(e.getX() + rowLoc[0] - tvLoc[0]) - tv.getTotalPaddingLeft() + tv.getScrollX();
        int y = Math.round(e.getY() + rowLoc[1] - tvLoc[1]) - tv.getTotalPaddingTop() + tv.getScrollY();
        if (x < 0 || y < 0 || x > tv.getWidth() || y > tv.getHeight()) return null;
        android.text.Layout layout = tv.getLayout();
        int line = layout.getLineForVertical(y);
        int off = layout.getOffsetForHorizontal(line, x);
        android.text.style.ClickableSpan[] links = ((android.text.Spanned) tv.getText())
            .getSpans(off, off, android.text.style.ClickableSpan.class);
        return (links != null && links.length > 0) ? links[0] : null;
    }

    private void showSelectableTextDialog(final String text) {
        if (text == null || text.isEmpty()) return;
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        final EditText et = new EditText(this);
        et.setText(text);
        et.setTextSize(ThemeManager.sp(this, 16));
        et.setTextColor(ThemeManager.textColor(this));
        et.setBackgroundColor(Color.TRANSPARENT);
        et.setTextIsSelectable(true);
        et.setShowSoftInputOnFocus(false);
        et.setCursorVisible(true);
        int pad = ThemeManager.dp(this, 10);
        et.setPadding(pad, pad, pad, pad);
        sv.addView(et);
        int maxH = Math.round(getResources().getDisplayMetrics().heightPixels * 0.42f);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(sv, new LinearLayout.LayoutParams(-1, -2));

        int wordEnd = 0;
        while (wordEnd < text.length() && !Character.isWhitespace(text.charAt(wordEnd))) {
            wordEnd++;
        }
        final int initEnd = wordEnd > 0 ? wordEnd : Math.min(text.length(), 1);

        ThemeManager.alert(this)
            .setTitle(Strings.isEn(this) ? "Select text" : "Выбор текста")
            .setView(box)
            .setPositiveButton(Strings.isEn(this) ? "Copy" : "Копировать", (d, w) -> {
                int st = Math.max(0, Math.min(et.getSelectionStart(), et.getSelectionEnd()));
                int en = Math.max(0, Math.max(et.getSelectionStart(), et.getSelectionEnd()));
                String out = (en > st && en <= text.length()) ? text.substring(st, en) : text;
                android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("msg", out));
                    android.widget.Toast.makeText(this, Strings.get(this, "copied"), android.widget.Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton(Strings.get(this, "close"), null)
            .show();
        et.post(() -> {
            et.requestFocus();
            try { et.setSelection(0, initEnd); } catch (Exception ignored) {}
        });
    }

    private void toggleMsgSelected(long mid) {
        if (selectedMsgIds.contains(mid)) selectedMsgIds.remove(mid);
        else selectedMsgIds.add(mid);
        updateMsgSelectUi();
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    private void exitMsgSelectMode() {
        msgSelectMode = false;
        selectedMsgIds.clear();
        updateMsgSelectUi();
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    private void copySelectedMessages() {
        if (selectedMsgIds.isEmpty()) return;
        StringBuilder sb = new StringBuilder();
        for (MessageItem mi : messages) {
            if (selectedMsgIds.contains(mi.id) && mi.text != null && !mi.text.isEmpty()) {
                if (sb.length() > 0) sb.append("\n");
                sb.append(mi.text);
            }
        }
        if (sb.length() > 0) {
            android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("WPgram", sb.toString()));
            android.widget.Toast.makeText(this, Strings.get(this, "copied"), android.widget.Toast.LENGTH_SHORT).show();
        }
        exitMsgSelectMode();
    }

    private void forwardSelectedMessages() {
        if (selectedMsgIds.isEmpty()) return;
        StringBuilder sb = new StringBuilder();
        for (Long id : selectedMsgIds) {
            if (sb.length() > 0) sb.append(",");
            sb.append(id);
        }
        exitMsgSelectMode();
        Intent it = new Intent(this, ForwardActivity.class);
        it.putExtra("from_cid", chatId);
        it.putExtra("msg_ids", sb.toString());
        startActivity(it);
    }

    private void confirmDeleteSelectedMessages() {
        if (selectedMsgIds.isEmpty()) return;
        final StringBuilder sb = new StringBuilder();
        for (Long id : selectedMsgIds) {
            if (sb.length() > 0) sb.append(",");
            sb.append(id);
        }
        ThemeManager.alert(this)
            .setMessage(Strings.isEn(this) ? ("Delete selected messages (" + selectedMsgIds.size() + ")?") : ("Удалить выбранные сообщения (" + selectedMsgIds.size() + ")?"))
            .setPositiveButton(Strings.get(this, "yes"), (d, w) -> {
                exitMsgSelectMode();
                ApiClient.getJson(this, "/delete_messages?id=" + ApiClient.enc(chatId) + "&msg_ids=" + ApiClient.enc(sb.toString()),
                    (c, j, e) -> { seenIds.clear(); messages.clear(); fetchMessages(true); });
            })
            .setNegativeButton(Strings.get(this, "cancel"), null)
            .show();
    }

    private void openTopActions() {
        titleWrap.animate().alpha(0f).translationX(-ThemeManager.dp(this, 16)).setDuration(180).withEndAction(() -> titleWrap.setVisibility(View.GONE)).start();
        btnMore.setVisibility(View.GONE);
        topActionsWrap.setVisibility(View.VISIBLE);
        topActionsWrap.setAlpha(0f);
        topActionsWrap.setTranslationX(ThemeManager.dp(this, 20));
        topActionsWrap.animate().alpha(1f).translationX(0).setDuration(200).start();
    }

    private void closeTopActions() {
        topActionsWrap.setVisibility(View.GONE);
        titleWrap.setVisibility(View.VISIBLE);
        titleWrap.setAlpha(1f);
        titleWrap.setTranslationX(0);
        btnMore.setVisibility(View.VISIBLE);
        exitSearchMode();
    }

    private boolean shouldShowBotStartButton() {
        if (!isChatMember || !isBotChat || botStartTriggered) return false;
        if (pendingBotStartParam != null && !pendingBotStartParam.isEmpty()) return true;
        return initialLoadDone && messages.isEmpty();
    }

    private void updateBottomJoinState() {
        if (normalFormBar == null || channelBottomBar == null || joinBottomBar == null) return;
        if (isSearchMode) return;
        if (!isChatMember) {
            normalFormBar.setVisibility(View.GONE);
            channelBottomBar.setVisibility(View.GONE);
            joinBottomBar.setVisibility(View.VISIBLE);
            if (btnJoinChat != null) {
                btnJoinChat.setText("channel".equals(chatType) ? (Strings.isEn(this) ? "FOLLOW" : "ПОДПИСАТЬСЯ") : (Strings.isEn(this) ? "JOIN" : "ВСТУПИТЬ"));
                btnJoinChat.setBackgroundColor(ThemeManager.getAccentColor(this));
            }
        } else if (shouldShowBotStartButton()) {
            normalFormBar.setVisibility(View.GONE);
            channelBottomBar.setVisibility(View.GONE);
            joinBottomBar.setVisibility(View.VISIBLE);
            if (btnJoinChat != null) {
                btnJoinChat.setText(Strings.isEn(this) ? "START" : "СТАРТ");
                btnJoinChat.setBackgroundColor(ThemeManager.getAccentColor(this));
            }
        } else {
            joinBottomBar.setVisibility(View.GONE);
            if ("channel".equals(chatType)) {
                normalFormBar.setVisibility(View.GONE);
                channelBottomBar.setVisibility(View.VISIBLE);
            } else {
                channelBottomBar.setVisibility(View.GONE);
                normalFormBar.setVisibility(View.VISIBLE);
            }
        }
        syncWmInputRowVisibility();
    }

    private void performJoinChat() {
        if (btnJoinChat == null) return;
        if (shouldShowBotStartButton()) {
            final String paramToSend = pendingBotStartParam != null ? pendingBotStartParam : "";
            btnJoinChat.setEnabled(false);
            btnJoinChat.setText(Strings.isEn(this) ? "Starting..." : "Запуск...");
            ApiClient.getJson(this, "/send_bot_start?id=" + ApiClient.enc(chatId) + "&param=" + ApiClient.enc(paramToSend), (c, j, e) -> {
                btnJoinChat.setEnabled(true);
                if (c == 200 && j != null && j.optBoolean("ok", false)) {
                    botStartTriggered = true;
                    pendingBotStartParam = "";
                    updateBottomJoinState();
                    fetchMessages(true);
                } else {
                    updateBottomJoinState();
                    String err = j != null ? j.optString("error", "") : "";
                    android.widget.Toast.makeText(this, !err.isEmpty() ? err : (Strings.isEn(this) ? "Failed to start bot" : "Не удалось запустить бота"), android.widget.Toast.LENGTH_SHORT).show();
                }
            });
            return;
        }
        btnJoinChat.setEnabled(false);
        btnJoinChat.setText(Strings.isEn(this) ? "Joining..." : "Подключение...");
        ApiClient.getJson(this, "/join_chat?id=" + ApiClient.enc(chatId), (c, j, e) -> {
            btnJoinChat.setEnabled(true);
            if (c == 200 && j != null && j.optBoolean("ok", false)) {
                isChatMember = true;
                updateBottomJoinState();
                loadMeta();
            } else {
                updateBottomJoinState();
                String err = j != null ? j.optString("error", "") : "";
                android.widget.Toast.makeText(this, !err.isEmpty() ? err : (Strings.isEn(this) ? "Failed to join" : "Не удалось вступить"), android.widget.Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void enterSearchMode() {
        isSearchMode = true;
        normalFormBar.setVisibility(View.VISIBLE);
        channelBottomBar.setVisibility(View.GONE);
        if (joinBottomBar != null) joinBottomBar.setVisibility(View.GONE);
        syncWmInputRowVisibility();
        searchNavBar.setVisibility(View.VISIBLE);
        msgInput.setHint(Strings.get(this, "search_chat"));
        msgInput.requestFocus();
    }

    private void exitSearchMode() {
        isSearchMode = false;
        searchNavBar.setVisibility(View.GONE);
        msgInput.setHint(Strings.get(this, "write_msg"));
        updateBottomJoinState();
    }

    private void stepSearch(int dir) {
        if (searchMatches.isEmpty()) return;
        searchIdx = (searchIdx + dir + searchMatches.size()) % searchMatches.size();
        updateSearchCount();
        jumpToMsgIdOrFetch(searchMatches.get(searchIdx));
    }

    private void updateSearchCount() {
        searchCountTv.setText(searchMatches.isEmpty() ? "0 / 0" : ((searchIdx + 1) + " / " + searchMatches.size()));
    }

    private void jumpToMsgIdOrFetch(final long mid) {
        for (int i = 0; i < messages.size(); i++) {
            if (messages.get(i).id == mid) {
                listView.setSelectionFromTop(i, ThemeManager.dp(this, 80));
                return;
            }
        }
        android.widget.Toast.makeText(this, Strings.isEn(this) ? "Loading message..." : "Загрузка сообщения...", android.widget.Toast.LENGTH_SHORT).show();
        ApiClient.getJson(this, "/fetch_more_history?id=" + ApiClient.enc(chatId) + "&thread_id=" + ApiClient.enc(activeThreadId) + "&before_id=" + (mid + 10), (c, j, e) -> {
            if (c == 200 && j != null) {
                JSONArray arr = j.optJSONArray("messages");
                if (arr != null && arr.length() > 0) {
                    List<MessageItem> prep = new ArrayList<>();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o == null) continue;
                        long id = o.optLong("id", 0);
                        if (id > 0 && seenIds.contains(id)) continue;
                        if (id > 0) seenIds.add(id);
                        prep.add(parseMsg(o));
                    }
                    if (!prep.isEmpty()) {
                        messages.addAll(0, prep);
                        java.util.Collections.sort(messages, (a, b) -> Long.compare(a.id, b.id));
                        mergeAlbums();
                        adapter.notifyDataSetChanged();
                    }
                }
            }
            for (int i = 0; i < messages.size(); i++) {
                if (messages.get(i).id == mid) {
                    final int targetPos = i;
                    listView.post(() -> listView.setSelectionFromTop(targetPos, ThemeManager.dp(this, 80)));
                    return;
                }
            }
        });
    }

    private void jumpToMsgId(long mid) {
        for (int i = 0; i < messages.size(); i++) {
            if (messages.get(i).id == mid) {
                listView.setSelection(i);
                return;
            }
        }
    }

    private String getDateDayKey(long tsSec) {
        if (tsSec <= 0) return "";
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.setTimeInMillis(tsSec * 1000L);
        return cal.get(java.util.Calendar.YEAR) + "-" + cal.get(java.util.Calendar.DAY_OF_YEAR);
    }

    private String formatDateSeparator(long tsSec) {
        if (tsSec <= 0) return "";
        java.util.Calendar msgCal = java.util.Calendar.getInstance();
        msgCal.setTimeInMillis(tsSec * 1000L);
        java.util.Calendar today = java.util.Calendar.getInstance();
        boolean en = Strings.isEn(this);
        if (msgCal.get(java.util.Calendar.YEAR) == today.get(java.util.Calendar.YEAR)
                && msgCal.get(java.util.Calendar.DAY_OF_YEAR) == today.get(java.util.Calendar.DAY_OF_YEAR)) {
            return en ? "Today" : "Сегодня";
        }
        java.util.Calendar yest = (java.util.Calendar) today.clone();
        yest.add(java.util.Calendar.DAY_OF_YEAR, -1);
        if (msgCal.get(java.util.Calendar.YEAR) == yest.get(java.util.Calendar.YEAR)
                && msgCal.get(java.util.Calendar.DAY_OF_YEAR) == yest.get(java.util.Calendar.DAY_OF_YEAR)) {
            return en ? "Yesterday" : "Вчера";
        }
        java.util.Locale loc = en ? java.util.Locale.US : new java.util.Locale("ru");
        String pattern = (msgCal.get(java.util.Calendar.YEAR) == today.get(java.util.Calendar.YEAR)) ? "d MMMM" : "d MMMM yyyy";
        return new java.text.SimpleDateFormat(pattern, loc).format(msgCal.getTime());
    }

    private void showJumpToDatePicker(long initialTsSec) {
        Intent it = new Intent(this, DateJumpActivity.class);
        it.putExtra("cid", chatId);
        it.putExtra("thread_id", activeThreadId);
        it.putExtra("ts", initialTsSec);
        it.putExtra("chat_title", chatTitle);
        ThemeManager.captureBackdrop(getParent() != null ? getParent() : this);
        (getParent() != null ? getParent() : this).startActivityForResult(it, REQ_DATE_JUMP);
    }

    private void jumpToSelectedDate(int year, int month, int dayOfMonth) {
        java.util.Calendar target = java.util.Calendar.getInstance();
        target.set(year, month, dayOfMonth, 23, 59, 59);
        target.set(java.util.Calendar.MILLISECOND, 0);
        final String targetKey = year + "-" + target.get(java.util.Calendar.DAY_OF_YEAR);
        for (int i = 0; i < messages.size(); i++) {
            if (targetKey.equals(getDateDayKey(messages.get(i).ts))) {
                final int pos = i;
                listView.post(() -> listView.setSelectionFromTop(pos, ThemeManager.dp(ChatActivity.this, 60)));
                return;
            }
        }
        int unixSec = (int) (target.getTimeInMillis() / 1000L);
        android.widget.Toast.makeText(this, Strings.isEn(this) ? "Loading date..." : "Переход к дате...", android.widget.Toast.LENGTH_SHORT).show();
        ApiClient.getJson(this, "/jump_to_date?id=" + ApiClient.enc(chatId)
                + "&thread_id=" + ApiClient.enc(activeThreadId) + "&date=" + unixSec, (c, j, e) -> {
            if (c == 200 && j != null) {
                JSONArray arr = j.optJSONArray("messages");
                long targetId = j.optLong("target_id", 0L);
                if (arr != null && arr.length() > 0) {
                    messages.clear();
                    seenIds.clear();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o == null) continue;
                        MessageItem mi = parseMsg(o);
                        if (mi.id > 0) {
                            seenIds.add(mi.id);
                            animatedIds.add(mi.id);
                        }
                        messages.add(mi);
                    }
                    java.util.Collections.sort(messages, (a, b) -> Long.compare(a.id, b.id));
                    mergeAlbums();
                    hasMoreOlder = true;
                    adapter.notifyDataSetChanged();
                    int jumpIdx = 0;
                    for (int i = 0; i < messages.size(); i++) {
                        if (targetKey.equals(getDateDayKey(messages.get(i).ts)) || (targetId > 0 && messages.get(i).id == targetId)) {
                            jumpIdx = i;
                            break;
                        }
                    }
                    final int fJump = jumpIdx;
                    listView.post(() -> listView.setSelectionFromTop(fJump, ThemeManager.dp(ChatActivity.this, 60)));
                    return;
                }
            }
            android.widget.Toast.makeText(this,
                Strings.isEn(this) ? "No messages found for this date" : "Сообщений на эту дату не найдено",
                android.widget.Toast.LENGTH_SHORT).show();
        });
    }

    private void jumpToStart() {
        ApiClient.getJson(this, "/get_chat_start?id=" + ApiClient.enc(chatId), (c, j, e) -> {
            if (c == 200 && j != null) {
                JSONArray arr = j.optJSONArray("messages");
                if (arr != null) {
                    messages.clear();
                    seenIds.clear();
                    for (int i = 0; i < arr.length(); i++) {
                        MessageItem m = parseMsg(arr.optJSONObject(i));
                        if (m.id > 0) seenIds.add(m.id);
                        messages.add(m);
                    }
                    mergeAlbums();
                    adapter.notifyDataSetChanged();
                    listView.setSelection(0);
                }
            }
        });
    }

    private void loadPinned() {
        ApiClient.getJson(this, "/get_pinned?id=" + ApiClient.enc(chatId), (c, j, e) -> {
            pinnedItems.clear();
            pinnedIdx = 0;
            if (c == 200 && j != null) {
                JSONArray all = j.optJSONArray("all");
                if (all != null) {
                    for (int i = 0; i < all.length(); i++) {
                        JSONObject po = all.optJSONObject(i);
                        if (po != null) pinnedItems.add(po);
                    }
                } else if (j.optJSONObject("pinned") != null) {
                    pinnedItems.add(j.optJSONObject("pinned"));
                }
            }
            updatePinBarUi();
        });
    }

    @Override
    public void onAudioStateChanged() {
        updateAudioBarUi();
    }

    private void updateAudioBarUi() {
        if (audioPlayerBar == null) return;
        if (!MetroAudioManager.hasActiveTrack()) {
            audioPlayerBar.setVisibility(View.GONE);
            updatePinBarUi();
            return;
        }
        pinBarWrap.setVisibility(View.GONE);
        audioPlayerBar.setVisibility(View.VISIBLE);
        MetroAudioManager.Track tr = MetroAudioManager.getCurrentTrack();
        if (tr != null) audioTitleTv.setText(tr.title);
        if (MetroAudioManager.isLoading()) {
            audioPlayBtn.setIcon(MetroCircleButton.IconType.PLAY);
            audioTimeTv.setText(Strings.get(this, "loading"));
            audioProgressFill.getLayoutParams().width = 0;
            audioProgressFill.requestLayout();
        } else {
            audioPlayBtn.setIcon(MetroAudioManager.isPlaying() ? MetroCircleButton.IconType.PAUSE : MetroCircleButton.IconType.PLAY);
            int pos = MetroAudioManager.getCurrentPositionMs() / 1000;
            int dur = Math.max(1, MetroAudioManager.getDurationMs() / 1000);
            audioTimeTv.setText(MetroAudioManager.fmtSec(pos) + " / " + MetroAudioManager.fmtSec(dur));
            float frac = Math.min(1f, (float) MetroAudioManager.getCurrentPositionMs() / Math.max(1, MetroAudioManager.getDurationMs()));
            LinearLayout parent = (LinearLayout) audioProgressFill.getParent();
            int pw = parent.getWidth();
            if (pw > 0) {
                audioProgressFill.getLayoutParams().width = Math.max(2, Math.round(pw * frac));
                audioProgressFill.requestLayout();
            }
        }
    }

    private void updatePinBarUi() {
        if (MetroAudioManager.hasActiveTrack() || pinnedItems.isEmpty()) {
            pinBarWrap.setVisibility(View.GONE);
            return;
        }
        boolean wasHidden = pinBarWrap.getVisibility() != View.VISIBLE;
        pinBarWrap.setVisibility(View.VISIBLE);
        if (wasHidden && !ThemeManager.isLegacyAnimations(this)) {
            pinBarWrap.post(() -> {
                if (pinBarWrap != null && pinBarWrap.getVisibility() == View.VISIBLE) {
                    com.metrogram.app.ui.MetroTurnstile.playEnter(
                        java.util.Collections.singletonList((View) pinBarWrap), 0, 0);
                }
            });
        }
        JSONObject cur = pinnedItems.get(pinnedIdx % pinnedItems.size());
        String suffix = pinnedItems.size() > 1 ? (" #" + (pinnedIdx + 1) + "/" + pinnedItems.size()) : "";
        pinTitleTv.setText(Strings.get(this, "pinned_msg") + suffix);
        pinBarTv.setText(cur.optString("text", Strings.isEn(this) ? "Message" : "Сообщение"));
    }

    private void showAllPinnedDialog() {
        if (pinnedItems.isEmpty()) return;
        String[] labels = new String[pinnedItems.size()];
        for (int i = 0; i < pinnedItems.size(); i++) {
            JSONObject p = pinnedItems.get(i);
            labels[i] = (p.optString("sender", "").isEmpty() ? "" : p.optString("sender") + ": ") + p.optString("text", "");
        }
        ThemeManager.alert(this)
            .setTitle(Strings.get(this, "pinned_msgs") + " (" + pinnedItems.size() + ")")
            .setItems(labels, (d, w) -> {
                long pid = pinnedItems.get(w).optLong("id", 0);
                if (pid > 0) jumpToMsgIdOrFetch(pid);
            })
            .show();
    }

    private void loadMentions() {
        ApiClient.getJson(this, "/get_mentions?id=" + ApiClient.enc(chatId), (c, j, e) -> {
            unreadMentions.clear();
            if (c == 200 && j != null) {
                JSONArray a = j.optJSONArray("mentions");
                if (a != null) for (int i = 0; i < a.length(); i++) unreadMentions.add(a.optLong(i));
            }
            updateMentionsPosition();
        });
    }

    private void jumpToNextMention() {
        if (unreadMentions.isEmpty()) return;
        long mid = unreadMentions.remove(0);
        updateMentionsPosition();
        ApiClient.getJson(this, "/read_mention?id=" + ApiClient.enc(chatId) + "&msg_id=" + mid, null);
        jumpToMsgIdOrFetch(mid);
    }

    private void loadMeta() {
        ApiClient.getJson(this, "/get_chat_meta?id=" + ApiClient.enc(chatId), (c, j, e) -> {
            if (c == 200 && j != null) {
                if (chatType == null || chatType.isEmpty()) {
                    chatType = j.optString("type", chatType);
                    if ("group".equals(chatType) || "supergroup".equals(chatType)) preloadMembers();
                }
                linkedChatId = j.optString("linked_chat_id", "");
                linkedChatTitle = j.optString("linked_chat_title", "");
                btnDiscuss.setAlpha(linkedChatId.isEmpty() ? 0.35f : 1f);
                isChatMember = j.optBoolean("is_member", true);
                isBotChat = isBotChat || j.optBoolean("is_bot", false);
                updateBottomJoinState();
                canCreateTopic = j.optBoolean("can_create_topic", false);
                if (!isCommentThread && j.optBoolean("is_forum", false)) {
                    loadForumTopics();
                }
            }
        });
    }

    private void loadForumTopics() {
        ApiClient.getJson(this, "/get_forum_topics?id=" + ApiClient.enc(chatId), (c, j, e) -> {
            if (c != 200 || j == null) return;
            JSONArray topics = j.optJSONArray("topics");
            if (topics == null) topics = new JSONArray();
            if (topics.length() == 0 && !canCreateTopic) return;
            forumTopicsBar.setVisibility(View.VISIBLE);
            forumTopicsRow.removeAllViews();
            if ("0".equals(activeThreadId) && topics.length() > 0) {
                String firstTid = topics.optJSONObject(0).optString("thread_id", "0");
                if (!"0".equals(firstTid)) {
                    activeThreadId = firstTid;
                    messages.clear();
                    seenIds.clear();
                    animatedIds.clear();
                    uploadMbViews.clear();
                    initialLoadDone = false;
                    hasMoreOlder = true;
                    if (adapter != null) adapter.notifyDataSetChanged();
                    fetchMessages(true);
                }
            }
            for (int i = 0; i < topics.length(); i++) {
                JSONObject t = topics.optJSONObject(i);
                if (t == null) continue;
                final String tid = t.optString("thread_id", "0");
                final String tname = t.optString("name", Strings.isEn(this) ? "Topic" : "Тема");
                final int un = t.optInt("unread", 0);
                final boolean sel = tid.equals(activeThreadId);
                TextView tab = new TextView(this);
                tab.setText("# " + tname + (un > 0 ? " (" + un + ")" : ""));
                tab.setTextSize(13);
                tab.setTypeface(sel ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                tab.setTextColor(sel ? 0xFFFFFFFF : ThemeManager.textColor(this));
                tab.setBackgroundColor(sel ? ThemeManager.getAccentColor(this) : 0x22888888);
                tab.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 6), ThemeManager.dp(this, 10), ThemeManager.dp(this, 6));
                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-2, -2);
                tlp.rightMargin = ThemeManager.dp(this, 6);
                tab.setOnClickListener(v -> {
                    if (tid.equals(activeThreadId)) return;
                    activeThreadId = tid;
                    messages.clear();
                    seenIds.clear();
                    animatedIds.clear();
                    uploadMbViews.clear();
                    initialLoadDone = false;
                    hasMoreOlder = true;
                    adapter.notifyDataSetChanged();
                    listView.setVisibility(View.INVISIBLE);
                    if (chatLoader != null) { chatLoader.setAlpha(1f); chatLoader.setVisibility(View.VISIBLE); }
                    loadForumTopics();
                    fetchMessages(true);
                });
                forumTopicsRow.addView(tab, tlp);
            }
            if (canCreateTopic) {
                TextView addTab = new TextView(this);
                addTab.setText("+");
                addTab.setTextSize(14);
                addTab.setTypeface(Typeface.DEFAULT_BOLD);
                addTab.setTextColor(0xFFFFFFFF);
                addTab.setBackgroundColor(ThemeManager.getAccentColor(this));
                addTab.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 6), ThemeManager.dp(this, 12), ThemeManager.dp(this, 6));
                addTab.setOnClickListener(v -> promptCreateTopic());
                forumTopicsRow.addView(addTab, new LinearLayout.LayoutParams(-2, -2));
            }
        });
    }

    private void promptCreateTopic() {
        boolean en = Strings.isEn(this);
        final EditText inp = new EditText(this);
        inp.setHint(en ? "Topic name" : "Название темы");
        inp.setTextColor(ThemeManager.textColor(this));
        inp.setHintTextColor(ThemeManager.subTextColor(this));
        ThemeManager.alert(this)
            .setTitle(en ? "New topic" : "Новая тема")
            .setView(inp)
            .setPositiveButton(en ? "Create" : "Создать", (d, w) -> {
                String nm = inp.getText().toString().trim();
                if (!nm.isEmpty()) {
                    ApiClient.getJson(this, "/create_forum_topic?id=" + ApiClient.enc(chatId) + "&name=" + ApiClient.enc(nm), (c, j, e) -> {
                        if (c == 200 && j != null && j.optBoolean("ok", false)) {
                            activeThreadId = j.optString("thread_id", "0");
                            messages.clear(); seenIds.clear();
                            loadForumTopics();
                            fetchMessages(true);
                        }
                    });
                }
            })
            .setNegativeButton(Strings.get(this, "cancel"), null)
            .show();
    }

    private void openDiscussion() {
        if (linkedChatId.isEmpty()) return;
        Intent it = new Intent(this, ChatActivity.class);
        it.putExtra("cid", linkedChatId);
        it.putExtra("title", linkedChatTitle.isEmpty() ? "Чат канала" : linkedChatTitle);
        it.putExtra("type", "supergroup");
        startActivity(it);
    }

    private void openCameraCapture() {
        hideAttachMenu();
        try {
            Intent it = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
            cameraOutputUri = null;
            try {
                android.content.ContentValues cv = new android.content.ContentValues();
                cv.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "wpgram_" + System.currentTimeMillis() + ".jpg");
                cv.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                cameraOutputUri = getContentResolver().insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                if (cameraOutputUri != null) {
                    it.putExtra(android.provider.MediaStore.EXTRA_OUTPUT, cameraOutputUri);
                }
            } catch (Exception ignored) { cameraOutputUri = null; }
            (getParent() != null ? getParent() : this).startActivityForResult(it, REQ_CAMERA);
        } catch (Exception ex) {
            android.widget.Toast.makeText(this, Strings.isEn(this) ? "Camera unavailable" : "Камера недоступна", android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    private void pickMedia() {
        Intent it = new Intent(Intent.ACTION_GET_CONTENT);
        it.setType("image/*");
        (getParent() != null ? getParent() : this).startActivityForResult(it, REQ_PICK_MEDIA);
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_DATE_JUMP && resultCode == RESULT_OK && data != null) {
            int y = data.getIntExtra("year", -1);
            int m = data.getIntExtra("month", -1);
            int d = data.getIntExtra("day", -1);
            if (y > 0 && m >= 0 && d > 0) jumpToSelectedDate(y, m, d);
            return;
        }
        if (requestCode == REQ_VIDEO_NOTE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            final Uri vUri = data.getData();
            new Thread(() -> {
                try (InputStream is = getContentResolver().openInputStream(vUri)) {
                    if (is == null) return;
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
                    ApiClient.uploadBytes(this, "/upload_video_note?id=" + ApiClient.enc(chatId), "video_note", "videonote.mp4", bos.toByteArray(),
                        (c, j, e) -> fetchMessages(true));
                } catch (Exception ignored) {}
            }).start();
            return;
        }
        if (requestCode == REQ_CAMERA) {
            if (resultCode == RESULT_OK) {
                final Uri capUri = cameraOutputUri != null ? cameraOutputUri : (data != null ? data.getData() : null);
                if (capUri != null) {
                    new Thread(() -> {
                        java.io.File tmpCam = null;
                        try {
                            tmpCam = new java.io.File(getCacheDir(), "cam_tmp_" + System.currentTimeMillis() + ".jpg");
                            try (InputStream is0 = getContentResolver().openInputStream(capUri);
                                 java.io.FileOutputStream fos0 = new java.io.FileOutputStream(tmpCam)) {
                                if (is0 != null) {
                                    byte[] b0 = new byte[16384];
                                    int n0;
                                    while ((n0 = is0.read(b0)) > 0) fos0.write(b0, 0, n0);
                                }
                            }
                            int rotDeg = 0;
                            try {
                                android.media.ExifInterface exif = new android.media.ExifInterface(tmpCam.getAbsolutePath());
                                int ori = exif.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL);
                                if (ori == android.media.ExifInterface.ORIENTATION_ROTATE_90) rotDeg = 90;
                                else if (ori == android.media.ExifInterface.ORIENTATION_ROTATE_180) rotDeg = 180;
                                else if (ori == android.media.ExifInterface.ORIENTATION_ROTATE_270) rotDeg = 270;
                            } catch (Exception ignored) {}

                            android.graphics.BitmapFactory.Options bo = new android.graphics.BitmapFactory.Options();
                            bo.inJustDecodeBounds = true;
                            android.graphics.BitmapFactory.decodeFile(tmpCam.getAbsolutePath(), bo);
                            int maxD = Math.max(bo.outWidth, bo.outHeight);
                            int sample = 1;
                            while (maxD / sample > 2560) sample *= 2;
                            android.graphics.BitmapFactory.Options do2 = new android.graphics.BitmapFactory.Options();
                            do2.inSampleSize = sample;
                            do2.inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888;
                            android.graphics.Bitmap bmp = null;
                            try {
                                bmp = android.graphics.BitmapFactory.decodeFile(tmpCam.getAbsolutePath(), do2);
                            } catch (OutOfMemoryError oom) {
                                do2.inSampleSize = Math.max(2, sample * 2);
                                do2.inPreferredConfig = android.graphics.Bitmap.Config.RGB_565;
                                bmp = android.graphics.BitmapFactory.decodeFile(tmpCam.getAbsolutePath(), do2);
                            }

                            byte[] bytes = null;
                            if (bmp != null) {
                                if (rotDeg != 0) {
                                    android.graphics.Matrix mx = new android.graphics.Matrix();
                                    mx.postRotate(rotDeg);
                                    android.graphics.Bitmap rotB = android.graphics.Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), mx, true);
                                    if (rotB != bmp) bmp.recycle();
                                    bmp = rotB;
                                }
                                int bw = bmp.getWidth(), bh = bmp.getHeight();
                                if (Math.max(bw, bh) > 2560) {
                                    float sc = 2560f / Math.max(bw, bh);
                                    android.graphics.Bitmap scB = android.graphics.Bitmap.createScaledBitmap(bmp, Math.round(bw * sc), Math.round(bh * sc), true);
                                    if (scB != bmp) bmp.recycle();
                                    bmp = scB;
                                }
                                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                                bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, bos);
                                bmp.recycle();
                                bytes = bos.toByteArray();
                            }
                            if (bytes != null && bytes.length > 0) {
                                final java.io.File prevFile = new java.io.File(getCacheDir(), "cam_prev_" + System.currentTimeMillis() + ".jpg");
                                try (java.io.FileOutputStream pfos = new java.io.FileOutputStream(prevFile)) {
                                    pfos.write(bytes);
                                }
                                runOnUiThread(() -> {
                                    hideAttachMenu();
                                    ArrayList<String> paths = new ArrayList<>();
                                    paths.add(prevFile.getAbsolutePath());
                                    Intent pit = new Intent(this, GalleryPickerActivity.class);
                                    pit.putExtra("cid", chatId);
                                    pit.putExtra("thread_id", activeThreadId);
                                    if (replyToId > 0) pit.putExtra("reply_to_id", replyToId);
                                    pit.putStringArrayListExtra("pre_paths", paths);
                                    pit.putExtra("pre_videos", new boolean[]{false});
                                    (getParent() != null ? getParent() : this).startActivityForResult(pit, REQ_GALLERY_PICK);
                                });
                            }
                        } catch (Throwable t) {
                            runOnUiThread(() -> android.widget.Toast.makeText(this, Strings.isEn(this) ? "Failed to process photo" : "Не удалось обработать фото", android.widget.Toast.LENGTH_SHORT).show());
                        } finally {
                            if (tmpCam != null && tmpCam.exists()) tmpCam.delete();
                        }
                    }).start();
                } else if (data != null && data.getExtras() != null && data.getExtras().get("data") instanceof android.graphics.Bitmap) {
                    final android.graphics.Bitmap bmp = (android.graphics.Bitmap) data.getExtras().get("data");
                    new Thread(() -> {
                        try {
                            ByteArrayOutputStream bos = new ByteArrayOutputStream();
                            bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, bos);
                            ApiClient.uploadBytes(this, "/upload_photo?id=" + ApiClient.enc(chatId), "photo", "camera.jpg", bos.toByteArray(),
                                (c, j, e) -> fetchMessages(true));
                        } catch (Exception ignored) {}
                    }).start();
                }
            } else if (cameraOutputUri != null) {
                try { getContentResolver().delete(cameraOutputUri, null, null); } catch (Exception ignored) {}
            }
            cameraOutputUri = null;
            return;
        }
        if (requestCode == REQ_CHAT_INFO && resultCode == RESULT_OK && data != null) {
            long jumpMid = data.getLongExtra("jump_msg_id", 0);
            if (jumpMid > 0) {
                jumpToMsgIdOrFetch(jumpMid);
            }
            return;
        }
        if (requestCode == REQ_GALLERY_PICK) {
            if (resultCode == RESULT_OK) {
                galSelectedIdx.clear();
                inlineGalDoneBtn.setVisibility(View.GONE);
                inlineGalAdapter.notifyDataSetChanged();
                replyToId = 0;
                if (replyBar != null) replyBar.setVisibility(View.GONE);
                hideAttachMenu();
                fetchMessages(true);
            } else if (resultCode == RESULT_FIRST_USER + 1 && data != null) {
                ArrayList<String> keep = data.getStringArrayListExtra("pre_paths");
                galSelectedIdx.clear();
                if (keep != null) {
                    for (String kp : keep) {
                        int idx = galPaths.indexOf(kp);
                        if (idx >= 0) galSelectedIdx.add(idx);
                    }
                }
                inlineGalDoneBtn.setVisibility(galSelectedIdx.isEmpty() ? View.GONE : View.VISIBLE);
                inlineGalAdapter.notifyDataSetChanged();
                if (attachMenu != null) attachMenu.setVisibility(View.VISIBLE);
            } else if (resultCode == RESULT_FIRST_USER) {
                pickMediaType("*/*");
            }
            return;
        }
        if (requestCode == REQ_MEDIA_REPLY && resultCode == RESULT_OK && data != null) {
            long rId = data.getLongExtra("reply_msg_id", 0);
            String rTxt = data.getStringExtra("reply_text");
            if (rId > 0) {
                replyToId = rId;
                setReplyBarText(rTxt != null ? rTxt : "");
                replyBar.setVisibility(View.VISIBLE);
                msgInput.requestFocus();
            }
            return;
        }
        if (requestCode == REQ_PICK_MEDIA && resultCode == RESULT_OK && data != null && data.getData() != null) {
            final Uri uri = data.getData();
            final String mime = getContentResolver().getType(uri);
            final boolean isVid = mime != null && mime.startsWith("video/");
            final String pickedName = resolvePickedFileName(uri, mime);
            new Thread(() -> {
                try (InputStream is = getContentResolver().openInputStream(uri)) {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
                    boolean isImg = mime != null && mime.startsWith("image/");
                    String ep = isVid ? "/upload_video" : (isImg ? "/upload_photo" : "/upload_file");
                    String fld = isVid ? "video" : (isImg ? "photo" : "file");
                    String fn = pickedName != null ? pickedName : (isVid ? "video.mp4" : (isImg ? "photo.jpg" : "file.dat"));
                    ApiClient.uploadBytes(this, ep + "?id=" + ApiClient.enc(chatId) + "&thread_id=" + ApiClient.enc(activeThreadId) + "&name=" + ApiClient.enc(fn), fld, fn, bos.toByteArray(),
                        (c, j, e) -> {
                            if (c != 200 && j != null && !j.optString("error", "").isEmpty()) {
                                android.widget.Toast.makeText(this, j.optString("error"), android.widget.Toast.LENGTH_SHORT).show();
                            }
                            fetchMessages(true);
                        });
                } catch (Exception ignored) {}
            }).start();
        }
    }

    private String resolvePickedFileName(Uri uri, String mime) {
        if (uri == null) return null;
        String name = null;
        try (android.database.Cursor cur = getContentResolver().query(uri, new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cur != null && cur.moveToFirst()) {
                int idx = cur.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) name = cur.getString(idx);
            }
        } catch (Exception ignored) {}
        if ((name == null || name.trim().isEmpty()) && uri.getLastPathSegment() != null) {
            String seg = uri.getLastPathSegment();
            int sl = seg.lastIndexOf('/');
            name = sl >= 0 ? seg.substring(sl + 1) : seg;
        }
        if (name != null) name = name.trim();
        if (name != null && !name.isEmpty() && !name.contains(".") && mime != null) {
            String ext = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime);
            if (ext != null && !ext.isEmpty()) name = name + "." + ext;
        }
        return (name == null || name.isEmpty()) ? null : name;
    }

    private void showMetroContextMenu(View anchor, final MessageItem m) {
        if (swActive) return;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        android.graphics.drawable.GradientDrawable ctxBg = new android.graphics.drawable.GradientDrawable();
        ctxBg.setColor(ThemeManager.isLight(this) ? 0xFFFFFFFF : 0xFF1F1F1F);
        ctxBg.setStroke(Math.max(1, ThemeManager.dp(this, 1)), ThemeManager.borderColor(this));
        box.setBackground(ctxBg);
        if (android.os.Build.VERSION.SDK_INT >= 21) box.setElevation(ThemeManager.dp(this, 8));
        int pd = ThemeManager.dp(this, 4);
        box.setPadding(0, pd, 0, pd);

        final PopupWindow pw = new PopupWindow(box, ThemeManager.dp(this, 220), -2, true);
        pw.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));

        LinearLayout rxRow = new LinearLayout(this);
        rxRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] emojis = {"👍", "❤️", "🔥", "😂", "😮", "😢"};
        int rxCellH = ThemeManager.dp(this, 36);
        for (final String em : emojis) {
            final String url = com.metrogram.app.util.AppleEmojiCatalog.resolveEmojiUrl(em, tgEmojiMap);
            View cell;
            if (url != null && !url.isEmpty() && !url.startsWith("tgs:")) {
                ImageView iv = new ImageView(this);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                int pad = ThemeManager.dp(this, 4);
                iv.setPadding(pad, pad, pad, pad);
                iv.setTag(url);
                ApiClient.loadImage(this, url, true, bmp -> {
                    if (!url.equals(iv.getTag())) return;
                    if (bmp != null) iv.setImageBitmap(bmp);
                    else if (url.contains("-fe0f")) ApiClient.loadImage(this, url.replace("-fe0f", ""), true, bmp2 -> { if (bmp2 != null && url.equals(iv.getTag())) iv.setImageBitmap(bmp2); });
                });
                cell = iv;
            } else {
                TextView tv = new TextView(this);
                tv.setText(em);
                tv.setTextSize(20);
                tv.setGravity(Gravity.CENTER);
                cell = tv;
            }
            cell.setOnClickListener(v -> {
                pw.dismiss();
                triggerReactionWithAnim(m, em, null);
            });
            rxRow.addView(cell, new LinearLayout.LayoutParams(0, rxCellH, 1f));
        }
        box.addView(rxRow);

        box.addView(makeCtxBtn(Strings.get(this, "reply"), false, v -> {
            pw.dismiss();
            replyToId = m.id;
            setReplyBarText(m.sender + ": " + getMessagePreviewLabel(m));
            replyBar.setVisibility(View.VISIBLE);
        }));
        if (m.out) {
            box.addView(makeCtxBtn(Strings.get(this, "edit"), false, v -> {
                pw.dismiss();
                editingMsgId = m.id;
                msgInput.setText(m.text);
                updateSendBtnIcon();
                replyInfoTv.setText(Strings.get(this, "edit"));
                replyBar.setVisibility(View.VISIBLE);
            }));
        }
        box.addView(makeCtxBtn(Strings.get(this, "forward"), false, v -> {
            pw.dismiss();
            Intent it = new Intent(this, ForwardActivity.class);
            it.putExtra("from_cid", chatId);
            it.putExtra("msg_id", m.id);
            startActivity(it);
        }));
        box.addView(makeCtxBtn(Strings.get(this, "pin"), false, v -> {
            pw.dismiss();
            ApiClient.getJson(this, "/pin_message?id=" + ApiClient.enc(chatId) + "&msg_id=" + m.id, (c, j, e) -> loadPinned());
        }));
        if (m.out) {
            box.addView(makeCtxBtn(Strings.get(this, "delete"), true, v -> {
                pw.dismiss();
                ApiClient.getJson(this, "/delete_message?id=" + ApiClient.enc(chatId) + "&msg_id=" + m.id,
                    (c, j, e) -> { seenIds.clear(); messages.clear(); fetchMessages(false); });
            }));
        }

        int[] loc = new int[2];
        anchor.getLocationOnScreen(loc);
        pw.showAtLocation(listView, Gravity.TOP | Gravity.START, Math.max(20, loc[0]), Math.max(60, loc[1] - ThemeManager.dp(this, 160)));
    }

    private TextView makeCtxBtn(String txt, boolean danger, View.OnClickListener l) {
        TextView tv = new TextView(this);
        tv.setText(txt);
        tv.setTextSize(17);
        tv.setTypeface(ThemeManager.lightTypeface());
        tv.setTextColor(danger ? 0xFFFF5555 : ThemeManager.textColor(this));
        tv.setPadding(ThemeManager.dp(this, 16), ThemeManager.dp(this, 9), ThemeManager.dp(this, 16), ThemeManager.dp(this, 9));
        tv.setOnClickListener(l);
        return tv;
    }

    private class MessageAdapter extends BaseAdapter {
        @Override public int getCount() { return messages.size(); }
        @Override public Object getItem(int p) { return messages.get(p); }
        @Override public long getItemId(int p) { return messages.get(p).id; }

        @Override
        public View getView(int pos, View cv, ViewGroup parent) {
            final MessageItem m = messages.get(pos);
            final boolean showDateSep = m.ts > 0 && (pos == 0 || !getDateDayKey(m.ts).equals(getDateDayKey(messages.get(pos - 1).ts)));
            boolean prevSame = !showDateSep && !m.isService && pos > 0 && !messages.get(pos - 1).isService && messages.get(pos - 1).out == m.out && messages.get(pos - 1).sender.equals(m.sender);

            if (m.isService) {
                LinearLayout svcWrap = new LinearLayout(ChatActivity.this);
                svcWrap.setOrientation(LinearLayout.VERTICAL);
                svcWrap.setGravity(Gravity.CENTER_HORIZONTAL);
                if (showDateSep) {
                    TextView dateTv = new TextView(ChatActivity.this);
                    dateTv.setText(formatDateSeparator(m.ts));
                    dateTv.setTextSize(12);
                    dateTv.setTypeface(Typeface.DEFAULT_BOLD);
                    dateTv.setTextColor(ThemeManager.subTextColor(ChatActivity.this));
                    dateTv.setBackgroundColor(ThemeManager.isLight(ChatActivity.this) ? 0x18000000 : 0x22FFFFFF);
                    dateTv.setPadding(ThemeManager.dp(ChatActivity.this, 12), ThemeManager.dp(ChatActivity.this, 4),
                                      ThemeManager.dp(ChatActivity.this, 12), ThemeManager.dp(ChatActivity.this, 4));
                    dateTv.setOnClickListener(v -> showJumpToDatePicker(m.ts));
                    LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-2, -2);
                    dlp.gravity = Gravity.CENTER_HORIZONTAL;
                    dlp.topMargin = ThemeManager.dp(ChatActivity.this, 8);
                    dlp.bottomMargin = ThemeManager.dp(ChatActivity.this, 4);
                    svcWrap.addView(dateTv, dlp);
                }
                TextView svcTv = new TextView(ChatActivity.this);
                svcTv.setText(m.text != null ? m.text : "");
                svcTv.setTextSize(12);
                svcTv.setTypeface(Typeface.DEFAULT_BOLD);
                svcTv.setGravity(Gravity.CENTER);
                svcTv.setTextColor(ThemeManager.isLight(ChatActivity.this) ? 0xFF222222 : 0xFFEAEAEA);
                android.graphics.drawable.GradientDrawable pill = new android.graphics.drawable.GradientDrawable();
                pill.setColor(ThemeManager.isLight(ChatActivity.this) ? 0x1C000000 : 0x332A3544);
                pill.setCornerRadius(ThemeManager.dp(ChatActivity.this, 14));
                svcTv.setBackground(pill);
                svcTv.setPadding(ThemeManager.dp(ChatActivity.this, 14), ThemeManager.dp(ChatActivity.this, 5),
                                 ThemeManager.dp(ChatActivity.this, 14), ThemeManager.dp(ChatActivity.this, 5));
                if (m.pinMsgId > 0) {
                    final long targetPinId = m.pinMsgId;
                    svcTv.setOnClickListener(v -> jumpToMsgIdOrFetch(targetPinId));
                }
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-2, -2);
                slp.gravity = Gravity.CENTER_HORIZONTAL;
                slp.topMargin = ThemeManager.dp(ChatActivity.this, 5);
                slp.bottomMargin = ThemeManager.dp(ChatActivity.this, 5);
                slp.leftMargin = ThemeManager.dp(ChatActivity.this, 24);
                slp.rightMargin = ThemeManager.dp(ChatActivity.this, 24);
                svcWrap.addView(svcTv, slp);
                svcWrap.setTag(Boolean.FALSE);
                return svcWrap;
            }
            final MessageItem rowMsg = m;
            LinearLayout row = new LinearLayout(ChatActivity.this) {
                float sx, sy, lastDx;
                boolean swiping = false;
                boolean hapticFired = false;
                @Override
                public boolean onInterceptTouchEvent(MotionEvent ev) {
                    switch (ev.getActionMasked()) {
                        case MotionEvent.ACTION_DOWN:
                            sx = ev.getRawX(); sy = ev.getRawY(); lastDx = 0; swiping = false; hapticFired = false;
                            break;
                        case MotionEvent.ACTION_MOVE:
                            float dx = ev.getRawX() - sx;
                            float dy = ev.getRawY() - sy;
                            if (!swiping && dx < -ThemeManager.dp(ChatActivity.this, 10) && Math.abs(dx) > Math.abs(dy) * 1.15f) {
                                swiping = true;
                                cancelLongPress();
                                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                                return true;
                            }
                            break;
                    }
                    return super.onInterceptTouchEvent(ev);
                }
                @Override
                public boolean onTouchEvent(MotionEvent ev) {
                    switch (ev.getActionMasked()) {
                        case MotionEvent.ACTION_DOWN:
                            sx = ev.getRawX(); sy = ev.getRawY(); lastDx = 0; swiping = false; hapticFired = false;
                            super.onTouchEvent(ev);
                            return true;
                        case MotionEvent.ACTION_MOVE:
                            float dx = ev.getRawX() - sx;
                            float dy = ev.getRawY() - sy;
                            if (Math.abs(dx) > 10 || Math.abs(dy) > 10) cancelLongPress();
                            if (!swiping && dx < -ThemeManager.dp(ChatActivity.this, 10) && Math.abs(dx) > Math.abs(dy) * 1.15f) {
                                swiping = true;
                                cancelLongPress();
                                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                            }
                            if (swiping) {
                                lastDx = Math.max(-ThemeManager.dp(ChatActivity.this, 70), Math.min(0, dx));
                                setTranslationX(lastDx);
                                if (!hapticFired && lastDx <= -ThemeManager.dp(ChatActivity.this, 34)) {
                                    hapticFired = true;
                                    performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
                                }
                                return true;
                            }
                            break;
                        case MotionEvent.ACTION_UP:
                        case MotionEvent.ACTION_CANCEL:
                            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                            if (swiping) {
                                swiping = false;
                                animate().translationX(0).setDuration(180).start();
                                if (lastDx <= -ThemeManager.dp(ChatActivity.this, 34)) {
                                    replyToId = rowMsg.id;
                                    setReplyBarText(rowMsg.sender + ": " + getMessagePreviewLabel(rowMsg));
                                    replyBar.setVisibility(View.VISIBLE);
                                }
                                return true;
                            }
                            break;
                    }
                    return super.onTouchEvent(ev);
                }
            };
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, ThemeManager.dp(ChatActivity.this, prevSame ? 2 : 6), 0, ThemeManager.dp(ChatActivity.this, 2));
            row.setGravity(m.out ? Gravity.END : Gravity.START);

            if (!m.out && !"private".equals(chatType)) {
                ImageView av = new ImageView(ChatActivity.this);
                int avSz = ThemeManager.dp(ChatActivity.this, 32);
                LinearLayout.LayoutParams avlp = new LinearLayout.LayoutParams(avSz, avSz);
                avlp.rightMargin = ThemeManager.dp(ChatActivity.this, 6);
                if (!prevSame && !m.userId.isEmpty()) {
                    av.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    av.setImageBitmap(ThemeManager.makeInitialAvatarBitmap(ChatActivity.this, m.userId, m.sender, 32));
                    av.setTag(m.userId);
                    final String avUid = m.userId;
                    ApiClient.loadImage(ChatActivity.this, "/avatar?id=" + ApiClient.enc(avUid), true, bmp -> {
                        if (bmp != null && avUid.equals(av.getTag())) av.setImageBitmap(bmp);
                    });
                    av.setOnClickListener(v -> {
                        Intent infoIt = new Intent(ChatActivity.this, ChatInfoActivity.class);
                        infoIt.putExtra("cid", m.userId);
                        infoIt.putExtra("title", m.sender);
                        infoIt.putExtra("type", "private");
                        startActivity(infoIt);
                    });
                } else {
                    av.setVisibility(View.INVISIBLE);
                }
                row.addView(av, avlp);
            }

            MetroBubbleLayout bubble = new MetroBubbleLayout(ChatActivity.this);
            final boolean wp8Both = ThemeManager.isWp8AccentBubbles(ChatActivity.this);
            final boolean accentBubble = m.out || wp8Both;
            int accCol = ThemeManager.getAccentColor(ChatActivity.this);
            int bg = wp8Both
                ? (m.out ? ThemeManager.darkenColor(accCol, 0.72f) : accCol)
                : (m.out ? accCol : ThemeManager.bubbleInColor(ChatActivity.this));
            MetroBubbleLayout.TailMode tail = m.out
                ? MetroBubbleLayout.TailMode.OUT_BOTTOM_RIGHT
                : MetroBubbleLayout.TailMode.IN_TOP_LEFT;
            bubble.setBubbleStyle(bg, tail);

            if (!m.forwardFrom.isEmpty()) {
                TextView fw = new TextView(ChatActivity.this);
                fw.setText(android.text.TextUtils.concat(Strings.isEn(ChatActivity.this) ? "Forwarded from: " : "Переслано от: ", NicknameFontHelper.format(ChatActivity.this, m.forwardFrom)));
                fw.setTextSize(11.5f);
                fw.setTypeface(Typeface.create("sans-serif", Typeface.ITALIC));
                fw.setTextColor(accentBubble ? 0xDDFFFFFF : ThemeManager.getAccentColor(ChatActivity.this));
                bubble.addView(fw);
            }
            if (!m.out && !prevSame && !m.sender.isEmpty()) {
                String badgeText = m.senderTitle;
                if (badgeText.isEmpty()) {
                    if ("owner".equals(m.senderRole)) badgeText = Strings.isEn(ChatActivity.this) ? "owner" : "владелец";
                    else if ("admin".equals(m.senderRole)) badgeText = Strings.isEn(ChatActivity.this) ? "admin" : "админ";
                }
                int senderCol = accentBubble ? 0xFFFFFFFF : ThemeManager.getAccentColor(ChatActivity.this);
                if ("owner".equals(m.senderRole)) {
                    senderCol = accentBubble ? 0xFFFFFFFF : (ThemeManager.isLight(ChatActivity.this) ? 0xFF8E24AA : 0xFFBA68C8);
                } else if ("admin".equals(m.senderRole)) {
                    senderCol = accentBubble ? 0xFFFFFFFF : (ThemeManager.isLight(ChatActivity.this) ? 0xFF2E7D32 : 0xFF4CAF50);
                }
                if (!badgeText.isEmpty()) {
                    LinearLayout hdrRow = new LinearLayout(ChatActivity.this);
                    hdrRow.setOrientation(LinearLayout.HORIZONTAL);
                    hdrRow.setGravity(Gravity.CENTER_VERTICAL);

                    TextView sn = new TextView(ChatActivity.this);
                    com.metrogram.app.util.AppleEmojiCatalog.applyEmojiSpans(ChatActivity.this, sn, NicknameFontHelper.format(ChatActivity.this, m.sender), ThemeManager.dp(ChatActivity.this, 14), tgEmojiMap);
                    sn.setTextSize(12);
                    sn.setTypeface(Typeface.DEFAULT_BOLD);
                    sn.setTextColor(senderCol);
                    sn.setSingleLine(true);
                    sn.setEllipsize(TextUtils.TruncateAt.END);
                    hdrRow.addView(sn, new LinearLayout.LayoutParams(0, -2, 1f));

                    TextView roleTv = new TextView(ChatActivity.this);
                    roleTv.setText(badgeText);
                    roleTv.setTextSize(11);
                    roleTv.setTextColor(accentBubble ? 0xCCFFFFFF : ThemeManager.subTextColor(ChatActivity.this));
                    roleTv.setPadding(ThemeManager.dp(ChatActivity.this, 8), 0, 0, 0);
                    roleTv.setSingleLine(true);
                    hdrRow.addView(roleTv, new LinearLayout.LayoutParams(-2, -2));

                    bubble.addView(hdrRow, new LinearLayout.LayoutParams(-1, -2));
                } else {
                    TextView sn = new TextView(ChatActivity.this);
                    com.metrogram.app.util.AppleEmojiCatalog.applyEmojiSpans(ChatActivity.this, sn, NicknameFontHelper.format(ChatActivity.this, m.sender), ThemeManager.dp(ChatActivity.this, 14), tgEmojiMap);
                    sn.setTextSize(12);
                    sn.setTypeface(Typeface.DEFAULT_BOLD);
                    sn.setTextColor(senderCol);
                    bubble.addView(sn);
                }
            }
            if (!m.replyText.isEmpty() || !m.replySender.isEmpty()) {
                LinearLayout rqBox = new LinearLayout(ChatActivity.this);
                rqBox.setOrientation(LinearLayout.HORIZONTAL);
                rqBox.setBackgroundColor(accentBubble ? 0x26FFFFFF : (ThemeManager.isLight(ChatActivity.this) ? 0x14000000 : 0x18888888));
                LinearLayout.LayoutParams rqlp = new LinearLayout.LayoutParams(-1, -2);
                rqlp.bottomMargin = ThemeManager.dp(ChatActivity.this, 4);

                View bar = new View(ChatActivity.this);
                bar.setBackgroundColor(accentBubble ? 0xFFFFFFFF : ThemeManager.getAccentColor(ChatActivity.this));
                rqBox.addView(bar, new LinearLayout.LayoutParams(ThemeManager.dp(ChatActivity.this, 3), -1));

                LinearLayout rTxtWrap = new LinearLayout(ChatActivity.this);
                rTxtWrap.setOrientation(LinearLayout.VERTICAL);
                rTxtWrap.setPadding(ThemeManager.dp(ChatActivity.this, 7), ThemeManager.dp(ChatActivity.this, 3),
                                    ThemeManager.dp(ChatActivity.this, 7), ThemeManager.dp(ChatActivity.this, 3));
                if (!m.replySender.isEmpty()) {
                    TextView rsTv = new TextView(ChatActivity.this);
                    rsTv.setText(hasEmojiChars(m.replySender) ? renderRichHtml(android.text.TextUtils.htmlEncode(m.replySender), rsTv) : NicknameFontHelper.format(ChatActivity.this, m.replySender));
                    rsTv.setTextSize(11.5f);
                    rsTv.setTypeface(Typeface.DEFAULT_BOLD);
                    rsTv.setSingleLine(true);
                    rsTv.setTextColor(accentBubble ? 0xFFFFFFFF : ThemeManager.getAccentColor(ChatActivity.this));
                    rTxtWrap.addView(rsTv);
                }
                TextView rtTv = new TextView(ChatActivity.this);
                rtTv.setText(hasEmojiChars(m.replyText) ? renderRichHtml(android.text.TextUtils.htmlEncode(m.replyText), rtTv) : m.replyText);
                rtTv.setTextSize(12);
                rtTv.setMaxLines(2);
                rtTv.setEllipsize(TextUtils.TruncateAt.END);
                rtTv.setTextColor(accentBubble ? 0xDDFFFFFF : ThemeManager.subTextColor(ChatActivity.this));
                rTxtWrap.addView(rtTv);

                rqBox.addView(rTxtWrap, new LinearLayout.LayoutParams(-1, -2));
                if (m.replyToId > 0) {
                    final long targetReplyId = m.replyToId;
                    rqBox.setOnClickListener(v -> jumpToMsgIdOrFetch(targetReplyId));
                }
                bubble.addView(rqBox, rqlp);
            }
            String imgUrl = (!m.stickerUrl.isEmpty() && m.stickerTgsUrl.isEmpty() && m.stickerVideoUrl.isEmpty())
                ? m.stickerUrl : (m.videoUrl.isEmpty() && m.stickerTgsUrl.isEmpty() && m.stickerVideoUrl.isEmpty() ? m.mediaUrl : "");
            if (!m.stickerTgsUrl.isEmpty()) {
                int sSz = ThemeManager.dp(ChatActivity.this, 140);
                android.widget.FrameLayout sWrap = new android.widget.FrameLayout(ChatActivity.this);
                final ImageView ph = new ImageView(ChatActivity.this);
                ph.setScaleType(ImageView.ScaleType.FIT_CENTER);
                if (!m.stickerUrl.isEmpty()) {
                    ph.setTag(m.stickerUrl);
                    final String stUrl = m.stickerUrl;
                    ApiClient.loadImage(ChatActivity.this, stUrl, true, bmp -> { if (bmp != null && stUrl.equals(ph.getTag())) ph.setImageBitmap(bmp); });
                }
                sWrap.addView(ph, new android.widget.FrameLayout.LayoutParams(sSz, sSz));
                final ImageView lav = new ImageView(ChatActivity.this);
                lav.setScaleType(ImageView.ScaleType.FIT_CENTER);
                final String tgsU = m.stickerTgsUrl;
                lav.setTag(tgsU);
                sWrap.addView(lav, new android.widget.FrameLayout.LayoutParams(sSz, sSz));
                ApiClient.downloadToCache(ChatActivity.this, tgsU, ".tgs", f -> {
                    if (f == null || !f.exists()) return;
                    new Thread(() -> {
                        try (java.util.zip.GZIPInputStream gz = new java.util.zip.GZIPInputStream(new java.io.FileInputStream(f))) {
                            com.airbnb.lottie.LottieResult<com.airbnb.lottie.LottieComposition> lr =
                                com.airbnb.lottie.LottieCompositionFactory.fromJsonInputStreamSync(gz, tgsU);
                            final com.airbnb.lottie.LottieComposition comp = lr != null ? lr.getValue() : null;
                            if (comp != null) {
                                lav.post(() -> {
                                    if (tgsU.equals(lav.getTag())) {
                                        com.airbnb.lottie.LottieDrawable ld = new com.airbnb.lottie.LottieDrawable();
                                        ld.setComposition(comp);
                                        ld.setRepeatCount(com.airbnb.lottie.LottieDrawable.INFINITE);
                                        ph.setVisibility(View.GONE);
                                        lav.setImageDrawable(ld);
                                        ld.start();
                                    }
                                });
                            }
                        } catch (Exception ignored) {}
                    }).start();
                });
                if (!m.stickerSetId.isEmpty()) { final String ssid = m.stickerSetId; sWrap.setOnClickListener(v -> openStickerSetDialog(ssid)); }
                bubble.addView(sWrap, new LinearLayout.LayoutParams(sSz, sSz));
            } else if (!m.stickerVideoUrl.isEmpty()) {
                int sSz = ThemeManager.dp(ChatActivity.this, 140);
                android.widget.FrameLayout sWrap = new android.widget.FrameLayout(ChatActivity.this);
                final ImageView ph = new ImageView(ChatActivity.this);
                ph.setScaleType(ImageView.ScaleType.FIT_CENTER);
                if (!m.stickerUrl.isEmpty()) {
                    final String stPhUrl = m.stickerUrl;
                    ph.setTag(stPhUrl);
                    ApiClient.loadImage(ChatActivity.this, stPhUrl, true, bmp -> { if (bmp != null && stPhUrl.equals(ph.getTag())) ph.setImageBitmap(bmp); });
                }
                sWrap.addView(ph, new android.widget.FrameLayout.LayoutParams(sSz, sSz));
                final android.view.TextureView tv = new android.view.TextureView(ChatActivity.this);
                tv.setOpaque(false);
                sWrap.addView(tv, new android.widget.FrameLayout.LayoutParams(sSz, sSz));
                final String vidU = m.stickerVideoUrl;
                tv.setSurfaceTextureListener(new android.view.TextureView.SurfaceTextureListener() {
                    android.media.MediaPlayer mp;
                    @Override public void onSurfaceTextureAvailable(android.graphics.SurfaceTexture st, int w, int h) {
                        ApiClient.downloadToCache(ChatActivity.this, vidU, ".webm", f -> {
                            if (f == null || !f.exists()) return;
                            try {
                                mp = new android.media.MediaPlayer();
                                mp.setSurface(new android.view.Surface(st));
                                mp.setDataSource(f.getAbsolutePath());
                                mp.setLooping(true);
                                mp.setVolume(0f, 0f);
                                mp.setOnErrorListener((p, what, extra) -> { ph.setVisibility(View.VISIBLE); return true; });
                                mp.setOnPreparedListener(p -> { ph.setVisibility(View.GONE); p.start(); });
                                mp.prepareAsync();
                            } catch (Exception ignored) {}
                        });
                    }
                    @Override public void onSurfaceTextureSizeChanged(android.graphics.SurfaceTexture st, int w, int h) {}
                    @Override public boolean onSurfaceTextureDestroyed(android.graphics.SurfaceTexture st) {
                        if (mp != null) { try { mp.release(); } catch (Exception ignored) {} mp = null; }
                        return true;
                    }
                    @Override public void onSurfaceTextureUpdated(android.graphics.SurfaceTexture st) {}
                });
                if (!m.stickerSetId.isEmpty()) { final String ssid = m.stickerSetId; sWrap.setOnClickListener(v -> openStickerSetDialog(ssid)); }
                bubble.addView(sWrap, new LinearLayout.LayoutParams(sSz, sSz));
            } else if (m.albumUrls.size() > 1 && m.videoUrl.isEmpty()) {
                android.widget.GridLayout grid = new android.widget.GridLayout(ChatActivity.this);
                grid.setColumnCount(2);
                int cellW = ThemeManager.dp(ChatActivity.this, 108);
                for (final String au : m.albumUrls) {
                    ImageView giv = new ImageView(ChatActivity.this);
                    giv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    android.widget.GridLayout.LayoutParams glp = new android.widget.GridLayout.LayoutParams();
                    glp.width = cellW;
                    glp.height = cellW;
                    glp.setMargins(ThemeManager.dp(ChatActivity.this, 2), ThemeManager.dp(ChatActivity.this, 2),
                                   ThemeManager.dp(ChatActivity.this, 2), ThemeManager.dp(ChatActivity.this, 2));
                    giv.setLayoutParams(glp);
                    giv.setTag(au);
                    ApiClient.loadImage(ChatActivity.this, au, true, bmp -> { if (bmp != null && au.equals(giv.getTag())) giv.setImageBitmap(bmp); });
                    giv.setOnClickListener(v -> openMediaGallery(m, au));
                    grid.addView(giv);
                }
                if (m.uploading || (m.hasSpoiler && !m.spoilerRevealed)) {
                    android.widget.FrameLayout gWrap = new android.widget.FrameLayout(ChatActivity.this);
                    gWrap.addView(grid);
                    if (m.hasSpoiler && !m.spoilerRevealed) addMediaSpoilerOverlay(gWrap, m);
                    if (m.uploading) addUploadOverlay(gWrap, m);
                    bubble.addView(gWrap);
                } else {
                    bubble.addView(grid);
                }
            } else if (!imgUrl.isEmpty()) {
                boolean isStickerImg = !m.stickerUrl.isEmpty();
                android.widget.FrameLayout pWrap = new android.widget.FrameLayout(ChatActivity.this);
                final ImageView iv = new ImageView(ChatActivity.this);
                iv.setAdjustViewBounds(true);
                iv.setMaxWidth(ThemeManager.dp(ChatActivity.this, isStickerImg ? 140 : 220));
                iv.setMaxHeight(ThemeManager.dp(ChatActivity.this, isStickerImg ? 140 : 220));
                android.graphics.Bitmap cachedBmp = com.metrogram.app.util.DiskCacheManager.get(ChatActivity.this).getMem(imgUrl);
                boolean hasPreviewBmp = (cachedBmp != null);
                int maxPx = ThemeManager.dp(ChatActivity.this, isStickerImg ? 140 : 220);
                int dispW = ThemeManager.dp(ChatActivity.this, isStickerImg ? 140 : 200);
                int dispH = ThemeManager.dp(ChatActivity.this, isStickerImg ? 140 : 150);
                if (!isStickerImg && m.mediaW > 0 && m.mediaH > 0) {
                    float sc = Math.min((float) maxPx / m.mediaW, (float) maxPx / m.mediaH);
                    dispW = Math.max(ThemeManager.dp(ChatActivity.this, 90), Math.round(m.mediaW * sc));
                    dispH = Math.max(ThemeManager.dp(ChatActivity.this, 90), Math.round(m.mediaH * sc));
                }
                iv.setAdjustViewBounds(false);
                iv.setScaleType(isStickerImg ? ImageView.ScaleType.FIT_CENTER : ImageView.ScaleType.CENTER_CROP);
                if (!isStickerImg) pWrap.setBackgroundColor(0x28000000);
                if (cachedBmp != null) {
                    iv.setImageBitmap(cachedBmp);
                } else if (!m.miniThumb.isEmpty()) {
                    try {
                        byte[] mt = android.util.Base64.decode(m.miniThumb, android.util.Base64.DEFAULT);
                        android.graphics.Bitmap mb = android.graphics.BitmapFactory.decodeByteArray(mt, 0, mt.length);
                        if (mb != null) {
                            iv.setImageBitmap(mb);
                            hasPreviewBmp = true;
                        }
                    } catch (Exception ignored) {}
                }
                if (!hasPreviewBmp) { iv.setImageBitmap(null); iv.setVisibility(View.INVISIBLE); }
                pWrap.addView(iv, new android.widget.FrameLayout.LayoutParams(dispW, dispH, Gravity.CENTER));
                final Win10DotsLoaderView imgLd = new Win10DotsLoaderView(ChatActivity.this);
                imgLd.setDotColor(0xFFFFFFFF);
                if (m.uploading || com.metrogram.app.util.DiskCacheManager.get(ChatActivity.this).getMem(imgUrl) != null) {
                    imgLd.setVisibility(View.GONE);
                }
                int lSz = ThemeManager.dp(ChatActivity.this, 28);
                pWrap.addView(imgLd, new android.widget.FrameLayout.LayoutParams(lSz, lSz, Gravity.CENTER));

                iv.setTag(imgUrl);
                boolean hasDisk = !isStickerImg && com.metrogram.app.util.DiskCacheManager.get(ChatActivity.this).getDisk(imgUrl) != null;
                boolean canAutoImg = isStickerImg || m.uploading || cachedBmp != null || hasDisk
                    || ThemeManager.shouldAutoDownload(ChatActivity.this, "photo", m.fileSize);
                Runnable doLoadPhoto = () -> ApiClient.loadImage(ChatActivity.this, imgUrl, true, bmp -> {
                    if (imgUrl.equals(iv.getTag())) {
                        imgLd.setVisibility(View.GONE);
                        if (bmp != null) {
                            iv.setVisibility(View.VISIBLE);
                            if (m.mediaW <= 0 || m.mediaH <= 0) {
                                int bw = bmp.getWidth(), bh = bmp.getHeight();
                                if (bw > 0 && bh > 0) {
                                    int mPx = ThemeManager.dp(ChatActivity.this, isStickerImg ? 140 : 220);
                                    float sc = Math.min((float) mPx / bw, (float) mPx / bh);
                                    android.view.ViewGroup.LayoutParams ilp = iv.getLayoutParams();
                                    if (ilp != null) {
                                        ilp.width = Math.max(ThemeManager.dp(ChatActivity.this, 90), Math.round(bw * sc));
                                        ilp.height = Math.max(ThemeManager.dp(ChatActivity.this, 90), Math.round(bh * sc));
                                        iv.setLayoutParams(ilp);
                                    }
                                }
                            }
                            iv.setImageBitmap(bmp);
                            if (!isStickerImg && !m.isSecret) {
                                ThemeManager.saveMediaToGalleryIfNeeded(ChatActivity.this, chatType, imgUrl, null, bmp, false);
                            }
                        }
                    }
                });
                if (canAutoImg) {
                    doLoadPhoto.run();
                } else {
                    imgLd.setVisibility(View.GONE);
                    final TextView dlBadge = new TextView(ChatActivity.this);
                    dlBadge.setText("⬇ " + Strings.get(ChatActivity.this, "photo"));
                    dlBadge.setTextColor(0xFFFFFFFF);
                    dlBadge.setTextSize(ThemeManager.sp(ChatActivity.this, 12));
                    dlBadge.setBackgroundColor(0xAA000000);
                    int bp = ThemeManager.dp(ChatActivity.this, 8);
                    dlBadge.setPadding(bp * 2, bp, bp * 2, bp);
                    pWrap.addView(dlBadge, new android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
                    dlBadge.setOnClickListener(v -> {
                        dlBadge.setVisibility(View.GONE);
                        imgLd.setVisibility(View.VISIBLE);
                        doLoadPhoto.run();
                    });
                }
                if (m.isSecret) {
                    View blurMask = new View(ChatActivity.this);
                    blurMask.setBackgroundColor(0xCC111111);
                    pWrap.addView(blurMask, new android.widget.FrameLayout.LayoutParams(dispW, dispH, Gravity.CENTER));
                    TextView secTv = new TextView(ChatActivity.this);
                    secTv.setText("Скрытое фото\n" + (m.ttl > 0 ? (m.ttl + " сек.") : "1 просмотр"));
                    secTv.setTextColor(0xFFFFFFFF);
                    secTv.setTextSize(13);
                    secTv.setGravity(Gravity.CENTER);
                    pWrap.addView(secTv, new android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
                }
                if (!m.mediaUrl.isEmpty() && m.stickerUrl.isEmpty()) {
                    final String fullUrl = m.mediaUrl;
                    View.OnClickListener openPhoto = v -> openMediaGallery(m, fullUrl);
                    pWrap.setOnClickListener(openPhoto);
                    iv.setOnClickListener(openPhoto);
                }
                if (isStickerImg && !m.stickerSetId.isEmpty()) { final String ssid = m.stickerSetId; pWrap.setOnClickListener(v -> openStickerSetDialog(ssid)); iv.setOnClickListener(v -> openStickerSetDialog(ssid)); }
                if (m.hasSpoiler && !m.spoilerRevealed && !isStickerImg) addMediaSpoilerOverlay(pWrap, m);
                if (m.uploading) addUploadOverlay(pWrap, m);
                bubble.addView(pWrap);
            }
            if (!m.audioUrl.isEmpty()) {
                String aLbl = (m.text != null && !m.text.isEmpty()) ? m.text : Strings.get(ChatActivity.this, "voice_msg");
                MetroAudioPlayerView apv = new MetroAudioPlayerView(ChatActivity.this, m.audioUrl, aLbl, m.out);
                apv.setArtist(m.sender != null && !m.sender.isEmpty() ? m.sender : chatTitle);
                java.util.List<MetroAudioManager.Track> q = new java.util.ArrayList<>();
                int qIdx = 0;
                for (MessageItem mi : messages) {
                    if (!mi.audioUrl.isEmpty()) {
                        if (mi == m || mi.id == m.id) qIdx = q.size();
                        String lbl = (mi.text != null && !mi.text.isEmpty()) ? mi.text : Strings.get(ChatActivity.this, "voice_msg");
                        String art = (mi.sender != null && !mi.sender.isEmpty()) ? mi.sender : chatTitle;
                        q.add(new MetroAudioManager.Track(mi.audioUrl, lbl, art));
                    }
                }
                apv.setQueue(q, qIdx);
                bubble.addView(apv);
            }
            if (!m.videoUrl.isEmpty()) {
                android.widget.FrameLayout vWrap = new android.widget.FrameLayout(ChatActivity.this);
                MetroVideoNoteView vnView = new MetroVideoNoteView(ChatActivity.this, m.videoUrl, m.mediaUrl, m.isVideoNote, m.isGif);
                vnView.setMessageMeta(m.id, m.sender + ": " + m.text);
                if (!m.isVideoNote) {
                    vnView.setOnOpenListener(() -> openMediaGallery(m, m.videoUrl));
                }
                if (!m.miniThumb.isEmpty()) vnView.setMiniThumb(m.miniThumb);
                vWrap.addView(vnView);
                if (m.hasSpoiler && !m.spoilerRevealed) {
                    addMediaSpoilerOverlay(vWrap, m);
                }
                if (m.uploading) {
                    addUploadOverlay(vWrap, m);
                }
                bubble.addView(vWrap);
            }
            boolean hasMedia = !imgUrl.isEmpty() || !m.videoUrl.isEmpty() || !m.audioUrl.isEmpty() || !m.fileUrl.isEmpty();
            String dispText = hasMedia ? cleanMediaCaption(m.text) : m.text;
            if (!m.fileUrl.isEmpty() && dispText != null && !dispText.isEmpty()) {
                if (dispText.startsWith("File: ") || dispText.startsWith("Файл: ") || dispText.startsWith("📎 ")) {
                    int nl = dispText.indexOf('\n');
                    dispText = (nl >= 0) ? dispText.substring(nl + 1).trim() : "";
                }
            }
            final TextView[] msgBodyTvHolder = new TextView[1];
            if (m.richBlocks != null && m.richBlocks.length() > 0) {
                for (int rbi = 0; rbi < m.richBlocks.length(); rbi++) {
                    JSONObject rb = m.richBlocks.optJSONObject(rbi);
                    if (rb == null) continue;
                    String kind = rb.optString("kind", "paragraph");
                    String rtxt = rb.optString("text", "");
                    if ("divider".equals(kind)) {
                        View div = new View(ChatActivity.this);
                        div.setBackgroundColor(accentBubble ? 0x44FFFFFF : ThemeManager.borderColor(ChatActivity.this));
                        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, Math.max(1, ThemeManager.dp(ChatActivity.this, 1)));
                        dlp.topMargin = ThemeManager.dp(ChatActivity.this, 6);
                        dlp.bottomMargin = ThemeManager.dp(ChatActivity.this, 6);
                        bubble.addView(div, dlp);
                        continue;
                    }
                    if ("photo".equals(kind)) {
                        final String pSrc = rb.optString("src", "");
                        if (!pSrc.isEmpty()) {
                            int pw = rb.optInt("w", 0);
                            int ph = rb.optInt("h", 0);
                            int maxW = Math.round(getResources().getDisplayMetrics().widthPixels * 0.72f);
                            int dispW = maxW;
                            int dispH = (pw > 0 && ph > 0) ? Math.min(ThemeManager.dp(ChatActivity.this, 280), Math.round(maxW * (ph / (float) pw))) : ThemeManager.dp(ChatActivity.this, 190);
                            final ImageView piv = new ImageView(ChatActivity.this);
                            piv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                            piv.setBackgroundColor(0x11000000);
                            LinearLayout.LayoutParams pilp = new LinearLayout.LayoutParams(dispW, dispH);
                            pilp.bottomMargin = ThemeManager.dp(ChatActivity.this, 6);
                            piv.setTag(pSrc); ApiClient.loadImage(ChatActivity.this, pSrc, true, bmp -> { if (bmp != null && pSrc.equals(piv.getTag())) piv.setImageBitmap(bmp); });
                            piv.setOnClickListener(v -> {
                                Intent mv = new Intent(ChatActivity.this, MediaViewerActivity.class);
                                mv.putExtra("kind", "photo");
                                mv.putExtra("url", pSrc);
                                mv.putExtra("msg_id", rowMsg.id);
                                startActivity(mv);
                            });
                            bubble.addView(piv, pilp);
                        }
                        String pcap = rb.optString("caption", "");
                        if (!pcap.isEmpty()) {
                            TextView pcapTv = new TextView(ChatActivity.this);
                            pcapTv.setText(pcap);
                            pcapTv.setTextSize(ThemeManager.sp(ChatActivity.this, 13.5f));
                            pcapTv.setTextColor(accentBubble ? 0xEEFFFFFF : ThemeManager.textColor(ChatActivity.this));
                            bubble.addView(pcapTv);
                        }
                        continue;
                    }
                    if ("table".equals(kind)) {
                        String cap = rb.optString("caption", "");
                        if (!cap.isEmpty()) {
                            TextView capTv = new TextView(ChatActivity.this);
                            capTv.setText(cap);
                            capTv.setTextSize(ThemeManager.sp(ChatActivity.this, 14));
                            capTv.setTypeface(Typeface.DEFAULT_BOLD);
                            capTv.setTextColor(accentBubble ? 0xFFFFFFFF : ThemeManager.textColor(ChatActivity.this));
                            capTv.setPadding(0, ThemeManager.dp(ChatActivity.this, 4), 0, ThemeManager.dp(ChatActivity.this, 4));
                            bubble.addView(capTv);
                        }
                        JSONArray tRows = rb.optJSONArray("rows");
                        if (tRows != null && tRows.length() > 0) {
                            android.widget.TableLayout tbl = new android.widget.TableLayout(ChatActivity.this);
                            int lineCol = accentBubble ? 0x44FFFFFF : ThemeManager.borderColor(ChatActivity.this);
                            android.graphics.drawable.GradientDrawable border = new android.graphics.drawable.GradientDrawable();
                            border.setColor(accentBubble ? 0x16000000 : (ThemeManager.isLight(ChatActivity.this) ? 0x08000000 : 0x14FFFFFF));
                            border.setStroke(Math.max(1, ThemeManager.dp(ChatActivity.this, 1)), lineCol);
                            tbl.setBackground(border);
                            int maxCols = 0;
                            for (int r = 0; r < tRows.length(); r++) {
                                JSONArray ra = tRows.optJSONArray(r);
                                if (ra != null && ra.length() > maxCols) maxCols = ra.length();
                            }
                            for (int col = 0; col < maxCols; col++) {
                                tbl.setColumnShrinkable(col, true);
                                if (col == maxCols - 1) tbl.setColumnStretchable(col, true);
                            }
                            int cellPadH = ThemeManager.dp(ChatActivity.this, 8);
                            int cellPadV = ThemeManager.dp(ChatActivity.this, 6);
                            for (int r = 0; r < tRows.length(); r++) {
                                JSONArray rArr = tRows.optJSONArray(r);
                                if (rArr == null) continue;
                                android.widget.TableRow tr = new android.widget.TableRow(ChatActivity.this);
                                boolean rowHasHdr = false;
                                for (int col = 0; col < rArr.length(); col++) {
                                    JSONObject co = rArr.optJSONObject(col);
                                    if (co != null && co.optBoolean("header", false)) rowHasHdr = true;
                                }
                                if (rowHasHdr) tr.setBackgroundColor(accentBubble ? 0x22FFFFFF : 0x18888888);
                                else if (r % 2 == 1) tr.setBackgroundColor(accentBubble ? 0x0DFFFFFF : 0x0A888888);
                                for (int col = 0; col < rArr.length(); col++) {
                                    JSONObject co = rArr.optJSONObject(col);
                                    String ct = co != null ? co.optString("text", "") : "";
                                    boolean isHdr = co != null && co.optBoolean("header", false);
                                    TextView ctv = new TextView(ChatActivity.this);
                                    ctv.setText(ct);
                                    ctv.setTextSize(ThemeManager.sp(ChatActivity.this, 13.5f));
                                    ctv.setTypeface((isHdr || col == 0) ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                                    if (isHdr) ctv.setGravity(Gravity.CENTER_HORIZONTAL);
                                    ctv.setTextColor(accentBubble ? 0xFFFFFFFF : ThemeManager.textColor(ChatActivity.this));
                                    ctv.setPadding(cellPadH, cellPadV, cellPadH, cellPadV);
                                    android.graphics.drawable.GradientDrawable cellBg = new android.graphics.drawable.GradientDrawable();
                                    cellBg.setColor(Color.TRANSPARENT);
                                    cellBg.setStroke(1, lineCol);
                                    ctv.setBackground(cellBg);
                                    tr.addView(ctv);
                                }
                                tbl.addView(tr);
                            }
                            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
                            tlp.topMargin = ThemeManager.dp(ChatActivity.this, 4);
                            tlp.bottomMargin = ThemeManager.dp(ChatActivity.this, 6);
                            bubble.addView(tbl, tlp);
                        }
                        continue;
                    }
                    if (rtxt.isEmpty()) continue;
                    TextView rtv = new TextView(ChatActivity.this);
                    rtv.setText(rtxt);
                    rtv.setTextColor(accentBubble ? 0xFFFFFFFF : ThemeManager.textColor(ChatActivity.this));
                    if ("heading".equals(kind)) {
                        rtv.setTextSize(ThemeManager.sp(ChatActivity.this, 17));
                        rtv.setTypeface(Typeface.DEFAULT_BOLD);
                        rtv.setPadding(0, ThemeManager.dp(ChatActivity.this, 4), 0, ThemeManager.dp(ChatActivity.this, 3));
                    } else if ("pre".equals(kind)) {
                        rtv.setTextSize(ThemeManager.sp(ChatActivity.this, 13.5f));
                        rtv.setTypeface(ThemeManager.geistMonoTypeface(ChatActivity.this));
                        rtv.setBackgroundColor(accentBubble ? 0x22000000 : (ThemeManager.isLight(ChatActivity.this) ? 0x14000000 : 0x22FFFFFF));
                        int cp = ThemeManager.dp(ChatActivity.this, 8);
                        rtv.setPadding(cp, cp, cp, cp);
                    } else if ("quote".equals(kind)) {
                        rtv.setTextSize(ThemeManager.sp(ChatActivity.this, 14));
                        rtv.setTypeface(Typeface.DEFAULT, Typeface.ITALIC);
                        rtv.setBackgroundColor(accentBubble ? 0x18FFFFFF : 0x14888888);
                        int qp = ThemeManager.dp(ChatActivity.this, 8);
                        rtv.setPadding(qp, ThemeManager.dp(ChatActivity.this, 4), qp, ThemeManager.dp(ChatActivity.this, 4));
                    } else if ("footer".equals(kind)) {
                        rtv.setTextSize(ThemeManager.sp(ChatActivity.this, 12));
                        rtv.setTextColor(accentBubble ? 0xCCFFFFFF : ThemeManager.subTextColor(ChatActivity.this));
                    } else {
                        rtv.setTextSize(ThemeManager.sp(ChatActivity.this, 15));
                    }
                    bubble.addView(rtv);
                }
            } else if (m.pollJson != null) {
                // rendered by buildPollView
            } else if (!dispText.isEmpty() && !m.html.isEmpty() && m.html.contains("<pre")) {
                renderHtmlWithCodeBlocks(bubble, m.html, m.out, msgBodyTvHolder);
            } else if (!dispText.isEmpty()) {
                TextView tv = new TextView(ChatActivity.this);
                if (!m.html.isEmpty() && (m.html.contains("<b>") || m.html.contains("<i>") || m.html.contains("<u>")
                    || m.html.contains("<s>") || m.html.contains("<strike>") || m.html.contains("<tt>")
                    || m.html.contains("<spoiler>") || m.html.contains("<blockquote>") || m.html.contains("<a ") || m.html.contains("<img "))) {
                    tv.setText(renderRichHtml(m.html, tv), TextView.BufferType.SPANNABLE);
                } else if (hasEmojiChars(dispText)) {
                    String enc = android.text.TextUtils.htmlEncode(dispText).replace("\n", "<br/>");
                    tv.setText(renderRichHtml(enc, tv), TextView.BufferType.SPANNABLE);
                    try {
                        android.text.util.Linkify.addLinks(tv, android.text.util.Linkify.WEB_URLS);
                        wrapUrlSpansInTextView(tv);
                    } catch (Exception ignored) {}
                } else {
                    tv.setText(dispText);
                    try {
                        android.text.util.Linkify.addLinks(tv, android.text.util.Linkify.WEB_URLS);
                        wrapUrlSpansInTextView(tv);
                    } catch (Exception ignored) {}
                }
                tv.setLinksClickable(true);
                tv.setMovementMethod(null);
                tv.setLinkTextColor(accentBubble ? 0xFFFFFFFF : ThemeManager.getAccentColor(ChatActivity.this));
                tv.setTextSize(ThemeManager.sp(ChatActivity.this, 15));
                tv.setTextColor(accentBubble ? 0xFFFFFFFF : ThemeManager.textColor(ChatActivity.this));
                tv.setTextIsSelectable(false);
                tv.setClickable(false);
                tv.setLongClickable(false);
                msgBodyTvHolder[0] = tv;
                bubble.addView(tv);
            }
            if (m.linkPreview != null) {
                final String lpUrl = m.linkPreview.optString("url", "");
                String lpSite = m.linkPreview.optString("site", "");
                String lpTitle = m.linkPreview.optString("title", "");
                String lpDesc = m.linkPreview.optString("desc", "");
                String lpPhoto = m.linkPreview.optString("photo", "");
                if (!lpSite.isEmpty() || !lpTitle.isEmpty() || !lpDesc.isEmpty() || !lpPhoto.isEmpty()) {
                    LinearLayout lpCard = new LinearLayout(ChatActivity.this);
                    lpCard.setOrientation(LinearLayout.HORIZONTAL);
                    lpCard.setBackgroundColor(accentBubble ? 0x1AFFFFFF : (ThemeManager.isLight(ChatActivity.this) ? 0x0F000000 : 0x18FFFFFF));
                    LinearLayout.LayoutParams lclp = new LinearLayout.LayoutParams(-1, -2);
                    lclp.topMargin = ThemeManager.dp(ChatActivity.this, 6);
                    lclp.bottomMargin = ThemeManager.dp(ChatActivity.this, 2);

                    View bar = new View(ChatActivity.this);
                    bar.setBackgroundColor(accentBubble ? 0xCCFFFFFF : ThemeManager.getAccentColor(ChatActivity.this));
                    lpCard.addView(bar, new LinearLayout.LayoutParams(ThemeManager.dp(ChatActivity.this, 3), -1));

                    LinearLayout lpInner = new LinearLayout(ChatActivity.this);
                    lpInner.setOrientation(LinearLayout.VERTICAL);
                    int lpad = ThemeManager.dp(ChatActivity.this, 8);
                    lpInner.setPadding(lpad, ThemeManager.dp(ChatActivity.this, 6), lpad, ThemeManager.dp(ChatActivity.this, 6));

                    if (!lpSite.isEmpty()) {
                        TextView sTv = new TextView(ChatActivity.this);
                        sTv.setText(lpSite);
                        sTv.setTextSize(12);
                        sTv.setTypeface(Typeface.DEFAULT_BOLD);
                        sTv.setTextColor(accentBubble ? 0xEEFFFFFF : ThemeManager.getAccentColor(ChatActivity.this));
                        sTv.setSingleLine(true);
                        sTv.setEllipsize(TextUtils.TruncateAt.END);
                        lpInner.addView(sTv);
                    }
                    if (!lpTitle.isEmpty()) {
                        TextView tTv = new TextView(ChatActivity.this);
                        tTv.setText(lpTitle);
                        tTv.setTextSize(13.5f);
                        tTv.setTypeface(Typeface.DEFAULT_BOLD);
                        tTv.setTextColor(accentBubble ? 0xFFFFFFFF : ThemeManager.textColor(ChatActivity.this));
                        tTv.setMaxLines(2);
                        tTv.setEllipsize(TextUtils.TruncateAt.END);
                        lpInner.addView(tTv);
                    }
                    if (!lpDesc.isEmpty()) {
                        TextView dTv = new TextView(ChatActivity.this);
                        dTv.setText(lpDesc);
                        dTv.setTextSize(12);
                        dTv.setTextColor(accentBubble ? 0xDDFFFFFF : ThemeManager.subTextColor(ChatActivity.this));
                        dTv.setMaxLines(3);
                        dTv.setEllipsize(TextUtils.TruncateAt.END);
                        lpInner.addView(dTv);
                    }
                    if (!lpPhoto.isEmpty()) {
                        ImageView piv = new ImageView(ChatActivity.this);
                        piv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                        LinearLayout.LayoutParams pilp = new LinearLayout.LayoutParams(-1, ThemeManager.dp(ChatActivity.this, 130));
                        pilp.topMargin = ThemeManager.dp(ChatActivity.this, 6);
                        piv.setTag(lpPhoto); ApiClient.loadImage(ChatActivity.this, lpPhoto, true, bmp -> { if (bmp != null && lpPhoto.equals(piv.getTag())) piv.setImageBitmap(bmp); });
                        lpInner.addView(piv, pilp);
                    }
                    lpCard.addView(lpInner, new LinearLayout.LayoutParams(0, -2, 1f));
                    if (!lpUrl.isEmpty()) {
                        lpCard.setOnClickListener(v -> openSmartUrl(lpUrl));
                    }
                    bubble.addView(lpCard, lclp);
                }
            }
            if (!m.fileUrl.isEmpty()) {
                final String rawName = !m.fileName.isEmpty() ? m.fileName
                    : (m.text != null ? m.text.replace("📎 ", "").replace("Файл: ", "").replace("File: ", "").split("\n")[0].trim() : ("file_" + m.id));
                com.metrogram.app.ui.MetroFileDownloadView fdv = new com.metrogram.app.ui.MetroFileDownloadView(
                    ChatActivity.this, m.fileUrl, rawName, m.fileSize, m.out,
                    (file, fn) -> saveDownloadedFileToDownloads(file, fn));
                if (!m.fileThumbUrl.isEmpty() || !m.miniThumb.isEmpty()) {
                    fdv.setThumbnail(m.fileThumbUrl, m.miniThumb);
                }
                bubble.addView(fdv);
            }
            if (m.pollJson != null) {
                bubble.addView(buildPollView(m.id, m.pollJson, m.out));
            }
            if (m.inlineButtons != null && m.inlineButtons.length() > 0) {
                bubble.addView(buildInlineButtonsView(m.id, m.inlineButtons));
            }
            if (!m.reactions.isEmpty()) {
                LinearLayout rxRow = new LinearLayout(ChatActivity.this);
                rxRow.setOrientation(LinearLayout.HORIZONTAL);
                rxRow.setPadding(0, ThemeManager.dp(ChatActivity.this, 4), 0, ThemeManager.dp(ChatActivity.this, 2));
                final boolean animThisMsg = (m.id == animateReactionMsgId);
                final String animEm = animateReactionEmoji;
                final int animKind = animateReactionKind;
                if (animThisMsg) {
                    animateReactionMsgId = 0;
                    animateReactionEmoji = "";
                    animateReactionKind = 0;
                }
                for (final String rxItem : m.reactions) {
                    String[] rParts = rxItem.split(" ");
                    final String emo = rParts.length > 0 ? rParts[0] : rxItem;
                    final String cntStr = rParts.length > 1 ? rParts[1] : "";

                    final LinearLayout pill = new LinearLayout(ChatActivity.this);
                    pill.setOrientation(LinearLayout.HORIZONTAL);
                    pill.setGravity(Gravity.CENTER_VERTICAL);
                    boolean isChosenRx = m.chosenReactions.contains(emo.replace("\uFE0F", ""));
                    int pillBg = isChosenRx
                        ? (accentBubble ? 0x66FFFFFF : ((ThemeManager.getAccentColor(ChatActivity.this) & 0x00FFFFFF) | 0x55000000))
                        : (accentBubble ? 0x33FFFFFF : (ThemeManager.isLight(ChatActivity.this) ? 0x1A000000 : 0x22888888));
                    pill.setBackgroundColor(pillBg);
                    pill.setPadding(ThemeManager.dp(ChatActivity.this, 7), ThemeManager.dp(ChatActivity.this, 3),
                                    ThemeManager.dp(ChatActivity.this, 7), ThemeManager.dp(ChatActivity.this, 3));

                    final String emUrl = com.metrogram.app.util.AppleEmojiCatalog.resolveEmojiUrl(emo, tgEmojiMap);
                    if (emUrl != null && !emUrl.isEmpty() && !emUrl.startsWith("tgs:")) {
                        ImageView eiv = new ImageView(ChatActivity.this);
                        eiv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                        int eSz = ThemeManager.dp(ChatActivity.this, 16);
                        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(eSz, eSz);
                        if (!cntStr.isEmpty()) elp.rightMargin = ThemeManager.dp(ChatActivity.this, 4);
                        eiv.setTag(emUrl);
                        ApiClient.loadImage(ChatActivity.this, emUrl, true, bmp -> {
                            if (!emUrl.equals(eiv.getTag())) return;
                            if (bmp != null) eiv.setImageBitmap(bmp);
                            else if (emUrl.contains("-fe0f")) ApiClient.loadImage(ChatActivity.this, emUrl.replace("-fe0f", ""), true, bmp2 -> { if (bmp2 != null && emUrl.equals(eiv.getTag())) eiv.setImageBitmap(bmp2); });
                        });
                        pill.addView(eiv, elp);
                    } else {
                        TextView etv = new TextView(ChatActivity.this);
                        etv.setText(emo);
                        etv.setTextSize(13);
                        if (!cntStr.isEmpty()) etv.setPadding(0, 0, ThemeManager.dp(ChatActivity.this, 3), 0);
                        pill.addView(etv);
                    }

                    TextView cntTv = null;
                    if (!cntStr.isEmpty()) {
                        cntTv = new TextView(ChatActivity.this);
                        cntTv.setText(cntStr);
                        cntTv.setTextSize(12);
                        cntTv.setTextColor(accentBubble ? 0xFFFFFFFF : ThemeManager.textColor(ChatActivity.this));
                        pill.addView(cntTv);
                    }

                    LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-2, -2);
                    plp.rightMargin = ThemeManager.dp(ChatActivity.this, 5);
                    pill.setOnClickListener(v -> triggerReactionWithAnim(rowMsg, emo, pill));

                    if (animThisMsg && emo.equals(animEm)) {
                        if (animKind > 0) {
                            pill.setScaleX(0.45f);
                            pill.setScaleY(0.45f);
                            pill.post(() -> pill.animate().scaleX(1f).scaleY(1f).setDuration(240)
                                .setInterpolator(new android.view.animation.OvershootInterpolator(2.1f)).start());
                        }
                        if (cntTv != null) {
                            final TextView fCntTv = cntTv;
                            fCntTv.setAlpha(1f);
                            fCntTv.setScaleX(animKind >= 0 ? 1.45f : 0.72f);
                            fCntTv.setScaleY(animKind >= 0 ? 1.45f : 0.72f);
                            fCntTv.animate().scaleX(1f).scaleY(1f).setDuration(220)
                                .setInterpolator(new android.view.animation.OvershootInterpolator(1.8f)).start();
                        }
                    }
                    rxRow.addView(pill, plp);
                }
                bubble.addView(rxRow);
            }

                        LinearLayout metaRow = new LinearLayout(ChatActivity.this);
            metaRow.setOrientation(LinearLayout.HORIZONTAL);
            metaRow.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
            TextView meta = new TextView(ChatActivity.this);
            String stMark = "";
            boolean isPendingClock = false;
            if (m.out) {
                if (m.failed) stMark = " ✕";
                else if (m.pending || m.uploading) isPendingClock = true;
                else stMark = m.read ? " ✓✓" : " ✓";
            }
            int metaColor = accentBubble ? 0xBBFFFFFF : ThemeManager.subTextColor(ChatActivity.this);
            String edMark = m.edited ? (Strings.isEn(ChatActivity.this) ? "edited " : "изм. ") : "";
            meta.setText(edMark + m.time + stMark);
            meta.setTextSize(10.5f);
            meta.setTextColor(metaColor);
            metaRow.addView(meta);
            if (isPendingClock) {
                MetroGlyphView clk = new MetroGlyphView(ChatActivity.this, MetroGlyphView.Glyph.CLOCK, metaColor, 1.3f);
                int clkSz = ThemeManager.dp(ChatActivity.this, 10);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(clkSz, clkSz);
                clp.leftMargin = ThemeManager.dp(ChatActivity.this, 4);
                metaRow.addView(clk, clp);
            }
            bubble.addView(metaRow);

            if ("channel".equals(chatType) && m.hasComments) {
                View cDiv = new View(ChatActivity.this);
                cDiv.setBackgroundColor(accentBubble ? 0xAAFFFFFF : ThemeManager.borderColor(ChatActivity.this));
                LinearLayout.LayoutParams cdlp = new LinearLayout.LayoutParams(-1, Math.max(1, ThemeManager.dp(ChatActivity.this, 1)));
                cdlp.topMargin = ThemeManager.dp(ChatActivity.this, 5);
                bubble.addView(cDiv, cdlp);

                LinearLayout cRow = new LinearLayout(ChatActivity.this);
                cRow.setOrientation(LinearLayout.HORIZONTAL);
                cRow.setGravity(Gravity.CENTER_VERTICAL);
                cRow.setPadding(0, ThemeManager.dp(ChatActivity.this, 6), 0, ThemeManager.dp(ChatActivity.this, 2));

                TextView cTv = new TextView(ChatActivity.this);
                boolean en = Strings.isEn(ChatActivity.this);
                String cLabel;
                if (m.replyCount > 0) {
                    cLabel = en ? (m.replyCount + (m.replyCount == 1 ? " comment" : " comments"))
                                : (m.replyCount + " коммент.");
                } else {
                    cLabel = en ? "Leave a comment" : "Комментарии";
                }
                cTv.setText(cLabel);
                cTv.setTextSize(12.5f);
                cTv.setTypeface(Typeface.DEFAULT_BOLD);
                cTv.setTextColor(accentBubble ? 0xFFFFFFFF : ThemeManager.getAccentColor(ChatActivity.this));
                cRow.addView(cTv, new LinearLayout.LayoutParams(0, -2, 1f));

                TextView cArrow = new TextView(ChatActivity.this);
                cArrow.setText("›");
                cArrow.setTextSize(16);
                cArrow.setTextColor(accentBubble ? 0xFFFFFFFF : ThemeManager.getAccentColor(ChatActivity.this));
                cArrow.setPadding(ThemeManager.dp(ChatActivity.this, 8), 0, 0, 0);
                cRow.addView(cArrow, new LinearLayout.LayoutParams(-2, -2));

                final MessageItem fPost = m;
                cRow.setOnClickListener(v -> openChannelComments(fPost));
                bubble.addView(cRow, new LinearLayout.LayoutParams(-1, -2));
            }

            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-2, -2);
            if (!m.out && !"private".equals(chatType) && tail == MetroBubbleLayout.TailMode.NONE) {
                blp.leftMargin = ThemeManager.dp(ChatActivity.this, 7);
            }
            bubble.setMaximumWidth(Math.round(getResources().getDisplayMetrics().widthPixels * 0.78f));
            row.addView(bubble, blp);

            if (msgSelectMode && selectedMsgIds.contains(m.id)) {
                row.setBackgroundColor(0x330050B3);
            } else {
                row.setBackgroundColor(Color.TRANSPARENT);
            }

            // Одиночный тап — выбор/ссылка/меню, двойной тап — быстрая реакция, долгое — мультивыбор
            final android.view.GestureDetector gd = new android.view.GestureDetector(ChatActivity.this,
                new android.view.GestureDetector.SimpleOnGestureListener() {
                    @Override public boolean onDown(MotionEvent e) {
                        return true;
                    }
                    @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                        if (swActive || swLastDx > 0) return true;
                        if (msgSelectMode) {
                            toggleMsgSelected(rowMsg.id);
                        } else {
                            android.text.style.ClickableSpan link = findClickableSpanAt(msgBodyTvHolder[0], row, e);
                            if (link != null) {
                                link.onClick(msgBodyTvHolder[0]);
                            } else {
                                showMetroContextMenu(row, rowMsg);
                            }
                        }
                        return true;
                    }
                    @Override public boolean onDoubleTap(MotionEvent e) {
                        if (swActive || swLastDx > 0) return true;
                        if (msgSelectMode) {
                            toggleMsgSelected(rowMsg.id);
                            return true;
                        }
                        row.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
                        bubble.animate().cancel();
                        bubble.setScaleX(0.96f);
                        bubble.setScaleY(0.96f);
                        bubble.animate().scaleX(1f).scaleY(1f).setDuration(160).setInterpolator(new android.view.animation.OvershootInterpolator(1.6f)).start();
                        String qr = ThemeManager.getQuickReaction(ChatActivity.this);
                        triggerReactionWithAnim(rowMsg, qr, null);
                        return true;
                    }
                    @Override public void onLongPress(MotionEvent e) {
                        if (!swActive && swLastDx <= 0) {
                            row.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                            if (msgSelectMode && rowMsg.text != null && !rowMsg.text.isEmpty()) {
                                showSelectableTextDialog(rowMsg.text);
                            } else {
                                msgSelectMode = true;
                                toggleMsgSelected(rowMsg.id);
                            }
                        }
                    }
                });
            row.setClickable(true);
            row.setOnTouchListener((v, ev) -> {
                gd.onTouchEvent(ev);
                return false;
            });

            if (m.id > 0 && turnstileEnterIds.remove(m.id)) {
                final View animTarget = showDateSep ? null : row;
                final Integer oldHObj = turnstileOldHeights.remove(m.id);
                final int oldH = oldHObj != null ? oldHObj : 0;
                final int msgPos = pos;
                final boolean fromRight = m.out;
                row.setAlpha(0f);
                row.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
                    @Override public boolean onPreDraw() {
                        row.getViewTreeObserver().removeOnPreDrawListener(this);
                        int newH = row.getHeight();
                        int deltaH = (oldH > 0 && newH > 0) ? (newH - oldH) : 0;
                        if (deltaH != 0 && listView != null) {
                            int firstVis = listView.getFirstVisiblePosition() - listView.getHeaderViewsCount();
                            int cnt = listView.getChildCount();
                            for (int ci = 0; ci < cnt; ci++) {
                                int cPos = firstVis + ci;
                                if (cPos > msgPos) {
                                    View sib = listView.getChildAt(ci);
                                    if (sib != null) {
                                        sib.animate().cancel();
                                        sib.setTranslationY(-deltaH);
                                        sib.animate().translationY(0f).setDuration(340)
                                            .setInterpolator(com.metrogram.app.ui.MetroTurnstile.EASE_OUT_QUINT).withLayer().start();
                                    }
                                }
                            }
                        }
                        float camDist = 2800f * getResources().getDisplayMetrics().density;
                        float shiftX = ThemeManager.dp(ChatActivity.this, 20);
                        row.setPivotX(fromRight ? Math.max(1f, row.getWidth()) : 0f);
                        row.setPivotY(Math.max(1f, row.getHeight() * 0.5f));
                        row.setCameraDistance(camDist);
                        row.setRotationY(fromRight ? -35f : 35f);
                        row.setTranslationX(fromRight ? -shiftX : shiftX);
                        android.animation.AnimatorSet as = new android.animation.AnimatorSet();
                        as.playTogether(
                            android.animation.ObjectAnimator.ofFloat(row, "rotationY", fromRight ? -35f : 35f, 0f),
                            android.animation.ObjectAnimator.ofFloat(row, "alpha", 0f, 1f),
                            android.animation.ObjectAnimator.ofFloat(row, "translationX", fromRight ? -shiftX : shiftX, 0f)
                        );
                        if (android.os.Build.VERSION.SDK_INT >= 23) row.setLayerType(View.LAYER_TYPE_HARDWARE, null);
                        as.setDuration(300);
                        as.setInterpolator(com.metrogram.app.ui.MetroTurnstile.BROCKMANN_OUT_EXPO);
                        as.addListener(new android.animation.AnimatorListenerAdapter() {
                            @Override public void onAnimationEnd(android.animation.Animator animation) { row.setLayerType(View.LAYER_TYPE_NONE, null); }
                            @Override public void onAnimationCancel(android.animation.Animator animation) { row.setLayerType(View.LAYER_TYPE_NONE, null); }
                        });
                        as.start();
                        return true;
                    }
                });
            } else if (initialLoadDone && m.id > 0 && animatedIds.add(m.id)) {
                row.setTranslationY(ThemeManager.dp(ChatActivity.this, 22));
                row.setAlpha(0f);
                row.animate().translationY(0f).alpha(1f).setDuration(320)
                    .setInterpolator(com.metrogram.app.ui.MetroTurnstile.EASE_OUT_QUINT).withLayer().start();
            }
            if (showDateSep) {
                LinearLayout outer = new LinearLayout(ChatActivity.this);
                outer.setOrientation(LinearLayout.VERTICAL);
                TextView dateTv = new TextView(ChatActivity.this);
                dateTv.setText(formatDateSeparator(m.ts));
                dateTv.setTextSize(12);
                dateTv.setTypeface(Typeface.DEFAULT_BOLD);
                dateTv.setTextColor(ThemeManager.subTextColor(ChatActivity.this));
                dateTv.setBackgroundColor(ThemeManager.isLight(ChatActivity.this) ? 0x18000000 : 0x22FFFFFF);
                dateTv.setPadding(ThemeManager.dp(ChatActivity.this, 12), ThemeManager.dp(ChatActivity.this, 4),
                                  ThemeManager.dp(ChatActivity.this, 12), ThemeManager.dp(ChatActivity.this, 4));
                dateTv.setOnClickListener(v -> showJumpToDatePicker(m.ts));
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-2, -2);
                dlp.gravity = Gravity.CENTER_HORIZONTAL;
                dlp.topMargin = ThemeManager.dp(ChatActivity.this, 8);
                dlp.bottomMargin = ThemeManager.dp(ChatActivity.this, 4);
                outer.addView(dateTv, dlp);
                outer.addView(row, new LinearLayout.LayoutParams(-1, -2));
                outer.setTag(Boolean.valueOf(m.out));
                return outer;
            }
            row.setTag(Boolean.valueOf(m.out));
            return row;
        }
    }

    private String formatUploadBytes(long up, long tot) {
        if (tot > 0 && tot < 1024L * 1024L) {
            return String.format(java.util.Locale.US, Strings.isEn(this) ? "%d / %d KB" : "%d / %d КБ",
                Math.round(up / 1024.0), Math.round(tot / 1024.0));
        } else if (tot > 0) {
            return String.format(java.util.Locale.US, Strings.isEn(this) ? "%.1f / %.1f MB" : "%.1f / %.1f МБ",
                up / (1024.0 * 1024.0), tot / (1024.0 * 1024.0));
        }
        return Strings.isEn(this) ? "Sending..." : "Отправка...";
    }

    private void addMediaSpoilerOverlay(android.widget.FrameLayout wrap, final MessageItem m) {
        if (wrap == null || m == null) return;
        final android.widget.FrameLayout mask = new android.widget.FrameLayout(this);
        mask.setBackgroundColor(0xEE1C222B);
        mask.setClickable(true);
        TextView tv = new TextView(this);
        tv.setText(Strings.isEn(this) ? "✨ Spoiler\nTap to view" : "✨ Спойлер\nНажмите, чтобы показать");
        tv.setTextColor(0xFFFFFFFF);
        tv.setTextSize(12.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        int p = ThemeManager.dp(this, 10);
        tv.setPadding(p, p, p, p);
        mask.addView(tv, new android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        mask.setOnClickListener(v -> {
            m.spoilerRevealed = true;
            mask.animate().alpha(0f).setDuration(200).withEndAction(() -> mask.setVisibility(View.GONE)).start();
        });
        wrap.addView(mask, new android.widget.FrameLayout.LayoutParams(-1, -1));
    }

    private void addUploadOverlay(android.widget.FrameLayout wrap, MessageItem m) {
        Win10DotsLoaderView ring = new Win10DotsLoaderView(this);
        ring.setDotColor(0xFFFFFFFF);
        int rSz = ThemeManager.dp(this, 34);
        wrap.addView(ring, new android.widget.FrameLayout.LayoutParams(rSz, rSz, Gravity.CENTER));

        TextView mbTv = new TextView(this);
        mbTv.setText(formatUploadBytes(m.uploadedBytes, m.totalBytes));
        uploadMbViews.put(m.id, mbTv);
        mbTv.setTextSize(10.5f);
        mbTv.setTextColor(0xFFFFFFFF);
        mbTv.setBackgroundColor(0xAA000000);
        mbTv.setPadding(ThemeManager.dp(this, 6), ThemeManager.dp(this, 2), ThemeManager.dp(this, 6), ThemeManager.dp(this, 2));
        android.widget.FrameLayout.LayoutParams mlp = new android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        mlp.setMargins(0, ThemeManager.dp(this, 6), ThemeManager.dp(this, 6), 0);
        wrap.addView(mbTv, mlp);
    }

    private View buildInlineButtonsView(final long msgId, JSONArray rows) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(0, ThemeManager.dp(this, 6), 0, 0);
        for (int r = 0; r < rows.length(); r++) {
            JSONArray rowArr = rows.optJSONArray(r);
            if (rowArr == null) continue;
            LinearLayout rBox = new LinearLayout(this);
            rBox.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < rowArr.length(); c++) {
                JSONObject btn = rowArr.optJSONObject(c);
                if (btn == null) continue;
                final int rIdx = r;
                final int cIdx = c;
                final String url = btn.optString("url", "");
                TextView bTv = new TextView(this);
                bTv.setText(btn.optString("text", Strings.isEn(this) ? "Button" : "Кнопка"));
                bTv.setTextSize(13);
                bTv.setGravity(Gravity.CENTER);
                bTv.setTextColor(0xFFFFFFFF);
                bTv.setBackgroundColor(0x44000000);
                bTv.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 7), ThemeManager.dp(this, 8), ThemeManager.dp(this, 7));
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, -2, 1f);
                blp.setMargins(ThemeManager.dp(this, 2), ThemeManager.dp(this, 2), ThemeManager.dp(this, 2), ThemeManager.dp(this, 2));
                bTv.setOnClickListener(v -> {
                    if (!url.isEmpty()) {
                        openSmartUrl(url);
                    } else {
                        ApiClient.getJson(this, "/click_button?id=" + ApiClient.enc(chatId) + "&msg_id=" + msgId + "&row=" + rIdx + "&col=" + cIdx,
                            (code, j, err) -> {
                                fetchMessages(false);
                                handler.postDelayed(() -> fetchMessages(false), 450);
                                if (j != null) {
                                    String al = j.optString("alert", "");
                                    if (!al.isEmpty()) {
                                        if (j.optBoolean("show_alert", false)) {
                                            ThemeManager.alert(this).setMessage(al).setPositiveButton("OK", null).show();
                                        } else {
                                            android.widget.Toast.makeText(this, al, android.widget.Toast.LENGTH_SHORT).show();
                                        }
                                    }
                                    String cbUrl = j.optString("url", "");
                                    if (!cbUrl.isEmpty()) openSmartUrl(cbUrl);
                                    String swQ = j.optString("switch_query", "");
                                    String bUname = j.optString("bot_username", "");
                                    if (!bUname.isEmpty() && j.has("switch_query")) {
                                        lastInlineBotKey = "";
                                        String txt = "@" + bUname + " " + swQ;
                                        msgInput.setText(txt);
                                        msgInput.setSelection(txt.length());
                                        msgInput.requestFocus();
                                    }
                                }
                                fetchMessages(false);
                            });
                    }
                });
                rBox.addView(bTv, blp);
            }
            wrap.addView(rBox);
        }
        return wrap;
    }

    private void wrapUrlSpansInTextView(TextView tv) {
        CharSequence cs = tv.getText();
        if (!(cs instanceof android.text.Spannable)) return;
        android.text.SpannableStringBuilder ssb = new android.text.SpannableStringBuilder(cs);
        android.text.style.URLSpan[] spans = ssb.getSpans(0, ssb.length(), android.text.style.URLSpan.class);
        if (spans != null && spans.length > 0) {
            for (final android.text.style.URLSpan us : spans) {
                final String u = us.getURL();
                if (u == null) continue;
                int start = ssb.getSpanStart(us);
                int end = ssb.getSpanEnd(us);
                int flags = ssb.getSpanFlags(us);
                ssb.removeSpan(us);
                ssb.setSpan(new android.text.style.ClickableSpan() {
                    @Override
                    public void onClick(View widget) {
                        openSmartUrl(u);
                    }
                }, start, end, flags);
            }
            tv.setText(ssb);
        }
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

    private CharSequence renderRichHtml(String html) {
        return renderRichHtml(html, null);
    }

    private void openMediaGallery(MessageItem targetMsg, String targetUrl) {
        if (targetMsg == null || targetUrl == null || targetUrl.isEmpty()) return;
        if (targetMsg.isSecret) {
            Intent mv = new Intent(ChatActivity.this, MediaViewerActivity.class);
            mv.putExtra("kind", "photo");
            mv.putExtra("url", targetUrl);
            mv.putExtra("msg_id", targetMsg.id);
            mv.putExtra("cid", chatId); mv.putExtra("chat_type", chatType);
            mv.putExtra("is_secret", true);
            mv.putExtra("ttl", targetMsg.ttl);
            mv.putExtra("reply_text", targetMsg.sender + ": " + targetMsg.text);
            (getParent() != null ? getParent() : ChatActivity.this).startActivityForResult(mv, REQ_MEDIA_REPLY);
            return;
        }
        java.util.ArrayList<String> urls = new java.util.ArrayList<>();
        java.util.ArrayList<String> thumbs = new java.util.ArrayList<>();
        java.util.ArrayList<String> kinds = new java.util.ArrayList<>();
        java.util.ArrayList<String> replies = new java.util.ArrayList<>();
        java.util.ArrayList<Long> msgIds = new java.util.ArrayList<>();
        int startIdx = -1;
        for (MessageItem mi : messages) {
            if (mi == null || mi.isSecret) continue;
            String rep = (mi.sender != null ? mi.sender : "") + ": " + (mi.text != null ? mi.text : "");
            if (rep.length() > 140) rep = rep.substring(0, 140);
            if (!mi.albumUrls.isEmpty()) {
                for (String au : mi.albumUrls) {
                    if (au == null || au.isEmpty()) continue;
                    if (mi.id == targetMsg.id && targetUrl.equals(au)) startIdx = urls.size();
                    urls.add(au);
                    thumbs.add(au);
                    kinds.add("photo");
                    replies.add(rep);
                    msgIds.add(mi.id);
                }
            } else if (!mi.mediaUrl.isEmpty() && mi.stickerUrl.isEmpty() && mi.videoUrl.isEmpty()) {
                if (mi.id == targetMsg.id && targetUrl.equals(mi.mediaUrl)) startIdx = urls.size();
                urls.add(mi.mediaUrl);
                thumbs.add(mi.mediaUrl);
                kinds.add("photo");
                replies.add(rep);
                msgIds.add(mi.id);
            }
            if (!mi.videoUrl.isEmpty() && !mi.isVideoNote) {
                if (mi.id == targetMsg.id && targetUrl.equals(mi.videoUrl)) startIdx = urls.size();
                urls.add(mi.videoUrl);
                thumbs.add(mi.mediaUrl != null ? mi.mediaUrl : "");
                kinds.add("video");
                replies.add(rep);
                msgIds.add(mi.id);
            }
        }
        if (startIdx < 0) {
            for (int i = 0; i < urls.size(); i++) {
                if (targetUrl.equals(urls.get(i))) { startIdx = i; break; }
            }
        }
        if (urls.isEmpty() || startIdx < 0) {
            Intent mv = new Intent(ChatActivity.this, MediaViewerActivity.class);
            mv.putExtra("kind", !targetMsg.videoUrl.isEmpty() && targetUrl.equals(targetMsg.videoUrl) ? "video" : "photo");
            mv.putExtra("url", targetUrl);
            mv.putExtra("msg_id", targetMsg.id);
            mv.putExtra("cid", chatId); mv.putExtra("chat_type", chatType);
            mv.putExtra("reply_text", targetMsg.sender + ": " + targetMsg.text);
            (getParent() != null ? getParent() : ChatActivity.this).startActivityForResult(mv, REQ_MEDIA_REPLY);
            return;
        }
        // Slice window around startIdx (max 200 items) to avoid Binder TransactionTooLargeException
        int winStart = Math.max(0, startIdx - 100);
        int winEnd = Math.min(urls.size(), winStart + 200);
        if (winEnd - winStart < 200 && winStart > 0) winStart = Math.max(0, winEnd - 200);
        java.util.ArrayList<String> sUrls = new java.util.ArrayList<>(urls.subList(winStart, winEnd));
        java.util.ArrayList<String> sThumbs = new java.util.ArrayList<>(thumbs.subList(winStart, winEnd));
        java.util.ArrayList<String> sKinds = new java.util.ArrayList<>(kinds.subList(winStart, winEnd));
        java.util.ArrayList<String> sReplies = new java.util.ArrayList<>(replies.subList(winStart, winEnd));
        long[] sIds = new long[winEnd - winStart];
        for (int i = winStart; i < winEnd; i++) sIds[i - winStart] = msgIds.get(i);
        int relIdx = startIdx - winStart;

        Intent mv = new Intent(ChatActivity.this, MediaViewerActivity.class);
        mv.putExtra("kind", sKinds.get(relIdx));
        mv.putExtra("url", sUrls.get(relIdx));
        mv.putExtra("msg_id", sIds[relIdx]);
        mv.putExtra("cid", chatId); mv.putExtra("chat_type", chatType);
        mv.putExtra("reply_text", sReplies.get(relIdx));
        mv.putStringArrayListExtra("gallery_urls", sUrls);
        mv.putStringArrayListExtra("gallery_thumbs", sThumbs);
        mv.putStringArrayListExtra("gallery_kinds", sKinds);
        mv.putStringArrayListExtra("gallery_replies", sReplies);
        mv.putExtra("gallery_msg_ids", sIds);
        mv.putExtra("gallery_index", relIdx);
        (getParent() != null ? getParent() : ChatActivity.this).startActivityForResult(mv, REQ_MEDIA_REPLY);
    }

    private void applyServerReactionsFromReact(MessageItem m, JSONObject j) {
        if (m == null || j == null) return;
        JSONArray rx = j.optJSONArray("reactions");
        if (rx == null) return;
        java.util.List<String> nextList = new java.util.ArrayList<>();
        java.util.Set<String> nextChosen = new java.util.HashSet<>();
        for (int i = 0; i < rx.length(); i++) {
            JSONObject ro = rx.optJSONObject(i);
            if (ro != null) {
                String rEmo = ro.optString("emoji");
                nextList.add(rEmo + " " + ro.optInt("count", 1));
                if (ro.optBoolean("chosen", false)) nextChosen.add(rEmo.replace("\uFE0F", ""));
            }
        }
        if (nextList.equals(m.reactions) && nextChosen.equals(m.chosenReactions)) return;
        m.reactions.clear();
        m.reactions.addAll(nextList);
        m.chosenReactions.clear();
        m.chosenReactions.addAll(nextChosen);
        if (adapter != null) adapter.notifyDataSetChanged();
    }

    private void triggerReactionWithAnim(final MessageItem m, final String rawEmoji, final View pillToShrink) {
        if (m == null || rawEmoji == null || rawEmoji.isEmpty()) return;
        final String emoji = rawEmoji.replace("\uFE0F", "");
        pendingReactionMsgId = m.id;
        pendingReactionUntilMs = System.currentTimeMillis() + 2500L;
        int foundIdx = -1;
        int curCount = 0;
        for (int i = 0; i < m.reactions.size(); i++) {
            String[] parts = m.reactions.get(i).split(" ");
            if (parts.length > 0 && parts[0].replace("\uFE0F", "").equals(emoji)) {
                foundIdx = i;
                try { curCount = parts.length > 1 ? Integer.parseInt(parts[1]) : 1; } catch (Exception ignored) { curCount = 1; }
                break;
            }
        }
        boolean wasChosen = m.chosenReactions.contains(emoji);
        if (wasChosen && foundIdx >= 0 && curCount <= 1 && pillToShrink != null) {
            final int rmIdx = foundIdx;
            pillToShrink.animate().cancel();
            pillToShrink.animate().scaleX(0.2f).scaleY(0.2f).alpha(0f).setDuration(170)
                .withEndAction(() -> {
                    if (rmIdx < m.reactions.size()) m.reactions.remove(rmIdx);
                    m.chosenReactions.remove(emoji);
                    if (adapter != null) adapter.notifyDataSetChanged();
                    ApiClient.getJson(ChatActivity.this,
                        "/react?id=" + ApiClient.enc(chatId) + "&msg_id=" + m.id + "&emoji=" + ApiClient.enc(emoji),
                        (c, j, e) -> {
                            pendingReactionUntilMs = 0L;
                            if (c == 200 && j != null && j.has("reactions")) applyServerReactionsFromReact(m, j);
                        });
                }).start();
            return;
        }
        if (wasChosen) {
            m.chosenReactions.remove(emoji);
            if (foundIdx >= 0) {
                if (curCount > 1) {
                    m.reactions.set(foundIdx, emoji + " " + (curCount - 1));
                } else {
                    m.reactions.remove(foundIdx);
                }
            }
            animateReactionKind = -1;
        } else {
            m.chosenReactions.add(emoji);
            if (foundIdx >= 0) {
                m.reactions.set(foundIdx, emoji + " " + (curCount + 1));
            } else {
                m.reactions.add(emoji + " 1");
            }
            animateReactionKind = 1;
        }
        animateReactionMsgId = m.id;
        animateReactionEmoji = emoji;
        if (adapter != null) adapter.notifyDataSetChanged();
        ApiClient.getJson(ChatActivity.this,
            "/react?id=" + ApiClient.enc(chatId) + "&msg_id=" + m.id + "&emoji=" + ApiClient.enc(emoji),
            (c, j, e) -> {
                pendingReactionUntilMs = 0L;
                if (c == 200 && j != null && j.has("reactions")) applyServerReactionsFromReact(m, j);
            });
    }

    private void loadTelegramEmojiMap() {
        if (!tgEmojiMap.isEmpty()) return;
        ApiClient.getJson(this, "/get_emoji_map", (c, j, e) -> {
            if (c == 200 && j != null) {
                java.util.Iterator<String> it = j.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    String v = j.optString(k, "");
                    if (!k.isEmpty() && !v.isEmpty()) tgEmojiMap.put(k, v);
                }
                if (adapter != null) adapter.notifyDataSetChanged();
            }
        });
    }

    private void applyTelegramEmojiSpansToEditable(final android.text.Editable ed) {
        if (ed == null || ed.length() == 0) return;
        android.text.style.ImageSpan[] oldSpans = ed.getSpans(0, ed.length(), android.text.style.ImageSpan.class);
        if (oldSpans != null) {
            for (android.text.style.ImageSpan sp : oldSpans) ed.removeSpan(sp);
        }
        String str = ed.toString();
        final int emSz = ThemeManager.dp(this, 19);
        int i = 0;
        while (i < str.length()) {
            int end = com.metrogram.app.util.AppleEmojiCatalog.nextEmojiEnd(str, i);
            if (end > i) {
                String sub = str.substring(i, end);
                String url = com.metrogram.app.util.AppleEmojiCatalog.resolveEmojiUrl(sub, tgEmojiMap);
                if (!url.isEmpty()) {
                    final boolean isTgs = url.startsWith("tgs:");
                    final String realUrl = isTgs ? url.substring(4) : url;
                    final String cKey = isTgs ? ("tgs_frame_" + realUrl) : realUrl;
                    android.graphics.Bitmap bmp = com.metrogram.app.util.DiskCacheManager.get(this).getMem(cKey);
                    if (bmp == null && !isTgs && realUrl.contains("-fe0f")) {
                        bmp = com.metrogram.app.util.DiskCacheManager.get(this).getMem(realUrl.replace("-fe0f", ""));
                    }
                    if (bmp != null) {
                        android.graphics.drawable.BitmapDrawable bd = new android.graphics.drawable.BitmapDrawable(getResources(), bmp);
                        bd.setBounds(0, 0, emSz, emSz);
                        ed.setSpan(new android.text.style.ImageSpan(bd, android.text.style.ImageSpan.ALIGN_BOTTOM), i, end, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    } else if (!isTgs) {
                        ApiClient.loadImage(this, realUrl, true, loaded -> {
                            if (loaded != null && msgInput != null) {
                                applyTelegramEmojiSpansToEditable(msgInput.getText());
                            } else if (loaded == null && realUrl.contains("-fe0f")) {
                                ApiClient.loadImage(this, realUrl.replace("-fe0f", ""), true, loaded2 -> {
                                    if (loaded2 != null && msgInput != null) applyTelegramEmojiSpansToEditable(msgInput.getText());
                                });
                            }
                        });
                    }
                }
                i = end;
                continue;
            }
            int cp = str.codePointAt(i);
            i += Character.charCount(cp);
        }
    }

    private static boolean hasEmojiChars(String txt) {
        return com.metrogram.app.util.AppleEmojiCatalog.hasAnyEmoji(txt);
    }

    private String injectTelegramEmojisIntoHtml(String html) {
        if (html == null || html.isEmpty()) return html;
        StringBuilder sb = new StringBuilder(html.length() + 32);
        boolean inTag = false;
        int i = 0;
        while (i < html.length()) {
            char ch = html.charAt(i);
            if (ch == '<') { inTag = true; sb.append(ch); i++; continue; }
            if (ch == '>') { inTag = false; sb.append(ch); i++; continue; }
            if (inTag) { sb.append(ch); i++; continue; }
            int end = com.metrogram.app.util.AppleEmojiCatalog.nextEmojiEnd(html, i);
            if (end > i) {
                String sub = html.substring(i, end);
                String url = com.metrogram.app.util.AppleEmojiCatalog.resolveEmojiUrl(sub, tgEmojiMap);
                if (!url.isEmpty()) {
                    sb.append("<img src=\"").append(url).append("\"/>");
                    i = end;
                    continue;
                }
            }
            int cp = html.codePointAt(i);
            int len = Character.charCount(cp);
            sb.append(html, i, i + len);
            i += len;
        }
        return sb.toString();
    }

    private void renderHtmlWithCodeBlocks(LinearLayout bubble, String html, boolean isOut, TextView[] msgBodyTvHolder) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?is)<pre(?:\\s+data-lang=[\"\']([^\"\']*)[\"\'])?>(.*?)</pre>").matcher(html);
        int last = 0;
        while (m.find()) {
            String before = html.substring(last, m.start());
            String cleanBefore = before.replaceAll("(?i)^(?:<br\\s*/?>)+|(?:<br\\s*/?>)+$", "");
            if (!cleanBefore.isEmpty()) {
                TextView tv = makeMessageHtmlTextView(cleanBefore, isOut);
                if (msgBodyTvHolder[0] == null) msgBodyTvHolder[0] = tv;
                bubble.addView(tv);
            }
            String lang = m.group(1) != null ? m.group(1) : "";
            String rawInner = m.group(2) != null ? m.group(2) : "";
            String codeTxt = android.text.Html.fromHtml(rawInner).toString();
            bubble.addView(buildCodeBlockCard(lang, codeTxt));
            last = m.end();
        }
        String tail = html.substring(last).replaceAll("(?i)^(?:<br\\s*/?>)+|(?:<br\\s*/?>)+$", "");
        if (!tail.isEmpty()) {
            TextView tv = makeMessageHtmlTextView(tail, isOut);
            if (msgBodyTvHolder[0] == null) msgBodyTvHolder[0] = tv;
            bubble.addView(tv);
        }
    }

    private TextView makeMessageHtmlTextView(String htmlPart, boolean isOut) {
        TextView tv = new TextView(this);
        tv.setText(renderRichHtml(htmlPart, tv), TextView.BufferType.SPANNABLE);
        tv.setLinksClickable(true);
        tv.setMovementMethod(null);
        tv.setLinkTextColor(isOut ? 0xFFFFFFFF : ThemeManager.getAccentColor(this));
        tv.setTextSize(ThemeManager.sp(this, 15));
        tv.setTextColor(isOut ? 0xFFFFFFFF : ThemeManager.textColor(this));
        tv.setTextIsSelectable(false);
        tv.setClickable(false);
        tv.setLongClickable(false);
        return tv;
    }

    private View buildCodeBlockCard(final String lang, final String code) {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-1, -2);
        olp.topMargin = ThemeManager.dp(this, 4);
        olp.bottomMargin = ThemeManager.dp(this, 4);
        outer.setLayoutParams(olp);
        outer.setBackgroundColor(0xFF0E131A);

        View bar = new View(this);
        bar.setBackgroundColor(0xFFA8C7FA);
        outer.addView(bar, new LinearLayout.LayoutParams(ThemeManager.dp(this, 3), -1));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        hdr.setBackgroundColor(0xFF283442);
        hdr.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 4), ThemeManager.dp(this, 8), ThemeManager.dp(this, 4));

        TextView langTv = new TextView(this);
        langTv.setText(lang != null && !lang.isEmpty() ? lang : "code");
        langTv.setTypeface(ThemeManager.geistMonoTypeface(this));
        langTv.setTextSize(12);
        langTv.setTextColor(0xFFCBD5E1);
        hdr.addView(langTv, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView copyTv = new TextView(this);
        copyTv.setText(Strings.isEn(this) ? "COPY" : "КОПИР.");
        copyTv.setTextSize(10.5f);
        copyTv.setTypeface(Typeface.DEFAULT_BOLD);
        copyTv.setTextColor(0xFFA8C7FA);
        copyTv.setPadding(ThemeManager.dp(this, 6), ThemeManager.dp(this, 2), ThemeManager.dp(this, 4), ThemeManager.dp(this, 2));
        copyTv.setOnClickListener(v -> {
            android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("code", code));
            android.widget.Toast.makeText(this, Strings.get(this, "copied"), android.widget.Toast.LENGTH_SHORT).show();
        });
        hdr.addView(copyTv);
        col.addView(hdr, new LinearLayout.LayoutParams(-1, -2));

        android.widget.HorizontalScrollView hsv = new android.widget.HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        TextView codeTv = new TextView(this);
        codeTv.setTypeface(ThemeManager.geistMonoTypeface(this));
        codeTv.setTextSize(13.5f);
        codeTv.setTextColor(0xFFE6EDF3);
        codeTv.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 6), ThemeManager.dp(this, 10), ThemeManager.dp(this, 8));
        codeTv.setText(highlightCodeSyntax(code));
        hsv.addView(codeTv);
        col.addView(hsv, new LinearLayout.LayoutParams(-1, -2));

        outer.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        return outer;
    }

    private CharSequence highlightCodeSyntax(String code) {
        android.text.SpannableStringBuilder ssb = new android.text.SpannableStringBuilder(code);
        try {
            // Strings "..." and '...'
            java.util.regex.Matcher sm = java.util.regex.Pattern.compile("\"([^\"\\\\]|\\\\.)*\"|\'([^\'\\\\]|\\\\.)*\'").matcher(code);
            while (sm.find()) {
                ssb.setSpan(new android.text.style.ForegroundColorSpan(0xFFF0A775), sm.start(), sm.end(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            // Numbers
            java.util.regex.Matcher nm = java.util.regex.Pattern.compile("\\b\\d+(?:\\.\\d+)?\\b").matcher(code);
            while (nm.find()) {
                if (ssb.getSpans(nm.start(), nm.end(), android.text.style.ForegroundColorSpan.class).length == 0) {
                    ssb.setSpan(new android.text.style.ForegroundColorSpan(0xFFE06C75), nm.start(), nm.end(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
            }
            // Keywords & function calls
            java.util.regex.Matcher km = java.util.regex.Pattern.compile("\\b(func|def|class|struct|let|var|val|const|final|int|long|float|double|boolean|void|return|if|else|for|while|import|from|public|private|static|new|true|false|null|nil|print|println)\\b").matcher(code);
            while (km.find()) {
                if (ssb.getSpans(km.start(), km.end(), android.text.style.ForegroundColorSpan.class).length == 0) {
                    ssb.setSpan(new android.text.style.ForegroundColorSpan(0xFF61AFEF), km.start(), km.end(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
            }
            // Operators (=, +, -, *, /)
            java.util.regex.Matcher om = java.util.regex.Pattern.compile("[=+\\-*/<>!]+").matcher(code);
            while (om.find()) {
                if (ssb.getSpans(om.start(), om.end(), android.text.style.ForegroundColorSpan.class).length == 0) {
                    ssb.setSpan(new android.text.style.ForegroundColorSpan(0xFFE06C75), om.start(), om.end(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                }
            }
            // Comments // or #
            java.util.regex.Matcher cm = java.util.regex.Pattern.compile("(?m)(//|#).*$").matcher(code);
            while (cm.find()) {
                ssb.setSpan(new android.text.style.ForegroundColorSpan(0xFF7D8590), cm.start(), cm.end(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        } catch (Throwable ignored) {}
        return ssb;
    }

    private CharSequence renderRichHtml(final String html, final TextView targetTv) {
        String fixed = injectTelegramEmojisIntoHtml(html.replace("<s>", "<strike>").replace("</s>", "</strike>"));
        final int emSz = ThemeManager.dp(this, 20);
        Html.ImageGetter ig = source -> {
            if (source == null || source.isEmpty()) return null;
            final boolean isTgs = source.startsWith("tgs:");
            final String realSrc = isTgs ? source.substring(4) : source;
            final String cacheKey = isTgs ? ("tgs_frame_" + realSrc) : realSrc;
            android.graphics.Bitmap bmp = com.metrogram.app.util.DiskCacheManager.get(this).getMem(cacheKey);
            if (bmp == null && !isTgs && realSrc.contains("-fe0f")) {
                bmp = com.metrogram.app.util.DiskCacheManager.get(this).getMem(realSrc.replace("-fe0f", ""));
            }
            if (bmp != null) {
                android.graphics.drawable.BitmapDrawable bd = new android.graphics.drawable.BitmapDrawable(getResources(), bmp);
                bd.setBounds(0, 0, emSz, emSz);
                return bd;
            }
            if (isTgs) {
                ApiClient.downloadToCache(this, realSrc, ".tgs", f -> {
                    if (f == null || !f.exists()) return;
                    TGS_POOL.execute(() -> {
                        try (java.util.zip.GZIPInputStream gz = new java.util.zip.GZIPInputStream(new java.io.FileInputStream(f))) {
                            com.airbnb.lottie.LottieResult<com.airbnb.lottie.LottieComposition> lr =
                                com.airbnb.lottie.LottieCompositionFactory.fromJsonInputStreamSync(gz, realSrc);
                            if (lr != null && lr.getValue() != null) {
                                com.airbnb.lottie.LottieDrawable ld = new com.airbnb.lottie.LottieDrawable();
                                ld.setComposition(lr.getValue());
                                int sz = 64;
                                ld.setBounds(0, 0, sz, sz);
                                android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(sz, sz, android.graphics.Bitmap.Config.ARGB_8888);
                                ld.draw(new android.graphics.Canvas(b));
                                com.metrogram.app.util.DiskCacheManager.get(this).putMem(cacheKey, b);
                                if (targetTv != null) targetTv.post(() -> targetTv.setText(renderRichHtml(html, null), TextView.BufferType.SPANNABLE));
                            }
                        } catch (Throwable ignored) {}
                    });
                });
            } else {
                ApiClient.loadImage(this, realSrc, true, loaded -> {
                    if (loaded != null && targetTv != null) {
                        targetTv.post(() -> targetTv.setText(renderRichHtml(html, null), TextView.BufferType.SPANNABLE));
                    } else if (loaded == null && realSrc.contains("-fe0f")) {
                        ApiClient.loadImage(this, realSrc.replace("-fe0f", ""), true, loaded2 -> {
                            if (loaded2 != null && targetTv != null) {
                                targetTv.post(() -> targetTv.setText(renderRichHtml(html, null), TextView.BufferType.SPANNABLE));
                            }
                        });
                    }
                });
            }
            android.graphics.drawable.ColorDrawable ph = new android.graphics.drawable.ColorDrawable(0x00000000);
            ph.setBounds(0, 0, emSz, emSz);
            return ph;
        };
        final int accColor = ThemeManager.getAccentColor(this);
        final int quotePad = ThemeManager.dp(this, 8);
        Html.TagHandler th = new Html.TagHandler() {
            private int strikeStart = -1, spoilerStart = -1, quoteStart = -1, ttStart = -1;
            @Override
            public void handleTag(boolean opening, String tag, android.text.Editable output, org.xml.sax.XMLReader xmlReader) {
                if (tag == null) return;
                String t = tag.toLowerCase(java.util.Locale.US);
                int len = output.length();
                if ("s".equals(t) || "strike".equals(t) || "del".equals(t)) {
                    if (opening) strikeStart = len;
                    else if (strikeStart >= 0 && len > strikeStart) {
                        output.setSpan(new android.text.style.StrikethroughSpan(), strikeStart, len, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        strikeStart = -1;
                    }
                } else if ("spoiler".equals(t)) {
                    if (opening) spoilerStart = len;
                    else if (spoilerStart >= 0 && len > spoilerStart) {
                        final int s0 = spoilerStart, s1 = len;
                        final android.text.style.BackgroundColorSpan initBg = new android.text.style.BackgroundColorSpan(0xCC555555);
                        final android.text.style.ForegroundColorSpan initFg = new android.text.style.ForegroundColorSpan(0x00000000);
                        output.setSpan(initBg, s0, s1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        output.setSpan(initFg, s0, s1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        output.setSpan(new android.text.style.ClickableSpan() {
                            boolean revealed = false;
                            android.text.style.BackgroundColorSpan curBg = initBg;
                            android.text.style.ForegroundColorSpan curFg = initFg;
                            @Override public void onClick(View widget) {
                                if (widget instanceof TextView && ((TextView) widget).getText() instanceof android.text.Spannable) {
                                    android.text.Spannable spn = (android.text.Spannable) ((TextView) widget).getText();
                                    int a = spn.getSpanStart(this);
                                    int b = spn.getSpanEnd(this);
                                    if (a < 0 || b <= a) return;
                                    revealed = !revealed;
                                    if (curBg != null) spn.removeSpan(curBg);
                                    if (curFg != null) spn.removeSpan(curFg);
                                    if (revealed) {
                                        curFg = null;
                                        curBg = new android.text.style.BackgroundColorSpan(0x33888888);
                                        spn.setSpan(curBg, a, b, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                                    } else {
                                        curBg = new android.text.style.BackgroundColorSpan(0xCC555555);
                                        curFg = new android.text.style.ForegroundColorSpan(0x00000000);
                                        spn.setSpan(curBg, a, b, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                                        spn.setSpan(curFg, a, b, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                                    }
                                    widget.invalidate();
                                }
                            }
                            @Override public void updateDrawState(android.text.TextPaint ds) {}
                        }, s0, s1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        spoilerStart = -1;
                    }
                } else if ("blockquote".equals(t)) {
                    if (opening) quoteStart = len;
                    else if (quoteStart >= 0 && len > quoteStart) {
                        output.setSpan(new android.text.style.QuoteSpan(accColor), quoteStart, len, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        output.setSpan(new android.text.style.LeadingMarginSpan.Standard(quotePad), quoteStart, len, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        quoteStart = -1;
                    }
                } else if ("tt".equals(t) || "code".equals(t)) {
                    if (opening) ttStart = len;
                    else if (ttStart >= 0 && len > ttStart) {
                        output.setSpan(new android.text.style.TypefaceSpan("monospace"), ttStart, len, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        output.setSpan(new android.text.style.BackgroundColorSpan(0x22000000), ttStart, len, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                        ttStart = -1;
                    }
                }
            }
        };
        android.text.Spanned sp = Html.fromHtml(fixed, ig, th);
        android.text.SpannableStringBuilder ssb = new android.text.SpannableStringBuilder(sp);
        android.text.style.TypefaceSpan[] tfSpans = ssb.getSpans(0, ssb.length(), android.text.style.TypefaceSpan.class);
        if (tfSpans != null) {
            for (android.text.style.TypefaceSpan tfs : tfSpans) {
                if ("monospace".equals(tfs.getFamily())) {
                    int a = ssb.getSpanStart(tfs), b = ssb.getSpanEnd(tfs), fl = ssb.getSpanFlags(tfs);
                    ssb.removeSpan(tfs);
                    final Typeface monoTf = ThemeManager.geistMonoTypeface(ChatActivity.this);
                    ssb.setSpan(new android.text.style.MetricAffectingSpan() {
                        @Override public void updateDrawState(android.text.TextPaint tp) { tp.setTypeface(monoTf); }
                        @Override public void updateMeasureState(android.text.TextPaint tp) { tp.setTypeface(monoTf); }
                    }, a, b, fl);
                    ssb.setSpan(new android.text.style.BackgroundColorSpan(0x28000000), a, b, fl);
                }
            }
        }
        android.text.style.URLSpan[] spans = ssb.getSpans(0, ssb.length(), android.text.style.URLSpan.class);
        if (spans != null) {
            for (final android.text.style.URLSpan us : spans) {
                final String u = us.getURL();
                if (u != null) {
                    int start = ssb.getSpanStart(us);
                    int end = ssb.getSpanEnd(us);
                    int flags = ssb.getSpanFlags(us);
                    final String label = ssb.subSequence(start, end).toString();
                    ssb.removeSpan(us);
                    ssb.setSpan(new android.text.style.ClickableSpan() {
                        @Override
                        public void onClick(View widget) {
                            if (u.startsWith("metrogram://")) handleMetrogramUri(u, label);
                            else openSmartUrl(u);
                        }
                    }, start, end, flags);
                }
            }
        }
        return ssb;
    }

    private static class InputUnderlineSpan extends android.text.style.UnderlineSpan {}

    private static class InputMonospaceSpan extends android.text.style.MetricAffectingSpan {
        @Override public void updateDrawState(android.text.TextPaint tp) {
            tp.setTypeface(ThemeManager.cachedMonoTypeface());
            tp.bgColor = 0x28000000;
        }
        @Override public void updateMeasureState(android.text.TextPaint tp) {
            tp.setTypeface(ThemeManager.cachedMonoTypeface());
        }
    }

    private static class InputSpoilerSpan extends android.text.style.BackgroundColorSpan {
        InputSpoilerSpan() { super(0x55888888); }
    }

    private static class InputQuoteSpan extends android.text.style.QuoteSpan {
        InputQuoteSpan(int color) { super(color); }
    }

    private void setupInputFormattingMenu() {
        if (msgInput == null) return;
        final int FMT_ID = 99101;
        msgInput.setCustomSelectionActionModeCallback(new android.view.ActionMode.Callback() {
            @Override
            public boolean onCreateActionMode(android.view.ActionMode mode, android.view.Menu menu) {
                menu.add(0, FMT_ID, 0, Strings.isEn(ChatActivity.this) ? "Format" : "Формат")
                    .setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_IF_ROOM);
                return true;
            }
            @Override public boolean onPrepareActionMode(android.view.ActionMode mode, android.view.Menu menu) { return false; }
            @Override
            public boolean onActionItemClicked(android.view.ActionMode mode, android.view.MenuItem item) {
                if (item.getItemId() == FMT_ID) {
                    int s0 = Math.max(0, Math.min(msgInput.getSelectionStart(), msgInput.getSelectionEnd()));
                    int s1 = Math.max(0, Math.max(msgInput.getSelectionStart(), msgInput.getSelectionEnd()));
                    mode.finish();
                    if (s1 > s0) showFormatPickerDialog(s0, s1);
                    return true;
                }
                return false;
            }
            @Override public void onDestroyActionMode(android.view.ActionMode mode) {}
        });
    }

    private void showFormatPickerDialog(final int s0, final int s1) {
        final boolean en = Strings.isEn(this);
        final String[] items = en
            ? new String[]{"Bold", "Italic", "Underline", "Strikethrough", "Monospace", "Spoiler", "Quote", "Create link", "Clear formatting"}
            : new String[]{"Жирный", "Курсив", "Подчёркнутый", "Зачёркнутый", "Моноширинный", "Спойлер", "Цитата", "Ссылка", "Очистить формат"};
        ThemeManager.alert(this)
            .setTitle(en ? "Formatting" : "Форматирование")
            .setItems(items, (d, which) -> {
                android.text.Editable ed = msgInput.getText();
                if (ed == null || s1 > ed.length() || s0 >= s1) return;
                if (which == 0) ed.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), s0, s1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                else if (which == 1) ed.setSpan(new android.text.style.StyleSpan(Typeface.ITALIC), s0, s1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                else if (which == 2) ed.setSpan(new InputUnderlineSpan(), s0, s1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                else if (which == 3) ed.setSpan(new android.text.style.StrikethroughSpan(), s0, s1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                else if (which == 4) ed.setSpan(new InputMonospaceSpan(), s0, s1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                else if (which == 5) ed.setSpan(new InputSpoilerSpan(), s0, s1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                else if (which == 6) ed.setSpan(new InputQuoteSpan(ThemeManager.getAccentColor(this)), s0, s1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                else if (which == 7) {
                    final EditText urlEt = new EditText(this);
                    urlEt.setHint("https://...");
                    urlEt.setSingleLine(true);
                    ThemeManager.alert(this)
                        .setTitle(en ? "Link URL" : "Адрес ссылки")
                        .setView(urlEt)
                        .setPositiveButton("OK", (d2, w2) -> {
                            String u = urlEt.getText().toString().trim();
                            if (!u.isEmpty()) {
                                if (!u.contains("://")) u = "https://" + u;
                                ed.setSpan(new android.text.style.URLSpan(u), s0, s1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                            }
                        })
                        .setNegativeButton(Strings.get(this, "cancel"), null)
                        .show();
                } else if (which == 8) {
                    Object[] spans = ed.getSpans(s0, s1, Object.class);
                    if (spans != null) {
                        for (Object sp : spans) {
                            if (sp instanceof android.text.style.StyleSpan
                                || sp instanceof android.text.style.UnderlineSpan
                                || sp instanceof android.text.style.StrikethroughSpan
                                || sp instanceof android.text.style.TypefaceSpan
                                || sp instanceof InputMonospaceSpan
                                || sp instanceof InputSpoilerSpan
                                || sp instanceof InputQuoteSpan
                                || sp instanceof android.text.style.URLSpan) {
                                ed.removeSpan(sp);
                            }
                        }
                    }
                }
            })
            .show();
    }

    private String extractInputEntitiesJson(android.text.Editable ed, String trimmedText) {
        if (ed == null || trimmedText == null || trimmedText.isEmpty()) return "";
        String raw = ed.toString();
        int leadTrim = 0;
        while (leadTrim < raw.length() && raw.charAt(leadTrim) <= ' ') leadTrim++;
        int maxLen = trimmedText.length();
        try {
            JSONArray arr = new JSONArray();
            Object[] spans = ed.getSpans(0, ed.length(), Object.class);
            if (spans != null) {
                for (Object sp : spans) {
                    if ((ed.getSpanFlags(sp) & android.text.Spanned.SPAN_COMPOSING) != 0) continue;
                    String type = null;
                    String url = null;
                    if (sp instanceof android.text.style.StyleSpan) {
                        int st = ((android.text.style.StyleSpan) sp).getStyle();
                        if (st == Typeface.BOLD) type = "bold";
                        else if (st == Typeface.ITALIC) type = "italic";
                    } else if (sp instanceof InputUnderlineSpan) type = "underline";
                    else if (sp instanceof android.text.style.StrikethroughSpan) type = "strikethrough";
                    else if (sp instanceof InputMonospaceSpan || (sp instanceof android.text.style.TypefaceSpan && "monospace".equals(((android.text.style.TypefaceSpan) sp).getFamily()))) type = "code";
                    else if (sp instanceof InputSpoilerSpan) type = "spoiler";
                    else if (sp instanceof InputQuoteSpan) type = "blockquote";
                    else if (sp instanceof android.text.style.URLSpan) {
                        type = "text_url";
                        url = ((android.text.style.URLSpan) sp).getURL();
                    }
                    if (type == null) continue;
                    int a = Math.max(0, ed.getSpanStart(sp) - leadTrim);
                    int b = Math.min(maxLen, ed.getSpanEnd(sp) - leadTrim);
                    if (b > a) {
                        if ("code".equals(type) && trimmedText.substring(a, b).contains("\n")) {
                            type = "pre";
                        }
                        JSONObject o = new JSONObject();
                        o.put("offset", a);
                        o.put("length", b - a);
                        o.put("type", type);
                        if (url != null) o.put("url", url);
                        arr.put(o);
                    }
                }
            }
            return arr.length() > 0 ? arr.toString() : "";
        } catch (Exception ignored) { return ""; }
    }

    private void handleMetrogramUri(String uriStr, String label) {
        try {
            Uri uri = Uri.parse(uriStr);
            String host = uri.getHost();
            if ("user".equals(host)) {
                String uid = uri.getQueryParameter("id");
                if (uid != null && !uid.isEmpty()) {
                    Intent infoIt = new Intent(this, ChatInfoActivity.class);
                    infoIt.putExtra("cid", uid);
                    infoIt.putExtra("title", label != null ? label : "Профиль");
                    infoIt.putExtra("type", "private");
                    startActivityForResult(infoIt, REQ_CHAT_INFO);
                }
            } else if ("mention".equals(host)) {
                final String uname = uri.getQueryParameter("u");
                if (uname == null || uname.isEmpty()) return;
                for (String[] m : chatMembers) {
                    if (uname.equalsIgnoreCase(m[2]) && !m[0].isEmpty()) {
                        Intent infoIt = new Intent(this, ChatInfoActivity.class);
                        infoIt.putExtra("cid", m[0]);
                        infoIt.putExtra("title", !m[1].isEmpty() ? m[1] : ("@" + uname));
                        infoIt.putExtra("type", "private");
                        startActivityForResult(infoIt, REQ_CHAT_INFO);
                        return;
                    }
                }
                ApiClient.getJson(this, "/resolve_username?u=" + ApiClient.enc(uname), (c, j, e) -> {
                    if (c == 200 && j != null && !j.optString("cid", "").isEmpty()) {
                        Intent infoIt = new Intent(this, ChatInfoActivity.class);
                        infoIt.putExtra("cid", j.optString("cid"));
                        infoIt.putExtra("title", j.optString("title", "@" + uname));
                        infoIt.putExtra("type", j.optString("type", "private"));
                        startActivityForResult(infoIt, REQ_CHAT_INFO);
                    } else {
                        android.widget.Toast.makeText(this, Strings.isEn(this) ? ("Profile @" + uname + " not found") : ("Профиль @" + uname + " не найден"), android.widget.Toast.LENGTH_SHORT).show();
                    }
                });
            }
        } catch (Exception ignored) {}
    }

    private void openChannelComments(final MessageItem post) {
        if (post == null || post.id <= 0) return;
        long targetPostId = post.commentPostId > 0 ? post.commentPostId : post.id;
        ApiClient.getJson(this, "/get_comment_thread?id=" + ApiClient.enc(chatId) + "&msg_id=" + targetPostId, (code, json, err) -> {
            if (code == 200 && json != null && json.optBoolean("ok", false)) {
                Intent it = new Intent(ChatActivity.this, ChatActivity.class);
                it.putExtra("cid", json.optString("chat_id"));
                it.putExtra("thread_id", json.optString("thread_id"));
                it.putExtra("type", "supergroup");
                it.putExtra("is_comment_thread", true);
                it.putExtra("title", (Strings.isEn(ChatActivity.this) ? "Comments • " : "Комментарии • ") + chatTitle);
                startActivity(it);
            } else {
                android.widget.Toast.makeText(ChatActivity.this,
                    Strings.isEn(ChatActivity.this) ? "Comments unavailable" : "Комментарии недоступны",
                    android.widget.Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void saveDownloadedFileToDownloads(final java.io.File src, final String name) {
        new Thread(() -> {
            boolean ok = false;
            String cleanName = (name == null || name.isEmpty()) ? ("wpgram_" + System.currentTimeMillis()) : name.replaceAll("[/\\\\:*?\"<>|]", "_");
            try {
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    android.content.ContentValues cv = new android.content.ContentValues();
                    cv.put(android.provider.MediaStore.Downloads.DISPLAY_NAME, cleanName);
                    cv.put(android.provider.MediaStore.Downloads.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS + "/WPgram");
                    android.net.Uri uri = getContentResolver().insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                    if (uri != null) {
                        try (java.io.FileInputStream in = new java.io.FileInputStream(src);
                             java.io.OutputStream out = getContentResolver().openOutputStream(uri)) {
                            if (out != null) {
                                byte[] buf = new byte[16384];
                                int n;
                                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                                ok = true;
                            }
                        }
                    }
                } else {
                    java.io.File dlDir = new java.io.File(android.os.Environment.getExternalStoragePublicDirectory(
                        android.os.Environment.DIRECTORY_DOWNLOADS), "WPgram");
                    if (!dlDir.exists()) dlDir.mkdirs();
                    java.io.File dst = new java.io.File(dlDir, cleanName);
                    try (java.io.FileInputStream in = new java.io.FileInputStream(src);
                         java.io.FileOutputStream out = new java.io.FileOutputStream(dst)) {
                        byte[] buf = new byte[16384];
                        int n;
                        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    }
                    ok = true;
                }
            } catch (Exception ignored) {}
            final boolean res = ok;
            runOnUiThread(() -> android.widget.Toast.makeText(this,
                res ? ((Strings.isEn(this) ? "Saved: Downloads/WPgram/" : "Сохранено: Downloads/WPgram/") + cleanName)
                    : (Strings.isEn(this) ? "Save failed" : "Ошибка сохранения"),
                android.widget.Toast.LENGTH_SHORT).show());
        }).start();
    }

    private View makePollAvatarRow(JSONArray voterIds, int szDp) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        if (voterIds == null) return row;
        int sz = ThemeManager.dp(this, szDp);
        int lim = Math.min(3, voterIds.length());
        for (int i = 0; i < lim; i++) {
            final String uid = voterIds.optString(i, "");
            if (uid.isEmpty()) continue;
            final ImageView av = new ImageView(this);
            av.setScaleType(ImageView.ScaleType.CENTER_CROP);
            android.graphics.drawable.GradientDrawable gd = new android.graphics.drawable.GradientDrawable();
            gd.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            gd.setColor(ThemeManager.getAccentColor(this));
            av.setBackground(gd);
            if (android.os.Build.VERSION.SDK_INT >= 21) {
                av.setClipToOutline(true);
                av.setOutlineProvider(new android.view.ViewOutlineProvider() {
                    @Override public void getOutline(View view, android.graphics.Outline outline) {
                        outline.setOval(0, 0, view.getWidth(), view.getHeight());
                    }
                });
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sz, sz);
            if (i > 0) lp.leftMargin = -ThemeManager.dp(this, 5);
            av.setTag(uid);
            ApiClient.loadImage(this, "/avatar?id=" + ApiClient.enc(uid), true, bmp -> {
                if (bmp != null && uid.equals(av.getTag())) av.setImageBitmap(bmp);
            });
            row.addView(av, lp);
        }
        return row;
    }

    private View makeMetroPollCheckBox(final boolean[] checkedRef, final boolean out) {
        final int acc = ThemeManager.getAccentColor(this);
        final int strokeCol = out ? 0xDDFFFFFF : ThemeManager.subTextColor(this);
        final int fillCol = out ? 0xFFFFFFFF : acc;
        final int tickCol = out ? acc : 0xFFFFFFFF;
        return new View(this) {
            final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            final android.graphics.Path tick = new android.graphics.Path();
            @Override protected void onDraw(android.graphics.Canvas c) {
                int w = getWidth(), h = getHeight();
                if (w <= 0 || h <= 0) return;
                float pad = ThemeManager.dp(ChatActivity.this, 1.5f);
                float rad = ThemeManager.dp(ChatActivity.this, 2f);
                android.graphics.RectF r = new android.graphics.RectF(pad, pad, w - pad, h - pad);
                if (checkedRef[0]) {
                    p.setStyle(android.graphics.Paint.Style.FILL);
                    p.setColor(fillCol);
                    c.drawRoundRect(r, rad, rad, p);
                    p.setStyle(android.graphics.Paint.Style.STROKE);
                    p.setStrokeWidth(ThemeManager.dp(ChatActivity.this, 2.2f));
                    p.setStrokeCap(android.graphics.Paint.Cap.ROUND);
                    p.setStrokeJoin(android.graphics.Paint.Join.ROUND);
                    p.setColor(tickCol);
                    tick.reset();
                    tick.moveTo(w * 0.24f, h * 0.52f);
                    tick.lineTo(w * 0.43f, h * 0.71f);
                    tick.lineTo(w * 0.77f, h * 0.31f);
                    c.drawPath(tick, p);
                } else {
                    p.setStyle(android.graphics.Paint.Style.STROKE);
                    p.setStrokeWidth(ThemeManager.dp(ChatActivity.this, 1.8f));
                    p.setColor(strokeCol);
                    c.drawRoundRect(r, rad, rad, p);
                }
            }
        };
    }

    private View buildPollView(final long msgId, final JSONObject poll, final boolean out) {
        final boolean en = Strings.isEn(this);
        final int totalVoters = poll.optInt("total_voters", 0);
        final boolean isAnon = poll.optBoolean("is_anonymous", true);
        final boolean isClosed = poll.optBoolean("is_closed", false);
        final boolean canSeeResults = poll.optBoolean("can_see_results", true);
        final boolean canGetVoters = poll.optBoolean("can_get_voters", false);
        final boolean canAddOption = poll.optBoolean("can_add_option", false);
        final boolean allowsMult = poll.optBoolean("allows_multiple", false);
        final boolean allowsRevote = poll.optBoolean("allows_revoting", true);
        final boolean isQuiz = poll.optBoolean("is_quiz", false);
        final int correctOptId = poll.optInt("correct_option_id", -1);
        final String quizExpl = poll.optString("explanation", "");
        final String pollDesc = poll.optString("description", "");
        final String pollMediaUrl = poll.optString("media_url", "");
        final boolean animBars = animatePollMsgIds.remove(msgId);
        final float[] barAnimFrac = new float[]{ animBars ? 0f : 1f };

        LinearLayout pBox = new LinearLayout(this);
        pBox.setOrientation(LinearLayout.VERTICAL);
        pBox.setMinimumWidth(ThemeManager.dp(this, 220));

        if (!pollMediaUrl.isEmpty()) {
            final ImageView pmIv = new ImageView(this);
            pmIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            pmIv.setBackgroundColor(0x22000000);
            pmIv.setTag(pollMediaUrl);
            ApiClient.loadImage(this, pollMediaUrl, true, bmp -> {
                if (bmp != null && pollMediaUrl.equals(pmIv.getTag())) pmIv.setImageBitmap(bmp);
            });
            pmIv.setOnClickListener(v -> {
                Intent mv = new Intent(this, MediaViewerActivity.class);
                mv.putExtra("kind", "photo");
                mv.putExtra("url", pollMediaUrl);
                mv.putExtra("msg_id", msgId);
                startActivity(mv);
            });
            LinearLayout.LayoutParams pmlp = new LinearLayout.LayoutParams(-1, ThemeManager.dp(this, 160));
            pmlp.bottomMargin = ThemeManager.dp(this, 6);
            pBox.addView(pmIv, pmlp);
        }

        if (!pollDesc.isEmpty()) {
            TextView descTv = new TextView(this);
            descTv.setText(pollDesc);
            descTv.setTextSize(ThemeManager.sp(this, 14f));
            descTv.setTextColor(out ? 0xFFFFFFFF : ThemeManager.textColor(this));
            descTv.setPadding(0, 0, 0, ThemeManager.dp(this, 4));
            pBox.addView(descTv);
        }

        TextView q = new TextView(this);
        q.setText(poll.optString("question", en ? "Poll" : "Опрос"));
        q.setTextSize(ThemeManager.sp(this, 15.5f));
        q.setTypeface(Typeface.DEFAULT_BOLD);
        q.setTextColor(out ? 0xFFFFFFFF : ThemeManager.textColor(this));
        pBox.addView(q);

        String sub = isQuiz ? (en ? "Quiz" : "Викторина") : (isAnon ? (en ? "Anonymous poll" : "Анонимный опрос") : (en ? "Public poll" : "Открытый опрос"));
        if (isClosed) sub += " • " + (en ? "Closed" : "Завершён");
        else if (!canSeeResults) sub += " • " + (en ? "Vote to see results" : "Проголосуйте, чтобы увидеть результаты");
        TextView subTv = new TextView(this);
        subTv.setText(sub);
        subTv.setTextSize(ThemeManager.sp(this, 11.5f));
        subTv.setTextColor(out ? 0xBBFFFFFF : ThemeManager.subTextColor(this));
        subTv.setPadding(0, ThemeManager.dp(this, 2), 0, ThemeManager.dp(this, 4));
        pBox.addView(subTv);

        JSONArray opts = poll.optJSONArray("options");
        boolean anyChosen = false;
        final java.util.List<String> chosenList = new java.util.ArrayList<>();
        final java.util.List<View> optViewsToInvalidate = new java.util.ArrayList<>();
        if (opts != null) {
            for (int i = 0; i < opts.length(); i++) {
                JSONObject op = opts.optJSONObject(i);
                if (op != null && op.optBoolean("chosen", false)) {
                    anyChosen = true;
                    chosenList.add(op.optString("option", ""));
                }
            }
            for (int i = 0; i < opts.length(); i++) {
                JSONObject op = opts.optJSONObject(i);
                if (op == null) continue;
                final String optId = op.optString("option", "");
                final boolean chosen = op.optBoolean("chosen", false);
                final int pct = op.optInt("percent", 0);
                final int cnt = op.optInt("count", 0);
                final String optTextStr = op.optString("text", "");
                final String optMediaUrl = op.optString("media_url", "");

                final LinearLayout optWrap = new LinearLayout(this);
                optWrap.setOrientation(LinearLayout.VERTICAL);
                final int bgCol = out ? 0x22FFFFFF : (ThemeManager.isLight(this) ? 0x14000000 : 0x22FFFFFF);
                final int barCol = chosen
                    ? (out ? 0x66FFFFFF : (0x66000000 | (ThemeManager.getAccentColor(this) & 0x00FFFFFF)))
                    : (out ? 0x33FFFFFF : (0x33000000 | (ThemeManager.getAccentColor(this) & 0x00FFFFFF)));
                final boolean drawFill = canSeeResults && pct > 0;
                final int minBarPx = ThemeManager.dp(this, 4);
                optWrap.setBackground(new android.graphics.drawable.Drawable() {
                    final android.graphics.Paint p = new android.graphics.Paint();
                    @Override public void draw(android.graphics.Canvas canvas) {
                        android.graphics.Rect b = getBounds();
                        p.setColor(bgCol);
                        canvas.drawRect(b, p);
                        if (drawFill && b.width() > 0) {
                            p.setColor(barCol);
                            float fw = Math.max(minBarPx, b.width() * (pct / 100f) * barAnimFrac[0]);
                            canvas.drawRect(b.left, b.top, Math.min(b.right, b.left + fw), b.bottom, p);
                        }
                    }
                    @Override public void setAlpha(int alpha) {}
                    @Override public void setColorFilter(android.graphics.ColorFilter cf) {}
                    @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
                });
                optViewsToInvalidate.add(optWrap);

                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 7), ThemeManager.dp(this, 8), ThemeManager.dp(this, 7));

                final boolean[] checkState = new boolean[]{ chosen };
                final View checkView = (allowsMult && !isClosed) ? makeMetroPollCheckBox(checkState, out) : null;
                if (checkView != null) {
                    int cbSz = ThemeManager.dp(this, 19);
                    LinearLayout.LayoutParams cblp = new LinearLayout.LayoutParams(cbSz, cbSz);
                    cblp.rightMargin = ThemeManager.dp(this, 8);
                    row.addView(checkView, cblp);
                }

                String prefix = "";
                if (isQuiz && (anyChosen || isClosed) && correctOptId >= 0) {
                    if (i == correctOptId) prefix = "✓ ";
                    else if (chosen) prefix = "✗ ";
                } else if (chosen && checkView == null) {
                    prefix = "✓ ";
                }
                final TextView labelTv = new TextView(this);
                labelTv.setText(prefix + optTextStr);
                labelTv.setTextSize(ThemeManager.sp(this, 14f));
                labelTv.setTypeface(chosen ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                int optColor = out ? 0xFFFFFFFF : ThemeManager.textColor(this);
                if (isQuiz && (anyChosen || isClosed) && correctOptId >= 0) {
                    if (i == correctOptId) optColor = 0xFF66BB6A;
                    else if (chosen) optColor = 0xFFEF5350;
                }
                labelTv.setTextColor(optColor);
                row.addView(labelTv, new LinearLayout.LayoutParams(0, -2, 1f));

                if (canSeeResults) {
                    TextView resTv = new TextView(this);
                    resTv.setText(pct + "% (" + cnt + ")");
                    resTv.setTextSize(ThemeManager.sp(this, 12.5f));
                    resTv.setTypeface(Typeface.DEFAULT_BOLD);
                    resTv.setTextColor(out ? 0xEEFFFFFF : (chosen ? ThemeManager.getAccentColor(this) : ThemeManager.subTextColor(this)));
                    resTv.setPadding(ThemeManager.dp(this, 8), 0, 0, 0);
                    row.addView(resTv);
                }
                optWrap.addView(row, new LinearLayout.LayoutParams(-1, -2));

                if (!optMediaUrl.isEmpty()) {
                    final ImageView omIv = new ImageView(this);
                    omIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    omIv.setBackgroundColor(0x22000000);
                    omIv.setTag(optMediaUrl);
                    ApiClient.loadImage(this, optMediaUrl, true, bmp -> {
                        if (bmp != null && optMediaUrl.equals(omIv.getTag())) omIv.setImageBitmap(bmp);
                    });
                    LinearLayout.LayoutParams omlp = new LinearLayout.LayoutParams(-1, ThemeManager.dp(this, 90));
                    omlp.setMargins(ThemeManager.dp(this, 8), 0, ThemeManager.dp(this, 8), ThemeManager.dp(this, 6));
                    optWrap.addView(omIv, omlp);
                }

                LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-1, -2);
                olp.topMargin = ThemeManager.dp(this, 4);
                if (!isClosed) {
                    final boolean curAnyChosen = anyChosen;
                    optWrap.setOnClickListener(v -> {
                        optWrap.animate().cancel();
                        optWrap.setScaleX(0.95f);
                        optWrap.setScaleY(0.95f);
                        optWrap.animate().scaleX(1f).scaleY(1f).setDuration(220)
                            .setInterpolator(new android.view.animation.OvershootInterpolator(2.2f)).start();

                        if (allowsMult && !curAnyChosen) {
                            if (chosenList.contains(optId)) {
                                chosenList.remove(optId);
                                checkState[0] = false;
                            } else {
                                chosenList.add(optId);
                                checkState[0] = true;
                            }
                            if (checkView != null) {
                                checkView.invalidate();
                                checkView.setScaleX(0.65f);
                                checkView.setScaleY(0.65f);
                                checkView.animate().scaleX(1f).scaleY(1f).setDuration(200)
                                    .setInterpolator(new android.view.animation.OvershootInterpolator(2.6f)).start();
                            }
                            return;
                        }
                        String nextOpts;
                        if (allowsMult) {
                            java.util.List<String> next = new java.util.ArrayList<>(chosenList);
                            if (chosen) next.remove(optId);
                            else next.add(optId);
                            nextOpts = android.text.TextUtils.join(",", next);
                        } else {
                            if (chosen && allowsRevote) nextOpts = "";
                            else if (curAnyChosen && !allowsRevote) return;
                            else nextOpts = optId;
                        }
                        animatePollMsgIds.add(msgId);
                        ApiClient.getJson(this,
                            "/vote_poll?id=" + ApiClient.enc(chatId) + "&msg_id=" + msgId + "&options=" + ApiClient.enc(nextOpts),
                            (c, j, e) -> {
                                if (j != null && !j.optBoolean("ok", true)) {
                                    String err = j.optString("error", "");
                                    if (!err.isEmpty()) android.widget.Toast.makeText(this, err, android.widget.Toast.LENGTH_SHORT).show();
                                }
                                fetchMessages(false);
                                handler.postDelayed(() -> fetchMessages(false), 350);
                            });
                    });
                }
                pBox.addView(optWrap, olp);
            }
        }

        if (animBars && !optViewsToInvalidate.isEmpty()) {
            android.animation.ValueAnimator va = android.animation.ValueAnimator.ofFloat(0f, 1f);
            va.setDuration(340);
            va.setInterpolator(new DecelerateInterpolator(2.0f));
            va.addUpdateListener(anim -> {
                barAnimFrac[0] = (Float) anim.getAnimatedValue();
                for (View ov : optViewsToInvalidate) ov.invalidate();
            });
            va.start();
        }

        if (canAddOption && !isClosed) {
            TextView addOptBtn = new TextView(this);
            addOptBtn.setText("+ " + (en ? "Add an Option" : "Добавить вариант"));
            addOptBtn.setTextSize(ThemeManager.sp(this, 13.5f));
            addOptBtn.setTextColor(out ? 0xFFFFFFFF : ThemeManager.getAccentColor(this));
            addOptBtn.setBackgroundColor(out ? 0x18FFFFFF : (ThemeManager.isLight(this) ? 0x0C000000 : 0x18FFFFFF));
            addOptBtn.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 6), ThemeManager.dp(this, 8), ThemeManager.dp(this, 6));
            LinearLayout.LayoutParams aolp = new LinearLayout.LayoutParams(-1, -2);
            aolp.topMargin = ThemeManager.dp(this, 4);
            addOptBtn.setOnClickListener(v -> {
                final EditText et = new EditText(this);
                et.setHint(en ? "Option text" : "Текст варианта");
                et.setSingleLine(true);
                ThemeManager.alert(this)
                    .setTitle(en ? "Add an Option" : "Добавить вариант")
                    .setView(et)
                    .setPositiveButton(en ? "Add" : "Добавить", (d, w) -> {
                        String val = et.getText().toString().trim();
                        if (val.isEmpty()) return;
                        ApiClient.getJson(this,
                            "/add_poll_option?id=" + ApiClient.enc(chatId) + "&msg_id=" + msgId + "&text=" + ApiClient.enc(val),
                            (c, j, e) -> {
                                if (j != null && !j.optBoolean("ok", true)) {
                                    String err = j.optString("error", "");
                                    if (!err.isEmpty()) android.widget.Toast.makeText(this, err, android.widget.Toast.LENGTH_SHORT).show();
                                }
                                fetchMessages(false);
                                handler.postDelayed(() -> fetchMessages(false), 350);
                            });
                    })
                    .setNegativeButton(Strings.get(this, "cancel"), null)
                    .show();
            });
            pBox.addView(addOptBtn, aolp);
        }

        if (allowsMult && !isClosed && !anyChosen) {
            TextView voteBtn = new TextView(this);
            voteBtn.setText(en ? "VOTE" : "ГОЛОСОВАТЬ");
            voteBtn.setTextSize(ThemeManager.sp(this, 13f));
            voteBtn.setTypeface(Typeface.DEFAULT_BOLD);
            voteBtn.setGravity(Gravity.CENTER);
            voteBtn.setTextColor(0xFFFFFFFF);
            voteBtn.setBackgroundColor(ThemeManager.getAccentColor(this));
            voteBtn.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 7), ThemeManager.dp(this, 10), ThemeManager.dp(this, 7));
            LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(-1, -2);
            vlp.topMargin = ThemeManager.dp(this, 6);
            voteBtn.setOnClickListener(v -> {
                if (chosenList.isEmpty()) return;
                animatePollMsgIds.add(msgId);
                String nextOpts = android.text.TextUtils.join(",", chosenList);
                ApiClient.getJson(this,
                    "/vote_poll?id=" + ApiClient.enc(chatId) + "&msg_id=" + msgId + "&options=" + ApiClient.enc(nextOpts),
                    (c, j, e) -> {
                        if (j != null && !j.optBoolean("ok", true)) {
                            String err = j.optString("error", "");
                            if (!err.isEmpty()) android.widget.Toast.makeText(this, err, android.widget.Toast.LENGTH_SHORT).show();
                        }
                        fetchMessages(false);
                        handler.postDelayed(() -> fetchMessages(false), 350);
                    });
            });
            pBox.addView(voteBtn, vlp);
        }

        if (isQuiz && !quizExpl.isEmpty() && (anyChosen || isClosed)) {
            TextView expTv = new TextView(this);
            expTv.setText(quizExpl);
            expTv.setTextSize(ThemeManager.sp(this, 12.5f));
            expTv.setTextColor(out ? 0xDDFFFFFF : ThemeManager.subTextColor(this));
            expTv.setPadding(0, ThemeManager.dp(this, 6), 0, 0);
            pBox.addView(expTv);
        }

        LinearLayout foot = new LinearLayout(this);
        foot.setOrientation(LinearLayout.HORIZONTAL);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(-1, -2);
        flp.topMargin = ThemeManager.dp(this, 6);

        TextView totalTv = new TextView(this);
        String totalTxt = totalVoters == 0
            ? (en ? "No votes yet" : "Пока нет голосов")
            : (en ? (totalVoters + (totalVoters == 1 ? " vote" : " votes")) : ("Голосов: " + totalVoters));
        totalTv.setText(totalTxt);
        totalTv.setTextSize(ThemeManager.sp(this, 11.5f));
        totalTv.setTextColor(out ? 0xBBFFFFFF : ThemeManager.subTextColor(this));
        foot.addView(totalTv, new LinearLayout.LayoutParams(0, -2, 1f));

        if (anyChosen && allowsRevote && !isClosed) {
            TextView retractTv = new TextView(this);
            retractTv.setText(en ? "Retract" : "Отменить");
            retractTv.setTextSize(ThemeManager.sp(this, 12f));
            retractTv.setTypeface(Typeface.DEFAULT_BOLD);
            retractTv.setTextColor(out ? 0xFFFFFFFF : ThemeManager.getAccentColor(this));
            retractTv.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 2), 0, ThemeManager.dp(this, 2));
            retractTv.setOnClickListener(v -> {
                animatePollMsgIds.add(msgId);
                ApiClient.getJson(this,
                    "/vote_poll?id=" + ApiClient.enc(chatId) + "&msg_id=" + msgId + "&options=",
                    (c, j, e) -> {
                        fetchMessages(false);
                        handler.postDelayed(() -> fetchMessages(false), 350);
                    });
            });
            foot.addView(retractTv);
        }

        if (canGetVoters && totalVoters > 0) {
            TextView votersBtn = new TextView(this);
            votersBtn.setText(en ? ("View voters (" + totalVoters + ")") : ("Участники (" + totalVoters + ")"));
            votersBtn.setTextSize(ThemeManager.sp(this, 12f));
            votersBtn.setTypeface(Typeface.DEFAULT_BOLD);
            votersBtn.setTextColor(out ? 0xFFFFFFFF : ThemeManager.getAccentColor(this));
            votersBtn.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 2), 0, ThemeManager.dp(this, 2));
            votersBtn.setOnClickListener(v -> showPollVotersDialog(msgId, poll));
            foot.addView(votersBtn);
        }

        pBox.addView(foot, flp);
        return pBox;
    }

    private void showCreatePollDialog() {
        final boolean en = Strings.isEn(this);
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(ThemeManager.dp(this, 16), ThemeManager.dp(this, 10), ThemeManager.dp(this, 16), ThemeManager.dp(this, 10));

        final EditText qEt = new EditText(this);
        qEt.setHint(en ? "Ask a question" : "Задайте вопрос");
        qEt.setTextColor(ThemeManager.textColor(this));
        qEt.setHintTextColor(ThemeManager.subTextColor(this));
        box.addView(qEt);

        TextView optHdr = new TextView(this);
        optHdr.setText(en ? "Options" : "Варианты ответа");
        optHdr.setTextSize(13);
        optHdr.setTypeface(Typeface.DEFAULT_BOLD);
        optHdr.setTextColor(ThemeManager.getAccentColor(this));
        optHdr.setPadding(0, ThemeManager.dp(this, 10), 0, ThemeManager.dp(this, 4));
        box.addView(optHdr);

        final LinearLayout optsBox = new LinearLayout(this);
        optsBox.setOrientation(LinearLayout.VERTICAL);
        box.addView(optsBox);

        final java.util.List<EditText> optFields = new java.util.ArrayList<>();
        final Runnable addOptField = () -> {
            if (optFields.size() >= 10) return;
            EditText oe = new EditText(this);
            oe.setHint((en ? "Option " : "Вариант ") + (optFields.size() + 1));
            oe.setTextColor(ThemeManager.textColor(this));
            oe.setHintTextColor(ThemeManager.subTextColor(this));
            oe.setSingleLine(true);
            optFields.add(oe);
            optsBox.addView(oe);
        };
        addOptField.run();
        addOptField.run();

        TextView addMoreBtn = new TextView(this);
        addMoreBtn.setText("+ " + (en ? "Add an Option" : "Добавить вариант"));
        addMoreBtn.setTextSize(14);
        addMoreBtn.setTextColor(ThemeManager.getAccentColor(this));
        addMoreBtn.setPadding(0, ThemeManager.dp(this, 6), 0, ThemeManager.dp(this, 10));
        addMoreBtn.setOnClickListener(v -> addOptField.run());
        box.addView(addMoreBtn);

        final com.metrogram.app.ui.MetroToggleSwitch swAnon = new com.metrogram.app.ui.MetroToggleSwitch(
            this, en ? "Anonymous voting" : "Анонимное голосование");
        swAnon.setChecked(!"private".equals(chatType));
        box.addView(swAnon);

        final com.metrogram.app.ui.MetroToggleSwitch swMult = new com.metrogram.app.ui.MetroToggleSwitch(
            this, en ? "Multiple answers" : "Выбор нескольких ответов");
        box.addView(swMult);

        final com.metrogram.app.ui.MetroToggleSwitch swAddOpt = new com.metrogram.app.ui.MetroToggleSwitch(
            this, en ? "Allow adding options" : "Разрешить добавлять варианты");
        swAddOpt.setOnCheckedChangeListener((b, chk) -> {
            if (chk && swAnon.isChecked()) swAnon.setChecked(false);
        });
        swAnon.setOnCheckedChangeListener((b, chk) -> {
            if (chk && swAddOpt.isChecked()) swAddOpt.setChecked(false);
        });
        box.addView(swAddOpt);

        final com.metrogram.app.ui.MetroToggleSwitch swQuiz = new com.metrogram.app.ui.MetroToggleSwitch(
            this, en ? "Quiz mode" : "Режим викторины");
        box.addView(swQuiz);

        final LinearLayout quizBox = new LinearLayout(this);
        quizBox.setOrientation(LinearLayout.VERTICAL);
        quizBox.setVisibility(View.GONE);
        final EditText correctEt = new EditText(this);
        correctEt.setHint(en ? "Correct option number (1, 2...)" : "Номер правильного ответа (1, 2...)");
        correctEt.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        correctEt.setText("1");
        correctEt.setTextColor(ThemeManager.textColor(this));
        correctEt.setHintTextColor(ThemeManager.subTextColor(this));
        quizBox.addView(correctEt);

        final EditText explEt = new EditText(this);
        explEt.setHint(en ? "Explanation (optional)" : "Пояснение (необязательно)");
        explEt.setTextColor(ThemeManager.textColor(this));
        explEt.setHintTextColor(ThemeManager.subTextColor(this));
        quizBox.addView(explEt);
        box.addView(quizBox);

        swQuiz.setOnCheckedChangeListener((b, chk) -> {
            quizBox.setVisibility(chk ? View.VISIBLE : View.GONE);
            if (chk) {
                swMult.setChecked(false);
                swAddOpt.setChecked(false);
            }
        });

        sv.addView(box);
        ThemeManager.alert(this)
            .setTitle(en ? "New Poll" : "Новый опрос")
            .setView(sv)
            .setPositiveButton(en ? "Create" : "Создать", (d, w) -> {
                try {
                    String q = qEt.getText().toString().trim();
                    JSONArray oArr = new JSONArray();
                    for (EditText oe : optFields) {
                        String val = oe.getText().toString().trim();
                        if (!val.isEmpty()) oArr.put(val);
                    }
                    if (q.isEmpty() || oArr.length() < 2) {
                        android.widget.Toast.makeText(this, en ? "Enter question and at least 2 options" : "Введите вопрос и минимум 2 варианта", android.widget.Toast.LENGTH_SHORT).show();
                        return;
                    }
                    JSONObject body = new JSONObject();
                    body.put("cid", chatId);
                    body.put("thread_id", activeThreadId);
                    body.put("reply_to_id", replyToId);
                    body.put("question", q);
                    body.put("options", oArr);
                    body.put("is_anonymous", swAnon.isChecked());
                    body.put("allows_multiple", swMult.isChecked());
                    body.put("allow_adding_options", swAddOpt.isChecked());
                    body.put("is_quiz", swQuiz.isChecked());
                    int cIdx = 0;
                    try { cIdx = Math.max(0, Integer.parseInt(correctEt.getText().toString().trim()) - 1); } catch (Exception ignored) {}
                    body.put("correct_idx", cIdx);
                    body.put("explanation", explEt.getText().toString().trim());
                    cancelReplyOrEdit();
                    ApiClient.postJson(this, "/create_poll", body.toString(), (c, j, e) -> {
                        if (j != null && !j.optBoolean("ok", true)) {
                            String err = j.optString("error", "");
                            if (!err.isEmpty()) android.widget.Toast.makeText(this, err, android.widget.Toast.LENGTH_SHORT).show();
                        }
                        fetchMessages(true);
                        handler.postDelayed(() -> fetchMessages(true), 350);
                    });
                } catch (Exception ignored) {}
            })
            .setNegativeButton(Strings.get(this, "cancel"), null)
            .show();
    }

    private void showPollVotersDialog(final long msgId, JSONObject poll) {
        final boolean en = Strings.isEn(this);
        final android.widget.ScrollView sv = new android.widget.ScrollView(this);
        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(ThemeManager.dp(this, 16), ThemeManager.dp(this, 10), ThemeManager.dp(this, 16), ThemeManager.dp(this, 10));
        TextView loading = new TextView(this);
        loading.setText(en ? "Loading voters..." : "Загрузка участников...");
        loading.setTextColor(ThemeManager.subTextColor(this));
        box.addView(loading);
        sv.addView(box);

        final android.app.Dialog dlg = ThemeManager.alert(this)
            .setTitle(poll.optString("question", en ? "Poll results" : "Результаты опроса"))
            .setView(sv)
            .setPositiveButton(Strings.get(this, "close"), null)
            .show();

        ApiClient.getJson(this, "/get_poll_voters?id=" + ApiClient.enc(chatId) + "&msg_id=" + msgId, (c, j, e) -> {
            box.removeAllViews();
            if (c != 200 || j == null) {
                TextView errTv = new TextView(this);
                errTv.setText(en ? "Failed to load voters" : "Не удалось загрузить список");
                errTv.setTextColor(ThemeManager.subTextColor(this));
                box.addView(errTv);
                return;
            }
            JSONArray opts = j.optJSONArray("options");
            if (opts == null || opts.length() == 0) {
                TextView emptyTv = new TextView(this);
                emptyTv.setText(en ? "No results available" : "Нет данных");
                emptyTv.setTextColor(ThemeManager.subTextColor(this));
                box.addView(emptyTv);
                return;
            }
            for (int i = 0; i < opts.length(); i++) {
                JSONObject oo = opts.optJSONObject(i);
                if (oo == null) continue;
                TextView hdr = new TextView(this);
                hdr.setText((oo.optBoolean("chosen", false) ? "✓ " : "") + oo.optString("text", "")
                    + " — " + oo.optInt("percent", 0) + "% (" + oo.optInt("count", 0) + ")");
                hdr.setTextSize(15);
                hdr.setTypeface(Typeface.DEFAULT_BOLD);
                hdr.setTextColor(ThemeManager.getAccentColor(this));
                hdr.setPadding(0, ThemeManager.dp(this, i == 0 ? 0 : 12), 0, ThemeManager.dp(this, 4));
                box.addView(hdr);

                JSONArray voters = oo.optJSONArray("voters");
                if (voters == null || voters.length() == 0) {
                    TextView nv = new TextView(this);
                    nv.setText(en ? "No votes" : "Никто не выбрал");
                    nv.setTextSize(13);
                    nv.setTextColor(ThemeManager.subTextColor(this));
                    nv.setPadding(ThemeManager.dp(this, 6), 0, 0, 0);
                    box.addView(nv);
                } else {
                    for (int vi = 0; vi < voters.length(); vi++) {
                        JSONObject vo = voters.optJSONObject(vi);
                        if (vo == null) continue;
                        final String vName = vo.optString("name", en ? "User" : "Участник");
                        final String vId = vo.optString("id", "");
                        TextView vTv = new TextView(this);
                        vTv.setText("• " + vName);
                        vTv.setTextSize(14.5f);
                        vTv.setTextColor(ThemeManager.textColor(this));
                        vTv.setPadding(ThemeManager.dp(this, 6), ThemeManager.dp(this, 4), ThemeManager.dp(this, 6), ThemeManager.dp(this, 4));
                        if (!vId.isEmpty()) {
                            vTv.setOnClickListener(v -> {
                                try { dlg.dismiss(); } catch (Exception ignored) {}
                                Intent infoIt = new Intent(this, ChatInfoActivity.class);
                                infoIt.putExtra("cid", vId);
                                infoIt.putExtra("title", vName);
                                infoIt.putExtra("type", "private");
                                (getParent() != null ? getParent() : this).startActivityForResult(infoIt, REQ_CHAT_INFO);
                            });
                        }
                        box.addView(vTv);
                    }
                }
            }
        });
    }

    private void handleIncomingSharePayload(Intent it) {
        if (it == null) return;
        final String sText = it.getStringExtra("share_text");
        final ArrayList<String> sPaths = it.getStringArrayListExtra("share_paths");
        final ArrayList<String> sMimes = it.getStringArrayListExtra("share_mimes");
        final ArrayList<String> sNames = it.getStringArrayListExtra("share_names");
        it.removeExtra("share_text");
        it.removeExtra("share_paths");
        it.removeExtra("share_mimes");
        it.removeExtra("share_names");

        if (sText != null && !sText.isEmpty() && msgInput != null) {
            msgInput.setText(sText);
            msgInput.setSelection(sText.length());
        }
        if (sPaths == null || sPaths.isEmpty()) return;

        android.widget.Toast.makeText(this, Strings.isEn(this) ? "Sending..." : "Отправка...", android.widget.Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            for (int i = 0; i < sPaths.size(); i++) {
                final String p = sPaths.get(i);
                final String mime = (sMimes != null && i < sMimes.size() && sMimes.get(i) != null) ? sMimes.get(i) : "";
                final String name = (sNames != null && i < sNames.size() && sNames.get(i) != null) ? sNames.get(i) : "file.bin";
                final boolean isLast = (i == sPaths.size() - 1);
                java.io.File f = new java.io.File(p);
                if (!f.exists()) continue;
                try (java.io.FileInputStream fis = new java.io.FileInputStream(f)) {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = fis.read(buf)) > 0) bos.write(buf, 0, n);
                    boolean isVid = mime.startsWith("video/");
                    boolean isImg = mime.startsWith("image/");
                    String ep = isVid ? "/upload_video" : (isImg ? "/upload_photo" : "/upload_file");
                    String fld = isVid ? "video" : (isImg ? "photo" : "file");
                    ApiClient.uploadBytes(this, ep + "?id=" + ApiClient.enc(chatId) + "&thread_id=" + ApiClient.enc(activeThreadId), fld, name, bos.toByteArray(),
                        (c, j, e) -> {
                            if (c != 200 && j != null && !j.optString("error", "").isEmpty()) {
                                android.widget.Toast.makeText(this, j.optString("error"), android.widget.Toast.LENGTH_SHORT).show();
                            }
                            if (isLast) fetchMessages(true);
                        });
                } catch (Exception ignored) {
                } finally {
                    try { f.delete(); } catch (Exception ignored) {}
                }
            }
        }).start();
    }

}
