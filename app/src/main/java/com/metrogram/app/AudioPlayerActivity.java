package com.metrogram.app;

import com.metrogram.app.ui.SwipeBackActivity;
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

public class AudioPlayerActivity extends SwipeBackActivity implements MetroAudioManager.Listener {
    private TextView headerTitleTv, titleTv, artistTv, curTimeTv, totalTimeTv, queueCountTv;
    private SeekBar seekBar;
    private MetroCircleButton btnPlayPause, btnMenu;
    private LinearLayout playerBox, queueBox;
    private ListView queueListView;
    private QueueAdapter queueAdapter;
    private final List<MetroAudioManager.Track> queueItems = new ArrayList<>();
    private boolean showQueue = false;
    private boolean seeking = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.applyWindowBars(this);

        RelativeLayout root = new RelativeLayout(this);
        root.setBackgroundColor(ThemeManager.bgColor(this));

        LinearLayout top = new LinearLayout(this);
        top.setId(ThemeManager.genId());
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 8), ThemeManager.dp(this, 12), ThemeManager.dp(this, 8));

        MetroCircleButton back = new MetroCircleButton(this, MetroCircleButton.IconType.BACK);
        back.setOnClickListener(v -> finish());
        top.addView(back, new LinearLayout.LayoutParams(ThemeManager.dp(this, 34), ThemeManager.dp(this, 34)));

        headerTitleTv = new TextView(this);
        headerTitleTv.setText(Strings.get(this, "player").toUpperCase());
        headerTitleTv.setTextSize(ThemeManager.sp(this, 17));
        headerTitleTv.setTextColor(ThemeManager.textColor(this));
        headerTitleTv.setPadding(ThemeManager.dp(this, 12), 0, 0, 0);
        top.addView(headerTitleTv, new LinearLayout.LayoutParams(0, -2, 1f));

        btnMenu = new MetroCircleButton(this, MetroCircleButton.IconType.MENU);
        btnMenu.setOnClickListener(v -> {
            showQueue = !showQueue;
            playerBox.setVisibility(showQueue ? View.GONE : View.VISIBLE);
            queueBox.setVisibility(showQueue ? View.VISIBLE : View.GONE);
        });
        top.addView(btnMenu, new LinearLayout.LayoutParams(ThemeManager.dp(this, 34), ThemeManager.dp(this, 34)));

        RelativeLayout.LayoutParams tlp = new RelativeLayout.LayoutParams(-1, -2);
        tlp.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        root.addView(top, tlp);

        playerBox = new LinearLayout(this);
        playerBox.setOrientation(LinearLayout.VERTICAL);
        playerBox.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = ThemeManager.dp(this, 24);
        playerBox.setPadding(pad, ThemeManager.dp(this, 28), pad, pad);

        LinearLayout coverTile = new LinearLayout(this);
        coverTile.setGravity(Gravity.CENTER);
        coverTile.setBackgroundColor(ThemeManager.getAccentColor(this));
        int cSz = ThemeManager.dp(this, 180);
        MetroGlyphView glyph = new MetroGlyphView(this, MetroGlyphView.Glyph.NOTE, 0xFFFFFFFF, 3.0f);
        coverTile.addView(glyph, new LinearLayout.LayoutParams(ThemeManager.dp(this, 64), ThemeManager.dp(this, 64)));
        LinearLayout.LayoutParams ctlp = new LinearLayout.LayoutParams(cSz, cSz);
        ctlp.bottomMargin = ThemeManager.dp(this, 26);
        playerBox.addView(coverTile, ctlp);

        titleTv = new TextView(this);
        titleTv.setTextSize(ThemeManager.sp(this, 22));
        titleTv.setTypeface(ThemeManager.lightTypeface());
        titleTv.setTextColor(ThemeManager.textColor(this));
        titleTv.setGravity(Gravity.CENTER);
        titleTv.setMaxLines(2);
        titleTv.setEllipsize(TextUtils.TruncateAt.END);
        playerBox.addView(titleTv, new LinearLayout.LayoutParams(-1, -2));

        artistTv = new TextView(this);
        artistTv.setTextSize(ThemeManager.sp(this, 14));
        artistTv.setTextColor(ThemeManager.getAccentColor(this));
        artistTv.setGravity(Gravity.CENTER);
        artistTv.setSingleLine(true);
        artistTv.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams arlp = new LinearLayout.LayoutParams(-1, -2);
        arlp.topMargin = ThemeManager.dp(this, 4);
        arlp.bottomMargin = ThemeManager.dp(this, 22);
        playerBox.addView(artistTv, arlp);

        seekBar = new SeekBar(this);
        try {
            int acc = ThemeManager.getAccentColor(this);
            seekBar.getProgressDrawable().setColorFilter(acc, PorterDuff.Mode.SRC_IN);
            seekBar.getThumb().setColorFilter(acc, PorterDuff.Mode.SRC_IN);
        } catch (Exception ignored) {}
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser) curTimeTv.setText(MetroAudioManager.fmtSec(progress / 1000));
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
        curTimeTv.setTextSize(ThemeManager.sp(this, 12));
        curTimeTv.setTextColor(ThemeManager.subTextColor(this));
        totalTimeTv = new TextView(this);
        totalTimeTv.setTextSize(ThemeManager.sp(this, 12));
        totalTimeTv.setTextColor(ThemeManager.subTextColor(this));
        totalTimeTv.setGravity(Gravity.END);
        timeRow.addView(curTimeTv, new LinearLayout.LayoutParams(0, -2, 1f));
        timeRow.addView(totalTimeTv, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout.LayoutParams trlp = new LinearLayout.LayoutParams(-1, -2);
        trlp.bottomMargin = ThemeManager.dp(this, 24);
        playerBox.addView(timeRow, trlp);

        LinearLayout ctrlRow = new LinearLayout(this);
        ctrlRow.setOrientation(LinearLayout.HORIZONTAL);
        ctrlRow.setGravity(Gravity.CENTER);
        int bSz = ThemeManager.dp(this, 44);
        MetroCircleButton btnPrev = new MetroCircleButton(this, MetroCircleButton.IconType.PREV);
        btnPrev.setOnClickListener(v -> MetroAudioManager.prev(this));
        btnPlayPause = new MetroCircleButton(this, MetroCircleButton.IconType.PLAY);
        btnPlayPause.setOnClickListener(v -> MetroAudioManager.togglePlayPause(this));
        MetroCircleButton btnNext = new MetroCircleButton(this, MetroCircleButton.IconType.NEXT);
        btnNext.setOnClickListener(v -> MetroAudioManager.next(this));

        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(bSz, bSz);
        pLp.rightMargin = ThemeManager.dp(this, 24);
        ctrlRow.addView(btnPrev, pLp);
        LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(ThemeManager.dp(this, 54), ThemeManager.dp(this, 54));
        mLp.rightMargin = ThemeManager.dp(this, 24);
        ctrlRow.addView(btnPlayPause, mLp);
        ctrlRow.addView(btnNext, new LinearLayout.LayoutParams(bSz, bSz));
        playerBox.addView(ctrlRow);

        queueBox = new LinearLayout(this);
        queueBox.setOrientation(LinearLayout.VERTICAL);
        queueBox.setVisibility(View.GONE);
        queueBox.setPadding(ThemeManager.dp(this, 16), ThemeManager.dp(this, 8), ThemeManager.dp(this, 16), ThemeManager.dp(this, 16));

        queueCountTv = new TextView(this);
        queueCountTv.setTextSize(ThemeManager.sp(this, 13));
        queueCountTv.setTextColor(ThemeManager.getAccentColor(this));
        queueCountTv.setPadding(0, 0, 0, ThemeManager.dp(this, 8));
        queueBox.addView(queueCountTv);

        queueListView = new ListView(this);
        queueListView.setDivider(null);
        queueListView.setDividerHeight(0);
        queueAdapter = new QueueAdapter();
        queueListView.setAdapter(queueAdapter);
        queueListView.setOnItemClickListener((av, v, pos, id) -> {
            MetroAudioManager.playIndex(this, pos);
            showQueue = false;
            playerBox.setVisibility(View.VISIBLE);
            queueBox.setVisibility(View.GONE);
        });
        queueBox.addView(queueListView, new LinearLayout.LayoutParams(-1, 0, 1f));

        RelativeLayout.LayoutParams bodyLp = new RelativeLayout.LayoutParams(-1, -1);
        bodyLp.addRule(RelativeLayout.BELOW, top.getId());
        root.addView(playerBox, bodyLp);
        root.addView(queueBox, bodyLp);

        setContentView(root);
        MetroAudioManager.addListener(this);
        syncUi();
    }

    @Override
    protected void onDestroy() {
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
