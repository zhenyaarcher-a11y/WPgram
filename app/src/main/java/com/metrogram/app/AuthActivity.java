package com.metrogram.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import com.metrogram.app.ui.MetroToggleSwitch;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.net.LocalServerManager;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.ThemeManager;

public class AuthActivity extends Activity {
    private static final String[][] COUNTRIES = {
        {"+7", "Россия / Казахстан (+7)", "Russia / Kazakhstan (+7)"},
        {"+380", "Украина (+380)", "Ukraine (+380)"},
        {"+375", "Беларусь (+375)", "Belarus (+375)"},
        {"+998", "Узбекистан (+998)", "Uzbekistan (+998)"},
        {"+996", "Кыргызстан (+996)", "Kyrgyzstan (+996)"},
        {"+992", "Таджикистан (+992)", "Tajikistan (+992)"},
        {"+994", "Азербайджан (+994)", "Azerbaijan (+994)"},
        {"+374", "Армения (+374)", "Armenia (+374)"},
        {"+995", "Грузия (+995)", "Georgia (+995)"},
        {"+373", "Молдова (+373)", "Moldova (+373)"},
        {"+1", "США / Канада (+1)", "USA / Canada (+1)"},
        {"+44", "Великобритания (+44)", "United Kingdom (+44)"},
        {"+49", "Германия (+49)", "Germany (+49)"},
        {"+33", "Франция (+33)", "France (+33)"},
        {"+90", "Турция (+90)", "Turkey (+90)"},
        {"+971", "ОАЭ (+971)", "UAE (+971)"},
        {"+86", "Китай (+86)", "China (+86)"},
        {"custom", "Другая страна (ввести код)", "Other country (enter code)"}
    };

    private boolean isEn() {
        return "en".equals(ThemeManager.getLang(this));
    }

    private String tr(String ru, String en) {
        return isEn() ? en : ru;
    }

    private LinearLayout panelQr, panelPhone, panelCode, panel2fa, panelBot;
    private ImageView qrImage;
    private TextView qrStatus, phoneStatus, codeStatus, pwdStatus, botStatus;
    private EditText codePrefixInput, phoneInput, codeInput, pwd2faInput, botTokenInput, serverEdit;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean qrActive = false;

    private final Runnable qrPollTask = new Runnable() {
        @Override
        public void run() {
            if (!qrActive) return;
            ApiClient.getJson(AuthActivity.this, "/check_auth", (c, j, e) -> {
                if (!qrActive) return;
                if (c == 200 && j != null && j.optBoolean("authorized", false)) {
                    qrActive = false;
                    goMain("account");
                    return;
                }
                handler.postDelayed(qrPollTask, 2000);
            });
        }
    };

