package com.metrogram.app;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.metrogram.app.ui.MetroCircleButton;
import com.metrogram.app.ui.MetroToggleSwitch;
import com.metrogram.app.ui.SwipeBackActivity;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.ThemeManager;
import com.metrogram.app.util.UpdateChecker;
import java.io.InputStream;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

public class ReportBugActivity extends SwipeBackActivity {
    private static final int REQ_PICK_SCREENSHOTS = 4101;
    private EditText titleInput, bodyInput;
    private MetroToggleSwitch deviceInfoToggle;
    private LinearLayout bottomBar, screenshotsRow;
    private HorizontalScrollView screenshotsScroll;
    private final List<Uri> attachedUris = new ArrayList<>();

    @Override
    protected ViewGroup getPersistentBottomBar() {
        return bottomBar;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.applyWindowBars(this);
        boolean en = Strings.isEn(this);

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
        TextView hdr = new TextView(this);
        hdr.setText(Strings.get(this, "report_bug").toUpperCase());
        hdr.setTextSize(ThemeManager.sp(this, 17));
        hdr.setTextColor(ThemeManager.textColor(this));
        hdr.setPadding(ThemeManager.dp(this, 12), 0, 0, 0);
        top.addView(hdr);
        RelativeLayout.LayoutParams tlp = new RelativeLayout.LayoutParams(-1, -2);
        tlp.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        root.addView(top, tlp);

        bottomBar = new LinearLayout(this);
        bottomBar.setId(ThemeManager.genId());
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER);
        bottomBar.setBackgroundColor(ThemeManager.barColor(this));
        int bSz = ThemeManager.dp(this, 34);
        MetroCircleButton btnAttach = new MetroCircleButton(this, MetroCircleButton.IconType.ATTACH);
        btnAttach.setOnClickListener(v -> pickScreenshots());
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(bSz, bSz);
        alp.rightMargin = ThemeManager.dp(this, 24);
        bottomBar.addView(btnAttach, alp);

        MetroCircleButton btnSend = new MetroCircleButton(this, MetroCircleButton.IconType.SEND);
        btnSend.setOnClickListener(v -> submitIssue());
        bottomBar.addView(btnSend, new LinearLayout.LayoutParams(bSz, bSz));
        RelativeLayout.LayoutParams bblp = new RelativeLayout.LayoutParams(-1, ThemeManager.dp(this, 48));
        bblp.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
        root.addView(bottomBar, bblp);

        ScrollView sv = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int p = ThemeManager.dp(this, 16);
        body.setPadding(p, ThemeManager.dp(this, 8), p, p);

        TextView titleLbl = new TextView(this);
        titleLbl.setText(en ? "Issue title" : "Заголовок проблемы");
        titleLbl.setTextSize(ThemeManager.sp(this, 13));
        titleLbl.setTextColor(ThemeManager.getAccentColor(this));
        body.addView(titleLbl);

