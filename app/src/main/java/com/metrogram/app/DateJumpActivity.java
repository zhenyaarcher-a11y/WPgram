package com.metrogram.app;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.metrogram.app.net.ApiClient;
import com.metrogram.app.ui.MetroCircleButton;
import com.metrogram.app.ui.SwipeBackActivity;
import com.metrogram.app.util.Strings;
import com.metrogram.app.util.ThemeManager;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;

public class DateJumpActivity extends SwipeBackActivity {
    private String chatId = "";
    private String threadId = "0";
    private int curYear;
    private int curMonth; // 0-based
    private int selYear, selMonth, selDay;
    private int todayYear, todayMonth, todayDay;

    private TextView monthTitleTv, yearTitleTv, statusTv;
    private View nextMonthBtn, nextYearBtn;
    private LinearLayout gridWrap;

    private final Map<String, Set<Integer>> monthDaysCache = new HashMap<>();
    private final Set<String> loadingMonths = new HashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeManager.applyWindowBars(this);

        chatId = getIntent().getStringExtra("cid");
        if (chatId == null) chatId = "";
        threadId = getIntent().getStringExtra("thread_id");
        if (threadId == null || threadId.isEmpty()) threadId = "0";

        Calendar now = Calendar.getInstance();
        todayYear = now.get(Calendar.YEAR);
        todayMonth = now.get(Calendar.MONTH);
        todayDay = now.get(Calendar.DAY_OF_MONTH);

        long initTs = getIntent().getLongExtra("ts", 0L);
        Calendar initCal = Calendar.getInstance();
        if (initTs > 0) initCal.setTimeInMillis(initTs * 1000L);
        selYear = initCal.get(Calendar.YEAR);
        selMonth = initCal.get(Calendar.MONTH);
        selDay = initCal.get(Calendar.DAY_OF_MONTH);

        curYear = selYear;
        curMonth = selMonth;

        String chatTitle = getIntent().getStringExtra("chat_title");
        if (chatTitle == null || chatTitle.isEmpty()) chatTitle = "WPGRAM";

        boolean en = Strings.isEn(this);
        int bg = ThemeManager.bgColor(this);
        int txt = ThemeManager.textColor(this);
        int sub = ThemeManager.subTextColor(this);
        int acc = ThemeManager.getAccentColor(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);
        root.setPadding(ThemeManager.dp(this, 16), ThemeManager.dp(this, 14), ThemeManager.dp(this, 16), ThemeManager.dp(this, 16));

        // Top bar
        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        MetroCircleButton backBtn = new MetroCircleButton(this, MetroCircleButton.IconType.BACK);
        int bSz = ThemeManager.dp(this, 32);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(bSz, bSz);
        blp.rightMargin = ThemeManager.dp(this, 12);
        backBtn.setOnClickListener(v -> finish());
        topRow.addView(backBtn, blp);

        TextView kTv = new TextView(this);
        kTv.setText(chatTitle.toUpperCase(Locale.US));
        kTv.setTextSize(12);
        kTv.setTypeface(Typeface.DEFAULT_BOLD);
        kTv.setTextColor(acc);
        kTv.setSingleLine(true);
        kTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        topRow.addView(kTv, new LinearLayout.LayoutParams(0, -2, 1f));
        root.addView(topRow);

        TextView pageTitle = new TextView(this);
        pageTitle.setText(en ? "jump to date" : "перейти к дате");
        pageTitle.setTextSize(32);
        pageTitle.setTypeface(ThemeManager.lightTypeface());
        pageTitle.setTextColor(txt);
        pageTitle.setPadding(0, ThemeManager.dp(this, 4), 0, ThemeManager.dp(this, 12));
        root.addView(pageTitle);

        // Year row
        LinearLayout yearRow = new LinearLayout(this);
        yearRow.setOrientation(LinearLayout.HORIZONTAL);
        yearRow.setGravity(Gravity.CENTER_VERTICAL);
        yearRow.setPadding(0, 0, 0, ThemeManager.dp(this, 6));

        TextView prevYearBtn = makeNavArrow("<");
        prevYearBtn.setOnClickListener(v -> {
            if (curYear > 2013) {
                curYear--;
                renderCalendar();
            }
        });
        yearTitleTv = new TextView(this);
        yearTitleTv.setTextSize(16);
        yearTitleTv.setTypeface(Typeface.DEFAULT_BOLD);
        yearTitleTv.setTextColor(acc);
        yearTitleTv.setGravity(Gravity.CENTER);
        yearTitleTv.setOnClickListener(v -> {
            curYear = todayYear;
            curMonth = todayMonth;
            renderCalendar();
        });
        TextView nyBtn = makeNavArrow(">");
        nextYearBtn = nyBtn;
        nyBtn.setOnClickListener(v -> {
            if (curYear < todayYear) {
                curYear++;
                if (curYear == todayYear && curMonth > todayMonth) curMonth = todayMonth;
                renderCalendar();
            }
        });
        yearRow.addView(prevYearBtn, new LinearLayout.LayoutParams(ThemeManager.dp(this, 44), ThemeManager.dp(this, 34)));
        yearRow.addView(yearTitleTv, new LinearLayout.LayoutParams(0, -2, 1f));
        yearRow.addView(nyBtn, new LinearLayout.LayoutParams(ThemeManager.dp(this, 44), ThemeManager.dp(this, 34)));
        root.addView(yearRow);