    private final Runnable qrRefreshTask = new Runnable() {
        @Override
        public void run() {
            if (!qrActive) return;
            ApiClient.loadImage(AuthActivity.this, "/qr_image?_t=" + System.currentTimeMillis(), false, bmp -> {
                if (bmp != null && qrImage != null) qrImage.setImageBitmap(bmp);
            });
            handler.postDelayed(qrRefreshTask, 10000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.applyWindowBars(this);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(ThemeManager.bgColor(this));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = ThemeManager.dp(this, 18);
        root.setPadding(p, ThemeManager.dp(this, 22), p, p);

        TextView app = new TextView(this);
        app.setText("TELEGRAM");
        app.setTextSize(12);
        if (android.os.Build.VERSION.SDK_INT >= 21) app.setLetterSpacing(0.15f);
        app.setTextColor(ThemeManager.subTextColor(this));
        root.addView(app);

        panelQr = buildQrPanel();
        panelPhone = buildPhonePanel();
        panelCode = buildCodePanel();
        panel2fa = build2faPanel();
        panelBot = buildBotPanel();

        root.addView(panelQr);
        root.addView(panelPhone);
        root.addView(panelCode);
        root.addView(panel2fa);
        root.addView(panelBot);

        sv.addView(root);
        setContentView(sv);

        String mode = getIntent().getStringExtra("mode");
        showPanel("bot".equals(mode) ? panelBot : panelQr);
    }

    private void showPanel(LinearLayout target) {
        qrActive = (target == panelQr);
        handler.removeCallbacks(qrPollTask);
        handler.removeCallbacks(qrRefreshTask);

        panelQr.setVisibility(target == panelQr ? View.VISIBLE : View.GONE);
        panelPhone.setVisibility(target == panelPhone ? View.VISIBLE : View.GONE);
        panelCode.setVisibility(target == panelCode ? View.VISIBLE : View.GONE);
        panel2fa.setVisibility(target == panel2fa ? View.VISIBLE : View.GONE);
        panelBot.setVisibility(target == panelBot ? View.VISIBLE : View.GONE);

        if (qrActive) {
            LocalServerManager.ensureStarted(this);
            startQrWithRetry(0);
            handler.postDelayed(qrPollTask, 2000);
            handler.postDelayed(qrRefreshTask, 10000);
        }
    }

    private void startQrWithRetry(final int attempt) {
        if (!qrActive) return;
        ApiClient.getJson(this, "/qr_start", (c, j, e) -> {
            if (!qrActive) return;
            if (c == 200) {
                if (qrStatus != null) qrStatus.setText(tr("Ожидание сканирования...", "Waiting for scan..."));
                ApiClient.loadImage(this, "/qr_image?_t=" + System.currentTimeMillis(), false, bmp -> {
                    if (bmp != null && qrImage != null) {
                        qrImage.setImageBitmap(bmp);
                    } else if (attempt < 8) {
                        handler.postDelayed(() -> startQrWithRetry(attempt + 1), 1200);
                    }
                });
            } else if (c >= 400 && j != null && !j.optString("error", "").isEmpty()) {
                if (qrStatus != null) qrStatus.setText(tr("Ошибка QR: ", "QR error: ") + j.optString("error"));
            } else if (attempt < 8) {
                if (qrStatus != null) qrStatus.setText(tr("Запуск локального сервера...", "Starting local server..."));
                handler.postDelayed(() -> startQrWithRetry(attempt + 1), 1000);
            } else if (qrStatus != null) {
                String srvErr = LocalServerManager.getLastError();
                qrStatus.setText(srvErr != null ? srvErr : (tr("Ошибка сети", "Network error") + (e != null ? ": " + e : "")));
            }
        });
    }

    private TextView makePageTitle(String txt) {
        TextView tv = new TextView(this);
        tv.setText(txt);
        tv.setTextSize(30);
        tv.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        tv.setTextColor(ThemeManager.textColor(this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = ThemeManager.dp(this, 16);
        tv.setLayoutParams(lp);
        return tv;
    }

    private EditText makeInput(String hint, int inputType) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setInputType(inputType);
        et.setTextColor(ThemeManager.textColor(this));
        et.setHintTextColor(ThemeManager.subTextColor(this));
        et.setBackgroundColor(ThemeManager.isLight(this) ? 0xFFF2F2F2 : 0xFF141414);
        int pd = ThemeManager.dp(this, 12);
        et.setPadding(pd, pd, pd, pd);
        et.setSingleLine(true);
        return et;
    }

    private Button makeAccentBtn(String txt, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(txt);
        b.setBackgroundColor(ThemeManager.getAccentColor(this));
        b.setTextColor(0xFFFFFFFF);
        b.setAllCaps(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, ThemeManager.dp(this, 48));
        lp.topMargin = ThemeManager.dp(this, 12);
        b.setLayoutParams(lp);
        b.setOnClickListener(l);
        return b;
    }

    private Button makeOutlineBtn(String txt, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(txt);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setTextColor(ThemeManager.subTextColor(this));
        b.setAllCaps(false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, ThemeManager.dp(this, 44));
        lp.topMargin = ThemeManager.dp(this, 10);
        b.setLayoutParams(lp);
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout buildQrPanel() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.addView(makePageTitle(Strings.get(this, "qr_title")));

        serverEdit = makeInput("http://192.168.1.100:8080", InputType.TYPE_TEXT_VARIATION_URI);
        serverEdit.setText(ApiClient.getServerUrl(this));
        serverEdit.setVisibility(View.GONE);
        p.addView(serverEdit);

        qrImage = new ImageView(this);
        qrImage.setBackgroundColor(0xFFFFFFFF);
        int sz = ThemeManager.dp(this, 210);
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(sz, sz);
        qlp.gravity = Gravity.CENTER_HORIZONTAL;
        qlp.topMargin = ThemeManager.dp(this, 16);
        p.addView(qrImage, qlp);

        qrStatus = new TextView(this);
        qrStatus.setText(tr("Ожидание сканирования...", "Waiting for scan..."));
        qrStatus.setTextColor(ThemeManager.getAccentColor(this));
        qrStatus.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.topMargin = ThemeManager.dp(this, 10);
        p.addView(qrStatus, slp);

        p.addView(makeAccentBtn(tr("войти по номеру телефона →", "sign in with phone →"), v -> {
            ApiClient.setServerUrl(this, serverEdit.getText().toString());
            showPanel(panelPhone);
        }));
        p.addView(makeOutlineBtn(tr("использовать telegram бота (токен)", "use telegram bot (token)"), v -> {
            ApiClient.setServerUrl(this, serverEdit.getText().toString());
            showPanel(panelBot);
        }));
        p.addView(makeOutlineBtn(tr("сменить язык / language", "change language / язык"), v -> {
            startActivity(new Intent(this, WelcomeLangActivity.class));
            finish();
        }));
        return p;
    }

    private LinearLayout buildPhonePanel() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.addView(makePageTitle(Strings.get(this, "phone_title")));

        Spinner sp = new Spinner(this);
        String[] labels = new String[COUNTRIES.length];
        boolean en = isEn();
        for (int i = 0; i < COUNTRIES.length; i++) labels[i] = en ? COUNTRIES[i][2] : COUNTRIES[i][1];
        ArrayAdapter<String> ad = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, labels);
        sp.setAdapter(ad);
        p.addView(sp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
        rlp.topMargin = ThemeManager.dp(this, 10);

        codePrefixInput = makeInput("+7", InputType.TYPE_CLASS_PHONE);
        codePrefixInput.setText("+7");
        codePrefixInput.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ThemeManager.dp(this, 78), -2);
        clp.rightMargin = ThemeManager.dp(this, 8);

        phoneInput = makeInput("9001234567", InputType.TYPE_CLASS_PHONE);
        row.addView(codePrefixInput, clp);
        row.addView(phoneInput, new LinearLayout.LayoutParams(0, -2, 1f));
        p.addView(row, rlp);

        sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                String code = COUNTRIES[pos][0];
                if (!"custom".equals(code)) codePrefixInput.setText(code);
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        phoneStatus = new TextView(this);
        phoneStatus.setTextColor(0xFFFF4444);
        p.addView(phoneStatus);

        p.addView(makeAccentBtn(tr("ОТПРАВИТЬ КОД →", "SEND CODE →"), v -> {
            String pref = codePrefixInput.getText().toString().replaceAll("[^\\d+]", "");
            String num = phoneInput.getText().toString().replaceAll("[^\\d+]", "");
            if (num.isEmpty()) { phoneStatus.setText(tr("Введите номер!", "Enter phone number!")); return; }
            String full = num.startsWith("+") ? num : ((pref.startsWith("+") ? pref : "+" + pref) + num);
            phoneStatus.setTextColor(ThemeManager.getAccentColor(this));
            phoneStatus.setText(tr("Отправка...", "Sending..."));
            ApiClient.getJson(this, "/send_phone?phone=" + ApiClient.enc(full), (c, j, e) -> {
                if (c == 200) {
                    phoneStatus.setText("");
                    showPanel(panelCode);
                } else {
                    phoneStatus.setTextColor(0xFFFF4444);
                    String srvErr = LocalServerManager.getLastError();
                    phoneStatus.setText(j != null ? j.optString("error", tr("Ошибка", "Error")) : (srvErr != null ? srvErr : (tr("Ошибка сети", "Network error") + (e != null ? ": " + e : ""))));
                }
            });
        }));
        p.addView(makeOutlineBtn(tr("← вход по qr-коду", "← qr code login"), v -> showPanel(panelQr)));
        return p;
    }

    private LinearLayout buildCodePanel() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.addView(makePageTitle(Strings.get(this, "code_title")));

        codeInput = makeInput("12345", InputType.TYPE_CLASS_NUMBER);
        codeInput.setGravity(Gravity.CENTER);
        p.addView(codeInput);

        codeStatus = new TextView(this);
        p.addView(codeStatus);

        p.addView(makeAccentBtn(tr("ВОЙТИ В АККАУНТ →", "SIGN IN →"), v -> {
            String codeVal = codeInput.getText().toString().trim();
            if (codeVal.isEmpty()) return;
            ApiClient.getJson(this, "/send_code?code=" + ApiClient.enc(codeVal), (c, j, e) -> {
                if (c == 200 && j != null) {
                    if ("need_password".equals(j.optString("status"))) {
                        showPanel(panel2fa);
                    } else {
                        goMain("account");
                    }
                } else {
                    codeStatus.setTextColor(0xFFFF4444);
                    codeStatus.setText(j != null ? j.optString("error", tr("Неверный код", "Invalid code")) : tr("Ошибка", "Error"));
                }
            });
        }));
        p.addView(makeOutlineBtn(tr("отправить код повторно", "resend code"), v -> ApiClient.getJson(this, "/resend_code", null)));
        p.addView(makeOutlineBtn(tr("← другой номер", "← another number"), v -> showPanel(panelPhone)));
        return p;
    }