        titleInput = new EditText(this);
        titleInput.setHint(en ? "Short summary..." : "Краткая суть проблемы...");
        titleInput.setTextColor(ThemeManager.textColor(this));
        titleInput.setHintTextColor(ThemeManager.subTextColor(this));
        titleInput.setBackgroundColor(ThemeManager.isLight(this) ? 0xFFF2F2F2 : 0xFF161616);
        titleInput.setTextSize(ThemeManager.sp(this, 15));
        titleInput.setSingleLine(true);
        titleInput.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 10), ThemeManager.dp(this, 10), ThemeManager.dp(this, 10));
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(-1, -2);
        ilp.topMargin = ThemeManager.dp(this, 6);
        ilp.bottomMargin = ThemeManager.dp(this, 14);
        body.addView(titleInput, ilp);

        TextView descLbl = new TextView(this);
        descLbl.setText(en ? "Details & steps to reproduce" : "Подробное описание и шаги воспроизведения");
        descLbl.setTextSize(ThemeManager.sp(this, 13));
        descLbl.setTextColor(ThemeManager.getAccentColor(this));
        body.addView(descLbl);

        bodyInput = new EditText(this);
        bodyInput.setHint(en ? "Describe what happened, what you expected, and how to reproduce..." : "Опишите подробно, что произошло и как воспроизвести...");
        bodyInput.setTextColor(ThemeManager.textColor(this));
        bodyInput.setHintTextColor(ThemeManager.subTextColor(this));
        bodyInput.setBackgroundColor(ThemeManager.isLight(this) ? 0xFFF2F2F2 : 0xFF161616);
        bodyInput.setTextSize(ThemeManager.sp(this, 15));
        bodyInput.setGravity(Gravity.TOP | Gravity.START);
        bodyInput.setMinLines(6);
        bodyInput.setPadding(ThemeManager.dp(this, 10), ThemeManager.dp(this, 10), ThemeManager.dp(this, 10), ThemeManager.dp(this, 10));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
        dlp.topMargin = ThemeManager.dp(this, 6);
        dlp.bottomMargin = ThemeManager.dp(this, 12);
        body.addView(bodyInput, dlp);

        TextView attachBtn = new TextView(this);
        attachBtn.setText(en ? "+ Attach screenshots" : "+ Прикрепить скриншоты");
        attachBtn.setTextSize(ThemeManager.sp(this, 14));
        attachBtn.setTextColor(0xFFFFFFFF);
        attachBtn.setBackgroundColor(ThemeManager.getAccentColor(this));
        attachBtn.setPadding(ThemeManager.dp(this, 14), ThemeManager.dp(this, 9), ThemeManager.dp(this, 14), ThemeManager.dp(this, 9));
        attachBtn.setOnClickListener(v -> pickScreenshots());
        LinearLayout.LayoutParams ablp = new LinearLayout.LayoutParams(-2, -2);
        ablp.bottomMargin = ThemeManager.dp(this, 10);
        body.addView(attachBtn, ablp);

        screenshotsScroll = new HorizontalScrollView(this);
        screenshotsScroll.setHorizontalScrollBarEnabled(false);
        screenshotsScroll.setVisibility(View.GONE);
        screenshotsRow = new LinearLayout(this);
        screenshotsRow.setOrientation(LinearLayout.HORIZONTAL);
        screenshotsScroll.addView(screenshotsRow);
        LinearLayout.LayoutParams sslp = new LinearLayout.LayoutParams(-1, -2);
        sslp.bottomMargin = ThemeManager.dp(this, 12);
        body.addView(screenshotsScroll, sslp);

        deviceInfoToggle = new MetroToggleSwitch(this, en ? "Include device & app info" : "Прикрепить данные об устройстве");
        deviceInfoToggle.setTextSize(ThemeManager.sp(this, 15));
        deviceInfoToggle.setChecked(true);
        body.addView(deviceInfoToggle);

        TextView hintTv = new TextView(this);
        hintTv.setText(en
            ? "Press Send below to open GitHub Issues with your report pre-filled."
            : "Нажмите кнопку отправки ниже, чтобы открыть GitHub Issues с готовым текстом.");
        hintTv.setTextSize(ThemeManager.sp(this, 12.5f));
        hintTv.setTypeface(Typeface.DEFAULT);
        hintTv.setTextColor(ThemeManager.subTextColor(this));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, -2);
        hlp.topMargin = ThemeManager.dp(this, 10);
        body.addView(hintTv, hlp);

        sv.addView(body);
        RelativeLayout.LayoutParams slp = new RelativeLayout.LayoutParams(-1, -1);
        slp.addRule(RelativeLayout.BELOW, top.getId());
        slp.addRule(RelativeLayout.ABOVE, bottomBar.getId());
        root.addView(sv, slp);
        setContentView(root);
    }

    private void pickScreenshots() {
        Intent it = new Intent(Intent.ACTION_GET_CONTENT);
        it.setType("image/*");
        if (Build.VERSION.SDK_INT >= 18) {
            it.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        }
        try {
            startActivityForResult(Intent.createChooser(it, Strings.isEn(this) ? "Select screenshots" : "Выберите скриншоты"), REQ_PICK_SCREENSHOTS);
        } catch (Exception ignored) {}
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_SCREENSHOTS && resultCode == RESULT_OK && data != null) {
            if (data.getClipData() != null) {
                ClipData cd = data.getClipData();
                for (int i = 0; i < cd.getItemCount(); i++) {
                    Uri u = cd.getItemAt(i).getUri();
                    if (u != null && !attachedUris.contains(u)) attachedUris.add(u);
                }
            } else if (data.getData() != null) {
                Uri u = data.getData();
                if (!attachedUris.contains(u)) attachedUris.add(u);
            }
            renderScreenshots();
        }
    }

    private void renderScreenshots() {
        screenshotsRow.removeAllViews();
        if (attachedUris.isEmpty()) {
            screenshotsScroll.setVisibility(View.GONE);
            return;
        }
        screenshotsScroll.setVisibility(View.VISIBLE);
        int sz = ThemeManager.dp(this, 76);
        int gap = ThemeManager.dp(this, 8);
        for (int i = 0; i < attachedUris.size(); i++) {
            final Uri u = attachedUris.get(i);
            FrameLayout cell = new FrameLayout(this);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(sz, sz);
            clp.rightMargin = gap;
            cell.setLayoutParams(clp);

            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackgroundColor(ThemeManager.barColor(this));
            cell.addView(iv, new FrameLayout.LayoutParams(-1, -1));
            loadThumbAsync(u, iv);

            TextView rm = new TextView(this);
            rm.setText("×");
            rm.setTextSize(14);
            rm.setTextColor(0xFFFFFFFF);
            rm.setBackgroundColor(0xAA000000);
            rm.setGravity(Gravity.CENTER);
            int rsz = ThemeManager.dp(this, 22);
            cell.addView(rm, new FrameLayout.LayoutParams(rsz, rsz, Gravity.TOP | Gravity.END));

            cell.setOnClickListener(v -> {
                attachedUris.remove(u);
                renderScreenshots();
            });
            screenshotsRow.addView(cell);
        }
    }

    private void loadThumbAsync(final Uri uri, final ImageView iv) {
        new Thread(() -> {
            try {
                BitmapFactory.Options bo = new BitmapFactory.Options();
                bo.inJustDecodeBounds = true;
                try (InputStream is1 = getContentResolver().openInputStream(uri)) {
                    BitmapFactory.decodeStream(is1, null, bo);
                }
                int max = Math.max(bo.outWidth, bo.outHeight);
                int sample = 1;
                while (max / sample > 240) sample *= 2;
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inSampleSize = sample;
                o.inPreferredConfig = Bitmap.Config.RGB_565;
                Bitmap bmp;
                try (InputStream is2 = getContentResolver().openInputStream(uri)) {
                    bmp = BitmapFactory.decodeStream(is2, null, o);
                }
                if (bmp != null) {
                    runOnUiThread(() -> {
                        if (!isFinishing()) iv.setImageBitmap(bmp);
                    });
                }
            } catch (Exception ignored) {}
        }).start();
    }

    private void submitIssue() {
        boolean en = Strings.isEn(this);
        String title = titleInput.getText().toString().trim();
        String desc = bodyInput.getText().toString().trim();
        if (title.isEmpty() && desc.isEmpty()) {
            Toast.makeText(this, en ? "Please describe the issue first" : "Сначала опишите проблему", Toast.LENGTH_SHORT).show();
            return;
        }
        if (title.isEmpty()) {
            title = desc.length() > 60 ? desc.substring(0, 60) + "..." : desc;
        }

        StringBuilder fullBody = new StringBuilder();
        if (!desc.isEmpty()) {
            fullBody.append(desc).append("\n\n");
        }
        if (!attachedUris.isEmpty()) {
            fullBody.append(en
                ? "<!-- Attached " + attachedUris.size() + " screenshot(s) — please attach them below in GitHub -->\n\n"
                : "<!-- Выбрано скриншотов: " + attachedUris.size() + " — прикрепите их в форме GitHub ниже -->\n\n");
        }
        if (deviceInfoToggle != null && deviceInfoToggle.isChecked()) {
            int w = getResources().getDisplayMetrics().widthPixels;
            int h = getResources().getDisplayMetrics().heightPixels;
            int scalePct = Math.round(ThemeManager.getUiScale(this) * 100);
            fullBody.append("**Environment**\n");
            fullBody.append("- App version: ").append(UpdateChecker.getCurrentVersion(this)).append("\n");
            fullBody.append("- Device: ").append(Build.MANUFACTURER).append(" ").append(Build.MODEL).append("\n");
            fullBody.append("- Android: ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
            fullBody.append("- Screen: ").append(w).append("x").append(h).append(" • UI scale: ").append(scalePct).append("%\n");
            fullBody.append("- Language: ").append(ThemeManager.getLang(this)).append("\n");
        }

        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("WPgram Bug Report", title + "\n\n" + fullBody.toString()));
            }
        } catch (Exception ignored) {}

        if (!attachedUris.isEmpty()) {
            Toast.makeText(this, en
                ? "Attach the selected screenshots in the GitHub form"
                : "Прикрепите выбранные скриншоты в форме GitHub", Toast.LENGTH_LONG).show();
        }

        try {
            String url = "https://github.com/" + UpdateChecker.GITHUB_OWNER + "/" + UpdateChecker.GITHUB_REPO
                + "/issues/new?title=" + URLEncoder.encode(title, "UTF-8")
                + "&body=" + URLEncoder.encode(fullBody.toString(), "UTF-8");
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            finish();
        } catch (Exception ex) {
            Toast.makeText(this, en ? "Could not open browser (report copied)" : "Не удалось открыть браузер (отчёт скопирован)", Toast.LENGTH_SHORT).show();
        }
    }
}
