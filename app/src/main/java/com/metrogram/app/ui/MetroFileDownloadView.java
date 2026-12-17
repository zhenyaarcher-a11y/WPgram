package com.metrogram.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.ThemeManager;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class MetroFileDownloadView extends LinearLayout {
    public interface OnSavedListener {
        void onSaved(File tempFile, String fileName);
    }

    private final String fileUrl;
    private final String fileName;
    private final long totalBytes;
    private final FrameLayout leftBox;
    private final ImageView thumbIv;
    private final MetroFileCircle btnCircle;
    private final Win10DotsLoaderView loadingRing;
    private final String extTag;
    private final TextView titleTv;
    private final TextView statusTv;
    private final OnSavedListener savedListener;
    private volatile boolean downloading = false;
    private volatile boolean cancelled = false;
    private volatile boolean completed = false;

    public MetroFileDownloadView(Context ctx, String fileUrl, String fileName, long totalBytes, boolean isOut, OnSavedListener listener) {
        super(ctx);
        this.fileUrl = fileUrl != null ? fileUrl : "";
        this.fileName = (fileName == null || fileName.isEmpty()) ? (Strings.isEn(getContext()) ? "File" : "Файл") : fileName;
        this.totalBytes = Math.max(0L, totalBytes);
        this.savedListener = listener;

        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(0, ThemeManager.dp(ctx, 4), 0, ThemeManager.dp(ctx, 4));

        String eTag = "";
        int dotIdx = this.fileName.lastIndexOf('.');
        if (dotIdx > 0 && dotIdx < this.fileName.length() - 1) {
            String rawExt = this.fileName.substring(dotIdx + 1).trim();
            if (rawExt.length() <= 6) eTag = rawExt.toUpperCase(java.util.Locale.US);
        }
        this.extTag = eTag;

        int fg = isOut ? 0xFFFFFFFF : ThemeManager.textColor(ctx);
        int bSz = ThemeManager.dp(ctx, 38);
        leftBox = new FrameLayout(ctx);
        LayoutParams blp = new LayoutParams(bSz, bSz);
        blp.rightMargin = ThemeManager.dp(ctx, 10);

        thumbIv = new ImageView(ctx);
        thumbIv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumbIv.setVisibility(View.GONE);
        leftBox.addView(thumbIv, new FrameLayout.LayoutParams(-1, -1));

        btnCircle = new MetroFileCircle(ctx, fg);
        int cSz = ThemeManager.dp(ctx, 36);
        leftBox.addView(btnCircle, new FrameLayout.LayoutParams(cSz, cSz, Gravity.CENTER));
        addView(leftBox, blp);

        LinearLayout meta = new LinearLayout(ctx);
        meta.setOrientation(VERTICAL);

        titleTv = new TextView(ctx);
        titleTv.setText(this.fileName);
        titleTv.setTextSize(13.5f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setMaxLines(2);
        titleTv.setEllipsize(TextUtils.TruncateAt.END);
        titleTv.setTextColor(fg);
        meta.addView(titleTv);

        LinearLayout statusRow = new LinearLayout(ctx);
        statusRow.setOrientation(HORIZONTAL);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        LayoutParams srlp = new LayoutParams(-1, -2);
        srlp.topMargin = ThemeManager.dp(ctx, 3);

        loadingRing = new Win10DotsLoaderView(ctx);
        loadingRing.setDotColor(fg);
        loadingRing.setVisibility(View.GONE);
        int rSz = ThemeManager.dp(ctx, 18);
        LayoutParams rlp = new LayoutParams(rSz, rSz);
        rlp.rightMargin = ThemeManager.dp(ctx, 6);
        statusRow.addView(loadingRing, rlp);

        statusTv = new TextView(ctx);
        statusTv.setText(formatSize(this.totalBytes));
        statusTv.setTextSize(11);
        statusTv.setTextColor(isOut ? 0xCCFFFFFF : ThemeManager.subTextColor(ctx));
        statusRow.addView(statusTv);

        meta.addView(statusRow, srlp);
        addView(meta, new LayoutParams(ThemeManager.dp(ctx, 185), -2));
        setOnClickListener(v -> onToggleClick());
    }

    public void setThumbnail(final String thumbUrl, final String miniThumbB64) {
        boolean hasUrl = (thumbUrl != null && !thumbUrl.isEmpty());
        boolean hasMini = (miniThumbB64 != null && !miniThumbB64.isEmpty());
        if (!hasUrl && !hasMini) return;

        int boxSz = ThemeManager.dp(getContext(), 56);
        LayoutParams lp = (LayoutParams) leftBox.getLayoutParams();
        lp.width = boxSz;
        lp.height = boxSz;
        leftBox.setLayoutParams(lp);
        leftBox.setBackgroundColor(0x28000000);
        thumbIv.setVisibility(View.VISIBLE);

        int cSz = ThemeManager.dp(getContext(), 32);
        FrameLayout.LayoutParams clp = (FrameLayout.LayoutParams) btnCircle.getLayoutParams();
        clp.width = cSz;
        clp.height = cSz;
        btnCircle.setLayoutParams(clp);
        btnCircle.setOverlayStyle(true);

        if (hasMini) {
            try {
                byte[] mt = android.util.Base64.decode(miniThumbB64, android.util.Base64.DEFAULT);
                android.graphics.Bitmap mb = android.graphics.BitmapFactory.decodeByteArray(mt, 0, mt.length);
                if (mb != null) thumbIv.setImageBitmap(mb);
            } catch (Exception ignored) {}
        }
        if (hasUrl) {
            thumbIv.setTag(thumbUrl);
            ApiClient.loadImage(getContext(), thumbUrl, true, bmp -> {
                if (bmp != null && thumbUrl.equals(thumbIv.getTag())) {
                    thumbIv.setImageBitmap(bmp);
                }
            });
        }
    }

    private void onToggleClick() {
        if (downloading) {
            cancelled = true;
            downloading = false;
            loadingRing.setVisibility(View.GONE);
            btnCircle.setState(0);
            statusTv.setText(formatSize(totalBytes));
            return;
        }
        startDownload();
    }

    private void startDownload() {
        downloading = true;
        cancelled = false;
        completed = false;
        btnCircle.setState(1);
        loadingRing.setVisibility(View.VISIBLE);
        statusTv.setText(formatProgress(0L, totalBytes));

        final Context ctx = getContext();
        new Thread(() -> {
            File outFile = null;
            HttpURLConnection conn = null;
            try {
                File dir = new File(ctx.getCacheDir(), "media_files");
                if (!dir.exists()) dir.mkdirs();
                outFile = new File(dir, "dl_" + Integer.toHexString(fileUrl.hashCode()) + "_" + System.currentTimeMillis() + ".bin");
                URL url = new URL(ApiClient.getServerUrl(ctx) + fileUrl);
                conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(300000);
                int code = conn.getResponseCode();
                long cLen = conn.getContentLength();
                final long effTotal = cLen > 0 ? cLen : totalBytes;
                if (code == 200 || code == 206) {
                    InputStream is = conn.getInputStream();
                    FileOutputStream fos = new FileOutputStream(outFile);
                    byte[] buf = new byte[16384];
                    long dl = 0;
                    long lastUi = 0;
                    int n;
                    while ((n = is.read(buf)) > 0) {
                        if (cancelled) break;
                        fos.write(buf, 0, n);
                        dl += n;
                        long now = System.currentTimeMillis();
                        if (now - lastUi >= 90) {
                            lastUi = now;
                            final long curDl = dl;
                            post(() -> {
                                if (downloading && !cancelled) {
                                    statusTv.setText(formatProgress(curDl, effTotal));
                                }
                            });
                        }
                    }
                    fos.flush();
                    fos.close();
                    is.close();
                    if (!cancelled && dl > 0 && (effTotal <= 0 || dl >= effTotal)) {
                        final File resFile = outFile;
                        final long finSz = effTotal > 0 ? effTotal : dl;
                        post(() -> {
                            downloading = false;
                            completed = true;
                            loadingRing.setVisibility(View.GONE);
                            btnCircle.setState(2);
                            statusTv.setText((Strings.isEn(getContext()) ? "Saved • " : "Сохранено • ") + formatSize(finSz));
                            if (savedListener != null) savedListener.onSaved(resFile, fileName);
                        });
                        return;
                    }
                }
            } catch (Exception ignored) {
            } finally {
                if (conn != null) try { conn.disconnect(); } catch (Exception ignored) {}
            }
            if (outFile != null && outFile.exists() && cancelled) {
                try { outFile.delete(); } catch (Exception ignored) {}
            }
            post(() -> {
                downloading = false;
                loadingRing.setVisibility(View.GONE);
                btnCircle.setState(0);
                statusTv.setText(cancelled ? formatSize(totalBytes) : (Strings.isEn(getContext()) ? "Download error" : "Ошибка загрузки"));
            });
        }).start();
    }

    private String formatSize(long bytes) {
        String s;
        if (bytes <= 0) {
            s = (Strings.isEn(getContext()) ? "File" : "Файл");
        } else if (bytes < 1024L * 1024L) {
            s = Math.max(1, Math.round(bytes / 1024.0)) + (Strings.isEn(getContext()) ? " KB" : " КБ");
        } else {
            s = String.format(java.util.Locale.US, (Strings.isEn(getContext()) ? "%.1f MB" : "%.1f МБ"), bytes / (1024.0 * 1024.0));
        }
        if (extTag != null && !extTag.isEmpty()) return s + " " + extTag;
        return s;
    }

    private String formatProgress(long dl, long tot) {
        if (tot <= 0) return formatSize(dl);
        if (tot < 1024L * 1024L) {
            return String.format(java.util.Locale.US, (Strings.isEn(getContext()) ? "%d / %d KB" : "%d / %d КБ"),
                Math.round(dl / 1024.0), Math.round(tot / 1024.0));
        }
        return String.format(java.util.Locale.US, (Strings.isEn(getContext()) ? "%.1f / %.1f MB" : "%.1f / %.1f МБ"),
            dl / (1024.0 * 1024.0), tot / (1024.0 * 1024.0));
    }

    private static class MetroFileCircle extends View {
        private final Paint ringP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint iconP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bgP = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean overlayStyle = false;
        private int state = 0; // 0=download, 1=cancel, 2=done

        MetroFileCircle(Context ctx, int color) {
            super(ctx);
            ringP.setStyle(Paint.Style.STROKE);
            ringP.setStrokeWidth(ThemeManager.dp(ctx, 2));
            ringP.setColor(color);
            iconP.setStyle(Paint.Style.STROKE);
            iconP.setStrokeCap(Paint.Cap.ROUND);
            iconP.setStrokeJoin(Paint.Join.ROUND);
            iconP.setStrokeWidth(ThemeManager.dp(ctx, 2));
            iconP.setColor(color);
            bgP.setStyle(Paint.Style.FILL);
            bgP.setColor(0x99000000);
        }

        void setOverlayStyle(boolean overlay) {
            this.overlayStyle = overlay;
            if (overlay) {
                ringP.setColor(0xFFFFFFFF);
                iconP.setColor(0xFFFFFFFF);
            }
            invalidate();
        }

        void setState(int st) {
            if (this.state != st) {
                this.state = st;
                invalidate();
            }
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float r = Math.min(cx, cy) - ThemeManager.dp(getContext(), 2);
            if (overlayStyle) c.drawCircle(cx, cy, r, bgP);
            c.drawCircle(cx, cy, r, ringP);

            float d = r * 0.42f;
            if (state == 1) {
                // Cancel X
                c.drawLine(cx - d * 0.7f, cy - d * 0.7f, cx + d * 0.7f, cy + d * 0.7f, iconP);
                c.drawLine(cx + d * 0.7f, cy - d * 0.7f, cx - d * 0.7f, cy + d * 0.7f, iconP);
            } else if (state == 2) {
                // Done Checkmark
                Path p = new Path();
                p.moveTo(cx - d * 0.8f, cy);
                p.lineTo(cx - d * 0.2f, cy + d * 0.65f);
                p.lineTo(cx + d * 0.85f, cy - d * 0.55f);
                c.drawPath(p, iconP);
            } else {
                // Download arrow
                c.drawLine(cx, cy - d * 0.8f, cx, cy + d * 0.6f, iconP);
                Path p = new Path();
                p.moveTo(cx - d * 0.6f, cy + d * 0.05f);
                p.lineTo(cx, cy + d * 0.7f);
                p.lineTo(cx + d * 0.6f, cy + d * 0.05f);
                c.drawPath(p, iconP);
            }
        }
    }
}