    private LinearLayout build2faPanel() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.addView(makePageTitle(Strings.get(this, "2fa_title")));

        pwd2faInput = makeInput("••••••••", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        p.addView(pwd2faInput);

        MetroToggleSwitch show = new MetroToggleSwitch(this, tr("Показать пароль", "Show password"));
        show.setOnCheckedChangeListener((btn, checked) -> {
            pwd2faInput.setInputType(checked
                ? (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
                : (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD));
        });
        p.addView(show);

        pwdStatus = new TextView(this);
        p.addView(pwdStatus);

        p.addView(makeAccentBtn(tr("ПОДТВЕРДИТЬ ПАРОЛЬ →", "CONFIRM PASSWORD →"), v -> {
            String pwd = pwd2faInput.getText().toString();
            if (pwd.isEmpty()) return;
            ApiClient.getJson(this, "/send_password?password=" + ApiClient.enc(pwd), (c, j, e) -> {
                if (c == 200) goMain("account");
                else {
                    pwdStatus.setTextColor(0xFFFF4444);
                    pwdStatus.setText(j != null ? j.optString("error", tr("Неверный пароль", "Wrong password")) : tr("Ошибка", "Error"));
                }
            });
        }));
        return p;
    }

    private LinearLayout buildBotPanel() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.addView(makePageTitle(Strings.get(this, "bot_title")));

        botTokenInput = makeInput("123456:ABC...", InputType.TYPE_CLASS_TEXT);
        p.addView(botTokenInput);

        botStatus = new TextView(this);
        p.addView(botStatus);

        p.addView(makeAccentBtn(tr("ПОДКЛЮЧИТЬ БОТА →", "CONNECT BOT →"), v -> {
            String tok = botTokenInput.getText().toString().trim();
            if (tok.isEmpty()) return;
            ApiClient.getJson(this, "/set_bot_token?token=" + ApiClient.enc(tok), (c, j, e) -> {
                if (c == 200) goMain("bot");
                else {
                    botStatus.setTextColor(0xFFFF4444);
                    botStatus.setText(tr("Неверный токен", "Invalid token"));
                }
            });
        }));
        p.addView(makeOutlineBtn(tr("личный аккаунт (QR / номер)", "personal account (QR / phone)"), v -> showPanel(panelQr)));
        return p;
    }

    private void goMain(String mode) {
        Intent it = new Intent(this, MainActivity.class);
        it.putExtra("mode", mode);
        startActivity(it);
        finish();
    }

    @Override
    protected void onDestroy() {
        qrActive = false;
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
