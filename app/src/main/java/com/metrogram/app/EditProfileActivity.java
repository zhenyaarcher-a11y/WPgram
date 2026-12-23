package com.metrogram.app;

import com.metrogram.app.ui.SwipeBackActivity;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.ui.MetroCircleButton;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.ThemeManager;

public class EditProfileActivity extends SwipeBackActivity {
    private EditText fnEd, lnEd, bioEd, userEd;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.applyWindowBars(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(ThemeManager.bgColor(this));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setPadding(ThemeManager.dp(this, 12), ThemeManager.dp(this, 8), ThemeManager.dp(this, 12), ThemeManager.dp(this, 8));
        MetroCircleButton back = new MetroCircleButton(this, MetroCircleButton.IconType.BACK);
        back.setOnClickListener(v -> finish());
        top.addView(back, new LinearLayout.LayoutParams(ThemeManager.dp(this, 32), ThemeManager.dp(this, 32)));
        TextView hdr = new TextView(this);
        hdr.setText(Strings.get(this, "profile_hdr").toLowerCase(java.util.Locale.getDefault()));
        hdr.setTextSize(17);
        hdr.setTextColor(ThemeManager.textColor(this));
        hdr.setPadding(ThemeManager.dp(this, 12), 0, 0, 0);
        top.addView(hdr);
        root.addView(top);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        int p = ThemeManager.dp(this, 16);
        body.setPadding(p, p, p, p);

        fnEd = makeField(Strings.get(this, "first_name"));
        lnEd = makeField(Strings.get(this, "last_name"));
        bioEd = makeField(Strings.get(this, "bio"));
        userEd = makeField("@username");
        body.addView(fnEd);
        body.addView(lnEd);
        body.addView(bioEd);
        body.addView(userEd);

        Button save = new Button(this);
        save.setText(Strings.get(this, "save"));
        save.setBackgroundColor(ThemeManager.getAccentColor(this));
        save.setTextColor(0xFFFFFFFF);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, ThemeManager.dp(this, 48));
        slp.topMargin = ThemeManager.dp(this, 16);
        save.setOnClickListener(v -> {
            String q = "/update_my_profile?first_name=" + ApiClient.enc(fnEd.getText().toString())
                + "&last_name=" + ApiClient.enc(lnEd.getText().toString())
                + "&bio=" + ApiClient.enc(bioEd.getText().toString())
                + "&username=" + ApiClient.enc(userEd.getText().toString());
            ApiClient.getJson(this, q, (c, j, e) -> finish());
        });
        body.addView(save, slp);
        root.addView(body);
        setContentView(root);

        ApiClient.getJson(this, "/get_my_profile", (c, j, e) -> {
            if (c == 200 && j != null) {
                fnEd.setText(j.optString("first_name", ""));
                lnEd.setText(j.optString("last_name", ""));
                bioEd.setText(j.optString("bio", ""));
                userEd.setText(j.optString("username", ""));
            }
        });
    }

    private GradientDrawable makeWpFieldBg(boolean focused) {
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(0f);
        boolean light = ThemeManager.isLight(this);
        if (focused) {
            gd.setColor(0xFFFFFFFF);
            gd.setStroke(Math.max(2, ThemeManager.dp(this, 2)), ThemeManager.getAccentColor(this));
        } else {
            // Classic WP8 gray input boxes
            gd.setColor(light ? 0xFFE5E5E5 : 0xFFBFBFBF);
            gd.setStroke(Math.max(1, ThemeManager.dp(this, 1)), light ? 0xFFC8C8C8 : 0xFF9E9E9E);
        }
        return gd;
    }

    private EditText makeField(String hint) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setTextColor(0xFF000000);
        et.setHintTextColor(0xFF555555);
        et.setBackground(makeWpFieldBg(false));
        et.setOnFocusChangeListener((v, hasFocus) -> v.setBackground(makeWpFieldBg(hasFocus)));
        int pd = ThemeManager.dp(this, 10);
        et.setPadding(pd, pd, pd, pd);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = ThemeManager.dp(this, 10);
        et.setLayoutParams(lp);
        return et;
    }
}
