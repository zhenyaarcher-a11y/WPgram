package com.metrogram.app.net;

import android.graphics.Bitmap;
import android.graphics.Color;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public class JavaLocalServer {
    private static volatile boolean running = false;
    private static TdLibEngine td;
    private static final ExecutorService POOL = Executors.newFixedThreadPool(8);

    public static synchronized void start(File filesDir, int port) throws IOException {
        if (running) return;
        td = TdLibEngine.get(filesDir);
        final ServerSocket ss = new ServerSocket(port, 50, InetAddress.getByName("127.0.0.1"));
        running = true;

        Thread srv = new Thread(() -> {
            while (running) {
                try {
                    final Socket sock = ss.accept();
                    POOL.execute(() -> handleClient(sock));
                } catch (Throwable ignored) {}
            }
        });
        srv.setDaemon(true);
        srv.start();
    }

    private static void handleClient(Socket sock) {
        try (Socket s = sock) {
            InputStream rawIn = s.getInputStream();
            ByteArrayOutputStream hdrBuf = new ByteArrayOutputStream();
            int prev4 = 0, b;
            while ((b = rawIn.read()) != -1) {
                hdrBuf.write(b);
                prev4 = ((prev4 << 8) | (b & 0xFF));
                if (prev4 == 0x0D0A0D0A) break;
                if (hdrBuf.size() > 16384) break;
            }
            String hdrStr = hdrBuf.toString("UTF-8");
            String[] hdrLines = hdrStr.split("\r\n");
            if (hdrLines.length == 0) return;
            String[] parts = hdrLines[0].split(" ");
            if (parts.length < 2) return;
            String method = parts[0];
            String fullUrl = parts[1];
            String path = fullUrl;
            Map<String, String> params = new HashMap<>();
            int qIdx = fullUrl.indexOf('?');
            if (qIdx >= 0) {
                path = fullUrl.substring(0, qIdx);
                for (String kv : fullUrl.substring(qIdx + 1).split("&")) {
                    int eq = kv.indexOf('=');
                    if (eq > 0) {
                        params.put(URLDecoder.decode(kv.substring(0, eq), "UTF-8"),
                                   URLDecoder.decode(kv.substring(eq + 1), "UTF-8"));
                    }
                }
            }
            int contentLen = 0;
            String contentType = "";
            String rangeHdr = null;
            for (String hl : hdrLines) {
                int c = hl.indexOf(':');
                if (c > 0) {
                    String k = hl.substring(0, c).trim().toLowerCase(Locale.US);
                    String v = hl.substring(c + 1).trim();
                    if ("content-length".equals(k)) try { contentLen = Integer.parseInt(v); } catch (Exception ignored) {}
                    if ("content-type".equals(k)) contentType = v;
                    if ("range".equals(k)) rangeHdr = v;
                }
            }
            OutputStream out = s.getOutputStream();

            if ("POST".equalsIgnoreCase(method) && "/create_poll".equals(path) && contentLen > 0) {
                byte[] body = new byte[contentLen];
                int off = 0, n;
                while (off < contentLen && (n = rawIn.read(body, off, contentLen - off)) > 0) off += n;
                try {
                    JSONObject req = new JSONObject(new String(body, "UTF-8"));
                    long cid = parseLong(req.optString("cid"));
                    long tid = parseLong(req.optString("thread_id", "0"));
                    long rid = req.optLong("reply_to_id", 0L);
                    sendJson(out, 200, td.createPoll(cid, tid, rid, req.toString()).toString());
                } catch (Exception ex) {
                    sendJson(out, 400, new JSONObject().put("ok", false).put("error", ex.getMessage()).toString());
                }
                return;
            }
            if ("POST".equalsIgnoreCase(method) && "/send_local_album".equals(path) && contentLen > 0) {
                byte[] body = new byte[contentLen];
                int off = 0, n;
                while (off < contentLen && (n = rawIn.read(body, off, contentLen - off)) > 0) off += n;
                try {
                    JSONObject req = new JSONObject(new String(body, "UTF-8"));
                    long cid = parseLong(req.optString("cid"));
                    String caption = req.optString("caption", "");
                    JSONArray arr = req.optJSONArray("items");
                    List<File> fList = new ArrayList<>();
                    List<Boolean> vList = new ArrayList<>();
                    if (arr != null) {
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject it = arr.getJSONObject(i);
                            fList.add(new File(it.getString("path")));
                            vList.add(it.optBoolean("video", false));
                        }
                    }
                    td.sendAlbum(cid, parseLong(req.optString("thread_id", "0")), fList, vList, caption, req.optInt("ttl", 0), req.optLong("reply_to_id", 0L));
                    sendJson(out, 200, "{\"ok\":true}");
                } catch (Exception ex) {
                    sendJson(out, 400, new JSONObject().put("error", ex.getMessage()).toString());
                }
                return;
            }
            if ("POST".equalsIgnoreCase(method) && ("/batch_delete_chats".equals(path) || "/batch_pin_chats".equals(path) || "/batch_read_chats".equals(path) || "/batch_archive_chats".equals(path)) && contentLen > 0) {
                byte[] body = new byte[contentLen];
                int off = 0, n;
                while (off < contentLen && (n = rawIn.read(body, off, contentLen - off)) > 0) off += n;
                try {
                    JSONObject req = new JSONObject(new String(body, "UTF-8"));
                    JSONArray cids = req.optJSONArray("cids");
                    if (cids != null) {
                        for (int i = 0; i < cids.length(); i++) {
                            long cid = parseLong(cids.optString(i));
                            if (cid == 0) continue;
                            if ("/batch_delete_chats".equals(path)) td.deleteChat(cid);
                            else if ("/batch_pin_chats".equals(path)) td.togglePinChat(cid);
                            else if ("/batch_archive_chats".equals(path)) td.toggleArchiveChat(cid, true);
                            else if ("/batch_read_chats".equals(path)) td.markChatAsRead(cid);
                        }
                    }
                    sendJson(out, 200, "{\"ok\":true}");
                } catch (Exception ex) {
                    sendJson(out, 400, new JSONObject().put("error", ex.getMessage()).toString());
                }
                return;
            }
            if ("POST".equalsIgnoreCase(method) && ("/upload_photo".equals(path) || "/upload_video".equals(path) || "/upload_file".equals(path) || "/upload_voice".equals(path) || "/upload_video_note".equals(path)) && contentLen > 0) {
                byte[] body = new byte[contentLen];
                int off = 0, n;
                while (off < contentLen && (n = rawIn.read(body, off, contentLen - off)) > 0) off += n;
                String kind = "/upload_video".equals(path) ? "video"
                    : ("/upload_file".equals(path) ? "file"
                    : ("/upload_voice".equals(path) ? "voice"
                    : ("/upload_video_note".equals(path) ? "video_note" : "photo")));
                String origName = params.get("name");
                if (origName == null || origName.trim().isEmpty()) {
                    origName = extractMultipartFilename(body);
                }
                String ext = ("video".equals(kind) || "video_note".equals(kind)) ? ".mp4"
                    : ("voice".equals(kind) ? ".m4a"
                    : ("file".equals(kind) ? ".bin" : ".jpg"));
                if ("file".equals(kind) && origName != null) {
                    int dot = origName.lastIndexOf('.');
                    if (dot > 0 && dot < origName.length() - 1) {
                        String candExt = origName.substring(dot).replaceAll("[^a-zA-Z0-9.]", "");
                        if (candExt.length() >= 2 && candExt.length() <= 12) ext = candExt;
                    }
                }
                File tmp = File.createTempFile("up_", ext);
                extractMultipartFile(body, contentType, tmp);
                try {
                    td.sendMedia(parseLong(params.get("id")), parseLong(params.get("thread_id")), tmp, kind, (int) parseLong(params.get("dur")), parseLong(params.get("reply_to_id")), origName);
                    sendJson(out, 200, "{\"ok\":true}");
                } catch (Exception ex) {
                    sendJson(out, 400, new JSONObject().put("error", ex.getMessage()).toString());
                }
                return;
            }

            if ("/check_auth".equals(path)) {
                JSONObject o = new JSONObject();
                o.put("authorized", td.authorized);
                o.put("bot_ready", td.authorized && "bot".equals(td.mode));
                o.put("auth_checked", td.authChecked);
                o.put("mode", td.mode);
                sendJson(out, 200, o.toString());
            } else if ("/qr_start".equals(path)) {
                try {
                    td.startQr();
                    sendJson(out, 200, "{\"ok\":true}");
                } catch (Exception ex) {
                    sendJson(out, 400, new JSONObject().put("error", ex.getMessage()).toString());
                }
            } else if ("/qr_image".equals(path) || "/qr_code.png".equals(path)) {
                String link = td.qrLink;
                if (link == null || link.isEmpty()) {
                    sendBytes(out, 404, "text/plain", new byte[0]);
                } else {
                    byte[] png = renderQrPng(link, 420);
                    sendBytes(out, 200, "image/png", png);
                }
            } else if ("/send_phone".equals(path)) {
                try {
                    td.sendPhone(params.get("phone"));
                    sendJson(out, 200, "{\"ok\":true}");
                } catch (Exception ex) {
                    sendJson(out, 400, new JSONObject().put("error", ex.getMessage()).toString());
                }
            } else if ("/send_code".equals(path)) {
                try {
                    String st = td.sendCode(params.get("code"));
                    sendJson(out, 200, new JSONObject().put("status", st).toString());
                } catch (Exception ex) {
                    sendJson(out, 400, new JSONObject().put("error", ex.getMessage()).toString());
                }
            } else if ("/send_password".equals(path)) {
                try {
                    td.sendPassword(params.get("password"));
                    sendJson(out, 200, "{\"ok\":true}");
                } catch (Exception ex) {
                    sendJson(out, 400, new JSONObject().put("error", ex.getMessage()).toString());
                }
            } else if ("/set_bot_token".equals(path)) {
                try {
                    td.setBotToken(params.get("token"));
                    sendJson(out, 200, "{\"ok\":true}");
                } catch (Exception ex) {
                    sendJson(out, 400, new JSONObject().put("error", ex.getMessage()).toString());
                }
            } else if ("/get_archive_chats".equals(path)) {
                sendJson(out, 200, td.getArchiveJson().toString());
            } else if ("/toggle_archive".equals(path)) {
                td.toggleArchiveChat(parseLong(params.get("id")), "1".equals(params.get("archive")));
                sendJson(out, 200, "{\"ok\":true}");
            } else if ("/get_comment_thread".equals(path)) {
                sendJson(out, 200, td.getCommentThread(parseLong(params.get("id")), parseLong(params.get("msg_id"))).toString());
            } else if ("/chat_media".equals(path)) {
                int lim = (int) parseLong(params.get("limit"));
                sendJson(out, 200, td.getChatMediaPage(parseLong(params.get("id")), parseLong(params.get("from_msg_id")), lim > 0 ? lim : 50).toString());
            } else if ("/get_home_json".equals(path)) {
                sendJson(out, 200, td.getHomeJson().toString());
            } else if ("/get_messages".equals(path)) {
                long cid = parseLong(params.get("id"));
                JSONObject res = new JSONObject();
                res.put("messages", td.getMessages(cid, parseLong(params.get("thread_id")), 0, 30, "1".equals(params.get("comment_thread"))));
                res.put("typing", td.getChatStatusText(cid));
                res.put("reply_keyboard", td.getReplyKeyboard(cid));
                sendJson(out, 200, res.toString());
            } else if ("/get_month_days".equals(path)) {
                long cid = parseLong(params.get("id"));
                long tid = parseLong(params.get("thread_id"));
                int yr = (int) parseLong(params.get("year"));
                int mo = (int) parseLong(params.get("month"));
                sendJson(out, 200, td.getMonthActiveDays(cid, tid, yr, mo).toString());
            } else if ("/jump_to_date".equals(path)) {
                long cid = parseLong(params.get("id"));
                long tid = parseLong(params.get("thread_id"));
                int dt = (int) parseLong(params.get("date"));
                sendJson(out, 200, td.jumpToDate(cid, tid, dt).toString());
            } else if ("/fetch_more_history".equals(path)) {
                long cid = parseLong(params.get("id"));
                long beforeId = parseLong(params.get("before_id"));
                sendJson(out, 200, td.getMessages(cid, parseLong(params.get("thread_id")), beforeId, 25, "1".equals(params.get("comment_thread"))).toString());
            } else if ("/send".equals(path)) {
                long cid = parseLong(params.get("id"));
                long rep = parseLong(params.get("reply_to"));
                try {
                    td.sendText(cid, parseLong(params.get("thread_id")), params.get("text"), rep, params.get("entities"));
                    sendJson(out, 200, "{\"ok\":true}");
                } catch (Exception ex) {
                    sendJson(out, 400, new JSONObject().put("error", ex.getMessage()).toString());
                }
            } else if ("/get_my_profile".equals(path)) {
                sendJson(out, 200, td.getMyProfile().toString());
            } else if ("/get_chat_media_gifts".equals(path)) {
                sendJson(out, 200, td.getChatMedia(parseLong(params.get("id")), params.get("tab")).toString());
            } else if ("/get_chat_info_json".equals(path)) {
                sendJson(out, 200, td.getChatInfo(parseLong(params.get("id"))).toString());
            } else if ("/resolve_username".equals(path)) {
                sendJson(out, 200, td.resolveUsername(params.get("u")).toString());
            } else if ("/resolve_link".equals(path)) {
                sendJson(out, 200, td.resolveLink(params.get("url")).toString());
            } else if ("/join_invite_link".equals(path)) {
                sendJson(out, 200, td.joinByInviteLink(params.get("url")).toString());
            } else if ("/send_bot_start".equals(path)) {
                sendJson(out, 200, td.sendBotStartMessage(parseLong(params.get("id")), params.get("param")).toString());
            } else if ("/get_language_packs".equals(path)) {
                sendJson(out, 200, td.getLanguagePacks().toString());
            } else if ("/apply_language_pack".equals(path)) {
                sendJson(out, 200, td.applyLanguagePack(params.get("id")).toString());
            } else if ("/delete_language_pack".equals(path)) {
                sendJson(out, 200, td.deleteLanguagePack(params.get("id")).toString());
            } else if ("/toggle_mute".equals(path)) {
                td.toggleMute(parseLong(params.get("id")), "1".equals(params.get("mute")));
                sendJson(out, 200, "{\"ok\":true}");
            } else if ("/get_stickers".equals(path)) {
                sendJson(out, 200, td.getStickers().toString());
            } else if ("/get_emoji_map".equals(path)) {
                sendJson(out, 200, td.getEmojiMap().toString());
            } else if ("/get_emoji_packs".equals(path)) {
                sendJson(out, 200, td.getEmojiPacks().toString());
            } else if ("/get_emoji_pack_items".equals(path)) {
                sendJson(out, 200, td.getEmojiPackItems(parseLong(params.get("id"))).toString());
            } else if ("/get_sticker_set_info".equals(path)) {
                sendJson(out, 200, td.getStickerSetInfo(parseLong(params.get("id"))).toString());
            } else if ("/toggle_sticker_set".equals(path)) {
                td.toggleStickerSet(parseLong(params.get("id")), "1".equals(params.get("install")));
                sendJson(out, 200, "{\"ok\":true}");
            } else if ("/get_sticker_pack".equals(path)) {
                JSONObject o = new JSONObject();
                o.put("stickers", td.getStickerPack(parseLong(params.get("id"))));
                sendJson(out, 200, o.toString());
            } else if ("/send_sticker".equals(path)) {
                td.sendSticker(parseLong(params.get("id")), parseLong(params.get("thread_id")), params.get("doc_id"));
                sendJson(out, 200, "{\"ok\":true}");
            } else if ("/avatar".equals(path)) {
                File f = td.downloadChatAvatar(parseLong(params.get("id")));
                serveFile(out, f, "image/jpeg");
            } else if ("/recent_inline_bots".equals(path)) {
                JSONObject o = new JSONObject();
                o.put("bots", td.getRecentInlineBots());
                sendJson(out, 200, o.toString());
            } else if ("/create_chat".equals(path)) {
                JSONObject o = td.createGroupOrChannel(params.get("title"), params.get("desc"), "1".equals(params.get("channel")), params.get("members"));
                sendJson(out, 200, o.toString());
            } else if ("/inline_bot_query".equals(path)) {
                JSONObject res = td.getInlineBotResults(parseLong(params.get("cid")), params.get("bot"), params.get("q"));
                sendJson(out, 200, res.toString());
            } else if ("/send_inline_result".equals(path)) {
                td.sendInlineBotResult(parseLong(params.get("cid")), parseLong(params.get("thread_id")), parseLong(params.get("qid")), params.get("rid"));
                sendJson(out, 200, "{\"ok\":true}");
            } else if ("/open_secret".equals(path)) {
                td.openSecretMessage(parseLong(params.get("cid")), parseLong(params.get("msg_id")));
                sendJson(out, 200, "{\"ok\":true}");
            } else if ("/click_button".equals(path)) {
                JSONObject res = td.clickInlineButton(parseLong(params.get("id")), parseLong(params.get("msg_id")), (int) parseLong(params.get("row")), (int) parseLong(params.get("col")));
                sendJson(out, 200, res.toString());
            } else if ("/vote_poll".equals(path)) {
                sendJson(out, 200, td.votePoll(parseLong(params.get("id")), parseLong(params.get("msg_id")), params.get("options")).toString());
            } else if ("/add_poll_option".equals(path)) {
                sendJson(out, 200, td.addPollOption(parseLong(params.get("id")), parseLong(params.get("msg_id")), params.get("text")).toString());
            } else if ("/get_poll_voters".equals(path)) {
                sendJson(out, 200, td.getPollVoters(parseLong(params.get("id")), parseLong(params.get("msg_id"))).toString());
            } else if ("/photo".equals(path) || "/sticker".equals(path) || "/sticker_pack_thumb".equals(path) || "/video".equals(path) || "/audio".equals(path) || "/file".equals(path)) {
                String fidStr = params.containsKey("file_id") ? params.get("file_id") : params.get("id");
                if (fidStr != null && fidStr.startsWith("td_")) {
                    int fid = Integer.parseInt(fidStr.substring(3));
                    String expU = "/sticker_pack_thumb".equals(path) ? null : params.get("u");
                    File f = td.downloadTdFile(fid, expU);
                    String mime = "/video".equals(path) ? "video/mp4" : ("/audio".equals(path) ? "audio/ogg" : "image/jpeg");
                    serveFile(out, f, mime, rangeHdr);
                } else {
                    sendBytes(out, 404, "text/plain", new byte[0]);
                }
            } else if ("/get_mentions".equals(path)) {
                sendJson(out, 200, td.getMentions(parseLong(params.get("id"))).toString());
            } else if ("/close_chat".equals(path)) {
                td.closeChat(parseLong(params.get("id")));
                sendJson(out, 200, "{\"ok\":true}");
            } else if ("/join_chat".equals(path)) {
                sendJson(out, 200, td.joinChat(parseLong(params.get("id"))).toString());
            } else if ("/read_mention".equals(path)) {
                td.readMention(parseLong(params.get("id")), parseLong(params.get("msg_id")));
                sendJson(out, 200, "{\"ok\":true}");
            } else if ("/create_forum_topic".equals(path)) {
                sendJson(out, 200, td.createForumTopic(parseLong(params.get("id")), params.get("name")).toString());
            } else if ("/get_forum_topics".equals(path)) {
                JSONObject o = new JSONObject();
                o.put("topics", td.getForumTopics(parseLong(params.get("id"))));
                sendJson(out, 200, o.toString());
            } else if ("/upload_progress".equals(path)) {
                sendJson(out, 200, td.getUploadProgress(parseLong(params.get("id"))).toString());
            } else if ("/get_chat_meta".equals(path)) {
                sendJson(out, 200, td.getChatMeta(parseLong(params.get("id"))).toString());
            } else if ("/get_pinned".equals(path)) {
                sendJson(out, 200, td.getPinned(parseLong(params.get("id"))).toString());
            } else if ("/react".equals(path)) {
                sendJson(out, 200, td.toggleReaction(parseLong(params.get("id")), parseLong(params.get("msg_id")), params.get("emoji")).toString());
            } else if ("/pin_message".equals(path)) {
                td.pinMessage(parseLong(params.get("id")), parseLong(params.get("msg_id")));
                sendJson(out, 200, "{\"ok\":true}");
            } else if ("/edit_message".equals(path)) {
                td.editMessage(parseLong(params.get("id")), parseLong(params.get("msg_id")), params.get("text"), params.get("entities"));
                sendJson(out, 200, "{\"ok\":true}");
            } else if ("/delete_message".equals(path)) {
                td.deleteMessage(parseLong(params.get("id")), parseLong(params.get("msg_id")));
                sendJson(out, 200, "{\"ok\":true}");
            } else if ("/delete_messages".equals(path)) {
                td.deleteMessages(parseLong(params.get("id")), params.get("msg_ids"));
                sendJson(out, 200, "{\"ok\":true}");
            } else if ("/clear_history".equals(path)) {
                td.clearHistory(parseLong(params.get("id")));
                sendJson(out, 200, "{\"ok\":true}");
            } else if ("/delete_chat".equals(path)) {
                td.deleteChat(parseLong(params.get("id")));
                sendJson(out, 200, "{\"ok\":true}");
            } else if ("/storage_stats".equals(path)) {
                sendJson(out, 200, td.getStorageStats().toString());
            } else if ("/clear_cache".equals(path)) {
                sendJson(out, 200, td.clearCache().toString());
            } else if ("/search_in_chat".equals(path)) {
                JSONObject o = new JSONObject();
                o.put("matches", td.searchInChat(parseLong(params.get("id")), params.get("q")));
                sendJson(out, 200, o.toString());
            } else if ("/forward_message".equals(path)) {
                String mids = params.containsKey("msg_ids") ? params.get("msg_ids") : params.get("msg_id");
                td.forwardMessages(parseLong(params.get("from_id")), mids, params.get("to_ids"), params.get("comment"));
                sendJson(out, 200, "{\"ok\":true}");
            } else if ("/global_search".equals(path)) {
                sendJson(out, 200, td.globalSearch(params.get("q")).toString());
            } else if ("/edit_profile".equals(path)) {
                td.editProfile(params.get("first_name"), params.get("last_name"), params.get("bio"));
                sendJson(out, 200, "{\"ok\":true}");
            } else if ("/logout".equals(path)) {
                td.logout();
                sendJson(out, 200, "{\"ok\":true}");
            } else {
                sendJson(out, 200, "{\"ok\":true}");
            }
        } catch (Exception ignored) {}
    }

    private static String extractMultipartFilename(byte[] body) {
        try {
            int hdrEnd = Math.min(body.length, 1024);
            for (int i = 0; i < hdrEnd - 4; i++) {
                if (body[i] == '\r' && body[i+1] == '\n' && body[i+2] == '\r' && body[i+3] == '\n') {
                    hdrEnd = i;
                    break;
                }
            }
            String hdr = new String(body, 0, hdrEnd, "UTF-8");
            int idx = hdr.indexOf("filename=\"");
            if (idx >= 0) {
                int s = idx + 10;
                int e = hdr.indexOf('"', s);
                if (e > s) return hdr.substring(s, e);
            }
        } catch (Exception ignored) {}
        return null;
    }

    private static void extractMultipartFile(byte[] body, String contentType, File outFile) throws IOException {
        int start = 0, end = body.length;
        int bIdx = contentType.indexOf("boundary=");
        if (bIdx >= 0) {
            String boundary = "--" + contentType.substring(bIdx + 9).trim();
            byte[] bBytes = boundary.getBytes("UTF-8");
            for (int i = 0; i < body.length - 4; i++) {
                if (body[i] == '\r' && body[i+1] == '\n' && body[i+2] == '\r' && body[i+3] == '\n') {
                    start = i + 4;
                    break;
                }
            }
            for (int i = body.length - bBytes.length - 4; i >= start; i--) {
                boolean match = true;
                for (int j = 0; j < bBytes.length; j++) {
                    if (body[i + j] != bBytes[j]) { match = false; break; }
                }
                if (match) {
                    end = Math.max(start, i - 2);
                    break;
                }
            }
        }
        try (FileOutputStream fos = new FileOutputStream(outFile)) {
            fos.write(body, start, Math.max(0, end - start));
        }
    }

    private static long parseLong(String s) {
        if (s == null || s.isEmpty()) return 0L;
        try { return Long.parseLong(s.trim()); } catch (Exception e) { return 0L; }
    }

    private static byte[] renderQrPng(String text, int size) throws Exception {
        BitMatrix bm = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size);
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565);
        for (int x = 0; x < size; x++) {
            for (int y = 0; y < size; y++) {
                bmp.setPixel(x, y, bm.get(x, y) ? Color.BLACK : Color.WHITE);
            }
        }
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        bmp.compress(Bitmap.CompressFormat.PNG, 100, bos);
        return bos.toByteArray();
    }

    private static void serveFile(OutputStream out, File f, String mime) throws IOException {
        serveFile(out, f, mime, null);
    }

    private static void serveFile(OutputStream out, File f, String mime, String rangeHdr) throws IOException {
        if (f == null || !f.exists()) {
            sendBytes(out, 404, "text/plain", new byte[0]);
            return;
        }
        long len = f.length();
        long start = 0;
        long end = len - 1;
        boolean isRange = false;
        if (rangeHdr != null && rangeHdr.startsWith("bytes=") && len > 0) {
            try {
                String spec = rangeHdr.substring(6).trim();
                int comma = spec.indexOf(',');
                if (comma >= 0) spec = spec.substring(0, comma).trim();
                int dash = spec.indexOf('-');
                if (dash >= 0) {
                    String sPart = spec.substring(0, dash).trim();
                    String ePart = spec.substring(dash + 1).trim();
                    if (!sPart.isEmpty()) {
                        start = Long.parseLong(sPart);
                        if (!ePart.isEmpty()) end = Math.min(len - 1, Long.parseLong(ePart));
                    } else if (!ePart.isEmpty()) {
                        long suf = Long.parseLong(ePart);
                        start = Math.max(0, len - suf);
                    }
                    if (start >= 0 && start <= end && start < len) isRange = true;
                }
            } catch (Exception ignored) {}
        }
        long contentLen = isRange ? (end - start + 1) : len;
        String hdr = isRange
            ? ("HTTP/1.1 206 Partial Content\r\nContent-Type: " + mime + "\r\nAccept-Ranges: bytes\r\nContent-Range: bytes " + start + "-" + end + "/" + len + "\r\nContent-Length: " + contentLen + "\r\nConnection: close\r\n\r\n")
            : ("HTTP/1.1 200 OK\r\nContent-Type: " + mime + "\r\nAccept-Ranges: bytes\r\nContent-Length: " + len + "\r\nConnection: close\r\n\r\n");
        out.write(hdr.getBytes("UTF-8"));
        try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(f, "r")) {
            if (start > 0) raf.seek(start);
            byte[] buf = new byte[16384];
            long rem = contentLen;
            while (rem > 0) {
                int toRead = (int) Math.min(buf.length, rem);
                int n = raf.read(buf, 0, toRead);
                if (n <= 0) break;
                out.write(buf, 0, n);
                rem -= n;
            }
        }
        out.flush();
    }

    private static void sendJson(OutputStream out, int code, String json) throws IOException {
        sendBytes(out, code, "application/json; charset=utf-8", json.getBytes("UTF-8"));
    }

    private static void sendBytes(OutputStream out, int code, String mime, byte[] b) throws IOException {
        String hdr = "HTTP/1.1 " + code + " OK\r\nContent-Type: " + mime + "\r\nContent-Length: " + b.length + "\r\nConnection: close\r\n\r\n";
        out.write(hdr.getBytes("UTF-8"));
        if (b.length > 0) out.write(b);
        out.flush();
    }
}
