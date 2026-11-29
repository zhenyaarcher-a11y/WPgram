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
import com.metrogram.app.ui.Win10DotsLoaderView;
import com.metrogram.app.util.MetroAudioManager;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.ThemeManager;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ChatActivity extends Activity implements MetroAudioManager.Listener {
    private static final int REQ_PICK_MEDIA = 101;
    private static final int REQ_MEDIA_REPLY = 102;
    private static final int REQ_GALLERY_PICK = 103;
    private static final int REQ_CHAT_INFO = 104;
    private static final int REQ_CAMERA = 105;
    private static final int REQ_VIDEO_NOTE = 106;
    private Uri cameraOutputUri = null;
    private String chatId, chatTitle, chatType;
    private final List<MessageItem> messages = new ArrayList<>();
    private final Set<Long> seenIds = new HashSet<>();
    private final Set<Long> animatedIds = new HashSet<>();
    private boolean initialLoadDone = false;
    private MessageAdapter adapter;
    private ListView listView;
    private Win10DotsLoaderView chatLoader;

    private LinearLayout titleWrap, topActionsWrap, replyBar, searchNavBar, normalFormBar, channelBottomBar, emojiPanel, attachMenu, stickerGridBox, emojiGridBox;
    private TextView tabEmojiBtn, tabStickerBtn;
    private LinearLayout mentionPopup, mentionList, stickerCatRow, stickerItemsBox, emojiCatRow, emojiItemsBox;
    private android.widget.ScrollView emojiScroll;
    private final List<String[]> chatMembers = new ArrayList<>();
    private final List<String> galPaths = new ArrayList<>();
    private final List<Boolean> galIsVid = new ArrayList<>();
    private final List<Integer> galSelectedIdx = new ArrayList<>();
    private final java.util.Map<String, android.graphics.Bitmap> galThumbs = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.concurrent.ExecutorService galPool = java.util.concurrent.Executors.newFixedThreadPool(4);
    private android.widget.GridView inlineGalGrid;
    private android.widget.BaseAdapter inlineGalAdapter;
    private TextView inlineGalDoneBtn;
    private boolean inlineGalLoaded = false;
    private boolean membersLoaded = false;
    private boolean membersLoading = false;
    private MetroCircleButton btnAttach, btnEmoji;
    private boolean emojiMode = false;
    private TextView headerTitleTv, typingStatusTv, pinTitleTv, pinBarTv, replyInfoTv, searchCountTv;
    private LinearLayout topBannerSlot, pinBarWrap, audioPlayerBar;
    private TextView audioTitleTv, audioTimeTv;
    private MetroCircleButton audioPlayBtn;
    private View audioProgressFill;
    private final List<JSONObject> pinnedItems = new ArrayList<>();
    private int pinnedIdx = 0;
    private EditText msgInput;
    private MetroCircleButton btnMore, btnScrollDown, btnMentions, btnDiscuss, btnSend;
    private boolean recordVideoNoteMode = false;
    private boolean recordingActive = false;
    private boolean recordingLocked = false;
    private boolean recordingIsVideo = false;
    private boolean useFrontCamera = false;
    private float recStartX, recStartY;
    private long recStartMs = 0;
    private android.media.MediaRecorder mediaRec = null;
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
            if (mediaRec != null) {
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
    private long editingMsgId = 0;
    private boolean isSearchMode = false;
    private final List<Long> searchMatches = new ArrayList<>();
    private int searchIdx = -1;
    private final List<Long> unreadMentions = new ArrayList<>();
    private String linkedChatId = "", linkedChatTitle = "";
    private String activeThreadId = "0";
    private android.widget.HorizontalScrollView forumTopicsBar;
    private LinearLayout forumTopicsRow;
    private android.widget.ScrollView botKeyboardScroll;
    private LinearLayout botKeyboardBox;
    private TextView btnBotKb;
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
    private boolean loadingOlder = false;
    private boolean hasMoreOlder = true;
    private boolean userScrolled = false;
    private boolean scrollDownVisible = false;
    private String lastSendTxt = "";
    private long lastSendAt = 0;

    public static volatile long activeChatId = 0L;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable pollTask = new Runnable() {
        @Override
        public void run() {
            fetchMessages(false);
            boolean up = false; for (MessageItem mi : messages) if (mi.uploading) { up = true; break; }
            handler.postDelayed(this, up ? 1000 : 2200);
        }
    };

    private float swSx, swSy, swLastDx;
    private boolean swActive = false;
    private boolean swBlockedByHScroll = false;

    private boolean isTouchInsideHScroll(View v, float rawX, float rawY) {
        if (v == null || v.getVisibility() != View.VISIBLE) return false;
        int[] loc = new int[2];
        v.getLocationOnScreen(loc);
        if (rawX < loc[0] || rawX > loc[0] + v.getWidth() || rawY < loc[1] || rawY > loc[1] + v.getHeight()) {
            return false;
        }
        if (v instanceof android.widget.HorizontalScrollView) {
            return v.canScrollHorizontally(1) || v.canScrollHorizontally(-1);
        }
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup vg = (android.view.ViewGroup) v;
            for (int i = 0; i < vg.getChildCount(); i++) {
                if (isTouchInsideHScroll(vg.getChildAt(i), rawX, rawY)) return true;
            }
        }
        return false;
    }
    private View swipeRootView, swipeDimView;
    private android.widget.ImageView swipeClearIv, swipeBackdropIv;
    private boolean backdropPopped = false;

    protected View wrapWithSwipeBackdrop(View root) {
        android.widget.FrameLayout wrap = new android.widget.FrameLayout(this);
        wrap.setBackgroundColor(ThemeManager.bgColor(this));
        ThemeManager.BackdropPair bp = ThemeManager.peekBackdropPair();

        swipeClearIv = new android.widget.ImageView(this);
        swipeClearIv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        if (bp != null) swipeClearIv.setImageBitmap(bp.sharp);
        swipeClearIv.setVisibility(View.GONE);
        wrap.addView(swipeClearIv, new android.widget.FrameLayout.LayoutParams(-1, -1));

        swipeBackdropIv = new android.widget.ImageView(this);
        swipeBackdropIv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        if (bp != null) swipeBackdropIv.setImageBitmap(bp.blurred);
        swipeBackdropIv.setVisibility(View.GONE);
        wrap.addView(swipeBackdropIv, new android.widget.FrameLayout.LayoutParams(-1, -1));

        swipeDimView = new View(this);
        swipeDimView.setBackgroundColor(0x66000000);
        swipeDimView.setVisibility(View.GONE);
        wrap.addView(swipeDimView, new android.widget.FrameLayout.LayoutParams(-1, -1));

        swipeRootView = root;
        wrap.addView(root, new android.widget.FrameLayout.LayoutParams(-1, -1));
        return wrap;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        if (recordingActive) return super.dispatchTouchEvent(ev);
        View content = swipeRootView != null ? swipeRootView : findViewById(android.R.id.content);
        int sw = getResources().getDisplayMetrics().widthPixels;
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                swSx = ev.getRawX();
                swSy = ev.getRawY();
                swLastDx = 0;
                swActive = false;
                swBlockedByHScroll = isTouchInsideHScroll(content, swSx, swSy);
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = ev.getRawX() - swSx;
                float dy = Math.abs(ev.getRawY() - swSy);
                if (!swBlockedByHScroll && !swActive && dx > ThemeManager.dp(this, 24) && dx > dy * 1.6f) {
                    swActive = true;
                    hideKeyboard();
                    MotionEvent cancel = MotionEvent.obtain(ev);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    super.dispatchTouchEvent(cancel);
                    cancel.recycle();
                    ThemeManager.BackdropPair bp = ThemeManager.peekBackdropPair();
                    if (bp != null) {
                        if (swipeClearIv != null) { swipeClearIv.setImageBitmap(bp.sharp); swipeClearIv.setVisibility(View.VISIBLE); }
                        if (swipeBackdropIv != null) { swipeBackdropIv.setImageBitmap(bp.blurred); swipeBackdropIv.setAlpha(1f); swipeBackdropIv.setVisibility(View.VISIBLE); }
                    }
                    if (swipeDimView != null) swipeDimView.setVisibility(View.VISIBLE);
                }
                if (swActive && content != null) {
                    swLastDx = Math.max(0, dx);
                    content.setTranslationX(swLastDx);
                    float prog = Math.min(1f, swLastDx / Math.max(1f, sw));
                    float parX = -sw * 0.16f * (1f - prog);
                    if (swipeClearIv != null) swipeClearIv.setTranslationX(parX);
                    if (swipeBackdropIv != null) {
                        swipeBackdropIv.setTranslationX(parX);
                        swipeBackdropIv.setAlpha(1f - prog);
                    }
                    if (swipeDimView != null) swipeDimView.setAlpha(1f - prog);
                    return true;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (swActive && content != null) {
                    swActive = false;
                    if (swLastDx > sw * 0.28f) {
                        if (swipeClearIv != null) swipeClearIv.animate().translationX(0).setDuration(160).start();
                        if (swipeBackdropIv != null) swipeBackdropIv.animate().translationX(0).alpha(0f).setDuration(160).start();
                        if (swipeDimView != null) swipeDimView.animate().alpha(0f).setDuration(160).start();
                        content.animate().translationX(sw).setDuration(160).withEndAction(() -> {
                            if (!backdropPopped) { backdropPopped = true; ThemeManager.popBackdrop(); }
                            finish();
                            overridePendingTransition(0, 0);
                        }).start();
                    } else {
                        if (swipeClearIv != null) swipeClearIv.animate().translationX(-sw * 0.16f).setDuration(180).start();
                        if (swipeBackdropIv != null) swipeBackdropIv.animate().translationX(-sw * 0.16f).alpha(1f).setDuration(180).start();
                        if (swipeDimView != null) swipeDimView.animate().alpha(1f).setDuration(180).start();
                        content.animate().translationX(0).setDuration(180).withEndAction(() -> {
                            if (swipeClearIv != null) swipeClearIv.setVisibility(View.GONE);
                            if (swipeBackdropIv != null) swipeBackdropIv.setVisibility(View.GONE);
                            if (swipeDimView != null) swipeDimView.setVisibility(View.GONE);
                        }).start();
                    }
                    return true;
                }
                break;
        }
        return super.dispatchTouchEvent(ev);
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
        ThemeManager.applyWindowBars(this);
        updateAudioBarUi();
        chatId = getIntent().getStringExtra("cid");
        chatTitle = getIntent().getStringExtra("title");
        chatType = getIntent().getStringExtra("type");
        if (chatTitle == null) chatTitle = "ЧАТ";
        buildUi();
        fetchMessages(true);
        loadPinned();
        loadMentions();
        loadMeta();
        if ("group".equals(chatType) || "supergroup".equals(chatType)) preloadMembers();
        MetroAudioManager.addListener(this);
        updateAudioBarUi();
    }

    @Override
    protected void onDestroy() {
        if (isFinishing() && !backdropPopped) { backdropPopped = true; ThemeManager.popBackdrop(); }
        MetroAudioManager.removeListener(this);
        super.onDestroy();
    }

    @Override
    protected void onResume() {
        super.onResume();
        applySendOnEnterSetting();
        applyInputButtonsMode();
        ThemeManager.applyWindowBars(this);
        try { activeChatId = Long.parseLong(chatId); } catch (Exception ignored) { activeChatId = 0L; }
        handler.removeCallbacks(pollTask);
        handler.removeCallbacks(uploadProgressTick);
        handler.postDelayed(pollTask, 2500);
    }

    @Override
    protected void onPause() {
        if (recordingActive) stopAndFinishRecording(false);
        activeChatId = 0L;
        handler.removeCallbacks(pollTask);
        handler.removeCallbacks(uploadProgressTick);
        super.onPause();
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

        // 1. Верхняя панель 48dp
        RelativeLayout topBar = new RelativeLayout(this);
        topBar.setId(ThemeManager.genId());
        topBar.setBackgroundColor(ThemeManager.bgColor(this));
        topBar.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 4), ThemeManager.dp(this, 10), ThemeManager.dp(this, 4));

        MetroCircleButton btnBack = new MetroCircleButton(this, MetroCircleButton.IconType.BACK);
        btnBack.setId(ThemeManager.genId());
        btnBack.setOnClickListener(v -> finish());
        RelativeLayout.LayoutParams bklp = new RelativeLayout.LayoutParams(ThemeManager.dp(this, 32), ThemeManager.dp(this, 32));
        bklp.addRule(RelativeLayout.CENTER_VERTICAL);
        bklp.rightMargin = ThemeManager.dp(this, 10);
        topBar.addView(btnBack, bklp);

        btnMore = new MetroCircleButton(this, MetroCircleButton.IconType.MORE);
        btnMore.setId(ThemeManager.genId());
        btnMore.setOnClickListener(v -> openTopActions());
        RelativeLayout.LayoutParams mrlp = new RelativeLayout.LayoutParams(ThemeManager.dp(this, 34), ThemeManager.dp(this, 34));
        mrlp.addRule(RelativeLayout.ALIGN_PARENT_RIGHT);
        mrlp.addRule(RelativeLayout.CENTER_VERTICAL);
        topBar.addView(btnMore, mrlp);

        titleWrap = new LinearLayout(this);
        titleWrap.setOrientation(LinearLayout.VERTICAL);
        titleWrap.setOnClickListener(v -> {
            Intent it = new Intent(this, ChatInfoActivity.class);
            it.putExtra("cid", chatId);
        it.putExtra("thread_id", activeThreadId);
            it.putExtra("title", chatTitle);
            it.putExtra("type", chatType);
            ThemeManager.captureBackdrop(this);
            startActivityForResult(it, REQ_CHAT_INFO);
        });
        headerTitleTv = new TextView(this);
        headerTitleTv.setText(chatTitle.toUpperCase());
        headerTitleTv.setTextSize(15.5f);
        headerTitleTv.setIncludeFontPadding(false);
        headerTitleTv.setTypeface(Typeface.DEFAULT_BOLD);
        headerTitleTv.setTextColor(ThemeManager.textColor(this));
        headerTitleTv.setSingleLine(true);
        headerTitleTv.setEllipsize(TextUtils.TruncateAt.END);

        typingStatusTv = new TextView(this);
        typingStatusTv.setTextSize(11.5f);
        typingStatusTv.setIncludeFontPadding(false);
        typingStatusTv.setSingleLine(true);
        typingStatusTv.setEllipsize(TextUtils.TruncateAt.END);
        typingStatusTv.setTextColor(ThemeManager.getAccentColor(this));
        typingStatusTv.setVisibility(View.GONE);
        titleWrap.addView(headerTitleTv);
        titleWrap.addView(typingStatusTv);

        RelativeLayout.LayoutParams twlp = new RelativeLayout.LayoutParams(-1, -2);
        twlp.addRule(RelativeLayout.RIGHT_OF, btnBack.getId());
        twlp.addRule(RelativeLayout.LEFT_OF, btnMore.getId());
        twlp.addRule(RelativeLayout.CENTER_VERTICAL);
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

        RelativeLayout.LayoutParams tplp = new RelativeLayout.LayoutParams(-1, ThemeManager.dp(this, 56));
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

        TextView pinListBtn = new TextView(this);
        pinListBtn.setText("☰");
        pinListBtn.setTextSize(16);
        pinListBtn.setTextColor(ThemeManager.subTextColor(this));
        pinListBtn.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 8), ThemeManager.dp(this, 12), ThemeManager.dp(this, 8));
        pinListBtn.setOnClickListener(v -> showAllPinnedDialog());
        pinBarWrap.addView(pinListBtn);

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
        LinearLayout bottomBar = new LinearLayout(this);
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
        msgInput.setHint(Strings.get(this, "write_msg"));
        msgInput.setBackgroundColor(0xFFFFFFFF);
        msgInput.setTextColor(0xFF000000);
        msgInput.setHintTextColor(0xFF888888);
        msgInput.setTextSize(15);
        msgInput.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 4), ThemeManager.dp(this, 8), ThemeManager.dp(this, 4));
        applySendOnEnterSetting();
        applyInputButtonsMode();
        LinearLayout.LayoutParams inlp = new LinearLayout.LayoutParams(0, ThemeManager.dp(this, 34), 1f);
        inlp.rightMargin = ThemeManager.dp(this, 6);
        msgInput.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(android.text.Editable s) {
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
        normalFormBar.addView(msgInput, inlp);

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
        btnBotKb = new TextView(this);
        btnBotKb.setText("⌘");
        btnBotKb.setTextSize(17);
        btnBotKb.setGravity(Gravity.CENTER);
        btnBotKb.setTextColor(ThemeManager.textColor(this));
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

        bottomBar.addView(normalFormBar);
        bottomBar.addView(channelBottomBar);
        if ("channel".equals(chatType)) {
            normalFormBar.setVisibility(View.GONE);
            channelBottomBar.setVisibility(View.VISIBLE);
        }

        LinearLayout bottomDock = new LinearLayout(this);
        bottomDock.setId(ThemeManager.genId());
        bottomDock.setOrientation(LinearLayout.VERTICAL);
        bottomDock.addView(bottomBar, new LinearLayout.LayoutParams(-1, ThemeManager.dp(this, 44)));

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
        TextView cancelReply = new TextView(this);
        cancelReply.setText("✕");
        cancelReply.setTextColor(0xFFFF4444);
        cancelReply.setTextSize(16);
        cancelReply.setOnClickListener(v -> cancelReplyOrEdit());
        replyBar.addView(replyInfoTv, new LinearLayout.LayoutParams(0, -2, 1f));
        replyBar.addView(cancelReply);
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
        TextView bExit = makeSmallNavBtn("✕", v -> exitSearchMode());
        searchNavBar.addView(bPrev);
        searchNavBar.addView(bNext);
        searchNavBar.addView(bExit);
        bottomDock.addView(searchNavBar, 0, new LinearLayout.LayoutParams(-1, -2));

        // Встроенная галерея ПОД строкой ввода (вертикальный скролл всех фото/видео + мультивыбор + ✓)
        attachMenu = new LinearLayout(this);
        attachMenu.setOrientation(LinearLayout.VERTICAL);
        attachMenu.setBackgroundColor(ThemeManager.barColor(this));
        attachMenu.setVisibility(View.GONE);

        LinearLayout galTop = new LinearLayout(this);
        galTop.setOrientation(LinearLayout.HORIZONTAL);
        galTop.setGravity(Gravity.CENTER_VERTICAL);
        galTop.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 6), ThemeManager.dp(this, 10), ThemeManager.dp(this, 6));
        TextView galLbl = new TextView(this);
        galLbl.setText(Strings.get(this, "gallery"));
        galLbl.setTextSize(12);
        galLbl.setTextColor(ThemeManager.getAccentColor(this));
        galTop.addView(galLbl, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView filePickBtn = new TextView(this);
        filePickBtn.setText(Strings.get(this, "file"));
        filePickBtn.setTextSize(12);
        filePickBtn.setTextColor(ThemeManager.textColor(this));
        filePickBtn.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 2), ThemeManager.dp(this, 8), ThemeManager.dp(this, 2));
        filePickBtn.setOnClickListener(v -> { hideAttachMenu(); pickMediaType("*/*"); });
        galTop.addView(filePickBtn);
        attachMenu.addView(galTop);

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
                                android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                                o.inSampleSize = 4;
                                o.inPreferredConfig = android.graphics.Bitmap.Config.RGB_565;
                                b = android.graphics.BitmapFactory.decodeFile(p, o);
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
        galFrame.addView(inlineGalGrid, new android.widget.FrameLayout.LayoutParams(-1, ThemeManager.dp(this, 260)));

        inlineGalDoneBtn = new TextView(this);
        inlineGalDoneBtn.setText("✓");
        inlineGalDoneBtn.setTextSize(22);
        inlineGalDoneBtn.setTextColor(0xFFFFFFFF);
        inlineGalDoneBtn.setGravity(Gravity.CENTER);
        inlineGalDoneBtn.setBackgroundColor(ThemeManager.getAccentColor(this));
        inlineGalDoneBtn.setVisibility(View.GONE);
        inlineGalDoneBtn.setOnClickListener(v -> openSelectedPreview());
        int gdSz = ThemeManager.dp(this, 48);
        android.widget.FrameLayout.LayoutParams gdlp = new android.widget.FrameLayout.LayoutParams(gdSz, gdSz, Gravity.BOTTOM | Gravity.END);
        gdlp.setMargins(0, 0, ThemeManager.dp(this, 12), ThemeManager.dp(this, 12));
        galFrame.addView(inlineGalDoneBtn, gdlp);

        attachMenu.addView(galFrame);
        bottomDock.addView(attachMenu, new LinearLayout.LayoutParams(-1, -2));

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

        emojiScroll = new android.widget.ScrollView(this);
        emojiItemsBox = new LinearLayout(this);
        emojiItemsBox.setOrientation(LinearLayout.VERTICAL);
        emojiScroll.addView(emojiItemsBox);
        emojiGridBox.addView(emojiScroll, new LinearLayout.LayoutParams(-1, ThemeManager.dp(this, 175)));
        initEmojiCategories();
        emojiPanel.addView(emojiGridBox);

        stickerGridBox = new LinearLayout(this);
        stickerGridBox.setOrientation(LinearLayout.VERTICAL);
        stickerGridBox.setVisibility(View.GONE);

        android.widget.HorizontalScrollView scScroll = new android.widget.HorizontalScrollView(this);
        scScroll.setHorizontalScrollBarEnabled(false);
        stickerCatRow = new LinearLayout(this);
        stickerCatRow.setOrientation(LinearLayout.HORIZONTAL);
        scScroll.addView(stickerCatRow);
        stickerGridBox.addView(scScroll);

        android.widget.ScrollView stScroll = new android.widget.ScrollView(this);
        stickerItemsBox = new LinearLayout(this);
        stickerItemsBox.setOrientation(LinearLayout.VERTICAL);
        stScroll.addView(stickerItemsBox);
        stickerGridBox.addView(stScroll, new LinearLayout.LayoutParams(-1, ThemeManager.dp(this, 175)));
        emojiPanel.addView(stickerGridBox);

        bottomDock.addView(emojiPanel, new LinearLayout.LayoutParams(-1, -2));

        // 5. Лента сообщений ListView
        listView = new ListView(this);
        listView.setDivider(null);
        listView.setDividerHeight(0);
        listView.setCacheColorHint(Color.TRANSPARENT);
        listView.setSelector(android.R.color.transparent);
        listView.setTranscriptMode(AbsListView.TRANSCRIPT_MODE_DISABLED);
        listView.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 8), ThemeManager.dp(this, 8), ThemeManager.dp(this, 8));
        listView.setClipToPadding(false);
        adapter = new MessageAdapter();
        listView.setAdapter(adapter);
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
        root.addView(listView, lvlp);

        // 6. Плавающие кнопки ↓ и @ (выезжают из-под серой панели)
        int fSz = ThemeManager.dp(this, 38);
        btnScrollDown = new MetroCircleButton(this, MetroCircleButton.IconType.DOWN);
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

        chatLoader = new Win10DotsLoaderView(this);
        RelativeLayout.LayoutParams cldlp = new RelativeLayout.LayoutParams(ThemeManager.dp(this, 36), ThemeManager.dp(this, 36));
        cldlp.addRule(RelativeLayout.CENTER_IN_PARENT);
        root.addView(chatLoader, cldlp);
        setContentView(wrapWithSwipeBackdrop(root));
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
        tv.setTextSize(15);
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
        startActivityForResult(Intent.createChooser(it, "Выбрать"), REQ_PICK_MEDIA);
    }

    private void runAfterKeyboardHidden(final Runnable action) {
        final View decor = getWindow() != null ? getWindow().getDecorView() : null;
        if (decor == null) { action.run(); return; }
        android.graphics.Rect r = new android.graphics.Rect();
        decor.getWindowVisibleDisplayFrame(r);
        int rootH = decor.getHeight();
        if (rootH <= 0 || (rootH - r.bottom) <= rootH * 0.12f) {
            action.run();
            return;
        }
        hideKeyboard();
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
            attachMenu.animate().translationY(0f).alpha(1f).setDuration(switchingFromEmoji ? 150 : 190)
                .setInterpolator(new DecelerateInterpolator()).start();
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
        it.putStringArrayListExtra("pre_paths", paths);
        it.putExtra("pre_videos", vids);
        startActivityForResult(it, REQ_GALLERY_PICK);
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
                ApiClient.uploadBytes(this, ep + "?id=" + ApiClient.enc(chatId) + "&thread_id=" + ApiClient.enc(activeThreadId), fld, f.getName(), bos.toByteArray(),
                    (c, j, e) -> fetchMessages(true));
            } catch (Exception ignored) {}
        }).start();
    }

    private void hideAttachMenu() {
        if (attachMenu != null && attachMenu.getVisibility() == View.VISIBLE) {
            attachMenu.animate().cancel();
            attachMenu.animate().translationY(ThemeManager.dp(this, 70)).alpha(0f).setDuration(150)
                .setInterpolator(new DecelerateInterpolator())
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
            emojiPanel.animate().translationY(ThemeManager.dp(this, 70)).alpha(0f).setDuration(150)
                .setInterpolator(new DecelerateInterpolator())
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
            emojiPanel.animate().translationY(0f).alpha(1f).setDuration(switchingFromAttach ? 150 : 190)
                .setInterpolator(new DecelerateInterpolator()).start();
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
        final String[][] cats = {
            {"😀", "😀😃😄😁😆😅😂🤣😊😇🙂🙃😉😌😍🥰😘😗😙😚😋😛😝😜🤪🤨🧐🤓😎🤩🥳😏😒😞😔😟😕🙁☹️😣😖😫😩🥺😢😭😤😠😡🤬🤯😳🥵🥶😱😨😰😥😓🤗🤔🤭🤫🤥😶😐😑😬🙄😯😦😧😮😲🥱😴🤤😪😵🤐🥴🤢🤮🤧😷🤒🤕"},
            {"👍", "👍👎👊✊🤛🤜🤞✌️🤟🤘👌🤏👈👉👆👇☝️✋🤚🖐🖖👋🤙💪🙏✍️💅🤳👏🙌👐🤲🤝"},
            {"❤️", "❤️🧡💛💚💙💜🖤🤍🤎💔❣️💕💞💓💗💖💘💝💟"},
            {"🐱", "🐶🐱🐭🐹🐰🦊🐻🐼🐨🐯🦁🐮🐷🐸🐵🙈🙉🙊🐒🐔🐧🐦🐤🦆🦅🦉🦇🐺🐗🐴🦄🐝🐛🦋🐌🐞🐜🦟🐢🐍🦎🦖🦕🐙🦑🦐🦀🐡🐠🐟🐬🐳🐋🦈🐊"},
            {"🍕", "🍏🍎🍐🍊🍋🍌🍉🍇🍓🍈🍒🍑🥭🍍🥥🥝🍅🍆🥑🥦🥬🥒🌶🌽🥕🧄🧅🥔🍠🥐🥯🍞🥖🥨🧀🥚🍳🧈🥞🧇🥓🥩🍗🍖🦴🌭🍔🍟🍕🥪🥙🧆🌮🌯🥗🥘🥫🍝🍜🍲🍛🍣🍱🥟🍤🍙🍚🍘🍥🥠🥮🍢🍡🍧🍨🍦🥧🧁🍰🎂🍮🍭🍬🍫🍿🍩🍪"},
            {"🔥", "🔥✨⭐🌟💫⚡💥❄️💧🌊🎉🎊🎈🎁🏆🥇🎯🎮🎧🎵🎶🚀✈️🚗📱💻⌚💎💰🔔✅❌⚠️💯"}
        };
        for (int c = 0; c < cats.length; c++) {
            final int idx = c;
            TextView tab = new TextView(this);
            tab.setText(cats[c][0]);
            tab.setTextSize(19);
            tab.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 4), ThemeManager.dp(this, 10), ThemeManager.dp(this, 6));
            tab.setOnClickListener(v -> showEmojiCategory(cats, idx));
            emojiCatRow.addView(tab);
        }
        TextView bsBtn = new TextView(this);
        bsBtn.setText("⌫");
        bsBtn.setTextSize(19);
        bsBtn.setTextColor(ThemeManager.textColor(this));
        bsBtn.setPadding(ThemeManager.dp(this, 14), ThemeManager.dp(this, 4), ThemeManager.dp(this, 14), ThemeManager.dp(this, 6));
        bsBtn.setOnClickListener(v -> {
            String cur = msgInput.getText().toString();
            if (!cur.isEmpty()) {
                int cp = Character.codePointBefore(cur, cur.length());
                int cnt = Character.charCount(cp);
                msgInput.setText(cur.substring(0, cur.length() - cnt));
                msgInput.setSelection(msgInput.getText().length());
            }
        });
        emojiCatRow.addView(bsBtn);
        showEmojiCategory(cats, 0);
    }

    private void showEmojiCategory(String[][] cats, int idx) {
        for (int i = 0; i < emojiCatRow.getChildCount(); i++) {
            emojiCatRow.getChildAt(i).setBackgroundColor(i == idx ? ThemeManager.getAccentColor(this) : 0x00000000);
        }
        emojiItemsBox.removeAllViews();
        String str = cats[idx][1];
        java.util.List<String> list = new java.util.ArrayList<>();
        int i = 0;
        while (i < str.length()) {
            int cp = str.codePointAt(i);
            int len = Character.charCount(cp);
            if (i + len < str.length()) {
                int next = str.codePointAt(i + len);
                if (next == 0xFE0F || next == 0x200D) {
                    len += Character.charCount(next);
                    if (next == 0x200D && i + len < str.length()) {
                        len += Character.charCount(str.codePointAt(i + len));
                    }
                }
            }
            list.add(str.substring(i, i + len));
            i += len;
        }
        LinearLayout row = null;
        for (int k = 0; k < list.size(); k++) {
            if (k % 8 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                emojiItemsBox.addView(row);
            }
            final String em = list.get(k);
            TextView etv = new TextView(this);
            etv.setText(em);
            etv.setTextSize(22);
            etv.setGravity(Gravity.CENTER);
            etv.setPadding(0, ThemeManager.dp(this, 5), 0, ThemeManager.dp(this, 5));
            etv.setOnClickListener(v -> msgInput.append(em));
            row.addView(etv, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        if (emojiScroll != null) emojiScroll.scrollTo(0, 0);
    }

    private void loadStickersDrawer() {
        stickerItemsBox.removeAllViews();
        Win10DotsLoaderView ld = new Win10DotsLoaderView(this);
        LinearLayout.LayoutParams sldp = new LinearLayout.LayoutParams(ThemeManager.dp(this, 32), ThemeManager.dp(this, 32));
        sldp.gravity = Gravity.CENTER_HORIZONTAL;
        sldp.topMargin = ThemeManager.dp(this, 24);
        stickerItemsBox.addView(ld, sldp);
        ApiClient.getJson(this, "/get_stickers", (c, j, e) -> {
            stickerItemsBox.removeAllViews();
            stickerCatRow.removeAllViews();
            final JSONArray packs = (c == 200 && j != null) ? j.optJSONArray("items") : null;
            if (packs == null || packs.length() == 0) {
                TextView emp = new TextView(this);
                emp.setText("Стикеры не найдены");
                emp.setTextColor(ThemeManager.subTextColor(this));
                stickerItemsBox.addView(emp);
                return;
            }
            for (int p = 0; p < packs.length(); p++) {
                final int pIdx = p;
                final JSONObject pk = packs.optJSONObject(p);
                if (pk == null) continue;
                TextView catTv = new TextView(this);
                catTv.setText(pk.optString("title", "Пак"));
                catTv.setTextSize(13);
                catTv.setSingleLine(true);
                catTv.setTextColor(ThemeManager.textColor(this));
                catTv.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 5), ThemeManager.dp(this, 10), ThemeManager.dp(this, 5));
                catTv.setOnClickListener(v -> showStickerPack(packs, pIdx));
                stickerCatRow.addView(catTv);
            }
            showStickerPack(packs, 0);
        });
    }

    private void showStickerPack(JSONArray packs, int idx) {
        for (int i = 0; i < stickerCatRow.getChildCount(); i++) {
            TextView tv = (TextView) stickerCatRow.getChildAt(i);
            tv.setBackgroundColor(i == idx ? ThemeManager.getAccentColor(this) : 0x00000000);
            tv.setTextColor(i == idx ? 0xFFFFFFFF : ThemeManager.textColor(this));
        }
        stickerItemsBox.removeAllViews();
        JSONObject pk = packs.optJSONObject(idx);
        if (pk == null) return;
        JSONArray stIds = pk.optJSONArray("stickers");
        if (stIds != null && stIds.length() > 0) {
            renderStickerIds(stIds);
        } else {
            Win10DotsLoaderView ld = new Win10DotsLoaderView(this);
            LinearLayout.LayoutParams sldp = new LinearLayout.LayoutParams(ThemeManager.dp(this, 32), ThemeManager.dp(this, 32));
            sldp.gravity = Gravity.CENTER_HORIZONTAL;
            sldp.topMargin = ThemeManager.dp(this, 24);
            stickerItemsBox.addView(ld, sldp);
            String packId = pk.optString("id", "");
            ApiClient.getJson(this, "/get_sticker_pack?id=" + ApiClient.enc(packId), (c, j, e) -> {
                stickerItemsBox.removeAllViews();
                JSONArray loaded = (c == 200 && j != null) ? j.optJSONArray("stickers") : null;
                if (loaded != null && loaded.length() > 0) {
                    try { pk.put("stickers", loaded); } catch (Exception ignored) {}
                    renderStickerIds(loaded);
                } else {
                    TextView emp = new TextView(this);
                    emp.setText("Пак пуст");
                    emp.setTextColor(ThemeManager.subTextColor(this));
                    stickerItemsBox.addView(emp);
                }
            });
        }
    }

    private void renderStickerIds(JSONArray stIds) {
        LinearLayout row = null;
        int cellSz = ThemeManager.dp(this, 68);
        for (int s = 0; s < stIds.length(); s++) {
            if (s % 4 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                stickerItemsBox.addView(row);
            }
            String rawSt = stIds.optString(s);
            String[] stParts = rawSt.split("\\|");
            final String thumbId = stParts.length > 0 ? stParts[0] : rawSt;
            final String docId = stParts.length > 1 ? stParts[1] : rawSt;
            final String uniq = stParts.length > 2 ? stParts[2] : docId;
            final String thumbUrl = "/sticker_pack_thumb?id=" + ApiClient.enc(thumbId) + "&u=" + ApiClient.enc(uniq);
            ImageView siv = new ImageView(this);
            siv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            siv.setTag(thumbUrl);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, cellSz, 1f);
            slp.setMargins(ThemeManager.dp(this, 3), ThemeManager.dp(this, 3), ThemeManager.dp(this, 3), ThemeManager.dp(this, 3));
            ApiClient.loadImage(this, thumbUrl, true, bmp -> {
                if (bmp != null && thumbUrl.equals(siv.getTag())) siv.setImageBitmap(bmp);
            });
            siv.setOnClickListener(v -> {
                emojiPanel.setVisibility(View.GONE);
                ApiClient.getJson(this, "/send_sticker?id=" + ApiClient.enc(chatId) + "&thread_id=" + ApiClient.enc(activeThreadId) + "&doc_id=" + ApiClient.enc(docId),
                    (sc, sj, se) -> fetchMessages(true));
            });
            row.addView(siv, slp);
        }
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
                        || "Animation".equalsIgnoreCase(tt) || "Sticker".equalsIgnoreCase(tt) || "Результат".equals(tt);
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
                        final String title = r.optString("title", "Результат");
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

    private void onInputChangedForMention(String fullText) {
        if (!isSearchMode && fullText != null && fullText.startsWith("@")) {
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
        if (isSearchMode || (!"group".equals(chatType) && !"supergroup".equals(chatType))) {
            mentionPopup.setVisibility(View.GONE);
            return;
        }
        int cursor = msgInput.getSelectionEnd();
        if (cursor < 0 || cursor > fullText.length()) cursor = fullText.length();
        String before = fullText.substring(0, cursor);
        int atIdx = before.lastIndexOf('@');
        if (atIdx < 0 || (atIdx > 0 && !Character.isWhitespace(before.charAt(atIdx - 1)))) {
            mentionPopup.setVisibility(View.GONE);
            return;
        }
        String query = before.substring(atIdx + 1);
        if (query.contains(" ") || query.contains("\n")) {
            mentionPopup.setVisibility(View.GONE);
            return;
        }
        if (!membersLoaded) {
            preloadMembers();
        }
        renderMentionMatches(query.toLowerCase(), atIdx, cursor);
    }

    private void renderMentionMatches(String q, final int atIdx, final int cursor) {
        mentionList.removeAllViews();
        int count = 0;
        for (final String[] m : chatMembers) {
            String uid = m[0], name = m[1], uname = m[2];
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

    private void fetchMessages(final boolean scrollBottom) {
        if (messages.isEmpty()) {
            String cached = getSharedPreferences("metrogram_cache", MODE_PRIVATE).getString("chat_" + chatId, null);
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
                        listView.setSelection(messages.size() - 1);
                    }
                } catch (Exception ignored) {}
            }
        }
        ApiClient.getJson(this, "/get_messages?id=" + ApiClient.enc(chatId) + "&thread_id=" + ApiClient.enc(activeThreadId), (c, j, e) -> {
            final boolean firstReveal = (listView != null && listView.getVisibility() != View.VISIBLE);
            if (c == 200 && j != null && j.optJSONArray("messages") != null) {
                getSharedPreferences("metrogram_cache", MODE_PRIVATE).edit().putString("chat_" + chatId, j.optJSONArray("messages").toString()).apply();
            }
            if (c == 200 && j != null) {
                JSONArray arr = j.optJSONArray("messages");
                if (arr == null) return;
                JSONArray rkb = j.optJSONArray("reply_keyboard");
                updateBotReplyKeyboard(rkb);
                String typ = j.optString("typing", "");
                if (!typ.isEmpty()) {
                    boolean activeSt = "в сети".equals(typ) || "online".equals(typ) || typ.endsWith("...");
                    typingStatusTv.setTextColor(activeSt ? ThemeManager.getAccentColor(ChatActivity.this) : ThemeManager.subTextColor(ChatActivity.this));
                    typingStatusTv.setText(typ);
                    typingStatusTv.setVisibility(View.VISIBLE);
                } else {
                    typingStatusTv.setVisibility(View.GONE);
                }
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
                boolean wasNearBottom = !userScrolled || messages.isEmpty() || (listView != null && listView.getLastVisiblePosition() >= messages.size() - 2);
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
                                boolean structChanged = mediaChanged || !exBtns.equals(upBtns) || !ex.text.equals(updated.text) || !ex.html.equals(updated.html) || ex.edited != updated.edited || !ex.reactions.equals(updated.reactions) || ex.read != updated.read || ex.pending != updated.pending || ex.failed != updated.failed || ex.uploading != updated.uploading || (updated.pollJson != null && !updated.pollJson.toString().equals(ex.pollJson != null ? ex.pollJson.toString() : ""));
                                if (structChanged) {
                                    ex.reactions.clear();
                                    ex.reactions.addAll(updated.reactions);
                                    ex.text = updated.text;
                                    ex.html = updated.html;
                                    ex.edited = updated.edited;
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
                                    addedNew = true;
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
                        if (!messages.isEmpty()) listView.setSelection(messages.size() - 1);
                        listView.setAlpha(0f);
                        listView.setVisibility(View.VISIBLE);
                        listView.animate().alpha(1f).setDuration(180).start();
                    });
                }
            } else if (firstReveal) {
                if (chatLoader != null) chatLoader.setVisibility(View.GONE);
                listView.setVisibility(View.VISIBLE);
            }
        });
    }

    private void loadOlderHistory() {
        if (messages.isEmpty() || loadingOlder || !hasMoreOlder) return;
        long oldestId = messages.get(0).id;
        if (oldestId <= 1) { hasMoreOlder = false; return; }
        loadingOlder = true;
        ApiClient.getJson(this, "/fetch_more_history?id=" + ApiClient.enc(chatId) + "&thread_id=" + ApiClient.enc(activeThreadId) + "&before_id=" + oldestId, (c, j, e) -> {
            loadingOlder = false;
            if (c == 200 && j != null) {
                JSONArray arr = j.optJSONArray("messages");
                if (arr == null || arr.length() == 0) {
                    hasMoreOlder = false;
                    return;
                }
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
                cur.uploadedBytes += nx.uploadedBytes;
                cur.totalBytes += nx.totalBytes;
                if (cur.text.isEmpty() && !nx.text.isEmpty()) {
                    cur.text = nx.text;
                    cur.html = nx.html;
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
        m.time = o.optString("time", "");
        m.out = o.optBoolean("out", false);
        m.read = o.optBoolean("read", false);
        m.pending = o.optBoolean("pending", false) || (m.id % 1048576L != 0);
        m.failed = o.optBoolean("failed", false);
        m.edited = o.optBoolean("edited", false);
        m.isSecret = o.optBoolean("is_secret", false);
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
        m.mediaUrl = o.optString("media_url", "");
        m.audioUrl = o.optString("audio_url", "");
        m.videoUrl = o.optString("video_url", "");
        m.isVideoNote = o.optBoolean("is_video_note", false);
        m.isGif = o.optBoolean("is_gif", false);
        m.forwardFrom = o.optString("forward_from", "");
        m.fileUrl = o.optString("file_url", "");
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
        m.inlineButtons = o.optJSONArray("inline_buttons");
        if (m.inlineButtons == null) m.inlineButtons = o.optJSONArray("buttons");
        JSONArray rx = o.optJSONArray("reactions");
        if (rx != null) {
            for (int i = 0; i < rx.length(); i++) {
                JSONObject ro = rx.optJSONObject(i);
                if (ro != null) m.reactions.add(ro.optString("emoji") + " " + ro.optInt("count", 1));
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
            mediaRec.setAudioSource(android.media.MediaRecorder.AudioSource.MIC);
            mediaRec.setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4);
            mediaRec.setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC);
            mediaRec.setAudioSamplingRate(44100);
            mediaRec.setAudioEncodingBitRate(96000);
            mediaRec.setOutputFile(recFile.getAbsolutePath());
            mediaRec.prepare();
            mediaRec.start();
        } catch (Exception ex) {
            stopAndFinishRecording(false);
            android.widget.Toast.makeText(this, "Не удалось начать запись", android.widget.Toast.LENGTH_SHORT).show();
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
            recCamera = android.hardware.Camera.open(camId);
            android.hardware.Camera.Parameters params = recCamera.getParameters();
            int vidW = 480, vidH = 480;
            java.util.List<android.hardware.Camera.Size> sizes = params.getSupportedVideoSizes();
            if (sizes == null || sizes.isEmpty()) sizes = params.getSupportedPreviewSizes();
            if (sizes != null) {
                int bestSq = 0;
                for (android.hardware.Camera.Size sz : sizes) {
                    if (sz.width == sz.height && sz.width >= 320 && sz.width <= 720) {
                        if (bestSq == 0 || Math.abs(sz.width - 480) < Math.abs(bestSq - 480)) {
                            bestSq = sz.width;
                        }
                    }
                }
                if (bestSq > 0) {
                    vidW = bestSq;
                    vidH = bestSq;
                }
            }
            recCamera.setDisplayOrientation(90);
            recCamera.setPreviewTexture(st);
            recCamera.startPreview();
            recCamera.unlock();

            recFile = new java.io.File(getCacheDir(), "vnote_" + System.currentTimeMillis() + ".mp4");
            mediaRec = new android.media.MediaRecorder();
            mediaRec.setCamera(recCamera);
            mediaRec.setAudioSource(android.media.MediaRecorder.AudioSource.CAMCORDER);
            mediaRec.setVideoSource(android.media.MediaRecorder.VideoSource.CAMERA);
            mediaRec.setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4);
            mediaRec.setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC);
            mediaRec.setVideoEncoder(android.media.MediaRecorder.VideoEncoder.H264);
            mediaRec.setVideoFrameRate(30);
            mediaRec.setVideoEncodingBitRate(1200000);
            mediaRec.setOrientationHint(camOrientation);
            try {
                mediaRec.setVideoSize(vidW, vidH);
                mediaRec.setOutputFile(recFile.getAbsolutePath());
                mediaRec.prepare();
            } catch (Exception sqEx) {
                mediaRec.reset();
                mediaRec.setCamera(recCamera);
                mediaRec.setAudioSource(android.media.MediaRecorder.AudioSource.CAMCORDER);
                mediaRec.setVideoSource(android.media.MediaRecorder.VideoSource.CAMERA);
                mediaRec.setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4);
                mediaRec.setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC);
                mediaRec.setVideoEncoder(android.media.MediaRecorder.VideoEncoder.H264);
                mediaRec.setVideoSize(640, 480);
                mediaRec.setVideoFrameRate(30);
                mediaRec.setVideoEncodingBitRate(1200000);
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
                android.widget.Toast.makeText(ChatActivity.this, "Не удалось запустить камеру кружка", android.widget.Toast.LENGTH_SHORT).show();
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
        return "Сообщение";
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
        msgInput.setText("");

        if (editingMsgId > 0) {
            long eid = editingMsgId;
            cancelReplyOrEdit();
            ApiClient.getJson(this, "/edit_message?id=" + ApiClient.enc(chatId) + "&msg_id=" + eid + "&text=" + ApiClient.enc(txt),
                (c, j, e) -> { seenIds.clear(); messages.clear(); fetchMessages(true); });
            return;
        }

        String q = "/send?id=" + ApiClient.enc(chatId) + "&thread_id=" + ApiClient.enc(activeThreadId) + "&text=" + ApiClient.enc(txt);
        if (replyToId > 0) q += "&reply_to=" + replyToId;
        cancelReplyOrEdit();
        ApiClient.getJson(this, q, (c, j, e) -> fetchMessages(true));
    }

    private void cancelReplyOrEdit() {
        replyToId = 0;
        editingMsgId = 0;
        replyBar.setVisibility(View.GONE);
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

    private void enterSearchMode() {
        isSearchMode = true;
        normalFormBar.setVisibility(View.VISIBLE);
        channelBottomBar.setVisibility(View.GONE);
        searchNavBar.setVisibility(View.VISIBLE);
        msgInput.setHint(Strings.get(this, "search_chat"));
        msgInput.requestFocus();
    }

    private void exitSearchMode() {
        isSearchMode = false;
        searchNavBar.setVisibility(View.GONE);
        msgInput.setHint(Strings.get(this, "write_msg"));
        if ("channel".equals(chatType)) {
            normalFormBar.setVisibility(View.GONE);
            channelBottomBar.setVisibility(View.VISIBLE);
        }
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
        android.widget.Toast.makeText(this, "Загрузка сообщения...", android.widget.Toast.LENGTH_SHORT).show();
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
        pinBarWrap.setVisibility(View.VISIBLE);
        JSONObject cur = pinnedItems.get(pinnedIdx % pinnedItems.size());
        String suffix = pinnedItems.size() > 1 ? (" #" + (pinnedIdx + 1) + "/" + pinnedItems.size()) : "";
        pinTitleTv.setText("Закреплённое сообщение" + suffix);
        pinBarTv.setText(cur.optString("text", "Сообщение"));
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
                if (j.optBoolean("is_forum", false)) {
                    loadForumTopics();
                }
            }
        });
    }

    private void loadForumTopics() {
        ApiClient.getJson(this, "/get_forum_topics?id=" + ApiClient.enc(chatId), (c, j, e) -> {
            if (c != 200 || j == null) return;
            JSONArray topics = j.optJSONArray("topics");
            if (topics == null || topics.length() == 0) return;
            forumTopicsBar.setVisibility(View.VISIBLE);
            forumTopicsRow.removeAllViews();
            if ("0".equals(activeThreadId)) {
                activeThreadId = topics.optJSONObject(0).optString("thread_id", "0");
            }
            for (int i = 0; i < topics.length(); i++) {
                JSONObject t = topics.optJSONObject(i);
                if (t == null) continue;
                final String tid = t.optString("thread_id", "0");
                final String tname = t.optString("name", "Тема");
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
        });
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
            startActivityForResult(it, REQ_CAMERA);
        } catch (Exception ex) {
            android.widget.Toast.makeText(this, "Камера недоступна", android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    private void pickMedia() {
        Intent it = new Intent(Intent.ACTION_GET_CONTENT);
        it.setType("image/*");
        startActivityForResult(it, REQ_PICK_MEDIA);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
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
                        try (InputStream is = getContentResolver().openInputStream(capUri)) {
                            if (is == null) return;
                            ByteArrayOutputStream bos = new ByteArrayOutputStream();
                            byte[] buf = new byte[16384];
                            int n;
                            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
                            byte[] bytes = bos.toByteArray();
                            if (bytes.length > 0) {
                                ApiClient.uploadBytes(this, "/upload_photo?id=" + ApiClient.enc(chatId), "photo", "camera.jpg", bytes,
                                    (c, j, e) -> {
                                        inlineGalLoaded = false;
                                        fetchMessages(true);
                                    });
                            }
                        } catch (Exception ignored) {}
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
                replyInfoTv.setText(rTxt != null ? rTxt : "");
                replyBar.setVisibility(View.VISIBLE);
                msgInput.requestFocus();
            }
            return;
        }
        if (requestCode == REQ_PICK_MEDIA && resultCode == RESULT_OK && data != null && data.getData() != null) {
            final Uri uri = data.getData();
            final String mime = getContentResolver().getType(uri);
            final boolean isVid = mime != null && mime.startsWith("video/");
            new Thread(() -> {
                try (InputStream is = getContentResolver().openInputStream(uri)) {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
                    boolean isImg = mime != null && mime.startsWith("image/");
                    String ep = isVid ? "/upload_video" : (isImg ? "/upload_photo" : "/upload_file");
                    String fld = isVid ? "video" : (isImg ? "photo" : "file");
                    String fn = isVid ? "video.mp4" : (isImg ? "photo.jpg" : "document.bin");
                    ApiClient.uploadBytes(this, ep + "?id=" + ApiClient.enc(chatId) + "&thread_id=" + ApiClient.enc(activeThreadId), fld, fn, bos.toByteArray(),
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
        for (final String em : emojis) {
            TextView tv = new TextView(this);
            tv.setText(em);
            tv.setTextSize(20);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(0, ThemeManager.dp(this, 6), 0, ThemeManager.dp(this, 6));
            tv.setOnClickListener(v -> {
                pw.dismiss();
                ApiClient.getJson(this, "/react?id=" + ApiClient.enc(chatId) + "&msg_id=" + m.id + "&emoji=" + ApiClient.enc(em),
                    (c, j, e) -> { seenIds.clear(); messages.clear(); fetchMessages(false); });
            });
            rxRow.addView(tv, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        box.addView(rxRow);

        box.addView(makeCtxBtn(Strings.get(this, "reply"), false, v -> {
            pw.dismiss();
            replyToId = m.id;
            replyInfoTv.setText(m.sender + ": " + getMessagePreviewLabel(m));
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
        tv.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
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
            boolean prevSame = pos > 0 && messages.get(pos - 1).out == m.out && messages.get(pos - 1).sender.equals(m.sender);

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
                                    replyInfoTv.setText(rowMsg.sender + ": " + getMessagePreviewLabel(rowMsg));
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
                    av.setBackgroundColor(ThemeManager.getAccentColor(ChatActivity.this));
                    ApiClient.loadImage(ChatActivity.this, "/avatar?id=" + ApiClient.enc(m.userId), true, bmp -> {
                        if (bmp != null) av.setImageBitmap(bmp);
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
            int bg = m.out ? ThemeManager.getAccentColor(ChatActivity.this) : ThemeManager.bubbleInColor(ChatActivity.this);
            MetroBubbleLayout.TailMode tail = m.out
                ? MetroBubbleLayout.TailMode.OUT_BOTTOM_RIGHT
                : ((!prevSame && !"private".equals(chatType)) ? MetroBubbleLayout.TailMode.IN_TOP_LEFT : MetroBubbleLayout.TailMode.NONE);
            bubble.setBubbleStyle(bg, tail);

            if (!m.forwardFrom.isEmpty()) {
                TextView fw = new TextView(ChatActivity.this);
                fw.setText("Переслано от: " + m.forwardFrom);
                fw.setTextSize(11.5f);
                fw.setTypeface(Typeface.create("sans-serif", Typeface.ITALIC));
                fw.setTextColor(m.out ? 0xDDFFFFFF : ThemeManager.getAccentColor(ChatActivity.this));
                bubble.addView(fw);
            }
            if (!m.out && !prevSame && !m.sender.isEmpty()) {
                TextView sn = new TextView(ChatActivity.this);
                sn.setText(m.sender);
                sn.setTextSize(12);
                sn.setTypeface(Typeface.DEFAULT_BOLD);
                sn.setTextColor(ThemeManager.getAccentColor(ChatActivity.this));
                bubble.addView(sn);
            }
            if (!m.replyText.isEmpty() || !m.replySender.isEmpty()) {
                LinearLayout rqBox = new LinearLayout(ChatActivity.this);
                rqBox.setOrientation(LinearLayout.HORIZONTAL);
                rqBox.setBackgroundColor(m.out ? 0x26FFFFFF : (ThemeManager.isLight(ChatActivity.this) ? 0x14000000 : 0x18888888));
                LinearLayout.LayoutParams rqlp = new LinearLayout.LayoutParams(-1, -2);
                rqlp.bottomMargin = ThemeManager.dp(ChatActivity.this, 4);

                View bar = new View(ChatActivity.this);
                bar.setBackgroundColor(m.out ? 0xFFFFFFFF : ThemeManager.getAccentColor(ChatActivity.this));
                rqBox.addView(bar, new LinearLayout.LayoutParams(ThemeManager.dp(ChatActivity.this, 3), -1));

                LinearLayout rTxtWrap = new LinearLayout(ChatActivity.this);
                rTxtWrap.setOrientation(LinearLayout.VERTICAL);
                rTxtWrap.setPadding(ThemeManager.dp(ChatActivity.this, 7), ThemeManager.dp(ChatActivity.this, 3),
                                    ThemeManager.dp(ChatActivity.this, 7), ThemeManager.dp(ChatActivity.this, 3));
                if (!m.replySender.isEmpty()) {
                    TextView rsTv = new TextView(ChatActivity.this);
                    rsTv.setText(m.replySender);
                    rsTv.setTextSize(11.5f);
                    rsTv.setTypeface(Typeface.DEFAULT_BOLD);
                    rsTv.setSingleLine(true);
                    rsTv.setTextColor(m.out ? 0xFFFFFFFF : ThemeManager.getAccentColor(ChatActivity.this));
                    rTxtWrap.addView(rsTv);
                }
                TextView rtTv = new TextView(ChatActivity.this);
                rtTv.setText(m.replyText);
                rtTv.setTextSize(12);
                rtTv.setMaxLines(2);
                rtTv.setEllipsize(TextUtils.TruncateAt.END);
                rtTv.setTextColor(m.out ? 0xDDFFFFFF : ThemeManager.subTextColor(ChatActivity.this));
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
                if (!m.stickerUrl.isEmpty()) {
                    ImageView ph = new ImageView(ChatActivity.this);
                    ph.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    ApiClient.loadImage(ChatActivity.this, m.stickerUrl, true, bmp -> { if (bmp != null) ph.setImageBitmap(bmp); });
                    sWrap.addView(ph, new android.widget.FrameLayout.LayoutParams(sSz, sSz));
                }
                try {
                    final Class<?> lavCls = Class.forName("com.airbnb.android.lottie.LottieAnimationView");
                    final View lav = (View) lavCls.getConstructor(android.content.Context.class).newInstance(ChatActivity.this);
                    lavCls.getMethod("setRepeatCount", int.class).invoke(lav, -1);
                    sWrap.addView(lav, new android.widget.FrameLayout.LayoutParams(sSz, sSz));
                    final String tgsU = m.stickerTgsUrl;
                    ApiClient.downloadToCache(ChatActivity.this, tgsU, ".tgs", f -> {
                        if (f == null || !f.exists()) return;
                        new Thread(() -> {
                            try (java.util.zip.GZIPInputStream gz = new java.util.zip.GZIPInputStream(new java.io.FileInputStream(f))) {
                                Class<?> factoryCls = Class.forName("com.airbnb.android.lottie.LottieCompositionFactory");
                                Object lr = factoryCls.getMethod("fromJsonInputStreamSync", InputStream.class, String.class).invoke(null, gz, tgsU);
                                final Object comp = lr != null ? lr.getClass().getMethod("getValue").invoke(lr) : null;
                                if (comp != null) {
                                    final Class<?> compCls = Class.forName("com.airbnb.android.lottie.LottieComposition");
                                    lav.post(() -> {
                                        try {
                                            lavCls.getMethod("setComposition", compCls).invoke(lav, comp);
                                            lavCls.getMethod("playAnimation").invoke(lav);
                                        } catch (Exception ignored) {}
                                    });
                                }
                            } catch (Exception ignored) {}
                        }).start();
                    });
                } catch (Exception ignored) {}
                bubble.addView(sWrap, new LinearLayout.LayoutParams(sSz, sSz));
            } else if (!m.stickerVideoUrl.isEmpty()) {
                int sSz = ThemeManager.dp(ChatActivity.this, 140);
                android.widget.FrameLayout sWrap = new android.widget.FrameLayout(ChatActivity.this);
                final ImageView ph = new ImageView(ChatActivity.this);
                ph.setScaleType(ImageView.ScaleType.FIT_CENTER);
                if (!m.stickerUrl.isEmpty()) {
                    ApiClient.loadImage(ChatActivity.this, m.stickerUrl, true, bmp -> { if (bmp != null) ph.setImageBitmap(bmp); });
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
                    giv.setOnClickListener(v -> {
                        Intent mv = new Intent(ChatActivity.this, MediaViewerActivity.class);
                        mv.putExtra("kind", "photo");
                        mv.putExtra("url", au);
                        mv.putExtra("msg_id", m.id);
                        mv.putExtra("reply_text", m.sender + ": " + m.text);
                        startActivityForResult(mv, REQ_MEDIA_REPLY);
                    });
                    grid.addView(giv);
                }
                if (m.uploading) {
                    android.widget.FrameLayout gWrap = new android.widget.FrameLayout(ChatActivity.this);
                    gWrap.addView(grid);
                    addUploadOverlay(gWrap, m);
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
                if (!hasPreviewBmp) iv.setVisibility(View.INVISIBLE);
                pWrap.addView(iv, new android.widget.FrameLayout.LayoutParams(dispW, dispH, Gravity.CENTER));
                final Win10DotsLoaderView imgLd = new Win10DotsLoaderView(ChatActivity.this);
                imgLd.setDotColor(0xFFFFFFFF);
                if (m.uploading || com.metrogram.app.util.DiskCacheManager.get(ChatActivity.this).getMem(imgUrl) != null) {
                    imgLd.setVisibility(View.GONE);
                }
                int lSz = ThemeManager.dp(ChatActivity.this, 28);
                pWrap.addView(imgLd, new android.widget.FrameLayout.LayoutParams(lSz, lSz, Gravity.CENTER));

                iv.setTag(imgUrl);
                ApiClient.loadImage(ChatActivity.this, imgUrl, true, bmp -> {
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
                        }
                    }
                });
                if (m.isSecret) {
                    View blurMask = new View(ChatActivity.this);
                    blurMask.setBackgroundColor(0xCC111111);
                    pWrap.addView(blurMask, new android.widget.FrameLayout.LayoutParams(dispW, dispH, Gravity.CENTER));
                    TextView secTv = new TextView(ChatActivity.this);
                    secTv.setText("🔥 Скрытое фото\n" + (m.ttl > 0 ? (m.ttl + " сек.") : "1 просмотр"));
                    secTv.setTextColor(0xFFFFFFFF);
                    secTv.setTextSize(13);
                    secTv.setGravity(Gravity.CENTER);
                    pWrap.addView(secTv, new android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
                }
                if (!m.mediaUrl.isEmpty() && m.stickerUrl.isEmpty()) {
                    final String fullUrl = m.mediaUrl;
                    View.OnClickListener openPhoto = v -> {
                        Intent mv = new Intent(ChatActivity.this, MediaViewerActivity.class);
                        mv.putExtra("kind", "photo");
                        mv.putExtra("url", fullUrl);
                        mv.putExtra("msg_id", m.id);
                        mv.putExtra("cid", chatId);
                        mv.putExtra("is_secret", m.isSecret);
                        mv.putExtra("ttl", m.ttl);
                        mv.putExtra("reply_text", m.sender + ": " + m.text);
                        startActivityForResult(mv, REQ_MEDIA_REPLY);
                    };
                    pWrap.setOnClickListener(openPhoto);
                    iv.setOnClickListener(openPhoto);
                }
                if (m.uploading) addUploadOverlay(pWrap, m);
                bubble.addView(pWrap);
            }
            if (!m.audioUrl.isEmpty()) {
                String aLbl = (m.text != null && !m.text.isEmpty()) ? m.text : "Голосовое сообщение";
                MetroAudioPlayerView apv = new MetroAudioPlayerView(ChatActivity.this, m.audioUrl, aLbl, m.out);
                apv.setArtist(m.sender != null && !m.sender.isEmpty() ? m.sender : chatTitle);
                java.util.List<MetroAudioManager.Track> q = new java.util.ArrayList<>();
                int qIdx = 0;
                for (MessageItem mi : messages) {
                    if (!mi.audioUrl.isEmpty()) {
                        if (mi == m || mi.id == m.id) qIdx = q.size();
                        String lbl = (mi.text != null && !mi.text.isEmpty()) ? mi.text : "Голосовое сообщение";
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
                if (!m.miniThumb.isEmpty()) vnView.setMiniThumb(m.miniThumb);
                vWrap.addView(vnView);
                if (m.uploading) {
                    addUploadOverlay(vWrap, m);
                }
                bubble.addView(vWrap);
            }
            boolean hasMedia = !imgUrl.isEmpty() || !m.videoUrl.isEmpty() || !m.audioUrl.isEmpty();
            String dispText = hasMedia ? cleanMediaCaption(m.text) : m.text;
            if (!dispText.isEmpty()) {
                TextView tv = new TextView(ChatActivity.this);
                if (!m.html.isEmpty() && (m.html.contains("<b>") || m.html.contains("<i>") || m.html.contains("<u>")
                    || m.html.contains("<s>") || m.html.contains("<tt>") || m.html.contains("<a "))) {
                    tv.setText(renderRichHtml(m.html));
                } else {
                    tv.setText(dispText);
                    try {
                        android.text.util.Linkify.addLinks(tv, android.text.util.Linkify.WEB_URLS);
                        wrapUrlSpansInTextView(tv);
                    } catch (Exception ignored) {}
                }
                tv.setLinksClickable(true);
                tv.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
                tv.setLinkTextColor(m.out ? 0xFFFFFFFF : ThemeManager.getAccentColor(ChatActivity.this));
                tv.setTextSize(15);
                tv.setTextColor(m.out ? 0xFFFFFFFF : ThemeManager.textColor(ChatActivity.this));
                bubble.addView(tv);
            }
            if (!m.fileUrl.isEmpty()) {
                final String rawName = !m.fileName.isEmpty() ? m.fileName
                    : (m.text != null ? m.text.replace("📎 ", "").split("\n")[0].trim() : ("file_" + m.id));
                com.metrogram.app.ui.MetroFileDownloadView fdv = new com.metrogram.app.ui.MetroFileDownloadView(
                    ChatActivity.this, m.fileUrl, rawName, m.fileSize, m.out,
                    (file, fn) -> saveDownloadedFileToDownloads(file, fn));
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
                for (final String rxItem : m.reactions) {
                    final String emo = rxItem.split(" ")[0];
                    TextView pill = new TextView(ChatActivity.this);
                    pill.setText(rxItem);
                    pill.setTextSize(12);
                    pill.setTextColor(m.out ? 0xFFFFFFFF : ThemeManager.textColor(ChatActivity.this));
                    pill.setBackgroundColor(m.out ? 0x33FFFFFF : (ThemeManager.isLight(ChatActivity.this) ? 0x1A000000 : 0x22888888));
                    pill.setPadding(ThemeManager.dp(ChatActivity.this, 7), ThemeManager.dp(ChatActivity.this, 2),
                                    ThemeManager.dp(ChatActivity.this, 7), ThemeManager.dp(ChatActivity.this, 2));
                    LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-2, -2);
                    plp.rightMargin = ThemeManager.dp(ChatActivity.this, 5);
                    pill.setOnClickListener(v -> ApiClient.getJson(ChatActivity.this,
                        "/react?id=" + ApiClient.enc(chatId) + "&msg_id=" + m.id + "&emoji=" + ApiClient.enc(emo),
                        (c, j, e) -> fetchMessages(false)));
                    rxRow.addView(pill, plp);
                }
                bubble.addView(rxRow);
            }

            TextView meta = new TextView(ChatActivity.this);
            String stMark = "";
            if (m.out) {
                if (m.failed) stMark = " ✕";
                else if (m.pending || m.uploading) stMark = " 🕒";
                else stMark = m.read ? " ✓✓" : " ✓";
            }
            String edMark = m.edited ? (Strings.isEn(ChatActivity.this) ? "edited " : "изм. ") : "";
            meta.setText(edMark + m.time + stMark);
            meta.setTextSize(10.5f);
            meta.setGravity(Gravity.END);
            meta.setTextColor(m.out ? 0xBBFFFFFF : ThemeManager.subTextColor(ChatActivity.this));
            bubble.addView(meta);

            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-2, -2);
            if (!m.out && !"private".equals(chatType) && tail == MetroBubbleLayout.TailMode.NONE) {
                blp.leftMargin = ThemeManager.dp(ChatActivity.this, 7);
            }
            bubble.setMaximumWidth(Math.round(getResources().getDisplayMetrics().widthPixels * 0.78f));
            row.addView(bubble, blp);

            // Долгое нажатие (свайп влево перехватывается через onInterceptTouchEvent выше)
            row.setOnClickListener(v -> {
                if (swActive || swLastDx > 0) return;
                showMetroContextMenu(v, rowMsg);
            });
            row.setOnLongClickListener(v -> {
                if (swActive || swLastDx > 0) return true;
                showMetroContextMenu(v, rowMsg);
                return true;
            });
            if (initialLoadDone && m.id > 0 && animatedIds.add(m.id)) {
                row.setTranslationY(ThemeManager.dp(ChatActivity.this, 22));
                row.setAlpha(0f);
                row.animate().translationY(0f).alpha(1f).setDuration(200)
                    .setInterpolator(new DecelerateInterpolator()).start();
            }
            return row;
        }
    }

    private String formatUploadBytes(long up, long tot) {
        if (tot > 0 && tot < 1024L * 1024L) {
            return String.format(java.util.Locale.US, "%d / %d КБ",
                Math.round(up / 1024.0), Math.round(tot / 1024.0));
        } else if (tot > 0) {
            return String.format(java.util.Locale.US, "%.1f / %.1f МБ",
                up / (1024.0 * 1024.0), tot / (1024.0 * 1024.0));
        }
        return "Отправка...";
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
                bTv.setText(btn.optString("text", "Кнопка"));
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
        try {
            Uri uri = Uri.parse(u);
            String host = uri.getHost() != null ? uri.getHost().toLowerCase(java.util.Locale.US) : "";
            String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(java.util.Locale.US) : "";
            String tgUser = null;
            if (("t.me".equals(host) || "telegram.me".equals(host)) && uri.getPathSegments() != null && !uri.getPathSegments().isEmpty()) {
                String seg0 = uri.getPathSegments().get(0);
                if (seg0 != null && !seg0.isEmpty() && !seg0.startsWith("+") && !"joinchat".equalsIgnoreCase(seg0) && !"c".equalsIgnoreCase(seg0) && !"s".equalsIgnoreCase(seg0)) {
                    tgUser = seg0;
                }
            } else if ("tg".equals(scheme) && "resolve".equalsIgnoreCase(host)) {
                tgUser = uri.getQueryParameter("domain");
            }
            if (tgUser != null && !tgUser.isEmpty()) {
                final String finalUrl = u;
                ApiClient.getJson(this, "/resolve_username?u=" + ApiClient.enc(tgUser), (c, j, e) -> {
                    if (c == 200 && j != null && !j.optString("cid", "").isEmpty()) {
                        Intent it = new Intent(this, ChatActivity.class);
                        it.putExtra("cid", j.optString("cid"));
                        it.putExtra("title", j.optString("title", "Чат"));
                        it.putExtra("type", j.optString("type", "private"));
                        startActivity(it);
                    } else {
                        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(finalUrl))); } catch (Exception ignored) {}
                    }
                });
                return;
            }
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (Exception ex) {
            android.widget.Toast.makeText(this, "Не удалось открыть ссылку", android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    private CharSequence renderRichHtml(String html) {
        String fixed = html.replace("<s>", "<strike>").replace("</s>", "</strike>");
        android.text.Spanned sp = Html.fromHtml(fixed);
        android.text.SpannableStringBuilder ssb = new android.text.SpannableStringBuilder(sp);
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
                        android.widget.Toast.makeText(this, "Профиль @" + uname + " не найден", android.widget.Toast.LENGTH_SHORT).show();
                    }
                });
            }
        } catch (Exception ignored) {}
    }

    private void saveDownloadedFileToDownloads(final java.io.File src, final String name) {
        new Thread(() -> {
            boolean ok = false;
            String cleanName = (name == null || name.isEmpty()) ? ("wpgram_" + System.currentTimeMillis()) : name.replaceAll("[/\\\\:*?\"<>|]", "_");
            try {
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
            } catch (Exception ignored) {}
            final boolean res = ok;
            runOnUiThread(() -> android.widget.Toast.makeText(this,
                res ? ("Сохранено: Downloads/WPgram/" + cleanName) : "Ошибка сохранения",
                android.widget.Toast.LENGTH_SHORT).show());
        }).start();
    }

    private View buildPollView(final long msgId, JSONObject poll, boolean out) {
        LinearLayout pBox = new LinearLayout(this);
        pBox.setOrientation(LinearLayout.VERTICAL);
        TextView q = new TextView(this);
        q.setText(poll.optString("question", "Опрос"));
        q.setTypeface(Typeface.DEFAULT_BOLD);
        q.setTextColor(out ? 0xFFFFFFFF : ThemeManager.textColor(this));
        pBox.addView(q);
        JSONArray opts = poll.optJSONArray("options");
        if (opts != null) {
            for (int i = 0; i < opts.length(); i++) {
                JSONObject op = opts.optJSONObject(i);
                if (op == null) continue;
                final String optId = op.optString("option", "");
                TextView otv = new TextView(this);
                otv.setText(op.optString("text", "") + "  (" + op.optInt("percent", 0) + "%)");
                otv.setTextColor(out ? 0xFFFFFFFF : ThemeManager.textColor(this));
                otv.setBackgroundColor(out ? 0x22FFFFFF : (ThemeManager.isLight(this) ? 0x18000000 : 0x22FFFFFF));
                otv.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 6), ThemeManager.dp(this, 8), ThemeManager.dp(this, 6));
                LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-1, -2);
                olp.topMargin = ThemeManager.dp(this, 4);
                otv.setOnClickListener(v -> ApiClient.getJson(this,
                    "/vote_poll?id=" + ApiClient.enc(chatId) + "&msg_id=" + msgId + "&options=" + ApiClient.enc(optId),
                    (c, j, e) -> handler.postDelayed(() -> fetchMessages(false), 350)));
                pBox.addView(otv, olp);
            }
        }
        return pBox;
    }
}
