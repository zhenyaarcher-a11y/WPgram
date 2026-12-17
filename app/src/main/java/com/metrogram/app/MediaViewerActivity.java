package com.metrogram.app;

import com.metrogram.app.ui.SwipeBackActivity;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.PointF;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.ui.MetroCircleButton;
import com.metrogram.app.ui.Win10DotsLoaderView;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.ThemeManager;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

public class MediaViewerActivity extends SwipeBackActivity implements TextureView.SurfaceTextureListener {
    private MediaPlayer mediaPlayer;
    private FileInputStream activeFis;
    private FrameLayout mediaContainer;
    private TextureView textureView;
    private ZoomImageView ziv;
    private SurfaceTexture readySurface;
    private String videoLocalPath, photoUrl, kind, replyText, chatType;
    private boolean wantHttpStream = false;
    private long msgId = 0;
    private boolean isSecret = false;
    private int ttlSec = 0;
    private String secretCid = null;
    private boolean prepared = false;
    private boolean uiVisible = true;
    private boolean userSeeking = false;
    private boolean retriedHttp = false;

    private final ArrayList<String> galleryUrls = new ArrayList<>();
    private final ArrayList<String> galleryThumbs = new ArrayList<>();
    private final ArrayList<String> galleryKinds = new ArrayList<>();
    private final ArrayList<String> galleryReplies = new ArrayList<>();
    private final ArrayList<Long> galleryMsgIds = new ArrayList<>();
    private int galleryIndex = 0;
    private boolean loadingOlderMedia = false;
    private boolean noMoreOlderMedia = false;
    private long oldestQueriedMsgId = Long.MAX_VALUE;
    private int swipeAnimSeq = 0;
    private int lastStripDir = 0;

    private Win10DotsLoaderView loader;
    private TextView statusTv, timeTv, playPauseTv, counterTv;
    private MetroCircleButton btnReply;
    private LinearLayout uiOverlay, bottomBar, seekRow, thumbStripRow;
    private SeekBar seekBar;
    private Bitmap loadedBitmap;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tickTask = new Runnable() {
        @Override
        public void run() {
            if (mediaPlayer != null && prepared && !userSeeking) {
                try {
                    int pos = mediaPlayer.getCurrentPosition();
                    int dur = Math.max(1, mediaPlayer.getDuration());
                    seekBar.setMax(dur);
                    seekBar.setProgress(pos);
                    timeTv.setText(fmt(pos / 1000) + " / " + fmt(dur / 1000));
                } catch (Exception ignored) {}
            }
            handler.postDelayed(this, 300);
        }
    };

    @Override
    protected android.view.ViewGroup getPersistentBottomBar() { return bottomBar; }

    @Override
    protected boolean isTurnstileContentEnabled() { return false; }

    @Override
    protected boolean isSwipeBlockedForTouch(float rawX, float rawY) { return rawX > ThemeManager.dp(this, 20); }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.applyWindowBars(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);

