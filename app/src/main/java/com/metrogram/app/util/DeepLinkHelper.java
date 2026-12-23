package com.metrogram.app.util;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import com.metrogram.app.ChatActivity;
import com.metrogram.app.net.ApiClient;
import java.util.List;
import java.util.Locale;

public class DeepLinkHelper {

    public static boolean isTelegramLink(String rawUrl) {
        if (rawUrl == null || rawUrl.trim().isEmpty()) return false;
        String u = rawUrl.trim();
        if (!u.startsWith("tg:") && !u.contains("://")) u = "https://" + u;
        try {
            Uri uri = Uri.parse(u);
            String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.US) : "";
            String host = uri.getHost() != null ? uri.getHost().toLowerCase(Locale.US) : "";
            if (host.startsWith("www.")) host = host.substring(4);
            return "tg".equals(scheme) || "t.me".equals(host) || "telegram.me".equals(host) || "telegram.dog".equals(host);
        } catch (Exception e) {
            return false;
        }
    }

    public static void openTelegramLink(final Activity act, final String rawUrl, final boolean fallbackToBrowser) {
        openWithRetry(act, rawUrl, fallbackToBrowser, 0);
    }

    private static void openWithRetry(final Activity act, final String rawUrl, final boolean fallbackToBrowser, final int attempt) {
        if (act == null || act.isFinishing() || rawUrl == null || rawUrl.trim().isEmpty()) return;
        ApiClient.getJson(act, "/resolve_link?url=" + ApiClient.enc(rawUrl.trim()), (c, j, e) -> {
            if (act.isFinishing()) return;
            boolean notReady = (c == 200 && j != null && j.optBoolean("not_ready", false));
            boolean emptyResp = (c == 200 && j != null
                && j.optString("cid", "").isEmpty()
                && j.optString("lang_pack_id", "").isEmpty()
                && !j.optBoolean("needs_join", false));
            if ((c != 200 || notReady || (emptyResp && attempt < 3)) && attempt < 15) {
                new Handler(Looper.getMainLooper()).postDelayed(() -> openWithRetry(act, rawUrl, fallbackToBrowser, attempt + 1), 700);
                return;
            }
            if (c == 200 && j != null) {
                final String langPackId = j.optString("lang_pack_id", "");
                if (!langPackId.isEmpty()) {
                    final String natName = j.optString("native_name", langPackId);
                    final String engName = j.optString("name", langPackId);
                    int tot = j.optInt("total_count", 0);
                    int tr = j.optInt("translated_count", 0);
                    int pct = tot > 0 ? Math.min(100, Math.round(tr * 100f / tot)) : 100;
                    boolean en = Strings.isEn(act);
                    String msg = (en ? "Language: " : "Язык: ") + natName
                        + (!engName.equals(natName) ? (" (" + engName + ")") : "")
                        + "\n" + (en ? "Translated: " : "Переведено: ") + pct + "% (" + tr + "/" + tot + ")";
                    new AlertDialog.Builder(act)
                        .setTitle(en ? "Language Pack" : "Языковой пакет")
                        .setMessage(msg)
                        .setPositiveButton(en ? "Apply" : "Применить", (d, w) -> {
                            ApiClient.getJson(act, "/apply_language_pack?id=" + ApiClient.enc(langPackId), (lc, lj, le) -> {
                                if (act.isFinishing()) return;
                                if (lc == 200 && lj != null && lj.optBoolean("ok", false)) {
                                    String id = lj.optString("id", langPackId);
                                    String nName = lj.optString("native_name", natName);
                                    String bId = lj.optString("base_id", "");
                                    org.json.JSONObject strs = lj.optJSONObject("strings");
                                    if (strs != null) Strings.saveCustomPackStrings(act, id, strs);
                                    boolean baseEn = !ThemeManager.isRussianFallbackPack(id, bId);
                                    ThemeManager.setCustomLang(act, id, nName, baseEn);
                                    Toast.makeText(act, Strings.get(act, "custom_lang_applied"), Toast.LENGTH_SHORT).show();
                                    Intent restart = new Intent(act, com.metrogram.app.MainActivity.class);
                                    restart.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                                    act.startActivity(restart);
                                    act.finish();
                                } else {
                                    Toast.makeText(act, Strings.get(act, "custom_lang_err"), Toast.LENGTH_SHORT).show();
                                }
                            });
                        })
                        .setNegativeButton(Strings.get(act, "cancel"), null)
                        .show();
                    return;
                }
                String cid = j.optString("cid", "");
                if (!cid.isEmpty()) {
                    openChat(act, cid, j.optString("title", Strings.isEn(act) ? "Chat" : "Чат"), j.optString("type", "private"), j.optLong("jump_msg_id", 0), j.optString("start_param", ""));
                    return;
                }
                if (j.optBoolean("needs_join", false)) {
                    final String inviteUrl = j.optString("invite_url", rawUrl);
                    String title = j.optString("title", "");
                    int mc = j.optInt("member_count", 0);
                    boolean en = Strings.isEn(act);
                    String msg = title.isEmpty()
                        ? (en ? "Join this chat via invite link?" : "Присоединиться к чату по ссылке?")
                        : (en ? ("Join \"" + title + "\"" + (mc > 0 ? " (" + mc + " members)?" : "?"))
                              : ("Присоединиться к «" + title + "»" + (mc > 0 ? " (" + mc + " уч.)?" : "?")));
                    new AlertDialog.Builder(act)
                        .setTitle(en ? "Invite Link" : "Приглашение")
                        .setMessage(msg)
                        .setPositiveButton(en ? "Join" : "Вступить", (d, w) -> {
                            ApiClient.getJson(act, "/join_invite_link?url=" + ApiClient.enc(inviteUrl), (jc, jj, je) -> {
                                if (act.isFinishing()) return;
                                if (jc == 200 && jj != null && jj.optBoolean("ok", false) && !jj.optString("cid", "").isEmpty()) {
                                    openChat(act, jj.optString("cid"), jj.optString("title", title), jj.optString("type", "group"), 0, "");
                                } else if (jj != null && jj.optBoolean("request_sent", false)) {
                                    Toast.makeText(act, en ? "Join request sent" : "Заявка на вступление отправлена", Toast.LENGTH_SHORT).show();
                                } else {
                                    Toast.makeText(act, en ? "Failed to join chat" : "Не удалось вступить в чат", Toast.LENGTH_SHORT).show();
                                }
                            });
                        })
                        .setNegativeButton(en ? "Cancel" : "Отмена", null)
                        .show();
                    return;
                }
            }
            if (fallbackToBrowser) {
                openInExternalBrowser(act, rawUrl);
            } else {
                Toast.makeText(act, Strings.isEn(act) ? "Link not found" : "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private static void openChat(Activity act, String cid, String title, String type, long jumpMsgId, String startParam) {
        Intent it = new Intent(act, ChatActivity.class);
        it.putExtra("cid", cid);
        it.putExtra("title", title);
        it.putExtra("type", type);
        if (jumpMsgId > 0) it.putExtra("jump_msg_id", jumpMsgId);
        if (startParam != null && !startParam.isEmpty()) it.putExtra("start_param", startParam);
        act.startActivity(it);
    }

    public static void openInExternalBrowser(Activity act, String rawUrl) {
        if (act == null || rawUrl == null || rawUrl.trim().isEmpty()) return;
        String u = rawUrl.trim();
        if (!u.contains("://")) u = "https://" + u;
        try {
            Uri uri = Uri.parse(u);
            Intent base = new Intent(Intent.ACTION_VIEW, uri);
            List<ResolveInfo> list = act.getPackageManager().queryIntentActivities(base, 0);
            String myPkg = act.getPackageName();
            if (list != null) {
                for (ResolveInfo ri : list) {
                    if (ri.activityInfo != null && !myPkg.equals(ri.activityInfo.packageName)) {
                        Intent targeted = new Intent(Intent.ACTION_VIEW, uri);
                        targeted.setPackage(ri.activityInfo.packageName);
                        act.startActivity(targeted);
                        return;
                    }
                }
            }
            act.startActivity(base);
        } catch (Exception ex) {
            Toast.makeText(act, Strings.isEn(act) ? "Failed to open link" : "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show();
        }
    }
}
