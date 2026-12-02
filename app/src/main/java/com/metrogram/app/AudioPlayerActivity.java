package com.metrogram.app;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.RelativeLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import com.metrogram.app.ui.MetroCircleButton;
import com.metrogram.app.ui.MetroGlyphView;
import com.metrogram.app.util.MetroAudioManager;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.ThemeManager;
import java.util.ArrayList;
import java.util.List;

public class AudioPlayerActivity extends Activity implements MetroAudioManager.Listener {
    private TextView headerTitleTv, titleTv, artistTv, curTimeTv, totalTimeTv, queueCountTv;
    private SeekBar seekBar;
    private MetroCircleButton btnPlayPause, btnMenu;
    private LinearLayout playerBox, queueBox;
    private ListView queueListView;
    private QueueAdapter queueAdapter;
    private final List<MetroAudioManager.Track> queueItems = new ArrayList<>();
    private boolean showQueue = false;
    private boolean seeking = false;

    private float swSx, swSy, swLastDx;
    private boolean swActive = false;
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
    public boolean dispatchTouchEvent(android.view.MotionEvent ev) {
        View content = swipeRootView != null ? swipeRootView : findViewById(android.R.id.content);
        int sw = getResources().getDisplayMetrics().widthPixels;
        switch (ev.getActionMasked()) {
            case android.view.MotionEvent.ACTION_DOWN:
                swSx = ev.getRawX();
                swSy = ev.getRawY();
                swLastDx = 0;
                swActive = false;
                break;
            case android.view.MotionEvent.ACTION_MOVE:
                float dx = ev.getRawX() - swSx;
                float dy = Math.abs(ev.getRawY() - swSy);
                if (!swActive && dx > ThemeManager.dp(this, 22) && dx > dy * 1.5f) {
                    swActive = true;
                    android.view.MotionEvent cancel = android.view.MotionEvent.obtain(ev);
                    cancel.setAction(android.view.MotionEvent.ACTION_CANCEL);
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
            case android.view.MotionEvent.ACTION_UP:
            case android.view.MotionEvent.ACTION_CANCEL:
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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.applyWindowBars(this);

        RelativeLayout root = new RelativeLayout(this);
        root.setBackgroundColor(ThemeManager.bgColor(this));

        // 1. Верхняя панель
        RelativeLayout topBar = new RelativeLayout(this);
        topBar.setId(ThemeManager.genId());
        topBar.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 8), ThemeManager.dp(this, 12), ThemeManager.dp(this, 8));

        MetroCircleButton btnBack = new MetroCircleButton(this, MetroCircleButton.IconType.BACK);
        btnBack.setId(ThemeManager.genId());
        btnBack.setOnClickListener(v -> finish());
        RelativeLayout.LayoutParams bklp = new RelativeLayout.LayoutParams(ThemeManager.dp(this, 32), ThemeManager.dp(this, 32));
        bklp.addRule(RelativeLayout.CENTER_VERTICAL);
        bklp.rightMargin = ThemeManager.dp(this, 12);
        topBar.addView(btnBack, bklp);

        btnMenu = new MetroCircleButton(this, MetroCircleButton.IconType.MENU);
        btnMenu.setId(ThemeManager.genId());
        btnMenu.setOnClickListener(v -> toggleQueueView());
        RelativeLayout.LayoutParams mnLp = new RelativeLayout.LayoutParams(ThemeManager.dp(this, 32), ThemeManager.dp(this, 32));
        mnLp.addRule(RelativeLayout.ALIGN_PARENT_RIGHT);
        mnLp.addRule(RelativeLayout.CENTER_VERTICAL);
        topBar.addView(btnMenu, mnLp);

        headerTitleTv = new TextView(this);
        headerTitleTv.setText(Strings.get(this, "player"));
        headerTitleTv.setTextSize(17);
        headerTitleTv.setTypeface(Typeface.DEFAULT_BOLD);
        headerTitleTv.setTextColor(ThemeManager.textColor(this));
        RelativeLayout.LayoutParams htlp = new RelativeLayout.LayoutParams(-1, -2);
        htlp.addRule(RelativeLayout.RIGHT_OF, btnBack.getId());
        htlp.addRule(RelativeLayout.LEFT_OF, btnMenu.getId());
        htlp.addRule(RelativeLayout.CENTER_VERTICAL);
        topBar.addView(headerTitleTv, htlp);

        RelativeLayout.LayoutParams tplp = new RelativeLayout.LayoutParams(-1, ThemeManager.dp(this, 48));
        tplp.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        root.addView(topBar, tplp);

        // 2. Экран плеера
        playerBox = new LinearLayout(this);
        playerBox.setOrientation(LinearLayout.VERTICAL);
        playerBox.setGravity(Gravity.CENTER_HORIZONTAL);
        int p = ThemeManager.dp(this, 24);
        playerBox.setPadding(p, ThemeManager.dp(this, 24), p, p);

        LinearLayout coverTile = new LinearLayout(this);
        coverTile.setGravity(Gravity.CENTER);
        coverTile.setBackgroundColor(ThemeManager.getAccentColor(this));
        TextView noteGlyph = new TextView(this);
        noteGlyph.setText("♫");
        noteGlyph.setTextSize(72);
        noteGlyph.setTextColor(0xFFFFFFFF);
        coverTile.addView(noteGlyph);
        int covSz = ThemeManager.dp(this, 190);
        LinearLayout.LayoutParams cvlp = new LinearLayout.LayoutParams(covSz, covSz);
        cvlp.topMargin = ThemeManager.dp(this, 16);
        cvlp.bottomMargin = ThemeManager.dp(this, 28);
        playerBox.addView(coverTile, cvlp);

        titleTv = new TextView(this);
        titleTv.setTextSize(22);
        titleTv.setTypeface(Typeface.create("sans-serif-light", Typeface.BOLD));
        titleTv.setTextColor(ThemeManager.textColor(this));
        titleTv.setGravity(Gravity.CENTER);
        titleTv.setMaxLines(2);
        titleTv.setEllipsize(TextUtils.TruncateAt.END);
        playerBox.addView(titleTv, new LinearLayout.LayoutParams(-1, -2));

        artistTv = new TextView(this);
        artistTv.setTextSize(15);
        artistTv.setTextColor(ThemeManager.getAccentColor(this));
        artistTv.setGravity(Gravity.CENTER);
        artistTv.setSingleLine(true);
        artistTv.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams artLp = new LinearLayout.LayoutParams(-1, -2);
        artLp.topMargin = ThemeManager.dp(this, 6);
        artLp.bottomMargin = ThemeManager.dp(this, 28);
        playerBox.addView(artistTv, artLp);

        seekBar = new SeekBar(this);
        int acc = ThemeManager.getAccentColor(this);
        seekBar.getProgressDrawable().setColorFilter(acc, PorterDuff.Mode.SRC_IN);
        seekBar.getThumb().setColorFilter(acc, PorterDuff.Mode.SRC_IN);
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser) {
                    curTimeTv.setText(MetroAudioManager.fmtSec(progress / 1000));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { seeking = true; }
            @Override public void onStopTrackingTouch(SeekBar sb) {
                seeking = false;
                MetroAudioManager.seekTo(AudioPlayerActivity.this, sb.getProgress());
            }
        });
        playerBox.addView(seekBar, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout timeRow = new LinearLayout(this);
        timeRow.setOrientation(LinearLayout.HORIZONTAL);
        curTimeTv = new TextView(this);
        curTimeTv.setTextSize(12);
        curTimeTv.setTextColor(ThemeManager.subTextColor(this));
        totalTimeTv = new TextView(this);
        totalTimeTv.setTextSize(12);
        totalTimeTv.setTextColor(ThemeManager.subTextColor(this));
        totalTimeTv.setGravity(Gravity.END);
        timeRow.addView(curTimeTv, new LinearLayout.LayoutParams(0, -2, 1f));
        timeRow.addView(totalTimeTv, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(-1, -2);
        trLp.topMargin = ThemeManager.dp(this, 4);
        trLp.bottomMargin = ThemeManager.dp(this, 26);
        playerBox.addView(timeRow, trLp);

        LinearLayout ctrlRow = new LinearLayout(this);
        ctrlRow.setOrientation(LinearLayout.HORIZONTAL);
        ctrlRow.setGravity(Gravity.CENTER);

        MetroCircleButton btnPrev = new MetroCircleButton(this, MetroCircleButton.IconType.PREV);
        btnPrev.setOnClickListener(v -> MetroAudioManager.prev(this));
        int smSz = ThemeManager.dp(this, 46);
        LinearLayout.LayoutParams prLp = new LinearLayout.LayoutParams(smSz, smSz);
        prLp.rightMargin = ThemeManager.dp(this, 24);
        ctrlRow.addView(btnPrev, prLp);

        btnPlayPause = new MetroCircleButton(this, MetroCircleButton.IconType.PLAY);
        btnPlayPause.setOnClickListener(v -> MetroAudioManager.togglePlayPause(this));
        int lgSz = ThemeManager.dp(this, 62);
        ctrlRow.addView(btnPlayPause, new LinearLayout.LayoutParams(lgSz, lgSz));

        MetroCircleButton btnNext = new MetroCircleButton(this, MetroCircleButton.IconType.NEXT);
        btnNext.setOnClickListener(v -> MetroAudioManager.next(this));
        LinearLayout.LayoutParams nxLp = new LinearLayout.LayoutParams(smSz, smSz);
        nxLp.leftMargin = ThemeManager.dp(this, 24);
        ctrlRow.addView(btnNext, nxLp);

        playerBox.addView(ctrlRow, new LinearLayout.LayoutParams(-1, -2));

        RelativeLayout.LayoutParams pxlp = new RelativeLayout.LayoutParams(-1, -1);
        pxlp.addRule(RelativeLayout.BELOW, topBar.getId());
        root.addView(playerBox, pxlp);

        // 3. Экран очереди треков (открывается кнопкой три полоски справа сверху)
        queueBox = new LinearLayout(this);
        queueBox.setOrientation(LinearLayout.VERTICAL);
        queueBox.setVisibility(View.GONE);
        queueBox.setPadding(ThemeManager.dp(this, 16), ThemeManager.dp(this, 6), ThemeManager.dp(this, 16), ThemeManager.dp(this, 12));

        queueCountTv = new TextView(this);
        queueCountTv.setTextSize(13);
        queueCountTv.setTextColor(ThemeManager.getAccentColor(this));
        queueCountTv.setPadding(0, 0, 0, ThemeManager.dp(this, 8));
        queueBox.addView(queueCountTv);

        queueListView = new ListView(this);
        queueListView.setDivider(null);
        queueListView.setDividerHeight(0);
        queueListView.setCacheColorHint(Color.TRANSPARENT);
        queueListView.setSelector(android.R.color.transparent);
        queueAdapter = new QueueAdapter();
        queueListView.setAdapter(queueAdapter);
        queueListView.setOnItemClickListener((parent, view, pos, id) -> {
            MetroAudioManager.playIndex(this, pos);
            toggleQueueView();
        });
        queueBox.addView(queueListView, new LinearLayout.LayoutParams(-1, 0, 1f));

        RelativeLayout.LayoutParams qxlp = new RelativeLayout.LayoutParams(-1, -1);
        qxlp.addRule(RelativeLayout.BELOW, topBar.getId());
        root.addView(queueBox, qxlp);

        setContentView(wrapWithSwipeBackdrop(root));
        MetroAudioManager.addListener(this);
        syncUi();
    }

    private void toggleQueueView() {
        showQueue = !showQueue;
        playerBox.setVisibility(showQueue ? View.GONE : View.VISIBLE);
        queueBox.setVisibility(showQueue ? View.VISIBLE : View.GONE);
        headerTitleTv.setText(Strings.get(this, showQueue ? "track_queue" : "player"));
        btnMenu.setIcon(showQueue ? MetroCircleButton.IconType.CLOSE : MetroCircleButton.IconType.MENU);
        if (showQueue) syncUi();
    }

    @Override
    protected void onDestroy() {
        if (isFinishing() && !backdropPopped) { backdropPopped = true; ThemeManager.popBackdrop(); }
        MetroAudioManager.removeListener(this);
        super.onDestroy();
    }

    @Override
    public void onAudioStateChanged() {
        syncUi();
    }

    private void syncUi() {
        MetroAudioManager.Track tr = MetroAudioManager.getCurrentTrack();
        if (tr == null && !MetroAudioManager.hasActiveTrack()) {
            titleTv.setText(Strings.get(this, "nothing_playing"));
            artistTv.setText("");
            btnPlayPause.setIcon(MetroCircleButton.IconType.PLAY);
            curTimeTv.setText("0:00");
            totalTimeTv.setText("0:00");
            seekBar.setProgress(0);
        } else if (tr != null) {
            titleTv.setText(tr.title);
            artistTv.setText(tr.artist.isEmpty() ? "WPgram" : tr.artist);
            btnPlayPause.setIcon(MetroAudioManager.isPlaying()
                ? MetroCircleButton.IconType.PAUSE
                : MetroCircleButton.IconType.PLAY);
            if (MetroAudioManager.isLoading()) {
                curTimeTv.setText(Strings.get(this, "loading"));
                totalTimeTv.setText("");
            } else {
                int posMs = MetroAudioManager.getCurrentPositionMs();
                int durMs = Math.max(1, MetroAudioManager.getDurationMs());
                seekBar.setMax(durMs);
                if (!seeking) seekBar.setProgress(posMs);
                curTimeTv.setText(MetroAudioManager.fmtSec(posMs / 1000));
                totalTimeTv.setText(MetroAudioManager.fmtSec(durMs / 1000));
            }
        }
        queueItems.clear();
        queueItems.addAll(MetroAudioManager.getQueue());
        queueCountTv.setText(Strings.get(this, "tracks_in_queue") + queueItems.size());
        queueAdapter.notifyDataSetChanged();
    }

    private class QueueAdapter extends BaseAdapter {
        @Override public int getCount() { return queueItems.size(); }
        @Override public Object getItem(int p) { return queueItems.get(p); }
        @Override public long getItemId(int p) { return p; }

        @Override
        public View getView(int pos, View cv, ViewGroup parent) {
            LinearLayout row = new LinearLayout(AudioPlayerActivity.this);
            row.setOrientation(LinearLayout.VERTICAL);
            LinearLayout inner = new LinearLayout(AudioPlayerActivity.this);
            inner.setOrientation(LinearLayout.HORIZONTAL);
            inner.setGravity(Gravity.CENTER_VERTICAL);
            inner.setPadding(ThemeManager.dp(AudioPlayerActivity.this, 4), ThemeManager.dp(AudioPlayerActivity.this, 10),
                ThemeManager.dp(AudioPlayerActivity.this, 4), ThemeManager.dp(AudioPlayerActivity.this, 10));

            boolean active = (pos == MetroAudioManager.getCurrentIndex());
            int acc = ThemeManager.getAccentColor(AudioPlayerActivity.this);

            TextView idxTv = new TextView(AudioPlayerActivity.this);
            idxTv.setText(active ? (MetroAudioManager.isPlaying() ? "▶" : "❚❚") : String.valueOf(pos + 1));
            idxTv.setTextSize(14);
            idxTv.setTypeface(Typeface.DEFAULT_BOLD);
            idxTv.setTextColor(active ? acc : ThemeManager.subTextColor(AudioPlayerActivity.this));
            idxTv.setGravity(Gravity.CENTER);
            inner.addView(idxTv, new LinearLayout.LayoutParams(ThemeManager.dp(AudioPlayerActivity.this, 30), -2));

            LinearLayout col = new LinearLayout(AudioPlayerActivity.this);
            col.setOrientation(LinearLayout.VERTICAL);
            MetroAudioManager.Track t = queueItems.get(pos);
            TextView t1 = new TextView(AudioPlayerActivity.this);
            t1.setText(t.title);
            t1.setTextSize(15);
            t1.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            t1.setTextColor(active ? acc : ThemeManager.textColor(AudioPlayerActivity.this));
            t1.setSingleLine(true);
            t1.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(t1);

            if (!t.artist.isEmpty()) {
                TextView t2 = new TextView(AudioPlayerActivity.this);
                t2.setText(t.artist);
                t2.setTextSize(12);
                t2.setTextColor(ThemeManager.subTextColor(AudioPlayerActivity.this));
                t2.setSingleLine(true);
                t2.setEllipsize(TextUtils.TruncateAt.END);
                col.addView(t2);
            }
            inner.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
            row.addView(inner);

            View div = new View(AudioPlayerActivity.this);
            div.setBackgroundColor(ThemeManager.borderColor(AudioPlayerActivity.this));
            row.addView(div, new LinearLayout.LayoutParams(-1, 1));
            return row;
        }
    }
}