        kind = getIntent().getStringExtra("kind");
        if (kind == null) kind = "photo";
        photoUrl = getIntent().getStringExtra("url");
        String localPath = getIntent().getStringExtra("path");
        msgId = getIntent().getLongExtra("msg_id", 0);
        replyText = getIntent().getStringExtra("reply_text");
        isSecret = getIntent().getBooleanExtra("is_secret", false);
        ttlSec = getIntent().getIntExtra("ttl", 0);
        secretCid = getIntent().getStringExtra("cid");
        chatType = getIntent().getStringExtra("chat_type");
        if (isSecret) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        } else {
            ArrayList<String> gUrls = getIntent().getStringArrayListExtra("gallery_urls");
            ArrayList<String> gThumbs = getIntent().getStringArrayListExtra("gallery_thumbs");
            ArrayList<String> gKinds = getIntent().getStringArrayListExtra("gallery_kinds");
            ArrayList<String> gReplies = getIntent().getStringArrayListExtra("gallery_replies");
            long[] gIds = getIntent().getLongArrayExtra("gallery_msg_ids");
            int gIdx = getIntent().getIntExtra("gallery_index", 0);
            if (gUrls != null && !gUrls.isEmpty() && gKinds != null && gKinds.size() == gUrls.size()) {
                galleryUrls.addAll(gUrls);
                galleryKinds.addAll(gKinds);
                for (int i = 0; i < gUrls.size(); i++) {
                    String th = (gThumbs != null && i < gThumbs.size()) ? gThumbs.get(i) : "";
                    galleryThumbs.add(th != null ? th : "");
                    galleryReplies.add((gReplies != null && i < gReplies.size()) ? gReplies.get(i) : "");
                    galleryMsgIds.add((gIds != null && i < gIds.length) ? gIds[i] : 0L);
                }
                galleryIndex = Math.max(0, Math.min(gIdx, galleryUrls.size() - 1));
            }
        }
        if (galleryUrls.isEmpty() && photoUrl != null) {
            galleryUrls.add(photoUrl);
            galleryThumbs.add("video".equals(kind) ? "" : photoUrl);
            galleryKinds.add(kind);
            galleryReplies.add(replyText != null ? replyText : "");
            galleryMsgIds.add(msgId);
            galleryIndex = 0;
        }
        for (Long id : galleryMsgIds) {
            if (id > 0 && id < oldestQueriedMsgId) oldestQueriedMsgId = id;
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);

        mediaContainer = new FrameLayout(this);
        root.addView(mediaContainer, new FrameLayout.LayoutParams(-1, -1));

        textureView = new TextureView(this);
        textureView.setSurfaceTextureListener(this);
        final int touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
        final float[] vDown = new float[2];
        final boolean[] vSwiping = new boolean[1];
        final GestureDetector videoGest = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                toggleUi();
                return true;
            }
            @Override public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 == null || e2 == null || galleryUrls.size() <= 1) return false;
                float dx = e2.getX() - e1.getX();
                if (Math.abs(vx) > 650 && Math.abs(vx) > Math.abs(vy) * 1.2f) {
                    if (dx > 0 && galleryIndex > 0) { animateAndStep(-1); return true; }
                    if (dx < 0 && galleryIndex < galleryUrls.size() - 1) { animateAndStep(1); return true; }
                }
                return false;
            }
        });
        textureView.setOnTouchListener((v, ev) -> {
            if (videoGest.onTouchEvent(ev)) {
                vSwiping[0] = false;
                return true;
            }
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    vDown[0] = ev.getRawX();
                    vDown[1] = ev.getRawY();
                    vSwiping[0] = false;
                    break;
                case MotionEvent.ACTION_MOVE:
                    float dx = ev.getRawX() - vDown[0];
                    float dy = ev.getRawY() - vDown[1];
                    if (!vSwiping[0] && galleryUrls.size() > 1 && Math.abs(dx) > touchSlop && Math.abs(dx) > Math.abs(dy) * 1.2f) {
                        vSwiping[0] = true;
                    }
                    if (vSwiping[0]) {
                        boolean atEdge = (dx > 0 && galleryIndex == 0) || (dx < 0 && galleryIndex == galleryUrls.size() - 1);
                        mediaContainer.setTranslationX(atEdge ? dx * 0.25f : dx);
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (vSwiping[0]) {
                        vSwiping[0] = false;
                        float dxEnd = ev.getRawX() - vDown[0];
                        int w = Math.max(1, getResources().getDisplayMetrics().widthPixels);
                        if (dxEnd > w * 0.18f && galleryIndex > 0) animateAndStep(-1);
                        else if (dxEnd < -w * 0.18f && galleryIndex < galleryUrls.size() - 1) animateAndStep(1);
                        else mediaContainer.animate().translationX(0f).setDuration(150).start();
                    }
                    break;
            }
            return true;
        });
        mediaContainer.addView(textureView, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));

        ziv = new ZoomImageView(this, this::toggleUi, new SwipeHost() {
            @Override public boolean canSwipe(int dir) {
                if (galleryUrls.size() <= 1) return false;
                return dir < 0 ? galleryIndex > 0 : galleryIndex < galleryUrls.size() - 1;
            }
            @Override public void onDrag(float dx) {
                boolean atEdge = (dx > 0 && galleryIndex == 0) || (dx < 0 && galleryIndex == galleryUrls.size() - 1);
                mediaContainer.setTranslationX(atEdge ? dx * 0.25f : dx);
            }
            @Override public void onRelease(float dx, float vx) {
                int w = Math.max(1, getResources().getDisplayMetrics().widthPixels);
                if ((dx > w * 0.18f || vx > 700) && galleryIndex > 0) {
                    animateAndStep(-1);
                } else if ((dx < -w * 0.18f || vx < -700) && galleryIndex < galleryUrls.size() - 1) {
                    animateAndStep(1);
                } else {
                    mediaContainer.animate().translationX(0f).setDuration(150).start();
                }
            }
        });
        mediaContainer.addView(ziv, new FrameLayout.LayoutParams(-1, -1));

        loader = new Win10DotsLoaderView(this);
        loader.setDotColor(0xFFFFFFFF);
        int lSz = ThemeManager.dp(this, 36);
        root.addView(loader, new FrameLayout.LayoutParams(lSz, lSz, Gravity.CENTER));

        statusTv = new TextView(this);
        statusTv.setTextColor(0xFFFFFFFF);
        statusTv.setTextSize(14);
        statusTv.setGravity(Gravity.CENTER);
        statusTv.setVisibility(View.GONE);
        root.addView(statusTv, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

        if (!isSecret) {
            counterTv = new TextView(this);
            counterTv.setTextColor(0xFFFFFFFF);
            counterTv.setBackgroundColor(0x88000000);
            counterTv.setTextSize(13);
            counterTv.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 4), ThemeManager.dp(this, 10), ThemeManager.dp(this, 4));
            FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
            clp.setMargins(ThemeManager.dp(this, 14), ThemeManager.dp(this, 14), 0, 0);
            counterTv.setVisibility(galleryUrls.size() > 1 ? View.VISIBLE : View.GONE);
            root.addView(counterTv, clp);
        }

        // Нижний оверлей: ползунок (для видео) + полоса мини-превью + серая плашка WP8
        uiOverlay = new LinearLayout(this);
        uiOverlay.setOrientation(LinearLayout.VERTICAL);
        FrameLayout.LayoutParams olp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);

        seekRow = new LinearLayout(this);
        seekRow.setOrientation(LinearLayout.HORIZONTAL);
        seekRow.setGravity(Gravity.CENTER_VERTICAL);
        seekRow.setBackgroundColor(ThemeManager.isLight(this) ? 0xDDF0F0F0 : 0xBB181818);
        seekRow.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 6), ThemeManager.dp(this, 12), ThemeManager.dp(this, 6));

        seekBar = new SeekBar(this);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                if (fromUser && mediaPlayer != null && prepared) {
                    timeTv.setText(fmt(p / 1000) + " / " + fmt(Math.max(1, mediaPlayer.getDuration()) / 1000));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { userSeeking = true; }
            @Override public void onStopTrackingTouch(SeekBar sb) {
                userSeeking = false;
                if (mediaPlayer != null && prepared) {
                    try { mediaPlayer.seekTo(sb.getProgress()); } catch (Exception ignored) {}
                }
            }
        });
        seekRow.addView(seekBar, new LinearLayout.LayoutParams(0, -2, 1f));

        timeTv = new TextView(this);
        timeTv.setText("0:00 / 0:00");
        timeTv.setTextSize(11.5f);
        timeTv.setTextColor(ThemeManager.textColor(this));
        timeTv.setPadding(ThemeManager.dp(this, 8), 0, 0, 0);
        seekRow.addView(timeTv);
        uiOverlay.addView(seekRow);

        bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER_VERTICAL);
        bottomBar.setBackgroundColor(ThemeManager.barColor(this));
        bottomBar.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 4), ThemeManager.dp(this, 12), ThemeManager.dp(this, 4));

        int bSz = ThemeManager.dp(this, 32);
        MetroCircleButton btnBack = new MetroCircleButton(this, MetroCircleButton.IconType.BACK);
        btnBack.setOnClickListener(v -> finish());
        bottomBar.addView(btnBack, new LinearLayout.LayoutParams(bSz, bSz));

        // Полоса мини-превью (предыдущая, текущая, следующая) прямо на серой строке
        thumbStripRow = new LinearLayout(this);
        thumbStripRow.setOrientation(LinearLayout.HORIZONTAL);
        thumbStripRow.setGravity(Gravity.CENTER);
        thumbStripRow.setVisibility(View.INVISIBLE);
        bottomBar.addView(thumbStripRow, new LinearLayout.LayoutParams(0, -2, 1f));

        playPauseTv = new TextView(this);
        playPauseTv.setText("❚❚");
        playPauseTv.setTextSize(15);
        playPauseTv.setGravity(Gravity.CENTER);
        playPauseTv.setTextColor(0xFFFFFFFF);
        playPauseTv.setBackgroundColor(ThemeManager.getAccentColor(this));
        LinearLayout.LayoutParams pplp = new LinearLayout.LayoutParams(bSz, bSz);
        pplp.rightMargin = ThemeManager.dp(this, 14);
        playPauseTv.setOnClickListener(v -> togglePlayPause());
        bottomBar.addView(playPauseTv, pplp);

        MetroCircleButton btnSave = new MetroCircleButton(this, MetroCircleButton.IconType.DOWN);
        btnSave.setOnClickListener(v -> saveToDownloads());
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(bSz, bSz);
        slp.rightMargin = ThemeManager.dp(this, 14);
        bottomBar.addView(btnSave, slp);

        btnReply = new MetroCircleButton(this, MetroCircleButton.IconType.CHAT);
        btnReply.setOnClickListener(v -> {
            if (msgId <= 0) return;
            Intent res = new Intent();
            res.putExtra("reply_msg_id", msgId);
            res.putExtra("reply_text", replyText != null ? replyText : "");
            setResult(RESULT_OK, res);
            finish();
        });
        bottomBar.addView(btnReply, new LinearLayout.LayoutParams(bSz, bSz));

        uiOverlay.addView(bottomBar, new LinearLayout.LayoutParams(-1, ThemeManager.dp(this, 48)));
        root.addView(uiOverlay, olp);
        if (isSecret) {
            final TextView secBadge = new TextView(this);
            secBadge.setTextColor(0xFFFFFFFF);
            secBadge.setBackgroundColor(0xBBFF3B30);
            secBadge.setTextSize(13);
            secBadge.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 5), ThemeManager.dp(this, 10), ThemeManager.dp(this, 5));
            secBadge.setText(ttlSec > 0 ? ((Strings.isEn(this) ? "Timer: " + ttlSec + "s" : "Таймер: " + ttlSec + "с")) : (Strings.isEn(this) ? "1 view" : "1 просмотр"));
            FrameLayout.LayoutParams sblp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
            sblp.setMargins(0, ThemeManager.dp(this, 14), ThemeManager.dp(this, 14), 0);
            root.addView(secBadge, sblp);
            if (ttlSec > 0) {
                final int[] rem = new int[]{ttlSec};
                Runnable cd = new Runnable() {
                    @Override public void run() {
                        rem[0]--;
                        if (rem[0] <= 0) {
                            finish();
                            return;
                        }
                        secBadge.setText((Strings.isEn(MediaViewerActivity.this) ? "Timer: " + rem[0] + "s" : "Таймер: " + rem[0] + "с"));
                        handler.postDelayed(this, 1000);
                    }
                };
                handler.postDelayed(cd, 1000);
            }
        }
        setContentView(root);

        loadCurrentMedia(localPath);
        maybeLoadOlderMedia();
    }

    private void animateAndStep(final int delta) {
        if (galleryUrls.size() <= 1) return;
        int next = galleryIndex + delta;
        if (next < 0 || next >= galleryUrls.size()) {
            mediaContainer.animate().translationX(0f).setDuration(140).start();
            return;
        }
        final int seq = ++swipeAnimSeq;
        final float w = Math.max(1, getResources().getDisplayMetrics().widthPixels);
        float exitX = delta > 0 ? -w : w;
        mediaContainer.animate().cancel();
        mediaContainer.animate().translationX(exitX).setDuration(110).withEndAction(() -> {
            if (seq != swipeAnimSeq) return;
            lastStripDir = delta;
            galleryIndex = next;
            loadCurrentMedia(null);
            maybeLoadOlderMedia();
            mediaContainer.setTranslationX(delta > 0 ? w * 0.35f : -w * 0.35f);
            mediaContainer.animate().translationX(0f).setDuration(150).start();
        }).start();
    }

    private void jumpToIndex(int targetIdx) {
        if (targetIdx < 0 || targetIdx >= galleryUrls.size() || targetIdx == galleryIndex) return;
        int dir = targetIdx > galleryIndex ? 1 : -1;
        lastStripDir = dir;
        galleryIndex = targetIdx;
        loadCurrentMedia(null);
        maybeLoadOlderMedia();
        float w = Math.max(1, getResources().getDisplayMetrics().widthPixels);
        mediaContainer.setTranslationX(dir > 0 ? w * 0.2f : -w * 0.2f);
        mediaContainer.animate().translationX(0f).setDuration(140).start();
    }

    private void maybeLoadOlderMedia() {
        if (isSecret || loadingOlderMedia || noMoreOlderMedia) return;
        if (secretCid == null || secretCid.isEmpty()) return;
        if (galleryIndex > 6) return;
        if (oldestQueriedMsgId <= 0 || oldestQueriedMsgId == Long.MAX_VALUE) return;

        loadingOlderMedia = true;
        final long queryFrom = oldestQueriedMsgId;
        ApiClient.getJson(this, "/chat_media?id=" + ApiClient.enc(secretCid) + "&from_msg_id=" + queryFrom + "&limit=50", (code, j, err) -> {
            loadingOlderMedia = false;
            if (isFinishing() || code != 200 || j == null) return;
            JSONArray items = j.optJSONArray("items");
            long nextFrom = j.optLong("next_from_msg_id", 0L);
            if (items == null || items.length() == 0) {
                noMoreOlderMedia = true;
                return;
            }
            Set<String> existingKeys = new HashSet<>();
            for (int i = 0; i < galleryUrls.size(); i++) {
                existingKeys.add(galleryMsgIds.get(i) + "|" + galleryUrls.get(i));
            }
            ArrayList<String> addUrls = new ArrayList<>();
            ArrayList<String> addThumbs = new ArrayList<>();
            ArrayList<String> addKinds = new ArrayList<>();
            ArrayList<String> addReplies = new ArrayList<>();
            ArrayList<Long> addIds = new ArrayList<>();
            long minSeenId = queryFrom;
            for (int i = 0; i < items.length(); i++) {
                JSONObject it = items.optJSONObject(i);
                if (it == null) continue;
                long mid = it.optLong("msg_id", 0L);
                String u = it.optString("url", "");
                if (mid > 0 && mid < minSeenId) minSeenId = mid;
                if (u.isEmpty()) continue;
                String key = mid + "|" + u;
                if (existingKeys.contains(key)) continue;
                existingKeys.add(key);
                addUrls.add(u);
                addThumbs.add(it.optString("thumb", ""));
                addKinds.add(it.optString("kind", "photo"));
                addReplies.add(it.optString("reply_text", ""));
                addIds.add(mid);
            }
            if (nextFrom > 0 && nextFrom < oldestQueriedMsgId) oldestQueriedMsgId = nextFrom;
            else if (minSeenId < oldestQueriedMsgId) oldestQueriedMsgId = minSeenId;
            if (nextFrom == 0) noMoreOlderMedia = true;

            if (!addUrls.isEmpty()) {
                String curUrl = (galleryIndex >= 0 && galleryIndex < galleryUrls.size()) ? galleryUrls.get(galleryIndex) : "";
                long curMid = (galleryIndex >= 0 && galleryIndex < galleryMsgIds.size()) ? galleryMsgIds.get(galleryIndex) : 0L;
                int total = addUrls.size() + galleryUrls.size();
                ArrayList<Integer> order = new ArrayList<>(total);
                final ArrayList<String> allUrls = new ArrayList<>(total);
                final ArrayList<String> allThumbs = new ArrayList<>(total);
                final ArrayList<String> allKinds = new ArrayList<>(total);
                final ArrayList<String> allReplies = new ArrayList<>(total);
                final ArrayList<Long> allIds = new ArrayList<>(total);
                allUrls.addAll(addUrls); allUrls.addAll(galleryUrls);
                allThumbs.addAll(addThumbs); allThumbs.addAll(galleryThumbs);
                allKinds.addAll(addKinds); allKinds.addAll(galleryKinds);
                allReplies.addAll(addReplies); allReplies.addAll(galleryReplies);
                allIds.addAll(addIds); allIds.addAll(galleryMsgIds);
                for (int i = 0; i < total; i++) order.add(i);
                java.util.Collections.sort(order, (a, b) -> {
                    long ida = allIds.get(a);
                    long idb = allIds.get(b);
                    int cmp = Long.compare(ida, idb);
                    return cmp != 0 ? cmp : Integer.compare(a, b);
                });
                galleryUrls.clear(); galleryThumbs.clear(); galleryKinds.clear(); galleryReplies.clear(); galleryMsgIds.clear();
                int newIdx = galleryIndex + addUrls.size();
                for (int i = 0; i < total; i++) {
                    int idx = order.get(i);
                    String u = allUrls.get(idx);
                    long id = allIds.get(idx);
                    galleryUrls.add(u);
                    galleryThumbs.add(allThumbs.get(idx));
                    galleryKinds.add(allKinds.get(idx));
                    galleryReplies.add(allReplies.get(idx));
                    galleryMsgIds.add(id);
                    if (id == curMid && u.equals(curUrl)) newIdx = i;
                }
                galleryIndex = Math.max(0, Math.min(newIdx, galleryUrls.size() - 1));
                updateGalleryChrome();
            }
        });
    }

    private void updateGalleryChrome() {
        if (counterTv != null) {
            counterTv.setVisibility(galleryUrls.size() > 1 ? View.VISIBLE : View.GONE);
            counterTv.setText((galleryIndex + 1) + " / " + galleryUrls.size());
        }
        rebuildThumbStrip();
    }

    private void rebuildThumbStrip() {
        if (thumbStripRow == null) return;
        thumbStripRow.removeAllViews();
        if (isSecret || galleryUrls.size() <= 1) {
            thumbStripRow.setVisibility(View.INVISIBLE);
            return;
        }
        thumbStripRow.setVisibility(View.VISIBLE);
        int start = Math.max(0, galleryIndex - 1);
        int end = Math.min(galleryUrls.size() - 1, galleryIndex + 1);
        int accent = ThemeManager.getAccentColor(this);
        int normalSz = ThemeManager.dp(this, 30);
        int activeSz = ThemeManager.dp(this, 36);
        int gap = ThemeManager.dp(this, 4);

        for (int i = start; i <= end; i++) {
            final int idx = i;
            boolean active = (i == galleryIndex);
            int sz = active ? activeSz : normalSz;
            FrameLayout cell = new FrameLayout(this);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(sz, sz);
            clp.setMargins(gap, 0, gap, 0);
            if (active) {
                cell.setBackgroundColor(accent);
                int pad = ThemeManager.dp(this, 2);
                cell.setPadding(pad, pad, pad, pad);
            } else {
                cell.setBackgroundColor(0x44FFFFFF);
                cell.setAlpha(0.68f);
            }

            ImageView tiv = new ImageView(this);
            tiv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            tiv.setBackgroundColor(0xFF222222);
            cell.addView(tiv, new FrameLayout.LayoutParams(-1, -1));

            String th = (i < galleryThumbs.size() && !galleryThumbs.get(i).isEmpty()) ? galleryThumbs.get(i) : "";
            if (th.isEmpty() && "photo".equals(galleryKinds.get(i))) th = galleryUrls.get(i);
            if (!th.isEmpty()) {
                tiv.setTag(th);
                final String loadUrl = th;
                ApiClient.loadImage(this, loadUrl, true, bmp -> {
                    if (bmp != null && loadUrl.equals(tiv.getTag())) tiv.setImageBitmap(bmp);
                });
            }

            if ("video".equals(galleryKinds.get(i))) {
                TextView playMark = new TextView(this);
                playMark.setText("▶");
                playMark.setTextSize(10);
                playMark.setTextColor(0xFFFFFFFF);
                playMark.setBackgroundColor(0x88000000);
                playMark.setGravity(Gravity.CENTER);
                int pmSz = ThemeManager.dp(this, 16);
                cell.addView(playMark, new FrameLayout.LayoutParams(pmSz, pmSz, Gravity.CENTER));
            }

            cell.setOnClickListener(v -> jumpToIndex(idx));
            thumbStripRow.addView(cell, clp);
            if (active && lastStripDir != 0) {
                cell.setScaleX(0.76f);
                cell.setScaleY(0.76f);
                cell.animate().scaleX(1f).scaleY(1f).setDuration(220)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(1.6f)).start();
            }
        }
        if (lastStripDir != 0) {
            float shift = ThemeManager.dp(this, 22) * (lastStripDir > 0 ? 1 : -1);
            lastStripDir = 0;
            thumbStripRow.animate().cancel();
            thumbStripRow.setTranslationX(shift);
            thumbStripRow.setAlpha(0.65f);
            thumbStripRow.animate().translationX(0f).alpha(1f).setDuration(190)
                .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        }
    }

    private void loadCurrentMedia(String initialLocalPath) {
        releasePlayer();
        videoLocalPath = null;
        loadedBitmap = null;
        retriedHttp = false;
        statusTv.setVisibility(View.GONE);
        loader.setVisibility(View.VISIBLE);

        if (!galleryUrls.isEmpty() && galleryIndex >= 0 && galleryIndex < galleryUrls.size()) {
            photoUrl = galleryUrls.get(galleryIndex);
            kind = galleryKinds.get(galleryIndex);
            if (galleryIndex < galleryReplies.size()) replyText = galleryReplies.get(galleryIndex);
            if (galleryIndex < galleryMsgIds.size()) msgId = galleryMsgIds.get(galleryIndex);
        }

        updateGalleryChrome();
        if (btnReply != null) {
            btnReply.setVisibility(msgId > 0 ? View.VISIBLE : View.GONE);
        }

        final int loadIdx = galleryIndex;
        boolean isVid = "video".equals(kind);
        textureView.setVisibility(isVid ? View.VISIBLE : View.GONE);
        ziv.setVisibility(isVid ? View.GONE : View.VISIBLE);
        if (!isVid) ziv.setImageBitmap(null);
        seekRow.setVisibility(isVid ? View.VISIBLE : View.GONE);
        playPauseTv.setVisibility(isVid ? View.VISIBLE : View.GONE);
        if (isVid) {
            seekBar.setProgress(0);
            timeTv.setText("0:00 / 0:00");
        }

        wantHttpStream = false;
        if (isVid) {
            if (initialLocalPath != null && !initialLocalPath.isEmpty()) {
                videoLocalPath = initialLocalPath;
                loader.setVisibility(View.GONE);
                tryStartVideo();
            } else if (photoUrl != null) {
                if (ThemeManager.isStreamingEnabled(this)) {
                    wantHttpStream = true;
                    tryHttpStream();
                } else {
                    downloadVideoFile(photoUrl, loadIdx);
                }
            }
        } else if (photoUrl != null) {
            ApiClient.loadFullImage(this, photoUrl, !isSecret, bmp -> {
                if (galleryIndex != loadIdx) return;
                loader.setVisibility(View.GONE);
                if (bmp != null) {
                    loadedBitmap = bmp;
                    ziv.setImageBitmap(bmp);
                    if (!isSecret) ThemeManager.saveMediaToGalleryIfNeeded(this, chatType, photoUrl, null, bmp, false);
                    if (isSecret && secretCid != null && msgId > 0) {
                        ApiClient.getJson(this, "/open_secret?cid=" + ApiClient.enc(secretCid) + "&msg_id=" + msgId, null);
                    }
                } else {
                    statusTv.setText(Strings.isEn(this) ? "Failed to load photo" : "Не удалось загрузить фото");
                    statusTv.setVisibility(View.VISIBLE);
                }
            });
        }
    }

    private void toggleUi() {
        uiVisible = !uiVisible;
        uiOverlay.animate().alpha(uiVisible ? 1f : 0f).setDuration(180)
            .withStartAction(() -> { if (uiVisible) uiOverlay.setVisibility(View.VISIBLE); })
            .withEndAction(() -> { if (!uiVisible) uiOverlay.setVisibility(View.GONE); })
            .start();
        if (counterTv != null && galleryUrls.size() > 1) {
            counterTv.animate().alpha(uiVisible ? 1f : 0f).setDuration(180)
                .withStartAction(() -> { if (uiVisible) counterTv.setVisibility(View.VISIBLE); })
                .withEndAction(() -> { if (!uiVisible) counterTv.setVisibility(View.GONE); })
                .start();
        }
    }

    private void togglePlayPause() {
        if (mediaPlayer == null || !prepared) return;
        try {
            if (mediaPlayer.isPlaying()) {
                mediaPlayer.pause();
                if (playPauseTv != null) playPauseTv.setText("▶");
            } else {
                mediaPlayer.start();
                if (playPauseTv != null) playPauseTv.setText("❚❚");
            }
        } catch (Exception ignored) {}
    }

    private void saveToDownloads() {
        new Thread(() -> {
            boolean ok = false;
            try {
                boolean isVid = "video".equals(kind) && videoLocalPath != null;
                if (!isVid && loadedBitmap == null) {
                    runOnUiThread(() -> Toast.makeText(this, Strings.isEn(this) ? "Save error" : "Ошибка сохранения", Toast.LENGTH_SHORT).show());
                    return;
                }
                String name = "metrogram_" + System.currentTimeMillis() + (isVid ? ".mp4" : ".jpg");
                String mime = isVid ? "video/mp4" : "image/jpeg";
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.Downloads.DISPLAY_NAME, name);
                    cv.put(MediaStore.Downloads.MIME_TYPE, mime);
                    cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/WPgram");
                    Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                    if (uri != null) {
                        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                            if (out != null) {
                                if (isVid) {
                                    try (FileInputStream in = new FileInputStream(videoLocalPath)) {
                                        byte[] buf = new byte[16384];
                                        int n;
                                        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                                    }
                                } else {
                                    loadedBitmap.compress(Bitmap.CompressFormat.JPEG, 95, out);
                                }
                                ok = true;
                            }
                        }
                    }
                } else {
                    File dlDir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "WPgram");
                    if (!dlDir.exists()) dlDir.mkdirs();
                    File dst = new File(dlDir, name);
                    try (FileOutputStream out = new FileOutputStream(dst)) {
                        if (isVid) {
                            try (FileInputStream in = new FileInputStream(videoLocalPath)) {
                                byte[] buf = new byte[16384];
                                int n;
                                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                            }
                        } else {
                            loadedBitmap.compress(Bitmap.CompressFormat.JPEG, 95, out);
                        }
                    }
                    ok = true;
                }
            } catch (Exception ignored) {}
            final boolean res = ok;
            runOnUiThread(() -> Toast.makeText(this, res ? (Strings.isEn(this) ? "Saved to Downloads/WPgram" : "Сохранено в Downloads/WPgram") : (Strings.isEn(this) ? "Save error" : "Ошибка сохранения"), Toast.LENGTH_SHORT).show());
        }).start();
    }

    private void downloadVideoFile(final String url, final int loadIdx) {
        loader.setVisibility(View.VISIBLE);
        statusTv.setVisibility(View.GONE);
        int tdFid = 0;
        if (url != null && url.contains("file_id=td_")) {
            try {
                String sub = url.substring(url.indexOf("file_id=td_") + "file_id=td_".length());
                int amp = sub.indexOf('&');
                if (amp >= 0) sub = sub.substring(0, amp);
                tdFid = Integer.parseInt(sub.trim());
            } catch (Exception ignored) {}
        }
        final int finalFid = tdFid;
        com.metrogram.app.net.TdLibEngine td = com.metrogram.app.net.TdLibEngine.getIfCreated();
        if (finalFid > 0 && td != null) {
            new Thread(() -> {
                File f = td.downloadTdFile(finalFid, null);
                runOnUiThread(() -> {
                    if (isFinishing() || galleryIndex != loadIdx) return;
                    if (f != null && f.exists() && f.length() > 0) {
                        loader.setVisibility(View.GONE);
                        videoLocalPath = f.getAbsolutePath();
                        if (!isSecret) ThemeManager.saveMediaToGalleryIfNeeded(this, chatType, url, f, null, true);
                        tryStartVideo();
                    } else {
                        ApiClient.downloadToCache(this, url, ".mp4", file -> {
                            if (isFinishing() || galleryIndex != loadIdx) return;
                            loader.setVisibility(View.GONE);
                            if (file != null) {
                                videoLocalPath = file.getAbsolutePath();
                                if (!isSecret) ThemeManager.saveMediaToGalleryIfNeeded(this, chatType, url, file, null, true);
                                tryStartVideo();
                            } else {
                                statusTv.setText(Strings.isEn(this) ? "Failed to load video" : "Не удалось загрузить видео");
                                statusTv.setVisibility(View.VISIBLE);
                            }
                        });
                    }
                });
            }).start();
            return;
        }
        ApiClient.downloadToCache(this, url, ".mp4", file -> {
            if (isFinishing() || galleryIndex != loadIdx) return;
            loader.setVisibility(View.GONE);
            if (file != null) {
                videoLocalPath = file.getAbsolutePath();
                if (!isSecret) ThemeManager.saveMediaToGalleryIfNeeded(this, chatType, url, file, null, true);
                tryStartVideo();
            } else {
                statusTv.setText(Strings.isEn(this) ? "Failed to load video" : "Не удалось загрузить видео");
                statusTv.setVisibility(View.VISIBLE);
            }
        });
    }

    private void tryStartVideo() {
        if (videoLocalPath == null || readySurface == null) return;
        releasePlayer();
        prepared = false;
        try {
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioStreamType(android.media.AudioManager.STREAM_MUSIC);
            File vf = new File(videoLocalPath);
            activeFis = new FileInputStream(vf);
            mp.setDataSource(activeFis.getFD(), 0, vf.length());
            mp.setSurface(new Surface(readySurface));
            mp.setOnVideoSizeChangedListener((m, vw, vh) -> adjustAspect(vw, vh));
            mp.setOnPreparedListener(m -> {
                prepared = true;
                adjustAspect(m.getVideoWidth(), m.getVideoHeight());
                m.start();
                if (playPauseTv != null) playPauseTv.setText("❚❚");
                handler.post(tickTask);
            });
            mp.setOnCompletionListener(m -> {
                if (playPauseTv != null) playPauseTv.setText("▶");
            });
            mp.setOnErrorListener((m, what, extra) -> {
                if (photoUrl != null && !photoUrl.isEmpty() && !retriedHttp) {
                    retriedHttp = true;
                    tryHttpStream();
                } else {
                    statusTv.setText((Strings.isEn(this) ? "Playback error (" : "Ошибка воспроизведения (") + what + ", " + extra + ")");
                    statusTv.setVisibility(View.VISIBLE);
                }
                return true;
            });
            mp.prepareAsync();
            mediaPlayer = mp;
        } catch (Exception ex) {
            statusTv.setText((Strings.isEn(this) ? "Failed to open video" : "Не удалось открыть видео"));
            statusTv.setVisibility(View.VISIBLE);
        }
    }

    private void adjustAspect(int vw, int vh) {
        if (textureView == null || vw <= 0 || vh <= 0) return;
        int tw = textureView.getWidth();
        int th = textureView.getHeight();
        if (tw <= 0 || th <= 0) return;
        float videoRatio = (float) vw / vh;
        float viewRatio = (float) tw / th;
        float sx = 1f, sy = 1f;
        if (videoRatio > viewRatio) sy = viewRatio / videoRatio;
        else sx = videoRatio / viewRatio;
        Matrix m = new Matrix();
        m.setScale(sx, sy, tw / 2f, th / 2f);
        textureView.setTransform(m);
    }

    private void tryHttpStream() {
        if (photoUrl == null || readySurface == null) return;
        releasePlayer();
        prepared = false;
        try {
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioStreamType(android.media.AudioManager.STREAM_MUSIC);
            mp.setDataSource(ApiClient.getServerUrl(this) + photoUrl);
            mp.setSurface(new Surface(readySurface));
            mp.setOnVideoSizeChangedListener((m, vw, vh) -> adjustAspect(vw, vh));
            mp.setOnPreparedListener(m -> {
                prepared = true;
                loader.setVisibility(View.GONE);
                adjustAspect(m.getVideoWidth(), m.getVideoHeight());
                m.start();
                if (playPauseTv != null) playPauseTv.setText("❚❚");
                handler.post(tickTask);
            });
            mp.setOnErrorListener((m, what, extra) -> {
                if (wantHttpStream && photoUrl != null) {
                    wantHttpStream = false;
                    downloadVideoFile(photoUrl, galleryIndex);
                } else {
                    loader.setVisibility(View.GONE);
                    statusTv.setText((Strings.isEn(this) ? "Video error (" : "Ошибка видео (") + what + "/" + extra + ")");
                    statusTv.setVisibility(View.VISIBLE);
                }
                return true;
            });
            mp.prepareAsync();
            mediaPlayer = mp;
        } catch (Exception ex) {
            statusTv.setText((Strings.isEn(this) ? "Failed to open video" : "Не удалось открыть видео"));
            statusTv.setVisibility(View.VISIBLE);
        }
    }

    private void releasePlayer() {
        handler.removeCallbacks(tickTask);
        prepared = false;
        if (mediaPlayer != null) {
            try { mediaPlayer.stop(); } catch (Exception ignored) {}
            try { mediaPlayer.release(); } catch (Exception ignored) {}
            mediaPlayer = null;
        }
        if (activeFis != null) {
            try { activeFis.close(); } catch (Exception ignored) {}
            activeFis = null;
        }
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture surface, int width, int height) {
        readySurface = surface;
        if (mediaPlayer == null && "video".equals(kind)) {
            if (videoLocalPath != null) tryStartVideo();
            else if (wantHttpStream) tryHttpStream();
        }
    }

    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int width, int height) {}
    @Override public void onSurfaceTextureUpdated(SurfaceTexture surface) {}

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) {
        readySurface = null;
        releasePlayer();
        return true;
    }

    @Override
    protected void onDestroy() {
        releasePlayer();
        super.onDestroy();
    }

    private static String fmt(int sec) {
        return (sec / 60) + ":" + (sec % 60 < 10 ? "0" : "") + (sec % 60);
    }

    private interface SwipeHost {
        boolean canSwipe(int dir);
        void onDrag(float dx);
        void onRelease(float dx, float vx);
    }

    // Pinch-to-zoom + Pan + Double-tap + Single-tap + Smooth horizontal gallery drag ImageView
    private static class ZoomImageView extends ImageView {
        private final Matrix matrix = new Matrix();
        private float scale = 1f;
        private float minScale = 1f;
        private final PointF last = new PointF();
        private float downRawX = 0f, downRawY = 0f, lastFlingVx = 0f;
        private boolean dragging = false;
        private boolean swipingGallery = false;
        private final int touchSlop;
        private final ScaleGestureDetector scaleDet;
        private final GestureDetector gestDet;
        private final SwipeHost swipeHost;
        private Bitmap bmpRef;

        ZoomImageView(Context ctx, final Runnable onSingleTap, final SwipeHost swipeHost) {
            super(ctx);
            this.swipeHost = swipeHost;
            this.touchSlop = ViewConfiguration.get(ctx).getScaledTouchSlop();
            setScaleType(ScaleType.MATRIX);
            scaleDet = new ScaleGestureDetector(ctx, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                @Override
                public boolean onScale(ScaleGestureDetector d) {
                    float f = d.getScaleFactor();
                    float next = Math.max(minScale, Math.min(minScale * 5f, scale * f));
                    float realF = next / scale;
                    scale = next;
                    matrix.postScale(realF, realF, d.getFocusX(), d.getFocusY());
                    setImageMatrix(matrix);
                    return true;
                }
            });
            gestDet = new GestureDetector(ctx, new GestureDetector.SimpleOnGestureListener() {
                @Override public boolean onSingleTapConfirmed(MotionEvent e) {
                    onSingleTap.run();
                    return true;
                }
                @Override public boolean onDoubleTap(MotionEvent e) {
                    if (scale > minScale * 1.3f) {
                        fitToScreen();
                    } else {
                        float target = minScale * 2.5f;
                        float f = target / scale;
                        scale = target;
                        matrix.postScale(f, f, e.getX(), e.getY());
                        setImageMatrix(matrix);
                    }
                    return true;
                }
                @Override public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                    lastFlingVx = vx;
                    return false;
                }
            });
        }

        @Override
        public void setImageBitmap(Bitmap bm) {
            super.setImageBitmap(bm);
            bmpRef = bm;
            post(this::fitToScreen);
        }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            super.onSizeChanged(w, h, ow, oh);
            fitToScreen();
        }

        private void fitToScreen() {
            if (bmpRef == null || getWidth() <= 0 || getHeight() <= 0) return;
            float vw = getWidth(), vh = getHeight();
            float bw = bmpRef.getWidth(), bh = bmpRef.getHeight();
            minScale = Math.min(vw / bw, vh / bh);
            scale = minScale;
            matrix.reset();
            matrix.postScale(scale, scale);
            matrix.postTranslate((vw - bw * scale) / 2f, (vh - bh * scale) / 2f);
            setImageMatrix(matrix);
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            scaleDet.onTouchEvent(ev);
            gestDet.onTouchEvent(ev);
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    last.set(ev.getX(), ev.getY());
                    downRawX = ev.getRawX();
                    downRawY = ev.getRawY();
                    lastFlingVx = 0f;
                    dragging = true;
                    swipingGallery = false;
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (ev.getPointerCount() > 1 || scaleDet.isInProgress()) {
                        if (swipingGallery && swipeHost != null) swipeHost.onDrag(0f);
                        swipingGallery = false;
                        break;
                    }
                    if (dragging && scale > minScale * 1.05f) {
                        matrix.postTranslate(ev.getX() - last.x, ev.getY() - last.y);
                        setImageMatrix(matrix);
                    } else if (dragging && swipeHost != null && scale <= minScale * 1.05f) {
                        float dx = ev.getRawX() - downRawX;
                        float dy = ev.getRawY() - downRawY;
                        if (!swipingGallery && Math.abs(dx) > touchSlop && Math.abs(dx) > Math.abs(dy) * 1.15f) {
                            swipingGallery = true;
                        }
                        if (swipingGallery) {
                            swipeHost.onDrag(dx);
                        }
                    }
                    last.set(ev.getX(), ev.getY());
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    if (swipingGallery && swipeHost != null) {
                        swipingGallery = false;
                        swipeHost.onRelease(ev.getRawX() - downRawX, lastFlingVx);
                    }
                    break;
            }
            return true;
        }
    }
}
