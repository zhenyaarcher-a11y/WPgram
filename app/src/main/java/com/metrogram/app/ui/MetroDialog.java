package com.metrogram.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.metrogram.app.util.ThemeManager;
import com.metrogram.app.util.WpSoundHelper;

/**
 * Windows Phone 8 Metro top-anchored notification/confirmation banner dialog.
 */
public class MetroDialog extends Dialog implements DialogInterface {
    private TextView msgTv;
    private LinearLayout banner;
    private View scrim;

    public MetroDialog(Context context) {
        super(context, ThemeManager.isLight(context) ? android.R.style.Theme_Material_Light_NoActionBar : android.R.style.Theme_Material_NoActionBar);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (getWindow() != null) {
            getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            getWindow().setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT);
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        }
    }

    public void setMessage(CharSequence msg) {
        if (msgTv != null) {
            msgTv.setText(msg);
            msgTv.setVisibility(msg != null && msg.length() > 0 ? View.VISIBLE : View.GONE);
        }
    }

    @Override
    public void show() {
        super.show();
        WpSoundHelper.playUiOpen(getContext());
        if (banner != null) {
            banner.post(() -> {
                int h = banner.getHeight();
                if (h <= 0) h = ThemeManager.dp(getContext(), 180);
                banner.setTranslationY(-h);
                banner.animate().translationY(0f).setDuration(200)
                    .setInterpolator(new DecelerateInterpolator()).start();
            });
        }
        if (scrim != null) {
            scrim.setAlpha(0f);
            scrim.animate().alpha(1f).setDuration(180).start();
        }
    }

    public static class Builder {
        private final Context ctx;
        private CharSequence title;
        private CharSequence message;
        private View customView;
        private CharSequence[] items;
        private DialogInterface.OnClickListener itemsListener;
        private CharSequence posText;
        private DialogInterface.OnClickListener posListener;
        private CharSequence negText;
        private DialogInterface.OnClickListener negListener;
        private boolean cancelable = true;

        public Builder(Context context) {
            if (context instanceof Activity && ((Activity) context).getParent() != null) {
                context = ((Activity) context).getParent();
            }
            this.ctx = context;
        }

        public Builder setTitle(CharSequence t) { this.title = t; return this; }
        public Builder setMessage(CharSequence m) { this.message = m; return this; }
        public Builder setView(View v) { this.customView = v; return this; }
        public Builder setItems(CharSequence[] items, DialogInterface.OnClickListener l) {
            this.items = items;
            this.itemsListener = l;
            return this;
        }
        public Builder setPositiveButton(CharSequence text, DialogInterface.OnClickListener l) {
            this.posText = text;
            this.posListener = l;
            return this;
        }
        public Builder setNegativeButton(CharSequence text, DialogInterface.OnClickListener l) {
            this.negText = text;
            this.negListener = l;
            return this;
        }
        public Builder setCancelable(boolean c) { this.cancelable = c; return this; }

        public MetroDialog create() {
            final MetroDialog dlg = new MetroDialog(ctx);
            dlg.setCancelable(cancelable);
            dlg.setCanceledOnTouchOutside(cancelable);

            boolean light = ThemeManager.isLight(ctx);
            int barBg = light ? 0xFFE8E8E8 : 0xFF1F1F1F;
            int txtCol = light ? 0xFF000000 : 0xFFFFFFFF;
            int subCol = light ? 0xDD000000 : 0xDDFFFFFF;

            FrameLayout root = new FrameLayout(ctx);

            View scrim = new View(ctx);
            scrim.setBackgroundColor(0x88000000);
            if (cancelable) {
                scrim.setOnClickListener(v -> dlg.dismiss());
            }
            dlg.scrim = scrim;
            root.addView(scrim, new FrameLayout.LayoutParams(-1, -1));

            LinearLayout banner = new LinearLayout(ctx);
            banner.setOrientation(LinearLayout.VERTICAL);
            banner.setBackgroundColor(barBg);
            int padH = ThemeManager.dp(ctx, 18);
            int padV = ThemeManager.dp(ctx, 18);
            banner.setPadding(padH, padV, padH, padV);
            banner.setClickable(true);
            if (android.os.Build.VERSION.SDK_INT >= 21) banner.setElevation(ThemeManager.dp(ctx, 10));
            dlg.banner = banner;

            if (title != null && title.length() > 0) {
                TextView tTv = new TextView(ctx);
                tTv.setText(title);
                tTv.setTextSize(22);
                tTv.setTypeface(Typeface.DEFAULT_BOLD);
                tTv.setTextColor(txtCol);
                tTv.setPadding(0, 0, 0, ThemeManager.dp(ctx, 6));
                banner.addView(tTv);
            }

            TextView mTv = new TextView(ctx);
            mTv.setTextSize(14.5f);
            mTv.setTextColor(subCol);
            mTv.setLineSpacing(0f, 1.15f);
            mTv.setPadding(0, 0, 0, ThemeManager.dp(ctx, 14));
            if (message != null && message.length() > 0) {
                mTv.setText(message);
                mTv.setVisibility(View.VISIBLE);
            } else {
                mTv.setVisibility(View.GONE);
            }
            dlg.msgTv = mTv;
            banner.addView(mTv);

            if (items != null && items.length > 0) {
                ScrollView sv = new ScrollView(ctx);
                LinearLayout list = new LinearLayout(ctx);
                list.setOrientation(LinearLayout.VERTICAL);
                for (int i = 0; i < items.length; i++) {
                    final int idx = i;
                    TextView row = new TextView(ctx);
                    row.setText(items[i]);
                    row.setTextSize(16);
                    row.setTypeface(ThemeManager.lightTypeface());
                    row.setTextColor(txtCol);
                    row.setPadding(ThemeManager.dp(ctx, 4), ThemeManager.dp(ctx, 10), ThemeManager.dp(ctx, 4), ThemeManager.dp(ctx, 10));
                    row.setOnClickListener(v -> {
                        WpSoundHelper.playUiSelect(ctx);
                        dlg.dismiss();
                        if (itemsListener != null) itemsListener.onClick(dlg, idx);
                    });
                    list.addView(row, new LinearLayout.LayoutParams(-1, -2));
                }
                sv.addView(list);
                int maxH = Math.round(ctx.getResources().getDisplayMetrics().heightPixels * 0.45f);
                banner.addView(sv, new LinearLayout.LayoutParams(-1, items.length > 6 ? maxH : ViewGroup.LayoutParams.WRAP_CONTENT));
            }

            if (customView != null) {
                if (customView.getParent() instanceof ViewGroup) {
                    ((ViewGroup) customView.getParent()).removeView(customView);
                }
                LinearLayout.LayoutParams cvlp = new LinearLayout.LayoutParams(-1, -2);
                cvlp.bottomMargin = ThemeManager.dp(ctx, 12);
                banner.addView(customView, cvlp);
            }

            boolean hasPos = posText != null && posText.length() > 0;
            boolean hasNeg = negText != null && negText.length() > 0;
            if (hasPos || hasNeg) {
                LinearLayout btnRow = new LinearLayout(ctx);
                btnRow.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams brlp = new LinearLayout.LayoutParams(-1, -2);
                brlp.topMargin = ThemeManager.dp(ctx, 4);

                if (hasPos) {
                    TextView pBtn = makeOutlinedBtn(ctx, posText, txtCol);
                    pBtn.setOnClickListener(v -> {
                        WpSoundHelper.playUiConfirm(ctx);
                        dlg.dismiss();
                        if (posListener != null) posListener.onClick(dlg, DialogInterface.BUTTON_POSITIVE);
                    });
                    LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, -2, 1f);
                    if (hasNeg) plp.rightMargin = ThemeManager.dp(ctx, 10);
                    btnRow.addView(pBtn, plp);
                }
                if (hasNeg) {
                    TextView nBtn = makeOutlinedBtn(ctx, negText, txtCol);
                    nBtn.setOnClickListener(v -> {
                        WpSoundHelper.playUiClose(ctx);
                        dlg.dismiss();
                        if (negListener != null) negListener.onClick(dlg, DialogInterface.BUTTON_NEGATIVE);
                    });
                    LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, -2, 1f);
                    btnRow.addView(nBtn, nlp);
                }
                banner.addView(btnRow, brlp);
            }

            root.addView(banner, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
            dlg.setContentView(root);
            return dlg;
        }

        public MetroDialog show() {
            MetroDialog d = create();
            d.show();
            return d;
        }

        private static TextView makeOutlinedBtn(Context ctx, CharSequence text, int txtCol) {
            TextView b = new TextView(ctx);
            b.setText(text.toString().toLowerCase());
            b.setTextSize(15);
            b.setTypeface(Typeface.DEFAULT_BOLD);
            b.setTextColor(txtCol);
            b.setGravity(Gravity.CENTER);
            b.setPadding(ThemeManager.dp(ctx, 10), ThemeManager.dp(ctx, 9), ThemeManager.dp(ctx, 10), ThemeManager.dp(ctx, 9));
            GradientDrawable gd = new GradientDrawable();
            gd.setColor(Color.TRANSPARENT);
            gd.setStroke(Math.max(2, ThemeManager.dp(ctx, 1.5f)), txtCol);
            b.setBackground(gd);
            return b;
        }
    }
}
