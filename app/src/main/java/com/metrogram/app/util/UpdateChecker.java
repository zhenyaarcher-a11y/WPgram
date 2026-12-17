package com.metrogram.app.util;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class UpdateChecker {
    public static final String GITHUB_OWNER = "zhenyaarcher-a11y";
    public static final String GITHUB_REPO = "WPgram";
    private static volatile boolean checkInFlight = false;
    private static volatile boolean promptedThisSession = false;
    private static volatile long lastSuccessfulCheckMs = 0L;
    private static final long AUTO_CHECK_COOLDOWN_MS = 15L * 60L * 1000L;
    private static String pendingUpdateUrl = null;

    public static String getCurrentVersion(Activity act) {
        try {
            PackageInfo pi = act.getPackageManager().getPackageInfo(act.getPackageName(), 0);
            return pi.versionName != null ? pi.versionName : "1.0";
        } catch (Exception e) {
            return "1.0";
        }
    }

    private static int getCurrentVersionCode(Activity act) {
        try {
            PackageInfo pi = act.getPackageManager().getPackageInfo(act.getPackageName(), 0);
            return pi.versionCode;
        } catch (Exception e) {
            return 1;
        }
    }

    public static void openFDroidPage(Activity act) {
        String pkg = act.getPackageName();
        try {
            act.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("fdroid.app://details?id=" + pkg)));
            return;
        } catch (Exception ignored) {}
        try {
            act.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://f-droid.org/packages/" + pkg + "/")));
        } catch (Exception ex) {
            Toast.makeText(act, Strings.isEn(act) ? "Could not open F-Droid" : "Не удалось открыть F-Droid", Toast.LENGTH_SHORT).show();
        }
    }

    private static void checkFDroid(final Activity act, final boolean manual) {
        new Thread(() -> {
            try {
                URL url = new URL("https://f-droid.org/api/v1/packages/" + act.getPackageName());
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(10000);
                conn.setRequestProperty("Accept", "application/json");
                conn.setRequestProperty("User-Agent", "WPgram-Android");
                int code = conn.getResponseCode();
                if (code != 200) {
                    conn.disconnect();
                    if (manual) {
                        act.runOnUiThread(() -> openFDroidPage(act));
                    }
                    return;
                }
                InputStream is = conn.getInputStream();
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
                is.close();
                conn.disconnect();

                JSONObject pkgJson = new JSONObject(bos.toString("UTF-8"));
                int suggestedCode = pkgJson.optInt("suggestedVersionCode", 0);
                int localCode = getCurrentVersionCode(act);
                String remoteVer = "";
                JSONArray pkgs = pkgJson.optJSONArray("packages");
                if (pkgs != null && pkgs.length() > 0) {
                    JSONObject first = pkgs.optJSONObject(0);
                    if (first != null) remoteVer = first.optString("versionName", "");
                }
                final String localVer = getCurrentVersion(act);
                boolean hasUpdate = suggestedCode > localCode || (!remoteVer.isEmpty() && compareVersions(remoteVer, localVer) > 0);
                if (!hasUpdate) {
                    if (manual) {
                        act.runOnUiThread(() -> Toast.makeText(act,
                            (Strings.isEn(act) ? "You are on the latest version: " : "У вас последняя версия: ") + localVer,
                            Toast.LENGTH_SHORT).show());
                    }
                    return;
                }
                final String verLabel = remoteVer.isEmpty() ? ("#" + suggestedCode) : remoteVer;
                act.runOnUiThread(() -> {
                    if (act.isFinishing()) return;
                    ThemeManager.alert(act)
                        .setTitle(Strings.isEn(act) ? ("Update available " + verLabel) : ("Доступно обновление " + verLabel))
                        .setMessage(Strings.isEn(act) ? "A new version of WPgram is available on F-Droid." : "Новая версия WPgram доступна в F-Droid.")
                        .setPositiveButton(Strings.isEn(act) ? "Open F-Droid" : "Открыть F-Droid", (d, w) -> openFDroidPage(act))
                        .setNegativeButton(Strings.isEn(act) ? "Later" : "Позже", null)
                        .show();
                });
            } catch (Exception ex) {
                if (manual) act.runOnUiThread(() -> openFDroidPage(act));
            }
        }).start();
    }

    public static void resetAutoCheckCooldown() {
        lastSuccessfulCheckMs = 0L;
        promptedThisSession = false;
    }

    private static boolean shouldSkipAutoCheck() {
        if (checkInFlight || promptedThisSession) return true;
        long last = lastSuccessfulCheckMs;
        return last > 0L && (System.currentTimeMillis() - last) < AUTO_CHECK_COOLDOWN_MS;
    }

    private static String fetchGithubBody(String apiUrl) throws Exception {
        URL url = new URL(apiUrl);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(10000);
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        conn.setRequestProperty("User-Agent", "WPgram-Android");
        int code = conn.getResponseCode();
        if (code != 200) {
            conn.disconnect();
            return null;
        }
        InputStream is = conn.getInputStream();
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
        is.close();
        conn.disconnect();
        return bos.toString("UTF-8");
    }

    public static void check(final Activity act, final boolean manual) {
        if (act == null) return;
        if (!com.metrogram.app.BuildConfig.SELF_UPDATE_ENABLED) {
            if (!manual && shouldSkipAutoCheck()) return;
            if (!manual) lastSuccessfulCheckMs = System.currentTimeMillis();
            checkFDroid(act, manual);
            return;
        }
        if (!manual && shouldSkipAutoCheck()) return;
        if (checkInFlight) return;
        checkInFlight = true;
        new Thread(() -> {
            try {
                final boolean allowPrerelease = ThemeManager.isIncludePrereleaseUpdates(act);
                JSONObject rel = null;
                if (allowPrerelease) {
                    String listBody = fetchGithubBody("https://api.github.com/repos/" + GITHUB_OWNER + "/" + GITHUB_REPO + "/releases?per_page=10");
                    if (listBody != null) {
                        JSONArray arr = new JSONArray(listBody);
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject item = arr.optJSONObject(i);
                            if (item != null && !item.optBoolean("draft", false)) {
                                rel = item;
                                break;
                            }
                        }
                    }
                } else {
                    String body = fetchGithubBody("https://api.github.com/repos/" + GITHUB_OWNER + "/" + GITHUB_REPO + "/releases/latest");
                    if (body != null) {
                        JSONObject item = new JSONObject(body);
                        if (!item.optBoolean("draft", false) && !item.optBoolean("prerelease", false)) {
                            rel = item;
                        }
                    }
                }
                if (rel == null) {
                    lastSuccessfulCheckMs = System.currentTimeMillis();
                    if (manual) act.runOnUiThread(() -> Toast.makeText(act, Strings.isEn(act) ? "No releases found yet" : "Релизов на GitHub пока нет", Toast.LENGTH_SHORT).show());
                    return;
                }
                lastSuccessfulCheckMs = System.currentTimeMillis();
                final String tag = rel.optString("tag_name", "").trim();
                final String notes = rel.optString("body", "").trim();
                JSONArray assets = rel.optJSONArray("assets");
                String apkUrl = null;
                long apkSize = 0;
                String fallbackApkUrl = null;
                long fallbackApkSize = 0;
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject a = assets.optJSONObject(i);
                        if (a == null) continue;
                        String name = a.optString("name", "").toLowerCase(java.util.Locale.US);
                        if (name.endsWith(".apk")) {
                            String dl = a.optString("browser_download_url", "");
                            long sz = a.optLong("size", 0L);
                            if (name.contains("github") || !name.contains("fdroid")) {
                                apkUrl = dl;
                                apkSize = sz;
                                break;
                            } else if (fallbackApkUrl == null) {
                                fallbackApkUrl = dl;
                                fallbackApkSize = sz;
                            }
                        }
                    }
                }
                if (apkUrl == null || apkUrl.isEmpty()) {
                    apkUrl = fallbackApkUrl;
                    apkSize = fallbackApkSize;
                }
                final String localVer = getCurrentVersion(act);
                if (apkUrl == null || apkUrl.isEmpty() || compareVersions(tag, localVer) <= 0) {
                    if (manual) {
                        act.runOnUiThread(() -> Toast.makeText(act,
                            (Strings.isEn(act) ? "You are on the latest version: " : "У вас последняя версия: ") + localVer,
                            Toast.LENGTH_SHORT).show());
                    }
                    return;
                }
                final String dlUrl = apkUrl;
                final long dlSize = apkSize;
                act.runOnUiThread(() -> {
                    if (act.isFinishing() || (Build.VERSION.SDK_INT >= 17 && act.isDestroyed())) return;
                    promptedThisSession = true;
                    String szStr = dlSize > 0 ? String.format(java.util.Locale.US, (Strings.isEn(act) ? " (%.1f MB)" : " (%.1f МБ)"), dlSize / (1024.0 * 1024.0)) : "";
                    String msg = (notes.isEmpty() ? (Strings.isEn(act) ? "New version available on GitHub." : "Доступна новая версия на GitHub.") : notes) + "\n\n" + tag + szStr;
                    ThemeManager.alert(act)
                        .setTitle(Strings.isEn(act) ? ("Update available " + tag) : ("Доступно обновление " + tag))
                        .setMessage(msg)
                        .setPositiveButton(Strings.isEn(act) ? "Download & Install" : "Скачать и установить", (d, w) -> ensureInstallPermissionThenDownload(act, dlUrl))
                        .setNegativeButton(Strings.isEn(act) ? "Later" : "Позже", null)
                        .show();
                });
            } catch (Exception ex) {
                if (manual) act.runOnUiThread(() -> Toast.makeText(act, Strings.isEn(act) ? "Update check failed" : "Не удалось проверить обновления", Toast.LENGTH_SHORT).show());
            } finally {
                checkInFlight = false;
            }
        }).start();
    }

    public static void onResume(Activity act) {
        if (act == null) return;
        if (pendingUpdateUrl != null && hasInstallPermission(act)) {
            String url = pendingUpdateUrl;
            pendingUpdateUrl = null;
            downloadAndInstall(act, url);
            return;
        }
        check(act, false);
    }

    private static boolean hasInstallPermission(Activity act) {
        if (Build.VERSION.SDK_INT >= 26) {
            return act.getPackageManager().canRequestPackageInstalls();
        }
        try {
            return Settings.Secure.getInt(act.getContentResolver(), Settings.Secure.INSTALL_NON_MARKET_APPS, 1) == 1;
        } catch (Exception e) {
            return true;
        }
    }

    private static void ensureInstallPermissionThenDownload(final Activity act, final String dlUrl) {
        if (hasInstallPermission(act)) {
            pendingUpdateUrl = null;
            downloadAndInstall(act, dlUrl);
            return;
        }
        boolean en = Strings.isEn(act);
        ThemeManager.alert(act)
            .setTitle(en ? "Install permission required" : "Нужно разрешение на установку")
            .setMessage(en
                ? "Before downloading the update, allow installing apps from unknown sources for WPgram."
                : "Перед скачиванием обновления разрешите установку приложений из неизвестных источников для WPgram.")
            .setPositiveButton(en ? "Settings" : "Разрешить", (d, w) -> {
                pendingUpdateUrl = dlUrl;
                try {
                    if (Build.VERSION.SDK_INT >= 26) {
                        act.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + act.getPackageName())));
                    } else {
                        act.startActivity(new Intent(Settings.ACTION_SECURITY_SETTINGS));
                    }
                } catch (Exception ex) {
                    pendingUpdateUrl = null;
                    Toast.makeText(act, en ? "Open Settings manually" : "Откройте настройки вручную", Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton(Strings.get(act, "cancel"), (d, w) -> pendingUpdateUrl = null)
            .show();
    }

    private static void downloadAndInstall(final Activity act, final String dlUrl) {
        final com.metrogram.app.ui.MetroDialog prog = ThemeManager.alert(act)
            .setTitle(Strings.isEn(act) ? "Downloading update..." : "Скачивание обновления...")
            .setMessage("0%")
            .setCancelable(false)
            .create();
        prog.show();

        new Thread(() -> {
            File apkFile = new File(act.getCacheDir(), "wpgram_update.apk");
            try {
                URL url = new URL(dlUrl);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(60000);
                if (conn.getResponseCode() == 200) {
                    long total = conn.getContentLength();
                    InputStream is = conn.getInputStream();
                    FileOutputStream fos = new FileOutputStream(apkFile);
                    byte[] buf = new byte[16384];
                    long dl = 0;
                    long lastUi = 0;
                    int n;
                    while ((n = is.read(buf)) > 0) {
                        fos.write(buf, 0, n);
                        dl += n;
                        long now = System.currentTimeMillis();
                        if (now - lastUi >= 150) {
                            lastUi = now;
                            final int pct = total > 0 ? (int) ((dl * 100L) / total) : -1;
                            final String txt = pct >= 0
                                ? String.format(java.util.Locale.US, (Strings.isEn(act) ? "%d%% (%.1f / %.1f MB)" : "%d%% (%.1f / %.1f МБ)"), pct, dl / (1024.0 * 1024.0), total / (1024.0 * 1024.0))
                                : String.format(java.util.Locale.US, (Strings.isEn(act) ? "%.1f MB" : "%.1f МБ"), dl / (1024.0 * 1024.0));
                            act.runOnUiThread(() -> { if (prog.isShowing()) prog.setMessage(txt); });
                        }
                    }
                    fos.flush();
                    fos.close();
                    is.close();
                    conn.disconnect();
                    act.runOnUiThread(() -> {
                        if (prog.isShowing()) prog.dismiss();
                        installApk(act, apkFile);
                    });
                    return;
                }
            } catch (Exception ignored) {}
            act.runOnUiThread(() -> {
                if (prog.isShowing()) prog.dismiss();
                Toast.makeText(act, Strings.isEn(act) ? "Download error" : "Ошибка скачивания APK", Toast.LENGTH_SHORT).show();
            });
        }).start();
    }

    private static void installApk(Activity act, File apkFile) {
        if (Build.VERSION.SDK_INT >= 26 && !act.getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(act, Strings.isEn(act) ? "Allow installing updates for WPgram" : "Разрешите установку обновлений для WPgram", Toast.LENGTH_LONG).show();
            try {
                act.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + act.getPackageName())));
            } catch (Exception ignored) {}
            return;
        }
        try {
            Uri uri;
            if (Build.VERSION.SDK_INT >= 24) {
                uri = androidx.core.content.FileProvider.getUriForFile(act, act.getPackageName() + ".fileprovider", apkFile);
            } else {
                uri = Uri.fromFile(apkFile);
            }
            Intent it = new Intent(Intent.ACTION_VIEW);
            it.setDataAndType(uri, "application/vnd.android.package-archive");
            it.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            act.startActivity(it);
        } catch (Exception ex) {
            Toast.makeText(act, (Strings.isEn(act) ? "Failed to open installer" : "Не удалось открыть установщик"), Toast.LENGTH_SHORT).show();
        }
    }

    private static int compareVersions(String remoteRaw, String localRaw) {
        String r = remoteRaw.replaceAll("^[^0-9]*", "");
        String l = localRaw.replaceAll("^[^0-9]*", "");
        if (r.isEmpty()) return 0;
        String[] rp = r.split("[^0-9]+");
        String[] lp = l.isEmpty() ? new String[]{"0"} : l.split("[^0-9]+");
        int len = Math.max(rp.length, lp.length);
        for (int i = 0; i < len; i++) {
            int rv = (i < rp.length && !rp[i].isEmpty()) ? Integer.parseInt(rp[i]) : 0;
            int lv = (i < lp.length && !lp[i].isEmpty()) ? Integer.parseInt(lp[i]) : 0;
            if (rv != lv) return Integer.compare(rv, lv);
        }
        return 0;
    }
}