        // Month row
        LinearLayout monthRow = new LinearLayout(this);
        monthRow.setOrientation(LinearLayout.HORIZONTAL);
        monthRow.setGravity(Gravity.CENTER_VERTICAL);
        monthRow.setPadding(0, 0, 0, ThemeManager.dp(this, 10));

        TextView prevMonthBtn = makeNavArrow("<");
        prevMonthBtn.setOnClickListener(v -> {
            curMonth--;
            if (curMonth < 0) {
                curMonth = 11;
                curYear--;
            }
            renderCalendar();
        });
        monthTitleTv = new TextView(this);
        monthTitleTv.setTextSize(24);
        monthTitleTv.setTypeface(ThemeManager.lightTypeface());
        monthTitleTv.setTextColor(txt);
        monthTitleTv.setGravity(Gravity.CENTER);
        TextView nmBtn = makeNavArrow(">");
        nextMonthBtn = nmBtn;
        nmBtn.setOnClickListener(v -> {
            if (curYear > todayYear || (curYear == todayYear && curMonth >= todayMonth)) return;
            curMonth++;
            if (curMonth > 11) {
                curMonth = 0;
                curYear++;
            }
            renderCalendar();
        });
        monthRow.addView(prevMonthBtn, new LinearLayout.LayoutParams(ThemeManager.dp(this, 44), ThemeManager.dp(this, 40)));
        monthRow.addView(monthTitleTv, new LinearLayout.LayoutParams(0, -2, 1f));
        monthRow.addView(nmBtn, new LinearLayout.LayoutParams(ThemeManager.dp(this, 44), ThemeManager.dp(this, 40)));
        root.addView(monthRow);

