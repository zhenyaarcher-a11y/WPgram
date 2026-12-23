package com.metrogram.app;

import com.metrogram.app.util.Strings;
import com.metrogram.app.ui.SwipeBackActivity;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.ThumbnailUtils;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.ui.MetroCircleButton;
import com.metrogram.app.ui.MetroGlyphView;
import com.metrogram.app.ui.MetroPivotView;
import com.metrogram.app.ui.Win10DotsLoaderView;
import com.metrogram.app.util.ThemeManager;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GalleryPickerActivity extends SwipeBackActivity {
    private static class MediaItem {
        String path;
        long dateAdded;
        boolean isVideo;
    }

    private String chatId;
    private final List<MediaItem> allMedia = new ArrayList<>();
    private final List<MediaItem> selected = new ArrayList<>();
    private final android.util.LruCache<String, Bitmap> thumbCache = new android.util.LruCache<String, Bitmap>(android.os.Build.VERSION.SDK_INT <= 22 ? 2048 : 6144) {
        @Override protected int sizeOf(String k, Bitmap v) { return Math.max(1, v.getByteCount() / 1024); }
    };
    private final ExecutorService thumbPool = Executors.newFixedThreadPool(4);

    private RelativeLayout stepGridWrap, stepPreviewWrap;
    private GridView gridView;
    private GridAdapter gridAdapter;
    private TextView selCountHdr, previewCounterTv;
    private android.widget.FrameLayout fabDoneBtn;
    private MetroPivotView previewPager;
    private EditText captionInput;
    private int selectedTtl = 0;
    private TtlCircleButton ttlBtn;
    private Win10DotsLoaderView loader;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.applyWindowBars(this);
        chatId = getIntent().getStringExtra("cid");

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(ThemeManager.bgColor(this));

        stepGridWrap = buildGridStep();
        stepPreviewWrap = buildPreviewStep();
        stepPreviewWrap.setVisibility(View.GONE);

        root.addView(stepGridWrap, new FrameLayout.LayoutParams(-1, -1));
        root.addView(stepPreviewWrap, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);

        ArrayList<String> prePaths = getIntent().getStringArrayListExtra("pre_paths");
        boolean[] preVids = getIntent().getBooleanArrayExtra("pre_videos");
        if (prePaths != null && !prePaths.isEmpty()) {
            for (int i = 0; i < prePaths.size(); i++) {
                MediaItem mi = new MediaItem();
                mi.path = prePaths.get(i);
                mi.isVideo = preVids != null && i < preVids.length && preVids[i];
                selected.add(mi);
            }
            openPreviewStep();
        } else {
            loadAllMedia();
        }
    }

    private RelativeLayout buildGridStep() {
        RelativeLayout wrap = new RelativeLayout(this);

        LinearLayout top = new LinearLayout(this);
        top.setId(ThemeManager.genId());
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 8), ThemeManager.dp(this, 10), ThemeManager.dp(this, 8));
        MetroCircleButton back = new MetroCircleButton(this, MetroCircleButton.IconType.BACK);
        back.setOnClickListener(v -> finish());
        top.addView(back, new LinearLayout.LayoutParams(ThemeManager.dp(this, 32), ThemeManager.dp(this, 32)));

        selCountHdr = new TextView(this);
        selCountHdr.setText(Strings.get(this, "gallery"));
        selCountHdr.setTextSize(17);
        selCountHdr.setTextColor(ThemeManager.textColor(this));
        selCountHdr.setPadding(ThemeManager.dp(this, 12), 0, 0, 0);
        top.addView(selCountHdr, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView docPickBtn = new TextView(this);
        docPickBtn.setText(Strings.get(this, "file"));
        docPickBtn.setTextSize(13);
        docPickBtn.setTextColor(ThemeManager.getAccentColor(this));
        docPickBtn.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 6), ThemeManager.dp(this, 10), ThemeManager.dp(this, 6));
        docPickBtn.setOnClickListener(v -> {
            setResult(RESULT_FIRST_USER);
            finish();
        });
        top.addView(docPickBtn);

        RelativeLayout.LayoutParams tlp = new RelativeLayout.LayoutParams(-1, ThemeManager.dp(this, 48));
        tlp.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        wrap.addView(top, tlp);

        gridView = new GridView(this);
        gridView.setNumColumns(3);
        gridView.setHorizontalSpacing(ThemeManager.dp(this, 3));
        gridView.setVerticalSpacing(ThemeManager.dp(this, 3));
        gridAdapter = new GridAdapter();
        gridView.setAdapter(gridAdapter);
        gridView.setOnItemClickListener((p, v, pos, id) -> {
            MediaItem mi = allMedia.get(pos);
            if (selected.contains(mi)) selected.remove(mi);
            else selected.add(mi);
            updateGridSelectionUi();
            gridAdapter.notifyDataSetChanged();
        });

        RelativeLayout.LayoutParams glp = new RelativeLayout.LayoutParams(-1, -1);
        glp.addRule(RelativeLayout.BELOW, top.getId());
        wrap.addView(gridView, glp);

        loader = new Win10DotsLoaderView(this);
        RelativeLayout.LayoutParams ldp = new RelativeLayout.LayoutParams(ThemeManager.dp(this, 36), ThemeManager.dp(this, 36));
        ldp.addRule(RelativeLayout.CENTER_IN_PARENT);
        wrap.addView(loader, ldp);

        // Кнопка-галочка справа снизу
        fabDoneBtn = new android.widget.FrameLayout(this);
        fabDoneBtn.setBackgroundColor(ThemeManager.getAccentColor(this));
        MetroGlyphView fabChk = new MetroGlyphView(this, MetroGlyphView.Glyph.CHECK, 0xFFFFFFFF, 2.5f);
        int fcSz = ThemeManager.dp(this, 26);
        fabDoneBtn.addView(fabChk, new android.widget.FrameLayout.LayoutParams(fcSz, fcSz, Gravity.CENTER));
        fabDoneBtn.setVisibility(View.GONE);
        fabDoneBtn.setOnClickListener(v -> openPreviewStep());
        int fSz = ThemeManager.dp(this, 54);
        RelativeLayout.LayoutParams flp = new RelativeLayout.LayoutParams(fSz, fSz);
        flp.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
        flp.addRule(RelativeLayout.ALIGN_PARENT_RIGHT);
        flp.setMargins(0, 0, ThemeManager.dp(this, 18), ThemeManager.dp(this, 18));
        wrap.addView(fabDoneBtn, flp);

        return wrap;
    }

    private RelativeLayout buildPreviewStep() {
        RelativeLayout wrap = new RelativeLayout(this);
        wrap.setBackgroundColor(0xFF000000);

        LinearLayout top = new LinearLayout(this);
        top.setId(ThemeManager.genId());
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 8), ThemeManager.dp(this, 10), ThemeManager.dp(this, 8));
        MetroCircleButton back = new MetroCircleButton(this, MetroCircleButton.IconType.BACK);
        back.setOnClickListener(v -> backToGridStep());
        top.addView(back, new LinearLayout.LayoutParams(ThemeManager.dp(this, 32), ThemeManager.dp(this, 32)));

        previewCounterTv = new TextView(this);
        previewCounterTv.setText("1 / 1");
        previewCounterTv.setTextSize(17);
        previewCounterTv.setTextColor(0xFFFFFFFF);
        previewCounterTv.setPadding(ThemeManager.dp(this, 12), 0, 0, 0);
        top.addView(previewCounterTv);
        RelativeLayout.LayoutParams tlp = new RelativeLayout.LayoutParams(-1, ThemeManager.dp(this, 48));
        tlp.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        wrap.addView(top, tlp);

        // Серая нижняя панелька с кнопкой добавления (+), инпутом и кнопкой отправить
        LinearLayout bottomBar = new LinearLayout(this);
        bottomBar.setId(ThemeManager.genId());
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER_VERTICAL);
        bottomBar.setBackgroundColor(ThemeManager.barColor(this));
        bottomBar.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 5), ThemeManager.dp(this, 8), ThemeManager.dp(this, 5));

        int bSz = ThemeManager.dp(this, 32);
        MetroCircleButton btnAddMore = new MetroCircleButton(this, MetroCircleButton.IconType.ADD);
        btnAddMore.setOnClickListener(v -> backToGridStep());
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(bSz, bSz);
        alp.rightMargin = ThemeManager.dp(this, 6);
        bottomBar.addView(btnAddMore, alp);

        captionInput = new EditText(this);
        captionInput.setHint(Strings.isEn(this) ? "Add a caption..." : "Добавить подпись...");
        captionInput.setBackgroundColor(0xFFFFFFFF);
        captionInput.setTextColor(0xFF000000);
        captionInput.setHintTextColor(0xFF888888);
        captionInput.setTextSize(14);
        captionInput.setSingleLine(true);
        captionInput.setPadding(ThemeManager.dp(this, 8), ThemeManager.dp(this, 4), ThemeManager.dp(this, 8), ThemeManager.dp(this, 4));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, ThemeManager.dp(this, 34), 1f);
        ilp.rightMargin = ThemeManager.dp(this, 6);
        bottomBar.addView(captionInput, ilp);

        ttlBtn = new TtlCircleButton(this);
        ttlBtn.setOnClickListener(v -> {
            if (selectedTtl == 0) selectedTtl = -1;
            else if (selectedTtl == -1) selectedTtl = 5;
            else if (selectedTtl == 5) selectedTtl = 10;
            else if (selectedTtl == 10) selectedTtl = 30;
            else selectedTtl = 0;
            ttlBtn.setTtl(selectedTtl);
            if (selectedTtl == 0) {
                Toast.makeText(this, (Strings.isEn(this) ? "Standard photo (no timer)" : "Обычное фото (без таймера)"), Toast.LENGTH_SHORT).show();
            } else if (selectedTtl == -1) {
                Toast.makeText(this, (Strings.isEn(this) ? "Self-destruct: 1 view" : "Самоуничтожение: 1 просмотр"), Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Самоуничтожение: " + selectedTtl + " сек.", Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout.LayoutParams tllp = new LinearLayout.LayoutParams(ThemeManager.dp(this, 32), ThemeManager.dp(this, 32));
        tllp.rightMargin = ThemeManager.dp(this, 6);
        bottomBar.addView(ttlBtn, tllp);

        MetroCircleButton btnSend = new MetroCircleButton(this, MetroCircleButton.IconType.SEND);
        btnSend.setOnClickListener(v -> sendSelectedAlbum());
        bottomBar.addView(btnSend, new LinearLayout.LayoutParams(bSz, bSz));

        RelativeLayout.LayoutParams bblp = new RelativeLayout.LayoutParams(-1, ThemeManager.dp(this, 44));
        bblp.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
        wrap.addView(bottomBar, bblp);

        previewPager = new MetroPivotView(this);
        previewPager.setOnPageChangeListener(new MetroPivotView.OnPageChangeListener() {
            @Override public void onPageScrolled(float p) {}
            @Override public void onPageSelected(int pos) {
                previewCounterTv.setText((pos + 1) + " / " + Math.max(1, selected.size()));
            }
        });
        RelativeLayout.LayoutParams plp = new RelativeLayout.LayoutParams(-1, -1);
        plp.addRule(RelativeLayout.BELOW, top.getId());
        plp.addRule(RelativeLayout.ABOVE, bottomBar.getId());
        wrap.addView(previewPager, plp);

        return wrap;
    }

    private void updateGridSelectionUi() {
        if (selected.isEmpty()) {
            selCountHdr.setText(Strings.get(this, "gallery"));
            fabDoneBtn.setVisibility(View.GONE);
        } else {
            selCountHdr.setText((Strings.isEn(this) ? "SELECTED: " : "ВЫБРАНО: ") + selected.size());
            fabDoneBtn.setVisibility(View.VISIBLE);
        }
    }

    private void openPreviewStep() {
        if (selected.isEmpty()) return;
        previewPager.removeAllViews();
        for (MediaItem mi : selected) {
            if (mi.isVideo) {
                VideoView vv = new VideoView(this);
                vv.setVideoPath(mi.path);
                vv.setOnPreparedListener(mp -> { mp.setLooping(true); vv.start(); });
                previewPager.addView(vv);
            } else {
                ImageView iv = new ImageView(this);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                iv.setImageBitmap(decodeOrientedThumb(mi.path, 2));
                previewPager.addView(iv);
            }
        }
        previewPager.setCurrentPage(0, false);
        previewCounterTv.setText("1 / " + selected.size());
        stepGridWrap.setVisibility(View.GONE);
        stepPreviewWrap.setVisibility(View.VISIBLE);
    }

    private void backToGridStep() {
        if (getIntent().hasExtra("pre_paths")) {
            Intent res = new Intent();
            ArrayList<String> paths = new ArrayList<>();
            boolean[] vids = new boolean[selected.size()];
            for (int i = 0; i < selected.size(); i++) {
                paths.add(selected.get(i).path);
                vids[i] = selected.get(i).isVideo;
            }
            res.putStringArrayListExtra("pre_paths", paths);
            res.putExtra("pre_videos", vids);
            setResult(RESULT_FIRST_USER + 1, res);
            finish();
            return;
        }
        previewPager.removeAllViews();
        stepPreviewWrap.setVisibility(View.GONE);
        stepGridWrap.setVisibility(View.VISIBLE);
        updateGridSelectionUi();
        gridAdapter.notifyDataSetChanged();
    }

    private void sendSelectedAlbum() {
        if (selected.isEmpty()) return;
        try {
            JSONObject body = new JSONObject();
            body.put("cid", chatId);
            String tid = getIntent().getStringExtra("thread_id");
            if (tid != null && !tid.isEmpty() && !"0".equals(tid)) body.put("thread_id", tid);
            body.put("caption", captionInput.getText().toString().trim());
            if (selectedTtl != 0) body.put("ttl", selectedTtl);
            long replyToId = getIntent().getLongExtra("reply_to_id", 0L);
            if (replyToId > 0) body.put("reply_to_id", replyToId);
            JSONArray arr = new JSONArray();
            for (MediaItem mi : selected) {
                JSONObject o = new JSONObject();
                o.put("path", mi.path);
                o.put("video", mi.isVideo);
                arr.put(o);
            }
            body.put("items", arr);
            Toast.makeText(this, Strings.isEn(this) ? "Sending..." : "Отправка...", Toast.LENGTH_SHORT).show();
            ApiClient.postJson(this, "/send_local_album", body.toString(), (c, j, e) -> {
                setResult(RESULT_OK);
                finish();
            });
        } catch (Exception ex) {
            Toast.makeText(this, Strings.isEn(this) ? "Send error" : "Ошибка отправки", Toast.LENGTH_SHORT).show();
        }
    }

    private void loadAllMedia() {
        new Thread(() -> {
            final List<MediaItem> found = new ArrayList<>();
            queryStore(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, false, found);
            queryStore(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, found);
            Collections.sort(found, (a, b) -> Long.compare(b.dateAdded, a.dateAdded));
            runOnUiThread(() -> {
                loader.setVisibility(View.GONE);
                allMedia.clear();
                allMedia.addAll(found);
                gridAdapter.notifyDataSetChanged();
            });
        }).start();
    }

    private void queryStore(Uri uri, boolean isVideo, List<MediaItem> dst) {
        try (Cursor cur = getContentResolver().query(uri,
            new String[]{MediaStore.MediaColumns.DATA, MediaStore.MediaColumns.DATE_ADDED},
            null, null, MediaStore.MediaColumns.DATE_ADDED + " DESC")) {
            if (cur == null) return;
            int pIdx = cur.getColumnIndexOrThrow(MediaStore.MediaColumns.DATA);
            int dIdx = cur.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED);
            while (cur.moveToNext()) {
                String p = cur.getString(pIdx);
                if (p != null && !p.isEmpty()) {
                    MediaItem mi = new MediaItem();
                    mi.path = p;
                    mi.dateAdded = cur.getLong(dIdx);
                    mi.isVideo = isVideo;
                    dst.add(mi);
                }
            }
        } catch (Exception ignored) {}
    }

    @Override
    public void onBackPressed() {
        if (stepPreviewWrap.getVisibility() == View.VISIBLE) {
            backToGridStep();
        } else {
            super.onBackPressed();
        }
    }

    private class GridAdapter extends BaseAdapter {
        @Override public int getCount() { return allMedia.size(); }
        @Override public Object getItem(int p) { return allMedia.get(p); }
        @Override public long getItemId(int p) { return p; }

        @Override
        public View getView(int pos, View cv, ViewGroup parent) {
            int cellSz = getResources().getDisplayMetrics().widthPixels / 3 - ThemeManager.dp(GalleryPickerActivity.this, 2);
            FrameLayout cell;
            ImageView iv;
            TextView vidBadge, numBadge;
            if (cv == null) {
                cell = new FrameLayout(GalleryPickerActivity.this);
                cell.setLayoutParams(new GridView.LayoutParams(cellSz, cellSz));
                iv = new ImageView(GalleryPickerActivity.this);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                cell.addView(iv, new FrameLayout.LayoutParams(-1, -1));

                vidBadge = new TextView(GalleryPickerActivity.this);
                vidBadge.setText(Strings.get(GalleryPickerActivity.this, "video_badge"));
                vidBadge.setTextSize(10);
                vidBadge.setTextColor(0xFFFFFFFF);
                vidBadge.setBackgroundColor(0x99000000);
                vidBadge.setPadding(ThemeManager.dp(GalleryPickerActivity.this, 4), 2, ThemeManager.dp(GalleryPickerActivity.this, 4), 2);
                FrameLayout.LayoutParams vlp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START);
                vlp.setMargins(4, 0, 0, 4);
                cell.addView(vidBadge, vlp);

                numBadge = new TextView(GalleryPickerActivity.this);
                numBadge.setTextSize(12);
                numBadge.setTextColor(0xFFFFFFFF);
                numBadge.setGravity(Gravity.CENTER);
                int bSz = ThemeManager.dp(GalleryPickerActivity.this, 24);
                FrameLayout.LayoutParams nlp = new FrameLayout.LayoutParams(bSz, bSz, Gravity.TOP | Gravity.END);
                nlp.setMargins(0, 4, 4, 0);
                cell.addView(numBadge, nlp);
            } else {
                cell = (FrameLayout) cv;
                iv = (ImageView) cell.getChildAt(0);
                vidBadge = (TextView) cell.getChildAt(1);
                numBadge = (TextView) cell.getChildAt(2);
            }

            final MediaItem mi = allMedia.get(pos);
            vidBadge.setVisibility(mi.isVideo ? View.VISIBLE : View.GONE);
            int selIdx = selected.indexOf(mi);
            if (selIdx >= 0) {
                numBadge.setText(String.valueOf(selIdx + 1));
                numBadge.setBackgroundColor(ThemeManager.getAccentColor(GalleryPickerActivity.this));
            } else {
                numBadge.setText("");
                numBadge.setBackgroundColor(0x55000000);
            }

            iv.setTag(mi.path);
            Bitmap cached = thumbCache.get(mi.path);
            if (cached != null) {
                iv.setImageBitmap(cached);
            } else {
                iv.setImageBitmap(null);
                iv.setBackgroundColor(ThemeManager.barColor(GalleryPickerActivity.this));
                thumbPool.execute(() -> {
                    Bitmap b = null;
                    try {
                        if (mi.isVideo) {
                            b = ThumbnailUtils.createVideoThumbnail(mi.path, MediaStore.Images.Thumbnails.MINI_KIND);
                        } else {
                            b = decodeOrientedThumb(mi.path, 4);
                        }
                    } catch (Exception ignored) {}
                    if (b != null) {
                        thumbCache.put(mi.path, b);
                        final Bitmap fb = b;
                        iv.post(() -> { if (mi.path.equals(iv.getTag())) iv.setImageBitmap(fb); });
                    }
                });
            }
            return cell;
        }
    }
    public static Bitmap decodeOrientedThumb(String path, int sampleSize) {
        if (path == null) return null;
        try {
            BitmapFactory.Options bo = new BitmapFactory.Options();
            bo.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, bo);
            int targetMax = sampleSize <= 2 ? 960 : 256;
            int maxDim = Math.max(bo.outWidth, bo.outHeight);
            int dynSample = Math.max(1, sampleSize);
            while (maxDim / dynSample > targetMax) dynSample *= 2;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = dynSample;
            o.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap b = BitmapFactory.decodeFile(path, o);
            if (b == null) return null;
            int rot = 0;
            try {
                android.media.ExifInterface exif = new android.media.ExifInterface(path);
                int ori = exif.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL);
                if (ori == android.media.ExifInterface.ORIENTATION_ROTATE_90) rot = 90;
                else if (ori == android.media.ExifInterface.ORIENTATION_ROTATE_180) rot = 180;
                else if (ori == android.media.ExifInterface.ORIENTATION_ROTATE_270) rot = 270;
            } catch (Exception ignored) {}
            if (rot != 0) {
                android.graphics.Matrix mx = new android.graphics.Matrix();
                mx.postRotate(rot);
                Bitmap rb = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), mx, true);
                if (rb != b) b.recycle();
                b = rb;
            }
            return b;
        } catch (Throwable t) {
            return null;
        }
    }
    private class TtlCircleButton extends View {
        private final android.graphics.Paint circleStroke = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint circleFill = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint flamePaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint badgeText = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private int ttlVal = 0;

        TtlCircleButton(android.content.Context ctx) {
            super(ctx);
            circleStroke.setStyle(android.graphics.Paint.Style.STROKE);
            circleStroke.setStrokeWidth(ThemeManager.dp(ctx, 1.8f));
            circleStroke.setColor(0xFFFFFFFF);
            circleFill.setStyle(android.graphics.Paint.Style.FILL);
            circleFill.setColor(ThemeManager.getAccentColor(ctx));
            flamePaint.setStyle(android.graphics.Paint.Style.FILL);
            flamePaint.setColor(0xFFFFFFFF);
            badgeText.setColor(0xFFFFFFFF);
            badgeText.setTextAlign(android.graphics.Paint.Align.CENTER);
            badgeText.setTextSize(ThemeManager.dp(ctx, 8.5f));
            badgeText.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        }

        void setTtl(int t) {
            this.ttlVal = t;
            invalidate();
        }

        @Override
        protected void onDraw(android.graphics.Canvas c) {
            super.onDraw(c);
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float cx = w / 2f, cy = h / 2f;
            float r = Math.min(w, h) / 2f - ThemeManager.dp(getContext(), 2f);
            if (ttlVal != 0) {
                circleFill.setColor(ThemeManager.getAccentColor(getContext()));
                c.drawCircle(cx, cy, r, circleFill);
            }
            c.drawCircle(cx, cy, r, circleStroke);
            float d = r * 0.46f;
            float fy = ttlVal != 0 ? cy - d * 0.22f : cy;
            android.graphics.Path fl = new android.graphics.Path();
            fl.moveTo(cx, fy - d * 0.9f);
            fl.cubicTo(cx + d * 0.56f, fy - d * 0.3f, cx + d * 0.68f, fy + d * 0.35f, cx, fy + d * 0.82f);
            fl.cubicTo(cx - d * 0.68f, fy + d * 0.35f, cx - d * 0.56f, fy - d * 0.3f, cx, fy - d * 0.9f);
            fl.close();
            c.drawPath(fl, flamePaint);
            if (ttlVal != 0) {
                String lbl = ttlVal == -1 ? "1×" : (ttlVal + "с");
                c.drawText(lbl, cx, cy + r * 0.72f, badgeText);
            }
        }
    }
}