        // Weekday headers (Mon - Sun)
        LinearLayout weekRow = new LinearLayout(this);
        weekRow.setOrientation(LinearLayout.HORIZONTAL);
        weekRow.setPadding(0, 0, 0, ThemeManager.dp(this, 6));
        String[] days = en
            ? new String[]{"MO", "TU", "WE", "TH", "FR", "SA", "SU"}
            : new String[]{"ПН", "ВТ", "СР", "ЧТ", "ПТ", "СБ", "ВС"};
        for (String d : days) {
            TextView wTv = new TextView(this);
            wTv.setText(d);
            wTv.setTextSize(11);
            wTv.setTypeface(Typeface.DEFAULT_BOLD);
            wTv.setTextColor(sub);
            wTv.setGravity(Gravity.CENTER);
            weekRow.addView(wTv, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        root.addView(weekRow);

        gridWrap = new LinearLayout(this);
        gridWrap.setOrientation(LinearLayout.VERTICAL);
        root.addView(gridWrap, new LinearLayout.LayoutParams(-1, 0, 1f));

        statusTv = new TextView(this);
        statusTv.setTextSize(12);
        statusTv.setTextColor(sub);
        statusTv.setGravity(Gravity.CENTER);
        statusTv.setPadding(0, ThemeManager.dp(this, 6), 0, ThemeManager.dp(this, 4));
        statusTv.setVisibility(View.GONE);
        root.addView(statusTv);

        // Bottom "Today" button
        TextView todayBtn = new TextView(this);
        todayBtn.setText(en ? "Today" : "Сегодня");
        todayBtn.setTextSize(16);
        todayBtn.setTypeface(ThemeManager.lightTypeface());
        todayBtn.setTextColor(0xFFFFFFFF);
        todayBtn.setBackgroundColor(acc);
        todayBtn.setGravity(Gravity.CENTER);
        todayBtn.setPadding(ThemeManager.dp(this, 16), ThemeManager.dp(this, 12), ThemeManager.dp(this, 16), ThemeManager.dp(this, 12));
        todayBtn.setOnClickListener(v -> returnDate(todayYear, todayMonth, todayDay));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.topMargin = ThemeManager.dp(this, 8);
        root.addView(todayBtn, tlp);

        setContentView(root);
        renderCalendar();
    }

    private TextView makeNavArrow(String sym) {
        TextView tv = new TextView(this);
        tv.setText(sym);
        tv.setTextSize(22);
        tv.setTypeface(ThemeManager.lightTypeface());
        tv.setTextColor(ThemeManager.textColor(this));
        tv.setGravity(Gravity.CENTER);
        tv.setBackgroundColor(ThemeManager.isLight(this) ? 0x10000000 : 0x14FFFFFF);
        return tv;
    }

    private void fetchMonthDays(final int year, final int month) {
        final String key = year + "-" + month;
        if (chatId.isEmpty() || monthDaysCache.containsKey(key) || loadingMonths.contains(key)) return;
        loadingMonths.add(key);
        ApiClient.getJson(this, "/get_month_days?id=" + ApiClient.enc(chatId)
                + "&thread_id=" + ApiClient.enc(threadId)
                + "&year=" + year + "&month=" + month, (c, j, e) -> {
            loadingMonths.remove(key);
            Set<Integer> set = new HashSet<>();
            if (c == 200 && j != null) {
                JSONArray arr = j.optJSONArray("days");
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        int d = arr.optInt(i, -1);
                        if (d > 0) set.add(d);
                    }
                }
            }
            monthDaysCache.put(key, set);
            if (curYear == year && curMonth == month) {
                renderCalendar();
            }
        });
    }

    private void renderCalendar() {
        boolean en = Strings.isEn(this);
        Calendar cal = Calendar.getInstance();
        cal.set(curYear, curMonth, 1);

        yearTitleTv.setText(String.valueOf(curYear));
        Locale loc = en ? Locale.US : new Locale("ru");
        String[] ruMonths = {"Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
                             "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"};
        String mName = en ? new SimpleDateFormat("MMMM", loc).format(cal.getTime()) : ruMonths[curMonth];
        monthTitleTv.setText(mName);

        boolean canNextYear = curYear < todayYear;
        boolean canNextMonth = curYear < todayYear || (curYear == todayYear && curMonth < todayMonth);
        if (nextYearBtn != null) nextYearBtn.setAlpha(canNextYear ? 1f : 0.25f);
        if (nextMonthBtn != null) nextMonthBtn.setAlpha(canNextMonth ? 1f : 0.25f);

        String key = curYear + "-" + curMonth;
        Set<Integer> activeDays = monthDaysCache.get(key);
        if (activeDays == null && !chatId.isEmpty()) {
            fetchMonthDays(curYear, curMonth);
            statusTv.setText(en ? "Checking dates..." : "Проверка дат...");
            statusTv.setVisibility(View.VISIBLE);
        } else if (activeDays != null && activeDays.isEmpty()) {
            statusTv.setText(en ? "No messages in this month" : "Нет сообщений в этом месяце");
            statusTv.setVisibility(View.VISIBLE);
        } else {
            statusTv.setVisibility(View.GONE);
        }

        gridWrap.removeAllViews();

        int dow = cal.get(Calendar.DAY_OF_WEEK); // Sun=1, Mon=2..Sat=7
        int offset = (dow + 5) % 7; // Mon=0..Sun=6
        int maxDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH);

        int acc = ThemeManager.getAccentColor(this);
        int txt = ThemeManager.textColor(this);
        int tileBg = ThemeManager.isLight(this) ? 0x10000000 : 0x14FFFFFF;
        int dimTxt = ThemeManager.isLight(this) ? 0x33000000 : 0x33FFFFFF;
        int margin = ThemeManager.dp(this, 2);
        int cellH = ThemeManager.dp(this, 48);

        int dayNum = 1;
        for (int r = 0; r < 6; r++) {
            if (dayNum > maxDays) break;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 7; c++) {
                int cellIdx = r * 7 + c;
                TextView cell = new TextView(this);
                cell.setGravity(Gravity.CENTER);
                cell.setTextSize(16);
                cell.setTypeface(ThemeManager.lightTypeface());

                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, cellH, 1f);
                clp.setMargins(margin, margin, margin, margin);

                if (cellIdx < offset || dayNum > maxDays) {
                    cell.setText("");
                    cell.setBackgroundColor(Color.TRANSPARENT);
                } else {
                    final int d = dayNum++;
                    boolean isFuture = (curYear > todayYear)
                        || (curYear == todayYear && curMonth > todayMonth)
                        || (curYear == todayYear && curMonth == todayMonth && d > todayDay);
                    boolean hasMessages = activeDays != null && activeDays.contains(d);

                    if (isFuture || (activeDays != null && !hasMessages) || activeDays == null) {
                        cell.setText(activeDays == null ? String.valueOf(d) : (hasMessages ? String.valueOf(d) : ""));
                        if (activeDays == null && !isFuture) {
                            cell.setTextColor(dimTxt);
                        } else {
                            cell.setText("");
                        }
                        cell.setBackgroundColor(Color.TRANSPARENT);
                    } else {
                        cell.setText(String.valueOf(d));
                        boolean isSelected = (curYear == selYear && curMonth == selMonth && d == selDay);
                        boolean isToday = (curYear == todayYear && curMonth == todayMonth && d == todayDay);
                        if (isSelected) {
                            cell.setBackgroundColor(acc);
                            cell.setTextColor(0xFFFFFFFF);
                            cell.setTypeface(Typeface.DEFAULT_BOLD);
                        } else if (isToday) {
                            cell.setBackgroundColor(tileBg);
                            cell.setTextColor(acc);
                            cell.setTypeface(Typeface.DEFAULT_BOLD);
                        } else {
                            cell.setBackgroundColor(tileBg);
                            cell.setTextColor(txt);
                        }
                        cell.setOnClickListener(v -> returnDate(curYear, curMonth, d));
                    }
                }
                row.addView(cell, clp);
            }
            gridWrap.addView(row);
        }
    }

    private void returnDate(int year, int month, int day) {
        Intent res = new Intent();
        res.putExtra("year", year);
        res.putExtra("month", month);
        res.putExtra("day", day);
        setResult(RESULT_OK, res);
        finish();
    }
}
