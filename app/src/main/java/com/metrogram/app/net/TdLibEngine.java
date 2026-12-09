package com.metrogram.app.net;

import org.drinkless.tdlib.Client;
import org.drinkless.tdlib.TdApi;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;

public class TdLibEngine implements Client.ResultHandler {
    private static final int API_ID = 32837100;
    private static final String API_HASH = "6b5f450c18f8f12724799d885f4770e5";

    private static TdLibEngine instance;
    private Client client;
    private File baseDir;

    public volatile boolean authorized = false;
    public volatile boolean authChecked = false;
    public volatile String authStateName = "init";
    public volatile String qrLink = "";
    public volatile String mode = "account";
    public volatile String lastInitError = null;
    public volatile long myUserId = 0;
    public static volatile boolean isEnglish = false;
    public interface NewMsgListener { void onNewIncoming(long chatId, String title, String text, String type, boolean muted, boolean isMention); }
    private NewMsgListener notifyListener;
    public void setNotifyListener(NewMsgListener l) { this.notifyListener = l; }
    public interface ChatReadListener { void onChatRead(long chatId); }
    private ChatReadListener readListener;
    public void setReadListener(ChatReadListener l) { this.readListener = l; }

    private final Map<Long, TdApi.Chat> chats = new ConcurrentHashMap<>();
    private final Map<Long, TdApi.User> users = new ConcurrentHashMap<>();
    private final Map<Long, TdApi.BasicGroup> basicGroups = new ConcurrentHashMap<>();
    private final Map<Long, TdApi.Supergroup> supergroups = new ConcurrentHashMap<>();
    private final Map<Long, Integer> chatOnlineCounts = new ConcurrentHashMap<>();
    private final Map<Long, String> chatActionText = new ConcurrentHashMap<>();
    private final Map<Long, Long> chatActionTime = new ConcurrentHashMap<>();
    private final Map<Integer, TdApi.File> files = new ConcurrentHashMap<>();
    private final Map<String, TdApi.InputFile> stickerInputs = new ConcurrentHashMap<>();
    private final Map<String, String> tgEmojiThumbMap = new ConcurrentHashMap<>();
    private final Map<Long, TdApi.Message> msgCache = new ConcurrentHashMap<>();
    private final Map<Integer, Integer> scopeMuteFor = new ConcurrentHashMap<>();
    private volatile boolean scopeSettingsLoaded = false;
    private volatile boolean initialChatsLoaded = false;

    public static synchronized TdLibEngine get(File filesDir) {
        if (instance == null) {
            instance = new TdLibEngine(filesDir);
        }
        return instance;
    }

    private TdLibEngine(File filesDir) {
        this.baseDir = new File(filesDir, "tdlib");
        if (!this.baseDir.exists()) this.baseDir.mkdirs();
        try {
            Client.execute(new TdApi.SetLogVerbosityLevel(1));
        } catch (Throwable ignored) {}
        client = Client.create(this, null, null);
    }

    @Override
    public void onResult(TdApi.Object obj) {
        if (obj == null) return;
        switch (obj.getConstructor()) {
            case TdApi.UpdateAuthorizationState.CONSTRUCTOR: {
                TdApi.AuthorizationState st = ((TdApi.UpdateAuthorizationState) obj).authorizationState;
                handleAuthState(st);
                break;
            }
            case TdApi.UpdateNewChat.CONSTRUCTOR: {
                TdApi.Chat c = ((TdApi.UpdateNewChat) obj).chat;
                chats.put(c.id, c);
                break;
            }
            case TdApi.UpdateChatLastMessage.CONSTRUCTOR: {
                TdApi.UpdateChatLastMessage u = (TdApi.UpdateChatLastMessage) obj;
                TdApi.Chat c = chats.get(u.chatId);
                if (c != null) {
                    c.lastMessage = u.lastMessage;
                    if (u.positions != null && u.positions.length > 0) c.positions = u.positions;
                }
                break;
            }
            case TdApi.UpdateChatPosition.CONSTRUCTOR: {
                TdApi.UpdateChatPosition up = (TdApi.UpdateChatPosition) obj;
                TdApi.Chat c = chats.get(up.chatId);
                if (c != null && up.position != null) {
                    List<TdApi.ChatPosition> list = new ArrayList<>();
                    if (c.positions != null) {
                        for (TdApi.ChatPosition p : c.positions) {
                            if (p != null && p.list != null && up.position.list != null
                                && p.list.getConstructor() != up.position.list.getConstructor()) {
                                list.add(p);
                            }
                        }
                    }
                    if (up.position.order != 0) list.add(up.position);
                    c.positions = list.toArray(new TdApi.ChatPosition[0]);
                }
                break;
            }
            case TdApi.UpdateChatUnreadMentionCount.CONSTRUCTOR: {
                TdApi.UpdateChatUnreadMentionCount u = (TdApi.UpdateChatUnreadMentionCount) obj;
                TdApi.Chat c = chats.get(u.chatId);
                if (c != null) c.unreadMentionCount = u.unreadMentionCount;
                break;
            }
            case TdApi.UpdateScopeNotificationSettings.CONSTRUCTOR: {
                TdApi.UpdateScopeNotificationSettings us = (TdApi.UpdateScopeNotificationSettings) obj;
                if (us.scope != null && us.notificationSettings != null) {
                    scopeMuteFor.put(us.scope.getConstructor(), us.notificationSettings.muteFor);
                }
                break;
            }
            case TdApi.UpdateChatReadInbox.CONSTRUCTOR: {
                TdApi.UpdateChatReadInbox u = (TdApi.UpdateChatReadInbox) obj;
                TdApi.Chat c = chats.get(u.chatId);
                if (c != null) {
                    c.unreadCount = u.unreadCount;
                    c.lastReadInboxMessageId = u.lastReadInboxMessageId;
                }
                if (u.unreadCount == 0 && readListener != null) {
                    try { readListener.onChatRead(u.chatId); } catch (Exception ignored) {}
                }
                break;
            }
            case TdApi.UpdateChatReadOutbox.CONSTRUCTOR: {
                TdApi.UpdateChatReadOutbox u = (TdApi.UpdateChatReadOutbox) obj;
                TdApi.Chat c = chats.get(u.chatId);
                if (c != null) c.lastReadOutboxMessageId = u.lastReadOutboxMessageId;
                break;
            }
            case TdApi.UpdateChatReplyMarkup.CONSTRUCTOR: {
                TdApi.UpdateChatReplyMarkup u = (TdApi.UpdateChatReplyMarkup) obj;
                TdApi.Chat c = chats.get(u.chatId);
                if (u.replyMarkupMessage != null) msgCache.put(u.replyMarkupMessage.id, u.replyMarkupMessage);
                if (c != null) c.replyMarkupMessageId = u.replyMarkupMessage != null ? u.replyMarkupMessage.id : 0L;
                break;
            }
            case TdApi.UpdateChatNotificationSettings.CONSTRUCTOR: {
                TdApi.UpdateChatNotificationSettings u = (TdApi.UpdateChatNotificationSettings) obj;
                TdApi.Chat c = chats.get(u.chatId);
                if (c != null) c.notificationSettings = u.notificationSettings;
                break;
            }
            case TdApi.UpdateUser.CONSTRUCTOR: {
                TdApi.User u = ((TdApi.UpdateUser) obj).user;
                users.put(u.id, u);
                break;
            }
            case TdApi.UpdateUserStatus.CONSTRUCTOR: {
                TdApi.UpdateUserStatus us = (TdApi.UpdateUserStatus) obj;
                TdApi.User u = users.get(us.userId);
                if (u != null) u.status = us.status;
                break;
            }
            case TdApi.UpdateChatOnlineMemberCount.CONSTRUCTOR: {
                TdApi.UpdateChatOnlineMemberCount uo = (TdApi.UpdateChatOnlineMemberCount) obj;
                chatOnlineCounts.put(uo.chatId, uo.onlineMemberCount);
                break;
            }
            case TdApi.UpdateChatAction.CONSTRUCTOR: {
                TdApi.UpdateChatAction ua = (TdApi.UpdateChatAction) obj;
                if (ua.action instanceof TdApi.ChatActionCancel) {
                    chatActionText.remove(ua.chatId);
                    chatActionTime.remove(ua.chatId);
                } else {
                    boolean en = isEnglish;
                    String actStr = en ? "typing..." : "печатает...";
                    if (ua.action instanceof TdApi.ChatActionRecordingVoiceNote) actStr = en ? "recording voice..." : "записывает голосовое...";
                    else if (ua.action instanceof TdApi.ChatActionUploadingVoiceNote) actStr = en ? "sending voice..." : "отправляет голосовое...";
                    else if (ua.action instanceof TdApi.ChatActionRecordingVideoNote) actStr = en ? "recording video message..." : "записывает кружок...";
                    else if (ua.action instanceof TdApi.ChatActionUploadingVideoNote) actStr = en ? "sending video message..." : "отправляет кружок...";
                    else if (ua.action instanceof TdApi.ChatActionUploadingPhoto) actStr = en ? "sending photo..." : "отправляет фото...";
                    else if (ua.action instanceof TdApi.ChatActionUploadingVideo) actStr = en ? "sending video..." : "отправляет видео...";
                    else if (ua.action instanceof TdApi.ChatActionUploadingDocument) actStr = en ? "sending file..." : "отправляет файл...";
                    else if (ua.action instanceof TdApi.ChatActionChoosingSticker) actStr = en ? "choosing sticker..." : "выбирает стикер...";
                    else if (ua.action instanceof TdApi.ChatActionRecordingVideo) actStr = en ? "recording video..." : "записывает видео...";
                    TdApi.Chat ch = chats.get(ua.chatId);
                    boolean isPriv = ch != null && ch.type instanceof TdApi.ChatTypePrivate;
                    String label = isPriv ? actStr : (getSenderName(ua.senderId) + " " + actStr);
                    chatActionText.put(ua.chatId, label);
                    chatActionTime.put(ua.chatId, System.currentTimeMillis());
                }
                break;
            }
            case TdApi.UpdateBasicGroup.CONSTRUCTOR: {
                TdApi.BasicGroup g = ((TdApi.UpdateBasicGroup) obj).basicGroup;
                basicGroups.put(g.id, g);
                break;
            }
            case TdApi.UpdateSupergroup.CONSTRUCTOR: {
                TdApi.Supergroup sg = ((TdApi.UpdateSupergroup) obj).supergroup;
                supergroups.put(sg.id, sg);
                break;
            }
            case TdApi.UpdateNewMessage.CONSTRUCTOR: {
                TdApi.Message nm = ((TdApi.UpdateNewMessage) obj).message;
                if (nm != null) {
                    msgCache.put(nm.id, nm);
                    chatActionText.remove(nm.chatId);
                    chatActionTime.remove(nm.chatId);
                    if (!nm.isOutgoing && notifyListener != null) {
                        TdApi.Chat ch = chats.get(nm.chatId);
                        String title = ch != null ? ch.title : "WPgram";
                        ensureScopeSettings();
                        boolean muted = isChatMuted(ch);
                        String ctype = "private";
                        if (ch != null && ch.type instanceof TdApi.ChatTypeBasicGroup) ctype = "group";
                        else if (ch != null && ch.type instanceof TdApi.ChatTypeSupergroup) {
                            ctype = ((TdApi.ChatTypeSupergroup) ch.type).isChannel ? "channel" : "group";
                        }
                        String nTxt = extractHomePreview(nm.content);
                        if (nTxt.isEmpty()) nTxt = extractContentText(nm.content);
                        if (nm.containsUnreadMention) nTxt = "@ " + (nTxt.isEmpty() ? (isEnglish ? "Mentioned you" : "Вас упомянули") : nTxt);
                        if ("group".equals(ctype) && nm.senderId != null) {
                            String sender = getSenderName(nm.senderId);
                            if (sender != null && !sender.isEmpty() && !"Участник".equals(sender) && !"Member".equals(sender)) {
                                nTxt = sender + ": " + nTxt;
                            }
                        }
                        notifyListener.onNewIncoming(nm.chatId, title, nTxt, ctype, muted, nm.containsUnreadMention);
                    }
                }
                break;
            }
            case TdApi.UpdateMessageInteractionInfo.CONSTRUCTOR: {
                TdApi.UpdateMessageInteractionInfo uii = (TdApi.UpdateMessageInteractionInfo) obj;
                TdApi.Message cached = msgCache.get(uii.messageId);
                if (cached != null && cached.chatId == uii.chatId) cached.interactionInfo = uii.interactionInfo;
                break;
            }
            case TdApi.UpdateMessageContent.CONSTRUCTOR: {
                TdApi.UpdateMessageContent umc = (TdApi.UpdateMessageContent) obj;
                TdApi.Message cached = msgCache.get(umc.messageId);
                if (cached != null && cached.chatId == umc.chatId) cached.content = umc.newContent;
                break;
            }
            case TdApi.UpdateMessageEdited.CONSTRUCTOR: {
                TdApi.UpdateMessageEdited ume = (TdApi.UpdateMessageEdited) obj;
                TdApi.Message cached = msgCache.get(ume.messageId);
                if (cached != null && cached.chatId == ume.chatId) {
                    cached.editDate = ume.editDate;
                    cached.replyMarkup = ume.replyMarkup;
                }
                break;
            }
            case TdApi.UpdateMessageSendSucceeded.CONSTRUCTOR: {
                TdApi.UpdateMessageSendSucceeded us = (TdApi.UpdateMessageSendSucceeded) obj;
                msgCache.remove(us.oldMessageId);
                if (us.message != null) msgCache.put(us.message.id, us.message);
                break;
            }
            case TdApi.UpdateMessageSendFailed.CONSTRUCTOR: {
                TdApi.UpdateMessageSendFailed uf = (TdApi.UpdateMessageSendFailed) obj;
                msgCache.remove(uf.oldMessageId);
                if (uf.message != null) msgCache.put(uf.message.id, uf.message);
                break;
            }
            case TdApi.UpdateFile.CONSTRUCTOR: {
                TdApi.File f = ((TdApi.UpdateFile) obj).file;
                files.put(f.id, f);
                break;
            }
        }
    }

    private void handleAuthState(TdApi.AuthorizationState st) {
        if (st == null) return;
        switch (st.getConstructor()) {
            case TdApi.AuthorizationStateWaitTdlibParameters.CONSTRUCTOR: {
                TdApi.SetTdlibParameters p = new TdApi.SetTdlibParameters();
                p.databaseDirectory = new File(baseDir, "db").getAbsolutePath();
                p.filesDirectory = new File(baseDir, "files").getAbsolutePath();
                p.databaseEncryptionKey = new byte[0];
                p.useFileDatabase = true;
                p.useChatInfoDatabase = true;
                p.useMessageDatabase = true;
                p.useSecretChats = false;
                p.apiId = API_ID;
                p.apiHash = API_HASH;
                p.systemLanguageCode = "ru";
                p.deviceModel = "WPgram Android";
                p.systemVersion = android.os.Build.VERSION.RELEASE;
                p.applicationVersion = "1.0";
                client.send(p, r -> {
                    if (r instanceof TdApi.Error) {
                        lastInitError = ((TdApi.Error) r).message;
                    }
                });
                break;
            }
            case TdApi.AuthorizationStateWaitPhoneNumber.CONSTRUCTOR:
                authorized = false;
                authChecked = true;
                authStateName = "wait_phone";
                break;
            case TdApi.AuthorizationStateWaitOtherDeviceConfirmation.CONSTRUCTOR:
                authorized = false;
                authChecked = true;
                authStateName = "wait_qr";
                qrLink = ((TdApi.AuthorizationStateWaitOtherDeviceConfirmation) st).link;
                break;
            case TdApi.AuthorizationStateWaitCode.CONSTRUCTOR:
                authorized = false;
                authChecked = true;
                authStateName = "wait_code";
                break;
            case TdApi.AuthorizationStateWaitPassword.CONSTRUCTOR:
                authorized = false;
                authChecked = true;
                authStateName = "wait_password";
                break;
            case TdApi.AuthorizationStateReady.CONSTRUCTOR:
                authorized = true;
                authChecked = true;
                authStateName = "ready";
                client.send(new TdApi.LoadChats(new TdApi.ChatListMain(), 60), null);
                break;
            case TdApi.AuthorizationStateClosed.CONSTRUCTOR:
                authorized = false;
                client = Client.create(this, null, null);
                break;
        }
    }

    public TdApi.Object callSync(TdApi.Function fn, long timeoutMs) throws Exception {
        final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
        final java.util.concurrent.atomic.AtomicReference<TdApi.Object> ref = new java.util.concurrent.atomic.AtomicReference<>();
        client.send(fn, obj -> {
            ref.set(obj);
            latch.countDown();
        });
        if (!latch.await(timeoutMs, TimeUnit.MILLISECONDS)) {
            throw new TimeoutException("TDLib timeout");
        }
        TdApi.Object res = ref.get();
        if (res instanceof TdApi.Error) {
            TdApi.Error err = (TdApi.Error) res;
            throw new Exception(err.message != null ? err.message : ("TDLib error " + err.code));
        }
        return res;
    }

    private void waitUntilInitialized() throws Exception {
        long deadline = System.currentTimeMillis() + 5000;
        while ("init".equals(authStateName) && System.currentTimeMillis() < deadline) {
            if (lastInitError != null) throw new Exception("TDLib init: " + lastInitError);
            Thread.sleep(100);
        }
        if (lastInitError != null) throw new Exception("TDLib init: " + lastInitError);
    }

    private void ensureWaitPhoneState() throws Exception {
        waitUntilInitialized();
        if ("wait_qr".equals(authStateName) || "wait_code".equals(authStateName) || "wait_password".equals(authStateName)) {
            authStateName = "init";
            qrLink = "";
            client.send(new TdApi.LogOut(), null);
            long dl = System.currentTimeMillis() + 5000;
            while (!"wait_phone".equals(authStateName) && System.currentTimeMillis() < dl) {
                Thread.sleep(80);
            }
        }
    }

    public void sendPhone(String phone) throws Exception {
        ensureWaitPhoneState();
        callSync(new TdApi.SetAuthenticationPhoneNumber(phone, new TdApi.PhoneNumberAuthenticationSettings()), 15000);
        long deadline = System.currentTimeMillis() + 2500;
        while (!"wait_code".equals(authStateName) && !"ready".equals(authStateName) && System.currentTimeMillis() < deadline) {
            Thread.sleep(60);
        }
    }

    public String sendCode(String code) throws Exception {
        callSync(new TdApi.CheckAuthenticationCode(code), 15000);
        long deadline = System.currentTimeMillis() + 2000;
        while ("wait_code".equals(authStateName) && System.currentTimeMillis() < deadline) {
            Thread.sleep(60);
        }
        return "wait_password".equals(authStateName) ? "need_password" : "ok";
    }

    public void sendPassword(String pwd) throws Exception {
        callSync(new TdApi.CheckAuthenticationPassword(pwd), 15000);
    }

    public void startQr() throws Exception {
        waitUntilInitialized();
        if ("wait_qr".equals(authStateName) && qrLink != null && !qrLink.isEmpty()) return;
        if ("wait_code".equals(authStateName) || "wait_password".equals(authStateName)) {
            ensureWaitPhoneState();
        }
        qrLink = "";
        callSync(new TdApi.RequestQrCodeAuthentication(new long[0]), 15000);
        long deadline = System.currentTimeMillis() + 3500;
        while ((qrLink == null || qrLink.isEmpty()) && System.currentTimeMillis() < deadline) {
            Thread.sleep(80);
        }
    }

    public void setBotToken(String token) throws Exception {
        mode = "bot";
        callSync(new TdApi.CheckAuthenticationBotToken(token), 15000);
    }

    public void logout() {
        try { client.send(new TdApi.LogOut(), null); } catch (Exception ignored) {}
        chats.clear();
        initialChatsLoaded = false;
        myUserId = 0;
        authorized = false;
    }

    private static String fileUrlParam(TdApi.File f) {
        if (f == null) return "td_0";
        if (f.remote != null && f.remote.uniqueId != null && !f.remote.uniqueId.isEmpty()) {
            return "td_" + f.id + "&u=" + f.remote.uniqueId;
        }
        return "td_" + f.id;
    }

    private void ensureScopeSettings() {
        if (scopeSettingsLoaded || !authorized || client == null) return;
        scopeSettingsLoaded = true;
        TdApi.NotificationSettingsScope[] scopes = {
            new TdApi.NotificationSettingsScopeChannelChats(),
            new TdApi.NotificationSettingsScopeGroupChats(),
            new TdApi.NotificationSettingsScopePrivateChats()
        };
        for (final TdApi.NotificationSettingsScope sc : scopes) {
            client.send(new TdApi.GetScopeNotificationSettings(sc), obj -> {
                if (obj instanceof TdApi.ScopeNotificationSettings) {
                    scopeMuteFor.put(sc.getConstructor(), ((TdApi.ScopeNotificationSettings) obj).muteFor);
                }
            });
        }
    }

    private boolean isChatMuted(TdApi.Chat c) {
        if (c == null || c.notificationSettings == null) return false;
        if (!c.notificationSettings.useDefaultMuteFor) {
            return c.notificationSettings.muteFor > 0;
        }
        int scopeCtor = TdApi.NotificationSettingsScopePrivateChats.CONSTRUCTOR;
        if (c.type instanceof TdApi.ChatTypeBasicGroup) {
            scopeCtor = TdApi.NotificationSettingsScopeGroupChats.CONSTRUCTOR;
        } else if (c.type instanceof TdApi.ChatTypeSupergroup) {
            scopeCtor = ((TdApi.ChatTypeSupergroup) c.type).isChannel
                ? TdApi.NotificationSettingsScopeChannelChats.CONSTRUCTOR
                : TdApi.NotificationSettingsScopeGroupChats.CONSTRUCTOR;
        }
        Integer sf = scopeMuteFor.get(scopeCtor);
        return sf != null && sf > 0;
    }

    private static TdApi.ChatPosition getMainPos(TdApi.Chat c) {
        if (c == null || c.positions == null) return null;
        for (TdApi.ChatPosition p : c.positions) {
            if (p != null && p.list instanceof TdApi.ChatListMain) return p;
        }
        return null;
    }

    public JSONObject getHomeJson() {
        ensureScopeSettings();
        if (!initialChatsLoaded) {
            initialChatsLoaded = true;
            client.send(new TdApi.LoadChats(new TdApi.ChatListMain(), 80), null);
        }
        if (authorized && myUserId == 0) {
            try {
                TdApi.User me = (TdApi.User) callSync(new TdApi.GetMe(), 3000);
                if (me != null) myUserId = me.id;
            } catch (Exception ignored) {}
        }
        if (authorized && myUserId > 0 && !chats.containsKey(myUserId)) {
            try {
                TdApi.Chat savedChat = (TdApi.Chat) callSync(new TdApi.CreatePrivateChat(myUserId, false), 3000);
                if (savedChat != null) chats.put(savedChat.id, savedChat);
            } catch (Exception ignored) {}
        }
        final long savedCid = myUserId;
        JSONArray pArr = new JSONArray(), gArr = new JSONArray(), cArr = new JSONArray();
        List<TdApi.Chat> list = new ArrayList<>(chats.values());
        Collections.sort(list, (a, b) -> {
            boolean savA = (savedCid > 0 && a.id == savedCid);
            boolean savB = (savedCid > 0 && b.id == savedCid);
            if (savA != savB) return savA ? -1 : 1;
            TdApi.ChatPosition pa = getMainPos(a);
            TdApi.ChatPosition pb = getMainPos(b);
            boolean pinA = pa != null && pa.isPinned;
            boolean pinB = pb != null && pb.isPinned;
            if (pinA != pinB) return pinA ? -1 : 1;
            long oa = pa != null ? pa.order : 0;
            long ob = pb != null ? pb.order : 0;
            if (oa != ob) return Long.compare(ob, oa);
            long ta = a.lastMessage != null ? a.lastMessage.date : 0;
            long tb = b.lastMessage != null ? b.lastMessage.date : 0;
            return Long.compare(tb, ta);
        });
        for (TdApi.Chat c : list) {
            try {
                boolean isSaved = (savedCid > 0 && c.id == savedCid);
                TdApi.ChatPosition mp = getMainPos(c);
                if (!isSaved && (mp == null || mp.order == 0)) continue;
                String ctype = "private";
                if (c.type instanceof TdApi.ChatTypeBasicGroup) ctype = "group";
                else if (c.type instanceof TdApi.ChatTypeSupergroup) {
                    TdApi.ChatTypeSupergroup st = (TdApi.ChatTypeSupergroup) c.type;
                    ctype = st.isChannel ? "channel" : "group";
                }
                JSONObject o = new JSONObject();
                o.put("cid", String.valueOf(c.id));
                o.put("title", isSaved ? (isEnglish ? "Saved Messages" : "Избранное") : (c.title != null ? c.title : (isEnglish ? "Chat" : "Чат")));
                o.put("preview", extractHomePreview(c.lastMessage != null ? c.lastMessage.content : null));
                o.put("type", ctype);
                o.put("unread_count", c.unreadCount);
                o.put("mentions_count", c.unreadMentionCount);
                o.put("muted", isChatMuted(c));
                o.put("pinned", mp != null && mp.isPinned);
                o.put("is_saved", isSaved);
                if ("channel".equals(ctype)) cArr.put(o);
                else if ("group".equals(ctype)) gArr.put(o);
                else pArr.put(o);
            } catch (Exception ignored) {}
        }
        JSONObject root = new JSONObject();
        try {
            root.put("chats", pArr);
            root.put("groups", gArr);
            root.put("channels", cArr);
            root.put("mode", mode);
        } catch (Exception ignored) {}
        return root;
    }

    private static long extractTopicId(Object info) {
        if (info == null) return 0L;
        for (String fn : new String[]{"forumTopicId", "messageThreadId", "id"}) {
            try {
                java.lang.reflect.Field f = info.getClass().getField(fn);
                Object v = f.get(info);
                if (v instanceof Number) return ((Number) v).longValue();
            } catch (Throwable ignored) {}
        }
        return 0L;
    }

    private static TdApi.MessageTopic makeTopic(long threadId) {
        if (threadId == 0) return null;
        for (String clsName : new String[]{"org.drinkless.tdlib.TdApi$MessageTopicForum", "org.drinkless.tdlib.TdApi$MessageTopicThread"}) {
            try {
                Class<?> c = Class.forName(clsName);
                try { return (TdApi.MessageTopic) c.getConstructor(long.class).newInstance(threadId); } catch (Throwable ignored) {}
                try { return (TdApi.MessageTopic) c.getConstructor(int.class).newInstance((int) threadId); } catch (Throwable ignored) {}
            } catch (Throwable ignored) {}
        }
        return null;
    }

    public JSONObject createForumTopic(long chatId, String name) {
        JSONObject out = new JSONObject();
        try {
            if (name == null || name.trim().isEmpty()) return out;
            TdApi.ForumTopicInfo info = (TdApi.ForumTopicInfo) callSync(
                new TdApi.CreateForumTopic(chatId, name.trim(), false, null), 5000);
            if (info != null) {
                out.put("ok", true);
                out.put("thread_id", String.valueOf(extractTopicId(info)));
            }
        } catch (Exception ex) {
            try { out.put("error", ex.getMessage()); } catch (Exception ignored) {}
        }
        return out;
    }

    public JSONArray getForumTopics(long chatId) {
        JSONArray arr = new JSONArray();
        try {
            TdApi.ForumTopics res = (TdApi.ForumTopics) callSync(
                new TdApi.GetForumTopics(chatId, "", 0L, false, false, 0, 0L, 0, 60), 6000);
            if (res != null && res.topics != null) {
                for (TdApi.ForumTopic ft : res.topics) {
                    if (ft == null || ft.info == null) continue;
                    JSONObject o = new JSONObject();
                    o.put("thread_id", String.valueOf(extractTopicId(ft.info)));
                    o.put("name", ft.info.name != null ? ft.info.name : "Тема");
                    o.put("unread", ft.unreadCount);
                    o.put("preview", ft.lastMessage != null ? extractHomePreview(ft.lastMessage.content) : "");
                    arr.put(o);
                }
            }
        } catch (Exception ignored) {}
        return arr;
    }

    public JSONObject getUploadProgress(long chatId) {
        JSONObject out = new JSONObject();
        JSONArray items = new JSONArray();
        try {
            for (TdApi.Message m : msgCache.values()) {
                if (m == null || m.chatId != chatId) continue;
                boolean isPending = (m.sendingState instanceof TdApi.MessageSendingStatePending);
                if (!isPending) continue;
                TdApi.File tf = null;
                if (m.content instanceof TdApi.MessagePhoto) {
                    TdApi.MessagePhoto mp = (TdApi.MessagePhoto) m.content;
                    if (mp.photo != null && mp.photo.sizes.length > 0) tf = mp.photo.sizes[mp.photo.sizes.length - 1].photo;
                } else if (m.content instanceof TdApi.MessageVideo) {
                    TdApi.MessageVideo mv = (TdApi.MessageVideo) m.content;
                    if (mv.video != null) tf = mv.video.video;
                } else if (m.content instanceof TdApi.MessageDocument) {
                    TdApi.MessageDocument md = (TdApi.MessageDocument) m.content;
                    if (md.document != null) tf = md.document.document;
                }
                if (tf != null) {
                    TdApi.File lf = files.get(tf.id);
                    if (lf != null) tf = lf;
                    long totSz = tf.size > 0 ? tf.size : tf.expectedSize;
                    if (totSz <= 0 && tf.local != null && tf.local.path != null && !tf.local.path.isEmpty()) {
                        try { totSz = new File(tf.local.path).length(); } catch (Exception ignored) {}
                    }
                    long upSz = (tf.remote != null) ? tf.remote.uploadedSize : 0L;
                    boolean up = (tf.remote == null || !tf.remote.isUploadingCompleted);
                    JSONObject it = new JSONObject();
                    it.put("id", m.id);
                    it.put("uploaded", upSz);
                    it.put("total", totSz);
                    it.put("uploading", up);
                    items.put(it);
                }
            }
            out.put("items", items);
        } catch (Exception ignored) {}
        return out;
    }

    public JSONArray getMessages(long chatId, long fromMessageId, int limit) {
        return getMessages(chatId, 0L, fromMessageId, limit);
    }

    public JSONArray getMessages(long chatId, long threadId, long fromMessageId, int limit) {
        JSONArray out = new JSONArray();
        try {
            if (fromMessageId == 0) {
                client.send(new TdApi.OpenChat(chatId), null);
            }
            TdApi.Message[] msgArr = null;
            if (threadId != 0) {
                TdApi.MessageTopic topObj = makeTopic(threadId);
                TdApi.FoundChatMessages fcm = (TdApi.FoundChatMessages) callSync(
                    new TdApi.SearchChatMessages(chatId, topObj, "", null, fromMessageId, 0, limit, null), 10000);
                if ((fcm == null || fcm.messages == null || fcm.messages.length <= 2) && fromMessageId == 0) {
                    Thread.sleep(250);
                    fcm = (TdApi.FoundChatMessages) callSync(
                        new TdApi.SearchChatMessages(chatId, topObj, "", null, 0, 0, limit, null), 10000);
                }
                if (fcm != null) msgArr = fcm.messages;
            } else {
                TdApi.Messages res = (TdApi.Messages) callSync(new TdApi.GetChatHistory(chatId, fromMessageId, 0, limit, false), 10000);
                if (fromMessageId == 0 && (res == null || res.messages == null || res.messages.length <= 2)) {
                    long oldest = (res != null && res.messages != null && res.messages.length > 0)
                        ? res.messages[res.messages.length - 1].id : 0;
                    if (oldest > 0) {
                        try { callSync(new TdApi.GetChatHistory(chatId, oldest, 0, limit, false), 6000); } catch (Exception ignored) {}
                    } else {
                        Thread.sleep(300);
                    }
                    res = (TdApi.Messages) callSync(new TdApi.GetChatHistory(chatId, 0, 0, limit, false), 10000);
                }
                if (res != null) msgArr = res.messages;
            }
            if (msgArr != null) {
                Map<Long, TdApi.Message> byId = new HashMap<>();
                for (TdApi.Message m : msgArr) { byId.put(m.id, m); msgCache.put(m.id, m); }
                List<TdApi.Message> msgs = Arrays.asList(msgArr);
                Collections.reverse(msgs);
                SimpleDateFormat sdf = new SimpleDateFormat("HH:mm", Locale.US);
                for (TdApi.Message m : msgs) {
                    JSONObject mo = formatMessage(m, sdf, byId);
                    if (mo != null) out.put(mo);
                }
            }
            if (fromMessageId == 0 && msgArr != null && msgArr.length > 0) {
                TdApi.Chat chObj = chats.get(chatId);
                int extra = (chObj != null && chObj.lastMessage != null) ? 1 : 0;
                long[] ids = new long[msgArr.length + extra];
                for (int i = 0; i < msgArr.length; i++) ids[i] = msgArr[i].id;
                if (extra == 1) ids[msgArr.length] = chObj.lastMessage.id;
                client.send(new TdApi.ViewMessages(chatId, ids, new TdApi.MessageSourceChatHistory(), true), null);
                client.send(new TdApi.ReadAllChatMentions(chatId), null);
                if (chObj != null) {
                    chObj.unreadCount = 0;
                    chObj.unreadMentionCount = 0;
                }
                if (readListener != null) {
                    try { readListener.onChatRead(chatId); } catch (Exception ignored) {}
                }
            }
        } catch (Exception ignored) {}
        return out;
    }

    public JSONObject getMonthActiveDays(long chatId, long threadId, int year, int month0) {
        JSONObject root = new JSONObject();
        JSONArray daysArr = new JSONArray();
        try {
            Calendar startCal = Calendar.getInstance();
            startCal.set(year, month0, 1, 0, 0, 0);
            startCal.set(Calendar.MILLISECOND, 0);
            long monthStartSec = startCal.getTimeInMillis() / 1000L;

            Calendar endCal = Calendar.getInstance();
            endCal.set(year, month0, startCal.getActualMaximum(Calendar.DAY_OF_MONTH), 23, 59, 59);
            endCal.set(Calendar.MILLISECOND, 0);
            long monthEndSec = endCal.getTimeInMillis() / 1000L;

            Set<Integer> activeDays = new TreeSet<>();
            if (threadId != 0) {
                TdApi.MessageTopic topObj = makeTopic(threadId);
                long fromId = 0;
                int guard = 0;
                while (guard++ < 30) {
                    TdApi.FoundChatMessages fcm = (TdApi.FoundChatMessages) callSync(
                        new TdApi.SearchChatMessages(chatId, topObj, "", null, fromId, 0, 100, null), 8000);
                    if (fcm == null || fcm.messages == null || fcm.messages.length == 0) break;
                    long oldestTs = Long.MAX_VALUE;
                    for (TdApi.Message m : fcm.messages) {
                        if (m == null) continue;
                        if (m.date < oldestTs) oldestTs = m.date;
                        if (m.date >= monthStartSec && m.date <= monthEndSec) {
                            Calendar mc = Calendar.getInstance();
                            mc.setTimeInMillis(m.date * 1000L);
                            activeDays.add(mc.get(Calendar.DAY_OF_MONTH));
                        }
                    }
                    fromId = fcm.messages[fcm.messages.length - 1].id;
                    if (fcm.messages.length < 100 || oldestTs < monthStartSec) break;
                }
            } else {
                long cursorDateSec = monthEndSec;
                int guard = 0;
                while (cursorDateSec >= monthStartSec && guard++ < 35) {
                    TdApi.Message anchor = (TdApi.Message) callSync(
                        new TdApi.GetChatMessageByDate(chatId, (int) cursorDateSec), 6000);
                    if (anchor == null || anchor.date < monthStartSec) break;

                    Calendar mc = Calendar.getInstance();
                    mc.setTimeInMillis(anchor.date * 1000L);
                    if (mc.get(Calendar.YEAR) == year && mc.get(Calendar.MONTH) == month0) {
                        activeDays.add(mc.get(Calendar.DAY_OF_MONTH));
                    }

                    TdApi.Messages hist = (TdApi.Messages) callSync(
                        new TdApi.GetChatHistory(chatId, anchor.id, 0, 50, false), 6000);
                    long oldestDateInBatch = anchor.date;
                    if (hist != null && hist.messages != null && hist.messages.length > 0) {
                        for (TdApi.Message m : hist.messages) {
                            if (m == null) continue;
                            if (m.date < oldestDateInBatch) oldestDateInBatch = m.date;
                            if (m.date >= monthStartSec && m.date <= monthEndSec) {
                                Calendar c2 = Calendar.getInstance();
                                c2.setTimeInMillis(m.date * 1000L);
                                activeDays.add(c2.get(Calendar.DAY_OF_MONTH));
                            }
                        }
                        if (hist.messages.length < 50 || oldestDateInBatch < monthStartSec) {
                            break;
                        }
                    }

                    Calendar dayStart = Calendar.getInstance();
                    dayStart.setTimeInMillis(oldestDateInBatch * 1000L);
                    dayStart.set(Calendar.HOUR_OF_DAY, 0);
                    dayStart.set(Calendar.MINUTE, 0);
                    dayStart.set(Calendar.SECOND, 0);
                    dayStart.set(Calendar.MILLISECOND, 0);
                    long nextCursor = (dayStart.getTimeInMillis() / 1000L) - 1L;
                    if (nextCursor >= cursorDateSec) nextCursor = cursorDateSec - 86400L;
                    cursorDateSec = nextCursor;
                }
            }
            for (Integer d : activeDays) daysArr.put(d);
            root.put("days", daysArr);
        } catch (Exception ignored) {}
        return root;
    }

    public JSONObject jumpToDate(long chatId, long threadId, int unixDateSec) {
        JSONObject root = new JSONObject();
        JSONArray out = new JSONArray();
        long targetId = 0;
        try {
            TdApi.Message target = (TdApi.Message) callSync(new TdApi.GetChatMessageByDate(chatId, unixDateSec), 8000);
            if (target != null) {
                targetId = target.id;
                TdApi.Message[] msgArr = null;
                if (threadId != 0) {
                    TdApi.MessageTopic topObj = makeTopic(threadId);
                    TdApi.FoundChatMessages fcm = (TdApi.FoundChatMessages) callSync(
                        new TdApi.SearchChatMessages(chatId, topObj, "", null, targetId, -15, 35, null), 10000);
                    if (fcm != null) msgArr = fcm.messages;
                } else {
                    TdApi.Messages res = (TdApi.Messages) callSync(new TdApi.GetChatHistory(chatId, targetId, -15, 35, false), 10000);
                    if (res != null) msgArr = res.messages;
                }
                if (msgArr != null) {
                    Map<Long, TdApi.Message> byId = new HashMap<>();
                    for (TdApi.Message m : msgArr) { byId.put(m.id, m); msgCache.put(m.id, m); }
                    List<TdApi.Message> msgs = Arrays.asList(msgArr);
                    Collections.reverse(msgs);
                    SimpleDateFormat sdf = new SimpleDateFormat("HH:mm", Locale.US);
                    for (TdApi.Message m : msgs) {
                        JSONObject mo = formatMessage(m, sdf, byId);
                        if (mo != null) out.put(mo);
                    }
                }
            }
            root.put("target_id", targetId);
            root.put("messages", out);
        } catch (Exception ignored) {}
        return root;
    }

    public JSONObject getMentions(long chatId) {
        JSONObject out = new JSONObject();
        JSONArray arr = new JSONArray();
        try {
            TdApi.FoundChatMessages res = (TdApi.FoundChatMessages) callSync(
                new TdApi.SearchChatMessages(chatId, null, "", null, 0, 0, 30, new TdApi.SearchMessagesFilterUnreadMention()), 6000);
            if (res != null && res.messages != null) {
                for (int i = res.messages.length - 1; i >= 0; i--) {
                    arr.put(res.messages[i].id);
                }
            }
            out.put("mentions", arr);
        } catch (Exception ignored) {}
        return out;
    }

    public void closeChat(long chatId) {
        try {
            TdApi.Chat c = chats.get(chatId);
            if (c != null && (c.unreadCount > 0 || c.unreadMentionCount > 0)) {
                if (c.lastMessage != null) {
                    client.send(new TdApi.ViewMessages(chatId, new long[]{c.lastMessage.id}, new TdApi.MessageSourceChatHistory(), true), null);
                }
                client.send(new TdApi.ReadAllChatMentions(chatId), null);
                c.unreadCount = 0;
                c.unreadMentionCount = 0;
            }
            client.send(new TdApi.CloseChat(chatId), null);
        } catch (Exception ignored) {}
    }

    public void markChatAsRead(long chatId) {
        try {
            TdApi.Chat c = chats.get(chatId);
            if (c == null) {
                try { c = (TdApi.Chat) callSync(new TdApi.GetChat(chatId), 1500); } catch (Exception ignored) {}
            }
            if (c != null && c.lastMessage != null) {
                client.send(new TdApi.ViewMessages(chatId, new long[]{c.lastMessage.id}, new TdApi.MessageSourceChatHistory(), true), null);
            }
            client.send(new TdApi.ReadAllChatMentions(chatId), null);
            if (c != null) {
                c.unreadCount = 0;
                c.unreadMentionCount = 0;
            }
        } catch (Exception ignored) {}
    }

    public void readMention(long chatId, long msgId) {
        try {
            if (msgId > 0) client.send(new TdApi.ViewMessages(chatId, new long[]{msgId}, null, true), null);
            else client.send(new TdApi.ReadAllChatMentions(chatId), null);
        } catch (Exception ignored) {}
    }

    private static String formatCountShort(int n) {
        boolean en = isEnglish;
        if (n >= 1_000_000) {
            return String.format(Locale.US, en ? "%.1fM" : "%.1f млн", n / 1_000_000.0).replace(".0 ", " ").replace(".0M", "M");
        }
        if (n >= 10_000) {
            return (n / 1000) + (en ? "K" : " тыс.");
        }
        if (n >= 1_000) {
            return String.format(Locale.US, en ? "%.1fK" : "%.1f тыс.", n / 1000.0).replace(".0 ", " ").replace(".0K", "K");
        }
        return String.valueOf(Math.max(0, n));
    }

    public String getChatStatusText(long chatId) {
        try {
            Long at = chatActionTime.get(chatId);
            String act = chatActionText.get(chatId);
            if (at != null && act != null && (System.currentTimeMillis() - at) < 6000) {
                return act;
            }
            TdApi.Chat c = chats.get(chatId);
            if (c == null) c = (TdApi.Chat) callSync(new TdApi.GetChat(chatId), 1500);
            if (c == null || c.type == null) return "";
            if (c.type instanceof TdApi.ChatTypePrivate) {
                long uid = ((TdApi.ChatTypePrivate) c.type).userId;
                TdApi.User u = users.get(uid);
                if (u == null) try { u = (TdApi.User) callSync(new TdApi.GetUser(uid), 1500); } catch (Exception ignored) {}
                if (u == null) return "";
                boolean en = isEnglish;
                if (u.type instanceof TdApi.UserTypeBot) return en ? "bot" : "бот";
                if (u.status instanceof TdApi.UserStatusOnline) return en ? "online" : "в сети";
                if (u.status instanceof TdApi.UserStatusOffline) {
                    long wasSec = ((TdApi.UserStatusOffline) u.status).wasOnline;
                    long nowSec = System.currentTimeMillis() / 1000L;
                    long diff = Math.max(0, nowSec - wasSec);
                    if (diff < 60) return en ? "last seen just now" : "был(а) только что";
                    if (diff < 3600) return en ? ("last seen " + (diff / 60) + "m ago") : ("был(а) " + (diff / 60) + " мин. назад");
                    Calendar calNow = Calendar.getInstance();
                    Calendar calWas = Calendar.getInstance();
                    calWas.setTimeInMillis(wasSec * 1000L);
                    String hm = new SimpleDateFormat("HH:mm", Locale.US).format(calWas.getTime());
                    if (calNow.get(Calendar.YEAR) == calWas.get(Calendar.YEAR)
                        && calNow.get(Calendar.DAY_OF_YEAR) == calWas.get(Calendar.DAY_OF_YEAR)) {
                        return en ? ("last seen today at " + hm) : ("был(а) сегодня в " + hm);
                    }
                    calNow.add(Calendar.DAY_OF_YEAR, -1);
                    if (calNow.get(Calendar.YEAR) == calWas.get(Calendar.YEAR)
                        && calNow.get(Calendar.DAY_OF_YEAR) == calWas.get(Calendar.DAY_OF_YEAR)) {
                        return en ? ("last seen yesterday at " + hm) : ("был(а) вчера в " + hm);
                    }
                    return en
                        ? ("last seen " + new SimpleDateFormat("dd.MM 'at' HH:mm", Locale.US).format(calWas.getTime()))
                        : ("был(а) " + new SimpleDateFormat("dd.MM в HH:mm", Locale.US).format(calWas.getTime()));
                }
                if (u.status instanceof TdApi.UserStatusRecently) return en ? "last seen recently" : "был(а) недавно";
                if (u.status instanceof TdApi.UserStatusLastWeek) return en ? "last seen within a week" : "был(а) на этой неделе";
                if (u.status instanceof TdApi.UserStatusLastMonth) return en ? "last seen within a month" : "был(а) в этом месяце";
                return "";
            } else if (c.type instanceof TdApi.ChatTypeBasicGroup) {
                long gid = ((TdApi.ChatTypeBasicGroup) c.type).basicGroupId;
                TdApi.BasicGroup bg = basicGroups.get(gid);
                int mc = bg != null ? bg.memberCount : 0;
                if (mc == 0) {
                    try {
                        TdApi.BasicGroupFullInfo gfi = (TdApi.BasicGroupFullInfo) callSync(new TdApi.GetBasicGroupFullInfo(gid), 1500);
                        if (gfi != null && gfi.members != null) mc = gfi.members.length;
                    } catch (Exception ignored) {}
                }
                Integer onl = chatOnlineCounts.get(chatId);
                String baseStr = formatCountShort(mc) + (isEnglish ? " members" : " участников");
                if (onl != null && onl > 0) baseStr += ", " + formatCountShort(onl) + (isEnglish ? " online" : " в сети");
                return baseStr;
            } else if (c.type instanceof TdApi.ChatTypeSupergroup) {
                TdApi.ChatTypeSupergroup sgType = (TdApi.ChatTypeSupergroup) c.type;
                TdApi.Supergroup sg = supergroups.get(sgType.supergroupId);
                int mc = sg != null ? sg.memberCount : 0;
                if (mc == 0) {
                    try {
                        TdApi.SupergroupFullInfo sfi = (TdApi.SupergroupFullInfo) callSync(new TdApi.GetSupergroupFullInfo(sgType.supergroupId), 1500);
                        if (sfi != null) mc = sfi.memberCount;
                    } catch (Exception ignored) {}
                }
                if (sgType.isChannel) {
                    return formatCountShort(mc) + (isEnglish ? " subscribers" : " подписчиков");
                }
                Integer onl = chatOnlineCounts.get(chatId);
                String baseStr = formatCountShort(mc) + (isEnglish ? " members" : " участников");
                if (onl != null && onl > 0) baseStr += ", " + formatCountShort(onl) + (isEnglish ? " online" : " в сети");
                return baseStr;
            }
        } catch (Exception ignored) {}
        return "";
    }

    public JSONObject getChatMeta(long chatId) {
        JSONObject out = new JSONObject();
        try {
            TdApi.Chat c = chats.get(chatId);
            if (c != null) {
                if (c.type instanceof TdApi.ChatTypePrivate) {
                    out.put("type", "private");
                    long uid = ((TdApi.ChatTypePrivate) c.type).userId;
                    TdApi.User u = users.get(uid);
                    if (u == null) try { u = (TdApi.User) callSync(new TdApi.GetUser(uid), 1500); } catch (Exception ignored) {}
                    if (u != null && u.type instanceof TdApi.UserTypeBot) {
                        out.put("is_bot", true);
                        try {
                            Object hasT = u.type.getClass().getField("hasTopics").get(u.type);
                            if (hasT instanceof Boolean && ((Boolean) hasT).booleanValue()) {
                                out.put("is_forum", true);
                            }
                        } catch (Throwable ignored) {}
                        try {
                            Object allowC = u.type.getClass().getField("allowsUsersToCreateTopics").get(u.type);
                            if (allowC instanceof Boolean && ((Boolean) allowC).booleanValue()) {
                                out.put("can_create_topic", true);
                            }
                        } catch (Throwable ignored) {}
                    }
                }
                else if (c.type instanceof TdApi.ChatTypeBasicGroup) out.put("type", "group");
                else if (c.type instanceof TdApi.ChatTypeSupergroup) {
                    out.put("type", ((TdApi.ChatTypeSupergroup) c.type).isChannel ? "channel" : "supergroup");
                }
            }
            if (c != null && c.type instanceof TdApi.ChatTypeSupergroup) {
                long sgId = ((TdApi.ChatTypeSupergroup) c.type).supergroupId;
                TdApi.Supergroup sgObj = supergroups.get(sgId);
                if (sgObj == null) {
                    try { sgObj = (TdApi.Supergroup) callSync(new TdApi.GetSupergroup(sgId), 1500); } catch (Exception ignored) {}
                }
                if (sgObj != null && sgObj.isForum) out.put("is_forum", true);
                TdApi.SupergroupFullInfo sfi = (TdApi.SupergroupFullInfo) callSync(new TdApi.GetSupergroupFullInfo(sgId), 3000);
                if (sfi != null && sfi.linkedChatId != 0) {
                    out.put("linked_chat_id", String.valueOf(sfi.linkedChatId));
                    TdApi.Chat lc = chats.get(sfi.linkedChatId);
                    out.put("linked_chat_title", lc != null ? lc.title : "Обсуждение");
                }
            }
        } catch (Exception ignored) {}
        return out;
    }

    public JSONObject getPinned(long chatId) {
        JSONObject out = new JSONObject();
        try {
            TdApi.FoundChatMessages res = (TdApi.FoundChatMessages) callSync(
                new TdApi.SearchChatMessages(chatId, null, "", null, 0, 0, 20, new TdApi.SearchMessagesFilterPinned()), 8000);
            if (res != null && res.messages != null && res.messages.length > 0) {
                JSONArray all = new JSONArray();
                for (TdApi.Message pm : res.messages) {
                    JSONObject p = new JSONObject();
                    p.put("id", pm.id);
                    String t = extractHomePreview(pm.content);
                    if (t.isEmpty()) t = "Закреплённое сообщение";
                    p.put("text", t);
                    p.put("sender", getSenderName(pm.senderId));
                    all.put(p);
                }
                out.put("pinned", all.getJSONObject(0));
                out.put("all", all);
            }
        } catch (Exception ignored) {}
        return out;
    }

    public JSONObject toggleReaction(long chatId, long msgId, String emoji) {
        JSONObject out = new JSONObject();
        if (emoji == null || emoji.isEmpty()) return out;
        String cleanEmoji = emoji.replace("\uFE0F", "");
        try {
            TdApi.Message msg = msgCache.get(msgId);
            if (msg == null) {
                try { msg = (TdApi.Message) callSync(new TdApi.GetMessage(chatId, msgId), 2000); } catch (Exception ignored) {}
                if (msg != null) msgCache.put(msgId, msg);
            }
            boolean alreadyChosen = false;
            String matchedEmoji = cleanEmoji;
            if (msg != null && msg.interactionInfo != null && msg.interactionInfo.reactions != null && msg.interactionInfo.reactions.reactions != null) {
                for (TdApi.MessageReaction mr : msg.interactionInfo.reactions.reactions) {
                    if (mr != null && mr.isChosen && mr.type instanceof TdApi.ReactionTypeEmoji) {
                        String re = ((TdApi.ReactionTypeEmoji) mr.type).emoji;
                        if (emoji.equals(re) || cleanEmoji.equals(re.replace("\uFE0F", ""))) {
                            alreadyChosen = true;
                            matchedEmoji = re;
                            break;
                        }
                    }
                }
            }
            if (alreadyChosen) {
                callSync(new TdApi.RemoveMessageReaction(chatId, msgId, new TdApi.ReactionTypeEmoji(matchedEmoji)), 6000);
            } else {
                TdApi.Object rRes = callSync(new TdApi.AddMessageReaction(chatId, msgId, new TdApi.ReactionTypeEmoji(cleanEmoji), false, true), 6000);
                if (rRes instanceof TdApi.Error && !cleanEmoji.equals(emoji)) {
                    callSync(new TdApi.AddMessageReaction(chatId, msgId, new TdApi.ReactionTypeEmoji(emoji), false, true), 6000);
                }
            }
            try { Thread.sleep(120); } catch (Exception ignored) {}
            TdApi.Message fresh = (TdApi.Message) callSync(new TdApi.GetMessage(chatId, msgId), 2500);
            if (fresh != null) {
                msgCache.put(msgId, fresh);
                JSONArray rxArr = new JSONArray();
                if (fresh.interactionInfo != null && fresh.interactionInfo.reactions != null && fresh.interactionInfo.reactions.reactions != null) {
                    for (TdApi.MessageReaction mr : fresh.interactionInfo.reactions.reactions) {
                        if (mr != null && mr.type instanceof TdApi.ReactionTypeEmoji) {
                            JSONObject ro = new JSONObject();
                            ro.put("emoji", ((TdApi.ReactionTypeEmoji) mr.type).emoji);
                            ro.put("count", mr.totalCount);
                            ro.put("chosen", mr.isChosen);
                            rxArr.put(ro);
                        }
                    }
                }
                out.put("reactions", rxArr);
            }
            out.put("ok", true);
        } catch (Exception ignored) {}
        return out;
    }

    public void pinMessage(long chatId, long msgId) {
        try { callSync(new TdApi.PinChatMessage(chatId, msgId, false, false), 6000); } catch (Exception ignored) {}
    }

    public void editMessage(long chatId, long msgId, String text) {
        editMessage(chatId, msgId, text, null);
    }

    public void editMessage(long chatId, long msgId, String text, String entitiesJson) {
        try {
            TdApi.TextEntity[] ents = parseEntitiesJson(entitiesJson);
            TdApi.InputMessageText content = new TdApi.InputMessageText(new TdApi.FormattedText(text, ents), null, false);
            callSync(new TdApi.EditMessageText(chatId, msgId, null, content), 6000);
        } catch (Exception ignored) {}
    }

    public void deleteMessage(long chatId, long msgId) {
        try { callSync(new TdApi.DeleteMessages(chatId, new long[]{msgId}, true), 6000); } catch (Exception ignored) {}
    }

    public void deleteMessages(long chatId, String msgIdsCsv) {
        if (msgIdsCsv == null || msgIdsCsv.isEmpty()) return;
        List<Long> ids = new ArrayList<>();
        for (String p : msgIdsCsv.split(",")) {
            try { long id = Long.parseLong(p.trim()); if (id > 0) ids.add(id); } catch (Exception ignored) {}
        }
        if (ids.isEmpty()) return;
        long[] arr = new long[ids.size()];
        for (int i = 0; i < ids.size(); i++) arr[i] = ids.get(i);
        try { callSync(new TdApi.DeleteMessages(chatId, arr, true), 8000); } catch (Exception ignored) {}
    }

    public void clearHistory(long chatId) {
        try { callSync(new TdApi.DeleteChatHistory(chatId, false, true), 8000); } catch (Exception ignored) {}
    }

    public void deleteChat(long chatId) {
        TdApi.Chat c = chats.get(chatId);
        boolean isPrivOrSecret = (c != null && (c.type instanceof TdApi.ChatTypePrivate || c.type instanceof TdApi.ChatTypeSecret));
        if (!isPrivOrSecret) {
            try { callSync(new TdApi.LeaveChat(chatId), 6000); } catch (Exception ignored) {}
        }
        try { callSync(new TdApi.DeleteChatHistory(chatId, true, false), 6000); } catch (Exception ignored) {}
        try { callSync(new TdApi.DeleteChat(chatId), 4000); } catch (Exception ignored) {}
        if (c != null) c.positions = new TdApi.ChatPosition[0];
        chats.remove(chatId);
    }

    public void togglePinChat(long chatId) {
        TdApi.Chat c = chats.get(chatId);
        if (c == null) {
            try { c = (TdApi.Chat) callSync(new TdApi.GetChat(chatId), 1500); } catch (Exception ignored) {}
        }
        TdApi.ChatPosition mp = getMainPos(c);
        boolean nextPin = !(mp != null && mp.isPinned);
        try {
            callSync(new TdApi.ToggleChatIsPinned(new TdApi.ChatListMain(), chatId, nextPin), 5000);
            if (mp != null) mp.isPinned = nextPin;
        } catch (Exception ignored) {}
    }

    private static void collectDirStats(File dir, long[] res) {
        if (dir == null || !dir.exists()) return;
        File[] list = dir.listFiles();
        if (list == null) return;
        for (File f : list) {
            if (f.isDirectory()) collectDirStats(f, res);
            else if (f.isFile()) {
                res[0] += f.length();
                res[1] += 1;
            }
        }
    }

    private static void deleteDirContents(File dir) {
        if (dir == null || !dir.exists()) return;
        File[] list = dir.listFiles();
        if (list == null) return;
        for (File f : list) {
            if (f.isDirectory()) {
                deleteDirContents(f);
                f.delete();
            } else {
                f.delete();
            }
        }
    }

    public JSONObject getStorageStats() {
        JSONObject out = new JSONObject();
        long[] stats = new long[2];
        try {
            File tdFiles = new File(baseDir, "files");
            collectDirStats(tdFiles, stats);
            out.put("tdlib_bytes", stats[0]);
            out.put("tdlib_files", stats[1]);
        } catch (Exception ignored) {}
        return out;
    }

    public JSONObject clearCache() {
        JSONObject out = new JSONObject();
        try {
            TdApi.OptimizeStorage opt = new TdApi.OptimizeStorage();
            opt.size = 0;
            opt.ttl = 0;
            opt.count = 0;
            opt.immunityDelay = 0;
            opt.chatLimit = 200;
            try { callSync(opt, 10000); } catch (Exception ignored) {}
            File tdFiles = new File(baseDir, "files");
            deleteDirContents(tdFiles);
            files.clear();
            stickerInputs.clear();
            out.put("ok", true);
        } catch (Exception e) {
            try { out.put("ok", false); } catch (Exception ignored) {}
        }
        return out;
    }

    public JSONArray searchInChat(long chatId, String q) {
        JSONArray ids = new JSONArray();
        try {
            TdApi.FoundChatMessages res = (TdApi.FoundChatMessages) callSync(
                new TdApi.SearchChatMessages(chatId, null, q, null, 0, 0, 50, null), 8000);
            if (res != null && res.messages != null) {
                for (TdApi.Message m : res.messages) ids.put(m.id);
            }
        } catch (Exception ignored) {}
        return ids;
    }

    private String getSenderName(TdApi.MessageSender senderId) {
        if (senderId instanceof TdApi.MessageSenderUser) {
            long u = ((TdApi.MessageSenderUser) senderId).userId;
            TdApi.User uo = users.get(u);
            if (uo == null) {
                try { uo = (TdApi.User) callSync(new TdApi.GetUser(u), 200); } catch (Exception ignored) {}
            }
            if (uo != null) return (uo.firstName + " " + uo.lastName).trim();
        } else if (senderId instanceof TdApi.MessageSenderChat) {
            long sc = ((TdApi.MessageSenderChat) senderId).chatId;
            TdApi.Chat co = chats.get(sc);
            if (co != null) return co.title;
        }
        return isEnglish ? "Member" : "Участник";
    }

    private JSONObject formatMessage(TdApi.Message m, SimpleDateFormat sdf, Map<Long, TdApi.Message> byId) {
        try {
            JSONObject o = new JSONObject();
            o.put("id", m.id);
            o.put("out", m.isOutgoing);
            TdApi.Chat chRef = chats.get(m.chatId);
            boolean msgPending = (m.sendingState instanceof TdApi.MessageSendingStatePending);
            boolean msgFailed = (m.sendingState instanceof TdApi.MessageSendingStateFailed);
            boolean msgRead = !msgPending && !msgFailed && chRef != null && m.id <= chRef.lastReadOutboxMessageId;
            o.put("read", msgRead);
            o.put("pending", msgPending);
            o.put("failed", msgFailed);
            o.put("edited", m.editDate > 0);
            if (m.selfDestructType != null) {
                o.put("is_secret", true);
                int ttlSec = -1;
                if (m.selfDestructType instanceof TdApi.MessageSelfDestructTypeTimer) {
                    ttlSec = ((TdApi.MessageSelfDestructTypeTimer) m.selfDestructType).selfDestructTime;
                }
                o.put("ttl", ttlSec);
            }
            o.put("time", sdf.format(new Date(m.date * 1000L)));
            o.put("date_ts", (long) m.date);
            String senderName = "Участник";
            String uid = "";
            if (m.senderId instanceof TdApi.MessageSenderUser) {
                long u = ((TdApi.MessageSenderUser) m.senderId).userId;
                uid = String.valueOf(u);
                TdApi.User uo = users.get(u);
                if (uo != null) senderName = (uo.firstName + " " + uo.lastName).trim();
            } else if (m.senderId instanceof TdApi.MessageSenderChat) {
                long sc = ((TdApi.MessageSenderChat) m.senderId).chatId;
                uid = String.valueOf(sc);
                TdApi.Chat co = chats.get(sc);
                if (co != null) senderName = co.title;
            }
            o.put("sender", senderName);
            o.put("user_id", uid);
            String txt = extractContentText(m.content);
            if (m.sendingState instanceof TdApi.MessageSendingStateFailed) {
                TdApi.MessageSendingStateFailed fs = (TdApi.MessageSendingStateFailed) m.sendingState;
                String ferr = (fs.error != null && fs.error.message != null) ? fs.error.message : "ошибка";
                txt = (txt.isEmpty() ? "" : txt + "\n") + "[Ошибка отправки]: " + ferr;
            }
            o.put("text", txt);
            o.put("html", extractContentHtml(m.content, txt));
            JSONArray rBlocks = extractRichBlocks(m.content);
            if (rBlocks != null) o.put("rich_blocks", rBlocks);

            if (m.content instanceof TdApi.MessageText) {
                TdApi.MessageText mt = (TdApi.MessageText) m.content;
                if (mt.linkPreview != null) {
                    TdApi.LinkPreview lp = mt.linkPreview;
                    JSONObject lpo = new JSONObject();
                    lpo.put("url", lp.url != null ? lp.url : "");
                    lpo.put("site", lp.siteName != null ? lp.siteName : "");
                    lpo.put("title", lp.title != null ? lp.title : "");
                    lpo.put("desc", (lp.description != null && lp.description.text != null) ? lp.description.text : "");
                    String lpPhoto = extractLinkPreviewPhotoUrl(lp.type);
                    if (!lpPhoto.isEmpty()) lpo.put("photo", lpPhoto);
                    o.put("link_preview", lpo);
                }
            } else if (m.content instanceof TdApi.MessagePhoto) {
                TdApi.MessagePhoto mp = (TdApi.MessagePhoto) m.content;
                if (mp.photo != null && mp.photo.sizes.length > 0) {
                    TdApi.File pf = mp.photo.sizes[mp.photo.sizes.length - 1].photo;
                    TdApi.File lf = files.get(pf.id);
                    if (lf != null) pf = lf;
                    o.put("media_url", "/photo?file_id=" + fileUrlParam(pf));
                    TdApi.PhotoSize lastSz = mp.photo.sizes[mp.photo.sizes.length - 1];
                    if (lastSz.width > 0 && lastSz.height > 0) {
                        o.put("media_w", lastSz.width);
                        o.put("media_h", lastSz.height);
                    }
                    if (mp.photo.minithumbnail != null && mp.photo.minithumbnail.data != null && mp.photo.minithumbnail.data.length > 0) {
                        o.put("mini_thumb", android.util.Base64.encodeToString(mp.photo.minithumbnail.data, android.util.Base64.NO_WRAP));
                    }
                    long totSz = pf.size > 0 ? pf.size : pf.expectedSize;
                    if (totSz <= 0 && pf.local != null && pf.local.path != null && !pf.local.path.isEmpty()) {
                        try { totSz = new File(pf.local.path).length(); } catch (Exception ignored) {}
                    }
                    boolean isPending = (m.sendingState instanceof TdApi.MessageSendingStatePending);
                    boolean isUp = isPending && (pf.remote == null || !pf.remote.isUploadingCompleted);
                    if (isUp) {
                        o.put("uploading", true);
                        o.put("uploaded_bytes", pf.remote != null ? pf.remote.uploadedSize : 0L);
                        o.put("total_bytes", totSz);
                    }
                }
            } else if (m.content instanceof TdApi.MessageSticker) {
                TdApi.MessageSticker ms = (TdApi.MessageSticker) m.content;
                if (ms.sticker != null && ms.sticker.sticker != null) {
                    boolean thumbIsTgs = ms.sticker.thumbnail != null && (ms.sticker.thumbnail.format instanceof TdApi.ThumbnailFormatTgs);
                    boolean stickerIsStatic = !(ms.sticker.format instanceof TdApi.StickerFormatTgs) && !(ms.sticker.format instanceof TdApi.StickerFormatWebm);
                    TdApi.File sf = (ms.sticker.thumbnail != null && ms.sticker.thumbnail.file != null && !thumbIsTgs)
                        ? ms.sticker.thumbnail.file : (stickerIsStatic ? ms.sticker.sticker : null);
                    if (sf != null) {
                        TdApi.File lsf = files.get(sf.id);
                        if (lsf != null) sf = lsf;
                        o.put("sticker_url", "/sticker?file_id=" + fileUrlParam(sf));
                    }
                    if (ms.sticker.setId != 0) o.put("sticker_set_id", String.valueOf(ms.sticker.setId));
                    if (ms.sticker.format instanceof TdApi.StickerFormatTgs) {
                        o.put("sticker_tgs_url", "/file?file_id=" + fileUrlParam(ms.sticker.sticker));
                    } else if (ms.sticker.format instanceof TdApi.StickerFormatWebm) {
                        o.put("sticker_video_url", "/video?file_id=" + fileUrlParam(ms.sticker.sticker));
                    }
                }
            } else if (m.content instanceof TdApi.MessageVideo) {
                TdApi.MessageVideo mv = (TdApi.MessageVideo) m.content;
                if (mv.video != null && mv.video.video != null) {
                    TdApi.File vf = files.get(mv.video.video.id);
                    if (vf == null) vf = mv.video.video;
                    o.put("video_url", "/video?file_id=td_" + vf.id);
                    if (mv.video.width > 0 && mv.video.height > 0) {
                        o.put("media_w", mv.video.width);
                        o.put("media_h", mv.video.height);
                    }
                    if (mv.video.minithumbnail != null && mv.video.minithumbnail.data != null && mv.video.minithumbnail.data.length > 0) {
                        o.put("mini_thumb", android.util.Base64.encodeToString(mv.video.minithumbnail.data, android.util.Base64.NO_WRAP));
                    }
                    long totSz = vf.size > 0 ? vf.size : vf.expectedSize;
                    if (totSz <= 0 && vf.local != null && vf.local.path != null && !vf.local.path.isEmpty()) {
                        try { totSz = new File(vf.local.path).length(); } catch (Exception ignored) {}
                    }
                    boolean isPending = (m.sendingState instanceof TdApi.MessageSendingStatePending);
                    boolean isUp = isPending && (vf.remote == null || !vf.remote.isUploadingCompleted);
                    if (isUp) {
                        o.put("uploading", true);
                        o.put("uploaded_bytes", vf.remote != null ? vf.remote.uploadedSize : 0L);
                        o.put("total_bytes", totSz);
                    }
                    if (mv.video.thumbnail != null && mv.video.thumbnail.file != null) {
                        o.put("media_url", "/photo?file_id=" + fileUrlParam(mv.video.thumbnail.file));
                    }
                }
            } else if (m.content instanceof TdApi.MessageVideoNote) {
                TdApi.MessageVideoNote vn = (TdApi.MessageVideoNote) m.content;
                if (vn.videoNote != null && vn.videoNote.video != null) {
                    o.put("video_url", "/video?file_id=td_" + vn.videoNote.video.id);
                    o.put("is_video_note", true);
                }
            } else if (m.content instanceof TdApi.MessageVoiceNote) {
                TdApi.MessageVoiceNote vn = (TdApi.MessageVoiceNote) m.content;
                if (vn.voiceNote != null && vn.voiceNote.voice != null) {
                    o.put("audio_url", "/audio?file_id=td_" + vn.voiceNote.voice.id);
                }
            } else if (m.content instanceof TdApi.MessageAudio) {
                TdApi.MessageAudio ma = (TdApi.MessageAudio) m.content;
                if (ma.audio != null && ma.audio.audio != null) {
                    o.put("audio_url", "/audio?file_id=td_" + ma.audio.audio.id);
                }
            } else if (m.content instanceof TdApi.MessageAnimation) {
                TdApi.MessageAnimation ma = (TdApi.MessageAnimation) m.content;
                if (ma.animation != null && ma.animation.animation != null) {
                    o.put("video_url", "/video?file_id=td_" + ma.animation.animation.id);
                    o.put("is_gif", true);
                    if (ma.animation.width > 0 && ma.animation.height > 0) {
                        o.put("media_w", ma.animation.width);
                        o.put("media_h", ma.animation.height);
                    }
                    if (ma.animation.minithumbnail != null && ma.animation.minithumbnail.data != null && ma.animation.minithumbnail.data.length > 0) {
                        o.put("mini_thumb", android.util.Base64.encodeToString(ma.animation.minithumbnail.data, android.util.Base64.NO_WRAP));
                    }
                    if (ma.animation.thumbnail != null && ma.animation.thumbnail.file != null) {
                        o.put("media_url", "/photo?file_id=" + fileUrlParam(ma.animation.thumbnail.file));
                    }
                }
            } else if (m.content instanceof TdApi.MessageDocument) {
                TdApi.MessageDocument md = (TdApi.MessageDocument) m.content;
                if (md.document != null && md.document.document != null) {
                    TdApi.File df = files.get(md.document.document.id);
                    if (df == null) df = md.document.document;
                    o.put("file_url", "/file?file_id=td_" + df.id);
                    long dSz = df.size > 0 ? df.size : df.expectedSize;
                    o.put("file_size", dSz);
                    if (md.document.fileName != null) o.put("file_name", md.document.fileName);
                }
            } else if (m.content instanceof TdApi.MessagePoll) {
                TdApi.MessagePoll mpl = (TdApi.MessagePoll) m.content;
                if (mpl.poll != null) {
                    JSONObject po = new JSONObject();
                    po.put("question", mpl.poll.question != null ? mpl.poll.question.text : (isEnglish ? "Poll" : "Опрос"));
                    if (mpl.description != null && mpl.description.text != null && !mpl.description.text.isEmpty()) {
                        po.put("description", mpl.description.text);
                    }
                    po.put("can_add_option", mpl.canAddOption);
                    if (mpl.media instanceof TdApi.PollMediaPhoto) {
                        TdApi.Photo ph = ((TdApi.PollMediaPhoto) mpl.media).photo;
                        if (ph != null && ph.sizes != null && ph.sizes.length > 0) {
                            TdApi.File pf = ph.sizes[ph.sizes.length - 1].photo;
                            TdApi.File lf = files.get(pf.id);
                            if (lf != null) pf = lf;
                            po.put("media_url", "/photo?file_id=" + fileUrlParam(pf));
                        }
                    } else if (mpl.media instanceof TdApi.PollMediaVideo) {
                        TdApi.Video vid = ((TdApi.PollMediaVideo) mpl.media).video;
                        if (vid != null && vid.thumbnail != null && vid.thumbnail.file != null) {
                            po.put("media_url", "/photo?file_id=" + fileUrlParam(vid.thumbnail.file));
                        }
                    }
                    po.put("total_voters", mpl.poll.totalVoterCount);
                    JSONArray pRec = new JSONArray();
                    if (mpl.poll.recentVoterIds != null) {
                        for (TdApi.MessageSender ms : mpl.poll.recentVoterIds) {
                            if (ms instanceof TdApi.MessageSenderUser) pRec.put(String.valueOf(((TdApi.MessageSenderUser) ms).userId));
                            else if (ms instanceof TdApi.MessageSenderChat) pRec.put(String.valueOf(((TdApi.MessageSenderChat) ms).chatId));
                        }
                    }
                    po.put("recent_voters", pRec);
                    po.put("is_anonymous", mpl.poll.isAnonymous);
                    po.put("is_closed", mpl.poll.isClosed);
                    po.put("can_see_results", mpl.poll.canSeeResults);
                    po.put("can_get_voters", mpl.poll.canGetVoters);
                    po.put("allows_multiple", mpl.poll.allowsMultipleAnswers);
                    po.put("allows_revoting", mpl.poll.allowsRevoting);
                    boolean isQuiz = mpl.poll.type instanceof TdApi.PollTypeQuiz;
                    po.put("is_quiz", isQuiz);
                    if (isQuiz) {
                        TdApi.PollTypeQuiz qt = (TdApi.PollTypeQuiz) mpl.poll.type;
                        po.put("correct_option_id", (qt.correctOptionIds != null && qt.correctOptionIds.length > 0) ? qt.correctOptionIds[0] : -1);
                        if (qt.explanation != null && qt.explanation.text != null && !qt.explanation.text.isEmpty()) {
                            po.put("explanation", qt.explanation.text);
                        }
                    }
                    JSONArray opts = new JSONArray();
                    if (mpl.poll.options != null) {
                        for (int oi = 0; oi < mpl.poll.options.length; oi++) {
                            TdApi.PollOption opt = mpl.poll.options[oi];
                            JSONObject oo = new JSONObject();
                            oo.put("option", String.valueOf(oi));
                            oo.put("text", opt.text != null ? opt.text.text : "");
                            oo.put("percent", opt.votePercentage);
                            oo.put("count", opt.voterCount);
                            oo.put("chosen", opt.isChosen);
                            if (opt.media instanceof TdApi.PollMediaPhoto) {
                                TdApi.Photo oph = ((TdApi.PollMediaPhoto) opt.media).photo;
                                if (oph != null && oph.sizes != null && oph.sizes.length > 0) {
                                    TdApi.File opf = oph.sizes[oph.sizes.length - 1].photo;
                                    TdApi.File olf = files.get(opf.id);
                                    if (olf != null) opf = olf;
                                    oo.put("media_url", "/photo?file_id=" + fileUrlParam(opf));
                                }
                            }
                            JSONArray oRec = new JSONArray();
                            if (opt.recentVoterIds != null) {
                                for (TdApi.MessageSender ms : opt.recentVoterIds) {
                                    if (ms instanceof TdApi.MessageSenderUser) oRec.put(String.valueOf(((TdApi.MessageSenderUser) ms).userId));
                                    else if (ms instanceof TdApi.MessageSenderChat) oRec.put(String.valueOf(((TdApi.MessageSenderChat) ms).chatId));
                                }
                            }
                            oo.put("recent_voters", oRec);
                            opts.put(oo);
                        }
                    }
                    po.put("options", opts);
                    o.put("poll", po);
                }
            }
            if (m.mediaAlbumId != 0) {
                o.put("album_id", String.valueOf(m.mediaAlbumId));
            }
            if (m.forwardInfo != null && m.forwardInfo.origin != null) {
                String fwdFrom = "";
                TdApi.MessageOrigin orig = m.forwardInfo.origin;
                if (orig instanceof TdApi.MessageOriginUser) {
                    fwdFrom = getSenderName(new TdApi.MessageSenderUser(((TdApi.MessageOriginUser) orig).senderUserId));
                } else if (orig instanceof TdApi.MessageOriginChat) {
                    fwdFrom = getSenderName(new TdApi.MessageSenderChat(((TdApi.MessageOriginChat) orig).senderChatId));
                } else if (orig instanceof TdApi.MessageOriginChannel) {
                    TdApi.Chat ch = chats.get(((TdApi.MessageOriginChannel) orig).chatId);
                    fwdFrom = ch != null ? ch.title : "Канал";
                } else if (orig instanceof TdApi.MessageOriginHiddenUser) {
                    fwdFrom = ((TdApi.MessageOriginHiddenUser) orig).senderName;
                }
                o.put("forward_from", fwdFrom);
            }

            if (m.replyTo instanceof TdApi.MessageReplyToMessage) {
                TdApi.MessageReplyToMessage rtm = (TdApi.MessageReplyToMessage) m.replyTo;
                long rid = rtm.messageId;
                o.put("reply_to_id", rid);
                String rSender = "";
                String rText = "";
                if (rtm.quote != null && rtm.quote.text != null && !rtm.quote.text.text.isEmpty()) {
                    rText = rtm.quote.text.text;
                }
                TdApi.Message orig = byId != null ? byId.get(rid) : msgCache.get(rid);
                if (orig == null) orig = msgCache.get(rid);
                if (orig == null && rid > 0) {
                    try {
                        orig = (TdApi.Message) callSync(new TdApi.GetMessage(m.chatId, rid), 250);
                        if (orig != null) msgCache.put(rid, orig);
                    } catch (Exception ignored) {}
                }
                if (orig != null) {
                    rSender = getSenderName(orig.senderId);
                    if (rText.isEmpty()) rText = extractReplyPreview(orig.content);
                }
                if (rText.isEmpty()) rText = "Сообщение";
                o.put("reply_sender", rSender);
                o.put("reply_text", rText);
            }

            JSONArray rxArr = new JSONArray();
            if (m.replyMarkup instanceof TdApi.ReplyMarkupInlineKeyboard) {
                TdApi.ReplyMarkupInlineKeyboard kb = (TdApi.ReplyMarkupInlineKeyboard) m.replyMarkup;
                if (kb.rows != null && kb.rows.length > 0) {
                    JSONArray kbRows = new JSONArray();
                    for (TdApi.InlineKeyboardButton[] row : kb.rows) {
                        if (row == null) continue;
                        JSONArray kbRow = new JSONArray();
                        for (TdApi.InlineKeyboardButton btn : row) {
                            if (btn == null) continue;
                            JSONObject bo = new JSONObject();
                            bo.put("text", btn.text != null ? btn.text : "");
                            if (btn.type instanceof TdApi.InlineKeyboardButtonTypeUrl) {
                                bo.put("url", ((TdApi.InlineKeyboardButtonTypeUrl) btn.type).url);
                            } else if (btn.type instanceof TdApi.InlineKeyboardButtonTypeLoginUrl) {
                                bo.put("url", ((TdApi.InlineKeyboardButtonTypeLoginUrl) btn.type).url);
                            } else if (btn.type instanceof TdApi.InlineKeyboardButtonTypeWebApp) {
                                bo.put("url", ((TdApi.InlineKeyboardButtonTypeWebApp) btn.type).url);
                            }
                            kbRow.put(bo);
                        }
                        if (kbRow.length() > 0) kbRows.put(kbRow);
                    }
                    if (kbRows.length() > 0) o.put("inline_buttons", kbRows);
                }
            }
            if (m.interactionInfo != null && m.interactionInfo.reactions != null && m.interactionInfo.reactions.reactions != null) {
                for (TdApi.MessageReaction mr : m.interactionInfo.reactions.reactions) {
                    if (mr != null && mr.type instanceof TdApi.ReactionTypeEmoji) {
                        JSONObject ro = new JSONObject();
                        ro.put("emoji", ((TdApi.ReactionTypeEmoji) mr.type).emoji);
                        ro.put("count", mr.totalCount);
                        ro.put("chosen", mr.isChosen);
                        rxArr.put(ro);
                    }
                }
            }
            o.put("reactions", rxArr);
            return o;
        } catch (Exception e) {
            return null;
        }
    }

    private String extractReplyPreview(TdApi.MessageContent c) {
        if (c == null) return isEnglish ? "Message" : "Сообщение";
        if (c instanceof TdApi.MessagePhoto) {
            String cap = ((TdApi.MessagePhoto) c).caption.text;
            return cap.isEmpty() ? (isEnglish ? "Photo" : "Фото") : ((isEnglish ? "Photo: " : "Фото: ") + cap);
        }
        if (c instanceof TdApi.MessageVideo) {
            String cap = ((TdApi.MessageVideo) c).caption.text;
            return cap.isEmpty() ? (isEnglish ? "Video" : "Видео") : ((isEnglish ? "Video: " : "Видео: ") + cap);
        }
        if (c instanceof TdApi.MessageVideoNote) return isEnglish ? "Video message" : "Видеосообщение";
        if (c instanceof TdApi.MessageSticker) {
            String emo = ((TdApi.MessageSticker) c).sticker != null ? ((TdApi.MessageSticker) c).sticker.emoji : "";
            String st = isEnglish ? "Sticker" : "Стикер"; return emo.isEmpty() ? st : (emo + " " + st);
        }
        if (c instanceof TdApi.MessageVoiceNote) return isEnglish ? "Voice message" : "Голосовое сообщение";
        if (c instanceof TdApi.MessageAudio) {
            String t = ((TdApi.MessageAudio) c).audio.title;
            return t.isEmpty() ? (isEnglish ? "Audio" : "Аудио") : ((isEnglish ? "Audio: " : "Аудио: ") + t);
        }
        if (c instanceof TdApi.MessageAnimation) {
            String cap = ((TdApi.MessageAnimation) c).caption.text;
            return cap.isEmpty() ? "GIF" : ("GIF: " + cap);
        }
        return extractContentText(c);
    }

    private String extractHomePreview(TdApi.MessageContent c) {
        if (c == null) return "";
        if (c instanceof TdApi.MessagePhoto) {
            String cap = ((TdApi.MessagePhoto) c).caption.text;
            return cap.isEmpty() ? (isEnglish ? "Photo" : "Фото") : ((isEnglish ? "Photo: " : "Фото: ") + cap);
        }
        if (c instanceof TdApi.MessageVideo) {
            String cap = ((TdApi.MessageVideo) c).caption.text;
            return cap.isEmpty() ? (isEnglish ? "Video" : "Видео") : ((isEnglish ? "Video: " : "Видео: ") + cap);
        }
        if (c instanceof TdApi.MessageVideoNote) return isEnglish ? "Video message" : "Видеосообщение";
        if (c instanceof TdApi.MessageSticker) {
            String emo = ((TdApi.MessageSticker) c).sticker != null ? ((TdApi.MessageSticker) c).sticker.emoji : "";
            return isEnglish ? "Sticker" : "Стикер";
        }
        if (c instanceof TdApi.MessageVoiceNote) return isEnglish ? "Voice message" : "Голосовое сообщение";
        if (c instanceof TdApi.MessageAudio) {
            String t = ((TdApi.MessageAudio) c).audio.title;
            return t.isEmpty() ? (isEnglish ? "Audio" : "Аудио") : ((isEnglish ? "Audio: " : "Аудио: ") + t);
        }
        return extractContentText(c);
    }

    private String extractLinkPreviewPhotoUrl(TdApi.LinkPreviewType type) {
        if (type == null) return "";
        try {
            java.lang.reflect.Field pf = type.getClass().getField("photo");
            Object pv = pf.get(type);
            if (pv instanceof TdApi.Photo) {
                TdApi.Photo ph = (TdApi.Photo) pv;
                if (ph.sizes != null && ph.sizes.length > 0) {
                    TdApi.File f = ph.sizes[ph.sizes.length - 1].photo;
                    TdApi.File lf = files.get(f.id);
                    if (lf != null) f = lf;
                    return "/photo?file_id=" + fileUrlParam(f);
                }
            }
        } catch (Throwable ignored) {}
        try {
            java.lang.reflect.Field tf = type.getClass().getField("thumbnail");
            Object tv = tf.get(type);
            if (tv instanceof TdApi.Thumbnail && ((TdApi.Thumbnail) tv).file != null) {
                return "/photo?file_id=" + fileUrlParam(((TdApi.Thumbnail) tv).file);
            }
        } catch (Throwable ignored) {}
        return "";
    }

    private static String richTextToPlain(TdApi.RichText rt) {
        if (rt == null) return "";
        if (rt instanceof TdApi.RichTextPlain) {
            String t = ((TdApi.RichTextPlain) rt).text;
            return t != null ? t : "";
        }
        if (rt instanceof TdApi.RichTexts) {
            TdApi.RichText[] arr = ((TdApi.RichTexts) rt).texts;
            if (arr == null) return "";
            StringBuilder sb = new StringBuilder();
            for (TdApi.RichText item : arr) sb.append(richTextToPlain(item));
            return sb.toString();
        }
        if (rt instanceof TdApi.RichTextBold) return richTextToPlain(((TdApi.RichTextBold) rt).text);
        if (rt instanceof TdApi.RichTextItalic) return richTextToPlain(((TdApi.RichTextItalic) rt).text);
        if (rt instanceof TdApi.RichTextUnderline) return richTextToPlain(((TdApi.RichTextUnderline) rt).text);
        if (rt instanceof TdApi.RichTextStrikethrough) return richTextToPlain(((TdApi.RichTextStrikethrough) rt).text);
        if (rt instanceof TdApi.RichTextSpoiler) return richTextToPlain(((TdApi.RichTextSpoiler) rt).text);
        if (rt instanceof TdApi.RichTextFixed) return richTextToPlain(((TdApi.RichTextFixed) rt).text);
        if (rt instanceof TdApi.RichTextMarked) return richTextToPlain(((TdApi.RichTextMarked) rt).text);
        if (rt instanceof TdApi.RichTextSubscript) return richTextToPlain(((TdApi.RichTextSubscript) rt).text);
        if (rt instanceof TdApi.RichTextSuperscript) return richTextToPlain(((TdApi.RichTextSuperscript) rt).text);
        if (rt instanceof TdApi.RichTextUrl) return richTextToPlain(((TdApi.RichTextUrl) rt).text);
        if (rt instanceof TdApi.RichTextEmailAddress) return richTextToPlain(((TdApi.RichTextEmailAddress) rt).text);
        if (rt instanceof TdApi.RichTextPhoneNumber) return richTextToPlain(((TdApi.RichTextPhoneNumber) rt).text);
        if (rt instanceof TdApi.RichTextMention) return richTextToPlain(((TdApi.RichTextMention) rt).text);
        if (rt instanceof TdApi.RichTextMentionName) return richTextToPlain(((TdApi.RichTextMentionName) rt).text);
        if (rt instanceof TdApi.RichTextBotCommand) return richTextToPlain(((TdApi.RichTextBotCommand) rt).text);
        if (rt instanceof TdApi.RichTextHashtag) return richTextToPlain(((TdApi.RichTextHashtag) rt).text);
        if (rt instanceof TdApi.RichTextCashtag) return richTextToPlain(((TdApi.RichTextCashtag) rt).text);
        if (rt instanceof TdApi.RichTextButton) { TdApi.RichTextButton rb = (TdApi.RichTextButton) rt; return (rb.button != null) ? richTextToPlain(rb.button.text) : ""; }
        if (rt instanceof TdApi.RichTextMathematicalExpression) { String ex = ((TdApi.RichTextMathematicalExpression) rt).expression; return ex != null ? ex : ""; }
        if (rt instanceof TdApi.RichTextAnchorLink) return richTextToPlain(((TdApi.RichTextAnchorLink) rt).text);
        if (rt instanceof TdApi.RichTextReference) return richTextToPlain(((TdApi.RichTextReference) rt).text);
        if (rt instanceof TdApi.RichTextDateTime) return richTextToPlain(((TdApi.RichTextDateTime) rt).text);
        try {
            Object v = rt.getClass().getField("text").get(rt);
            if (v instanceof String) return (String) v;
            if (v instanceof TdApi.RichText) return richTextToPlain((TdApi.RichText) v);
        } catch (Throwable ignored) {}
        return "";
    }

    private void pageBlocksToJson(TdApi.PageBlock[] blocks, JSONArray out) {
        if (blocks == null) return;
        for (TdApi.PageBlock b : blocks) {
            if (b == null) continue;
            try {
                if (b instanceof TdApi.PageBlockTitle) {
                    JSONObject o = new JSONObject();
                    o.put("kind", "heading");
                    o.put("text", richTextToPlain(((TdApi.PageBlockTitle) b).title));
                    out.put(o);
                } else if (b instanceof TdApi.PageBlockSubtitle) {
                    JSONObject o = new JSONObject();
                    o.put("kind", "heading");
                    o.put("text", richTextToPlain(((TdApi.PageBlockSubtitle) b).subtitle));
                    out.put(o);
                } else if (b instanceof TdApi.PageBlockHeader) {
                    JSONObject o = new JSONObject();
                    o.put("kind", "heading");
                    o.put("text", richTextToPlain(((TdApi.PageBlockHeader) b).header));
                    out.put(o);
                } else if (b instanceof TdApi.PageBlockSubheader) {
                    JSONObject o = new JSONObject();
                    o.put("kind", "heading");
                    o.put("text", richTextToPlain(((TdApi.PageBlockSubheader) b).subheader));
                    out.put(o);
                } else if (b instanceof TdApi.PageBlockKicker) {
                    JSONObject o = new JSONObject();
                    o.put("kind", "heading");
                    o.put("text", richTextToPlain(((TdApi.PageBlockKicker) b).kicker));
                    out.put(o);
                } else if (b instanceof TdApi.PageBlockParagraph) {
                    JSONObject o = new JSONObject();
                    o.put("kind", "paragraph");
                    o.put("text", richTextToPlain(((TdApi.PageBlockParagraph) b).text));
                    out.put(o);
                } else if (b instanceof TdApi.PageBlockPreformatted) {
                    JSONObject o = new JSONObject();
                    o.put("kind", "pre");
                    o.put("text", richTextToPlain(((TdApi.PageBlockPreformatted) b).text));
                    out.put(o);
                } else if (b instanceof TdApi.PageBlockFooter) {
                    JSONObject o = new JSONObject();
                    o.put("kind", "footer");
                    o.put("text", richTextToPlain(((TdApi.PageBlockFooter) b).footer));
                    out.put(o);
                } else if (b instanceof TdApi.PageBlockDivider) {
                    JSONObject o = new JSONObject();
                    o.put("kind", "divider");
                    out.put(o);
                } else if (b instanceof TdApi.PageBlockPullQuote) {
                    TdApi.PageBlockPullQuote pq = (TdApi.PageBlockPullQuote) b;
                    JSONObject o = new JSONObject();
                    o.put("kind", "quote");
                    o.put("text", richTextToPlain(pq.text));
                    out.put(o);
                } else if (b instanceof TdApi.PageBlockBlockQuote) {
                    TdApi.PageBlockBlockQuote bq = (TdApi.PageBlockBlockQuote) b;
                    JSONArray sub = new JSONArray();
                    pageBlocksToJson(bq.blocks, sub);
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < sub.length(); i++) {
                        String st = sub.optJSONObject(i) != null ? sub.optJSONObject(i).optString("text", "") : "";
                        if (!st.isEmpty()) { if (sb.length() > 0) sb.append("\n"); sb.append(st); }
                    }
                    JSONObject o = new JSONObject();
                    o.put("kind", "quote");
                    o.put("text", sb.toString());
                    out.put(o);
                } else if (b instanceof TdApi.PageBlockDetails) {
                    TdApi.PageBlockDetails det = (TdApi.PageBlockDetails) b;
                    String hdr = richTextToPlain(det.header);
                    if (!hdr.isEmpty()) {
                        JSONObject ho = new JSONObject();
                        ho.put("kind", "heading");
                        ho.put("text", hdr);
                        out.put(ho);
                    }
                    pageBlocksToJson(det.blocks, out);
                } else if (b instanceof TdApi.PageBlockList) {
                    TdApi.PageBlockList lst = (TdApi.PageBlockList) b;
                    StringBuilder lsb = new StringBuilder();
                    if (lst.items != null) {
                        for (TdApi.PageBlockListItem li : lst.items) {
                            if (li == null) continue;
                            JSONArray sub = new JSONArray();
                            pageBlocksToJson(li.blocks, sub);
                            StringBuilder itemTxt = new StringBuilder();
                            for (int i = 0; i < sub.length(); i++) {
                                String st = sub.optJSONObject(i) != null ? sub.optJSONObject(i).optString("text", "") : "";
                                if (!st.isEmpty()) { if (itemTxt.length() > 0) itemTxt.append(" "); itemTxt.append(st); }
                            }
                            String lbl = (li.label != null && !li.label.isEmpty()) ? li.label : "•";
                            if (itemTxt.length() > 0) {
                                if (lsb.length() > 0) lsb.append("\n");
                                lsb.append(lbl).append(" ").append(itemTxt);
                            }
                        }
                    }
                    JSONObject o = new JSONObject();
                    o.put("kind", "list");
                    o.put("text", lsb.toString());
                    out.put(o);
                } else if (b instanceof TdApi.PageBlockTable) {
                    TdApi.PageBlockTable tbl = (TdApi.PageBlockTable) b;
                    JSONObject o = new JSONObject();
                    o.put("kind", "table");
                    o.put("caption", richTextToPlain(tbl.caption));
                    JSONArray rows = new JSONArray();
                    if (tbl.cells != null) {
                        for (TdApi.PageBlockTableCell[] row : tbl.cells) {
                            if (row == null) continue;
                            JSONArray rArr = new JSONArray();
                            for (TdApi.PageBlockTableCell cell : row) {
                                JSONObject co = new JSONObject();
                                co.put("text", cell != null ? richTextToPlain(cell.text) : "");
                                co.put("header", cell != null && cell.isHeader);
                                rArr.put(co);
                            }
                            rows.put(rArr);
                        }
                    }
                    o.put("rows", rows);
                    out.put(o);
                } else if (b instanceof TdApi.PageBlockPhoto) {
                    TdApi.PageBlockPhoto pb = (TdApi.PageBlockPhoto) b;
                    JSONObject o = new JSONObject();
                    o.put("kind", "photo");
                    if (pb.photo != null && pb.photo.sizes != null && pb.photo.sizes.length > 0) {
                        TdApi.PhotoSize best = pb.photo.sizes[pb.photo.sizes.length - 1];
                        TdApi.File pf = files.get(best.photo.id);
                        if (pf == null) pf = best.photo;
                        o.put("src", "/photo?file_id=" + fileUrlParam(pf));
                        o.put("w", best.width);
                        o.put("h", best.height);
                    } else if (pb.url != null && !pb.url.isEmpty()) {
                        o.put("src", pb.url);
                    }
                    if (pb.caption != null) o.put("caption", richTextToPlain(pb.caption.text));
                    if (o.has("src")) out.put(o);
                } else if (b instanceof TdApi.PageBlockCover) {
                    TdApi.PageBlock cov = ((TdApi.PageBlockCover) b).cover;
                    if (cov != null) pageBlocksToJson(new TdApi.PageBlock[]{cov}, out);
                } else if (b instanceof TdApi.PageBlockCollage) {
                    pageBlocksToJson(((TdApi.PageBlockCollage) b).blocks, out);
                } else if (b instanceof TdApi.PageBlockSlideshow) {
                    pageBlocksToJson(((TdApi.PageBlockSlideshow) b).blocks, out);
                }
            } catch (Exception ignored) {}
        }
    }

    private JSONArray extractRichBlocks(TdApi.MessageContent c) {
        if (!(c instanceof TdApi.MessageRichMessage)) return null;
        TdApi.RichMessage rm = ((TdApi.MessageRichMessage) c).message;
        if (rm == null || rm.blocks == null) return null;
        JSONArray out = new JSONArray();
        pageBlocksToJson(rm.blocks, out);
        return out.length() > 0 ? out : null;
    }

    private String extractRichFallbackText(TdApi.MessageContent c) {
        JSONArray arr = extractRichBlocks(c);
        if (arr == null || arr.length() == 0) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject bo = arr.optJSONObject(i);
            if (bo == null) continue;
            String kind = bo.optString("kind");
            if ("divider".equals(kind)) {
                if (sb.length() > 0) sb.append("\n────────\n");
                continue;
            }
            if ("table".equals(kind)) {
                String cap = bo.optString("caption", "");
                if (!cap.isEmpty()) {
                    if (sb.length() > 0) sb.append("\n");
                    sb.append(cap);
                }
                JSONArray rows = bo.optJSONArray("rows");
                if (rows != null) {
                    for (int r = 0; r < rows.length(); r++) {
                        JSONArray rArr = rows.optJSONArray(r);
                        if (rArr == null) continue;
                        StringBuilder line = new StringBuilder();
                        for (int col = 0; col < rArr.length(); col++) {
                            JSONObject co = rArr.optJSONObject(col);
                            String ct = co != null ? co.optString("text", "") : "";
                            if (col > 0) line.append(" | ");
                            line.append(ct);
                        }
                        if (line.length() > 0) {
                            if (sb.length() > 0) sb.append("\n");
                            sb.append(line);
                        }
                    }
                }
                continue;
            }
            String t = bo.optString("text", "");
            if (!t.isEmpty()) {
                if (sb.length() > 0) sb.append("\n");
                sb.append(t);
            }
        }
        return sb.toString().trim();
    }

    private String extractContentHtml(TdApi.MessageContent c, String fallbackTxt) {
        TdApi.FormattedText ft = null;
        if (c instanceof TdApi.MessageText) ft = ((TdApi.MessageText) c).text;
        else if (c instanceof TdApi.MessagePhoto) ft = ((TdApi.MessagePhoto) c).caption;
        else if (c instanceof TdApi.MessageVideo) ft = ((TdApi.MessageVideo) c).caption;
        else if (c instanceof TdApi.MessageAnimation) ft = ((TdApi.MessageAnimation) c).caption;
        else if (c instanceof TdApi.MessageAudio) ft = ((TdApi.MessageAudio) c).caption;
        else if (c instanceof TdApi.MessageVoiceNote) ft = ((TdApi.MessageVoiceNote) c).caption;
        else if (c instanceof TdApi.MessageDocument) ft = ((TdApi.MessageDocument) c).caption;
        if (ft != null && ft.entities != null && ft.entities.length > 0 && ft.text != null) {
            return formattedTextToHtml(ft);
        }
        return fallbackTxt;
    }

    private final Map<Long, String> customEmojiUrls = new ConcurrentHashMap<>();

    private void preloadCustomEmojis(TdApi.FormattedText ft) {
        if (ft == null || ft.entities == null) return;
        List<Long> missing = new ArrayList<>();
        for (TdApi.TextEntity e : ft.entities) {
            if (e != null && e.type instanceof TdApi.TextEntityTypeCustomEmoji) {
                long ceId = ((TdApi.TextEntityTypeCustomEmoji) e.type).customEmojiId;
                if (!customEmojiUrls.containsKey(ceId) && !missing.contains(ceId)) {
                    missing.add(ceId);
                }
            }
        }
        if (missing.isEmpty()) return;
        try {
            long[] ids = new long[missing.size()];
            for (int i = 0; i < missing.size(); i++) ids[i] = missing.get(i);
            TdApi.Stickers res = (TdApi.Stickers) callSync(new TdApi.GetCustomEmojiStickers(ids), 1500);
            if (res != null && res.stickers != null) {
                for (TdApi.Sticker st : res.stickers) {
                    if (st == null || st.sticker == null) continue;
                    int fid = (st.thumbnail != null && st.thumbnail.file != null) ? st.thumbnail.file.id : st.sticker.id;
                    String u = "/sticker?file_id=td_" + fid + "&u=ce_" + st.id;
                    if (st.fullType instanceof TdApi.StickerFullTypeCustomEmoji) {
                        long ceId = ((TdApi.StickerFullTypeCustomEmoji) st.fullType).customEmojiId;
                        customEmojiUrls.put(ceId, u);
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    private String formattedTextToHtml(TdApi.FormattedText ft) {
        preloadCustomEmojis(ft);
        String s = ft.text;
        int n = s.length();
        StringBuilder[] open = new StringBuilder[n + 1];
        StringBuilder[] close = new StringBuilder[n + 1];
        for (TdApi.TextEntity e : ft.entities) {
            if (e == null || e.offset < 0 || e.length <= 0 || e.offset + e.length > n) continue;
            String tagOpen = null, tagClose = null;
            if (e.type instanceof TdApi.TextEntityTypeBold) { tagOpen = "<b>"; tagClose = "</b>"; }
            else if (e.type instanceof TdApi.TextEntityTypeItalic) { tagOpen = "<i>"; tagClose = "</i>"; }
            else if (e.type instanceof TdApi.TextEntityTypeUnderline) { tagOpen = "<u>"; tagClose = "</u>"; }
            else if (e.type instanceof TdApi.TextEntityTypeStrikethrough) { tagOpen = "<s>"; tagClose = "</s>"; }
            else if (e.type instanceof TdApi.TextEntityTypeSpoiler) { tagOpen = "<spoiler>"; tagClose = "</spoiler>"; }
            else if (e.type instanceof TdApi.TextEntityTypeBlockQuote || e.type instanceof TdApi.TextEntityTypeExpandableBlockQuote) {
                tagOpen = "<blockquote>"; tagClose = "</blockquote>";
            }
            else if (e.type instanceof TdApi.TextEntityTypePreCode) {
                String lang = ((TdApi.TextEntityTypePreCode) e.type).language;
                String lAttr = (lang != null && !lang.isEmpty()) ? (" data-lang=\"" + android.text.TextUtils.htmlEncode(lang) + "\"") : "";
                tagOpen = "<pre" + lAttr + ">"; tagClose = "</pre>";
            } else if (e.type instanceof TdApi.TextEntityTypePre) {
                tagOpen = "<pre>"; tagClose = "</pre>";
            } else if (e.type instanceof TdApi.TextEntityTypeCode) {
                String sub = s.substring(e.offset, e.offset + e.length);
                if (sub.contains("\n")) { tagOpen = "<pre>"; tagClose = "</pre>"; }
                else { tagOpen = "<tt>"; tagClose = "</tt>"; }
            } else if (e.type instanceof TdApi.TextEntityTypeTextUrl) {
                String u = ((TdApi.TextEntityTypeTextUrl) e.type).url;
                tagOpen = "<a href=\"" + android.text.TextUtils.htmlEncode(u) + "\">";
                tagClose = "</a>";
            } else if (e.type instanceof TdApi.TextEntityTypeUrl) {
                String u = s.substring(e.offset, e.offset + e.length);
                String href = (u.startsWith("http://") || u.startsWith("https://") || u.startsWith("tg://")) ? u : ("https://" + u);
                tagOpen = "<a href=\"" + android.text.TextUtils.htmlEncode(href) + "\">";
                tagClose = "</a>";
            } else if (e.type instanceof TdApi.TextEntityTypeMention) {
                String mention = s.substring(e.offset, e.offset + e.length);
                String uname = mention.startsWith("@") ? mention.substring(1) : mention;
                tagOpen = "<a href=\"metrogram://mention?u=" + android.text.TextUtils.htmlEncode(uname) + "\">";
                tagClose = "</a>";
            } else if (e.type instanceof TdApi.TextEntityTypeMentionName) {
                long uid = ((TdApi.TextEntityTypeMentionName) e.type).userId;
                tagOpen = "<a href=\"metrogram://user?id=" + uid + "\">";
                tagClose = "</a>";
            } else if (e.type instanceof TdApi.TextEntityTypeCustomEmoji) {
                long ceId = ((TdApi.TextEntityTypeCustomEmoji) e.type).customEmojiId;
                String ceUrl = customEmojiUrls.get(ceId);
                if (ceUrl != null && !ceUrl.isEmpty()) {
                    tagOpen = "<img src=\"" + android.text.TextUtils.htmlEncode(ceUrl) + "\"/>";
                    tagClose = "";
                }
            }
            if (tagOpen != null) {
                if (open[e.offset] == null) open[e.offset] = new StringBuilder();
                open[e.offset].append(tagOpen);
                int end = e.offset + e.length;
                if (close[end] == null) close[end] = new StringBuilder();
                close[end].insert(0, tagClose);
            }
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i <= n; i++) {
            if (close[i] != null) out.append(close[i]);
            if (open[i] != null) out.append(open[i]);
            if (i < n) {
                char ch = s.charAt(i);
                if (ch == '<') out.append("&lt;");
                else if (ch == '>') out.append("&gt;");
                else if (ch == '&') out.append("&amp;");
                else if (ch == '\n') out.append("<br>");
                else out.append(ch);
            }
        }
        return out.toString();
    }

    private String extractContentText(TdApi.MessageContent c) {
        if (c == null) return "";
        if (c instanceof TdApi.MessageText) return ((TdApi.MessageText) c).text.text;
        if (c instanceof TdApi.MessagePhoto) return ((TdApi.MessagePhoto) c).caption.text;
        if (c instanceof TdApi.MessageVideo) return ((TdApi.MessageVideo) c).caption.text;
        if (c instanceof TdApi.MessageAnimation) {
            String cap = ((TdApi.MessageAnimation) c).caption.text;
            return cap.isEmpty() ? "[GIF]" : cap;
        }
        if (c instanceof TdApi.MessageDocument) {
            TdApi.MessageDocument md = (TdApi.MessageDocument) c;
            String fn = md.document != null ? md.document.fileName : (isEnglish ? "File" : "Файл");
            String cap = md.caption != null ? md.caption.text : "";
            String fp = isEnglish ? "File: " : "Файл: "; return cap.isEmpty() ? (fp + fn) : (fp + fn + "\n" + cap);
        }
        if (c instanceof TdApi.MessageAudio) return ((TdApi.MessageAudio) c).audio.title;
        if (c instanceof TdApi.MessageVoiceNote) return isEnglish ? "Voice message" : "Голосовое сообщение";
        if (c instanceof TdApi.MessageVideoNote) return "";
        if (c instanceof TdApi.MessageSticker) return "";
        if (c instanceof TdApi.MessageAnimatedEmoji) return ((TdApi.MessageAnimatedEmoji) c).emoji;
        if (c instanceof TdApi.MessagePoll) return (isEnglish ? "Poll: " : "Опрос: ") + ((TdApi.MessagePoll) c).poll.question.text;
        if (c instanceof TdApi.MessagePinMessage) return isEnglish ? "Pinned message" : "Закреплено сообщение";
        if (c instanceof TdApi.MessageCall) return isEnglish ? "Call" : "Звонок";
        if (c instanceof TdApi.MessageChatAddMembers) return isEnglish ? "Member joined" : "Участник добавлен";
        if (c instanceof TdApi.MessageChatDeleteMember) return isEnglish ? "Member left" : "Участник вышел";
        if (c instanceof TdApi.MessageUnsupported) {
            return isEnglish ? "[Unsupported message — update TDLib]" : "[Неподдерживаемое сообщение — обновите TDLib]";
        }
        String richTxt = extractRichFallbackText(c);
        if (!richTxt.isEmpty()) return richTxt;
        return isEnglish ? "[Message]" : "[Сообщение]";
    }

    private static final java.util.concurrent.atomic.AtomicInteger STAGE_SEQ = new java.util.concurrent.atomic.AtomicInteger(1);

    private File stageForTdLib(File src) throws Exception {
        File tmpDir = new File(baseDir, "upload_tmp");
        if (!tmpDir.exists()) tmpDir.mkdirs();
        File dst = new File(tmpDir, System.currentTimeMillis() + "_" + STAGE_SEQ.incrementAndGet() + "_" + src.getName());
        try (java.io.FileInputStream in = new java.io.FileInputStream(src);
             java.io.FileOutputStream out = new java.io.FileOutputStream(dst)) {
            byte[] buf = new byte[32768];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
        return dst;
    }

    private File stagePhotoForTdLib(File src, int[] outDims) throws Exception {
        File tmpDir = new File(baseDir, "upload_tmp");
        if (!tmpDir.exists()) tmpDir.mkdirs();
        android.graphics.BitmapFactory.Options opts = new android.graphics.BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        android.graphics.BitmapFactory.decodeFile(src.getAbsolutePath(), opts);
        int w = opts.outWidth;
        int h = opts.outHeight;
        String lower = src.getName().toLowerCase(Locale.US);
        boolean isJpg = lower.endsWith(".jpg") || lower.endsWith(".jpeg");
        if (isJpg && w > 0 && h > 0 && Math.max(w, h) <= 2560) {
            outDims[0] = w;
            outDims[1] = h;
            return stageForTdLib(src);
        }
        if (w > 0 && h > 0) {
            int sample = 1;
            int maxDim = Math.max(w, h);
            while (maxDim / sample > 2560) sample *= 2;
            android.graphics.BitmapFactory.Options decOpts = new android.graphics.BitmapFactory.Options();
            decOpts.inSampleSize = sample;
            decOpts.inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888;
            android.graphics.Bitmap bmp = null;
            try {
                bmp = android.graphics.BitmapFactory.decodeFile(src.getAbsolutePath(), decOpts);
            } catch (OutOfMemoryError oom) {
                decOpts.inSampleSize = Math.max(2, sample * 2);
                decOpts.inPreferredConfig = android.graphics.Bitmap.Config.RGB_565;
                try { bmp = android.graphics.BitmapFactory.decodeFile(src.getAbsolutePath(), decOpts); } catch (Throwable ignored) {}
            } catch (Throwable ignored) {}
            if (bmp != null) {
                int rotDeg = 0;
                try {
                    android.media.ExifInterface exif = new android.media.ExifInterface(src.getAbsolutePath());
                    int ori = exif.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL);
                    if (ori == android.media.ExifInterface.ORIENTATION_ROTATE_90) rotDeg = 90;
                    else if (ori == android.media.ExifInterface.ORIENTATION_ROTATE_180) rotDeg = 180;
                    else if (ori == android.media.ExifInterface.ORIENTATION_ROTATE_270) rotDeg = 270;
                } catch (Exception ignored) {}
                if (rotDeg != 0) {
                    android.graphics.Matrix mx = new android.graphics.Matrix();
                    mx.postRotate(rotDeg);
                    android.graphics.Bitmap rotB = android.graphics.Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), mx, true);
                    if (rotB != bmp) bmp.recycle();
                    bmp = rotB;
                }
                int bw = bmp.getWidth();
                int bh = bmp.getHeight();
                if (Math.max(bw, bh) > 2560) {
                    float sc = 2560f / Math.max(bw, bh);
                    android.graphics.Bitmap scaled = android.graphics.Bitmap.createScaledBitmap(bmp, Math.round(bw * sc), Math.round(bh * sc), true);
                    if (scaled != bmp) bmp.recycle();
                    bmp = scaled;
                }
                outDims[0] = bmp.getWidth();
                outDims[1] = bmp.getHeight();
                File dst = new File(tmpDir, System.currentTimeMillis() + "_" + STAGE_SEQ.incrementAndGet() + "_photo.jpg");
                try (java.io.FileOutputStream out = new java.io.FileOutputStream(dst)) {
                    bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, out);
                }
                bmp.recycle();
                return dst;
            }
        }
        outDims[0] = Math.max(0, w);
        outDims[1] = Math.max(0, h);
        return stageForTdLib(src);
    }

    private void sendAlbumBatch(long chatId, long threadId, List<TdApi.InputMessageContent> batch, TdApi.InputMessageReplyTo replyTo) {
        if (batch.isEmpty()) return;
        final TdApi.InputMessageContent[] arr = batch.toArray(new TdApi.InputMessageContent[0]);
        try {
            callSync(new TdApi.SendMessageAlbum(chatId, makeTopic(threadId), replyTo, null, arr), 15000);
        } catch (Exception ex) {
            for (TdApi.InputMessageContent item : arr) {
                try {
                    callSync(new TdApi.SendMessage(chatId, makeTopic(threadId), replyTo, null, null, item), 10000);
                } catch (Exception ignored) {}
            }
        }
    }

    public void sendAlbum(long chatId, List<File> filesList, List<Boolean> isVideos, String caption) throws Exception {
        sendAlbum(chatId, 0L, filesList, isVideos, caption);
    }
    public void openSecretMessage(long chatId, long msgId) {
        try {
            client.send(new TdApi.OpenMessageContent(chatId, msgId), null);
        } catch (Exception ignored) {}
    }

    private static TdApi.MessageSelfDestructType makeSelfDestruct(int ttl) {
        if (ttl == -1) return new TdApi.MessageSelfDestructTypeImmediately();
        if (ttl > 0) return new TdApi.MessageSelfDestructTypeTimer(ttl);
        return null;
    }

    public void sendAlbum(long chatId, long threadId, List<File> filesList, List<Boolean> isVideos, String caption) throws Exception {
        sendAlbum(chatId, threadId, filesList, isVideos, caption, 0);
    }

    public void sendAlbum(long chatId, long threadId, List<File> filesList, List<Boolean> isVideos, String caption, int ttl) throws Exception {
        sendAlbum(chatId, threadId, filesList, isVideos, caption, ttl, 0L);
    }

    public void sendAlbum(long chatId, long threadId, List<File> filesList, List<Boolean> isVideos, String caption, int ttl, long replyToMsgId) throws Exception {
        if (filesList == null || filesList.isEmpty()) return;
        TdApi.MessageSelfDestructType sd = makeSelfDestruct(ttl);
        TdApi.InputMessageReplyTo replyTo = replyToMsgId > 0 ? new TdApi.InputMessageReplyToMessage(replyToMsgId, null, 0, "") : null;
        if (filesList.size() == 1 || sd != null) {
            for (int i = 0; i < filesList.size(); i++) {
                boolean v = isVideos.get(i);
                TdApi.FormattedText cap = (i == 0 && caption != null && !caption.isEmpty()) ? new TdApi.FormattedText(caption, null) : null;
                TdApi.InputMessageContent content;
                if (v) {
                    File f = stageForTdLib(filesList.get(i));
                    content = new TdApi.InputMessageVideo(new TdApi.InputVideo(new TdApi.InputFileLocal(f.getAbsolutePath()), null, null, 0, null, 0, 0, 0, true), cap, false, sd, false);
                } else {
                    int[] dims = new int[2];
                    File f = stagePhotoForTdLib(filesList.get(i), dims);
                    content = new TdApi.InputMessagePhoto(new TdApi.InputPhoto(new TdApi.InputFileLocal(f.getAbsolutePath()), null, null, null, dims[0], dims[1]), cap, false, sd, false);
                }
                callSync(new TdApi.SendMessage(chatId, makeTopic(threadId), i == 0 ? replyTo : null, null, null, content), 10000);
            }
            return;
        }
        List<TdApi.InputMessageContent> contents = new ArrayList<>();
        for (int i = 0; i < filesList.size(); i++) {
            boolean v = isVideos.get(i);
            TdApi.FormattedText cap = (i == 0 && caption != null && !caption.isEmpty()) ? new TdApi.FormattedText(caption, null) : null;
            if (v) {
                File f = stageForTdLib(filesList.get(i));
                contents.add(new TdApi.InputMessageVideo(new TdApi.InputVideo(new TdApi.InputFileLocal(f.getAbsolutePath()), null, null, 0, null, 0, 0, 0, true), cap, false, null, false));
            } else {
                int[] dims = new int[2];
                File f = stagePhotoForTdLib(filesList.get(i), dims);
                contents.add(new TdApi.InputMessagePhoto(new TdApi.InputPhoto(new TdApi.InputFileLocal(f.getAbsolutePath()), null, null, null, dims[0], dims[1]), cap, false, null, false));
            }
            if (contents.size() == 10) {
                sendAlbumBatch(chatId, threadId, contents, replyTo);
                replyTo = null;
                contents.clear();
            }
        }
        if (!contents.isEmpty()) {
            sendAlbumBatch(chatId, threadId, contents, replyTo);
        }
    }

    public void sendMedia(long chatId, File file, String kind) throws Exception {
        sendMedia(chatId, file, kind, 0);
    }

    public void sendMedia(long chatId, File file, String kind, int durationSec) throws Exception {
        sendMedia(chatId, 0L, file, kind, durationSec);
    }

    public void sendMedia(long chatId, long threadId, File file, String kind, int durationSec) throws Exception {
        sendMedia(chatId, threadId, file, kind, durationSec, 0L);
    }

    public void sendMedia(long chatId, long threadId, File file, String kind, int durationSec, long replyToMsgId) throws Exception {
        TdApi.InputFileLocal inf = new TdApi.InputFileLocal(file.getAbsolutePath());
        TdApi.InputMessageContent content;
        if ("video".equals(kind)) {
            content = new TdApi.InputMessageVideo(new TdApi.InputVideo(inf, null, null, 0, null, 0, 0, 0, true), null, false, null, false);
        } else if ("voice".equals(kind)) {
            content = new TdApi.InputMessageVoiceNote(new TdApi.InputVoiceNote(inf, Math.max(1, durationSec), new byte[0]), null, null);
        } else if ("video_note".equals(kind)) {
            content = new TdApi.InputMessageVideoNote(new TdApi.InputVideoNote(inf, null, Math.max(1, durationSec), 480), null);
        } else if ("file".equals(kind)) {
            content = new TdApi.InputMessageDocument(new TdApi.InputDocument(inf, null, true), null);
        } else {
            content = new TdApi.InputMessagePhoto(new TdApi.InputPhoto(inf, null, null, null, 0, 0), null, false, null, false);
        }
        TdApi.InputMessageReplyTo replyTo = replyToMsgId > 0 ? new TdApi.InputMessageReplyToMessage(replyToMsgId, null, 0, "") : null;
        callSync(new TdApi.SendMessage(chatId, makeTopic(threadId), replyTo, null, null, content), 10000);
    }

    private final Map<String, Long> inlineBotIds = new ConcurrentHashMap<>();

    private static String reflectStrField(Object obj, String... names) {
        if (obj == null) return "";
        for (String n : names) {
            try {
                java.lang.reflect.Field f = obj.getClass().getField(n);
                Object v = f.get(obj);
                if (v instanceof String && !((String) v).isEmpty()) return (String) v;
            } catch (Throwable ignored) {}
        }
        return "";
    }

    private static int reflectThumbId(Object obj) {
        if (obj == null) return 0;
        try {
            java.lang.reflect.Field f = obj.getClass().getField("thumbnail");
            Object th = f.get(obj);
            if (th instanceof TdApi.Thumbnail && ((TdApi.Thumbnail) th).file != null) {
                return ((TdApi.Thumbnail) th).file.id;
            }
        } catch (Throwable ignored) {}
        try {
            java.lang.reflect.Field f = obj.getClass().getField("photo");
            Object ph = f.get(obj);
            if (ph instanceof TdApi.Photo && ((TdApi.Photo) ph).sizes != null && ((TdApi.Photo) ph).sizes.length > 0) {
                return ((TdApi.Photo) ph).sizes[((TdApi.Photo) ph).sizes.length - 1].photo.id;
            }
        } catch (Throwable ignored) {}
        try {
            java.lang.reflect.Field f = obj.getClass().getField("animation");
            Object an = f.get(obj);
            if (an instanceof TdApi.Animation) {
                TdApi.Animation anim = (TdApi.Animation) an;
                if (anim.thumbnail != null && anim.thumbnail.file != null) return anim.thumbnail.file.id;
                if (anim.animation != null) return anim.animation.id;
            }
        } catch (Throwable ignored) {}
        try {
            java.lang.reflect.Field f = obj.getClass().getField("video");
            Object vd = f.get(obj);
            if (vd instanceof TdApi.Video) {
                TdApi.Video vid = (TdApi.Video) vd;
                if (vid.thumbnail != null && vid.thumbnail.file != null) return vid.thumbnail.file.id;
            }
        } catch (Throwable ignored) {}
        try {
            java.lang.reflect.Field f = obj.getClass().getField("document");
            Object dc = f.get(obj);
            if (dc instanceof TdApi.Document && ((TdApi.Document) dc).thumbnail != null && ((TdApi.Document) dc).thumbnail.file != null) {
                return ((TdApi.Document) dc).thumbnail.file.id;
            }
        } catch (Throwable ignored) {}
        try {
            java.lang.reflect.Field f = obj.getClass().getField("sticker");
            Object st = f.get(obj);
            if (st instanceof TdApi.Sticker) {
                TdApi.Sticker sObj = (TdApi.Sticker) st;
                if (sObj.thumbnail != null && sObj.thumbnail.file != null) return sObj.thumbnail.file.id;
                if (sObj.sticker != null) return sObj.sticker.id;
            }
        } catch (Throwable ignored) {}
        return 0;
    }

    public JSONArray getRecentInlineBots() {
        JSONArray arr = new JSONArray();
        try {
            TdApi.Chats res = (TdApi.Chats) callSync(new TdApi.GetTopChats(new TdApi.TopChatCategoryInlineBots(), 20), 4000);
            if (res != null && res.chatIds != null) {
                for (long cid : res.chatIds) {
                    TdApi.Chat c = chats.get(cid);
                    if (c == null) try { c = (TdApi.Chat) callSync(new TdApi.GetChat(cid), 1000); } catch (Exception ignored) {}
                    if (c != null && c.type instanceof TdApi.ChatTypePrivate) {
                        long uid = ((TdApi.ChatTypePrivate) c.type).userId;
                        TdApi.User u = users.get(uid);
                        if (u == null) try { u = (TdApi.User) callSync(new TdApi.GetUser(uid), 1000); } catch (Exception ignored) {}
                        if (u != null && u.usernames != null && u.usernames.activeUsernames != null && u.usernames.activeUsernames.length > 0) {
                            JSONObject o = new JSONObject();
                            o.put("cid", String.valueOf(c.id));
                            o.put("title", c.title != null ? c.title : u.firstName);
                            o.put("username", u.usernames.activeUsernames[0]);
                            arr.put(o);
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return arr;
    }

    public JSONObject createGroupOrChannel(String title, String desc, boolean isChannel, String membersCsv) {
        JSONObject out = new JSONObject();
        try {
            TdApi.Chat c = (TdApi.Chat) callSync(
                new TdApi.CreateNewSupergroupChat(title != null ? title : "Новый чат", false, isChannel, desc != null ? desc : "", null, 0, false), 10000);
            if (c != null) {
                chats.put(c.id, c);
                if (membersCsv != null && !membersCsv.trim().isEmpty()) {
                    List<Long> uids = new ArrayList<>();
                    for (String p : membersCsv.split(",")) {
                        try {
                            long uid = Long.parseLong(p.trim());
                            if (uid > 0) uids.add(uid);
                        } catch (Exception ignored) {}
                    }
                    if (!uids.isEmpty()) {
                        long[] arr = new long[uids.size()];
                        for (int i = 0; i < uids.size(); i++) arr[i] = uids.get(i);
                        try { callSync(new TdApi.AddChatMembers(c.id, arr), 4000); } catch (Exception ignored) {}
                    }
                }
                out.put("cid", String.valueOf(c.id));
                out.put("title", c.title);
                out.put("type", isChannel ? "channel" : "supergroup");
            }
        } catch (Exception ex) {
            try { out.put("error", ex.getMessage()); } catch (Exception ignored) {}
        }
        return out;
    }

    public JSONObject getInlineBotResults(long chatId, String botUsername, String query) {
        JSONObject out = new JSONObject();
        try {
            if (botUsername == null || botUsername.isEmpty()) return out;
            String key = botUsername.toLowerCase(Locale.US);
            Long botUid = inlineBotIds.get(key);
            if (botUid == null) {
                TdApi.Chat ch = (TdApi.Chat) callSync(new TdApi.SearchPublicChat(botUsername), 4000);
                if (ch != null && ch.type instanceof TdApi.ChatTypePrivate) {
                    long uid = ((TdApi.ChatTypePrivate) ch.type).userId;
                    TdApi.User u = users.get(uid);
                    if (u == null) try { u = (TdApi.User) callSync(new TdApi.GetUser(uid), 2000); } catch (Exception ignored) {}
                    if (u != null && u.type instanceof TdApi.UserTypeBot) {
                        botUid = uid;
                        inlineBotIds.put(key, uid);
                    }
                }
            }
            if (botUid == null || botUid == 0) return out;
            TdApi.InlineQueryResults res = (TdApi.InlineQueryResults) callSync(
                new TdApi.GetInlineQueryResults(botUid, chatId, null, query != null ? query : "", ""), 8000);
            if (res == null) return out;
            out.put("query_id", String.valueOf(res.inlineQueryId));
            out.put("bot_id", String.valueOf(botUid));
            JSONArray arr = new JSONArray();
            if (res.results != null) {
                for (TdApi.InlineQueryResult r : res.results) {
                    if (r == null) continue;
                    JSONObject ro = new JSONObject();
                    String rid = reflectStrField(r, "id");
                    String title = reflectStrField(r, "title", "name");
                    String desc = reflectStrField(r, "description", "caption");
                    if (title.isEmpty()) {
                        String cn = r.getClass().getSimpleName().replace("InlineQueryResult", "");
                        title = cn.isEmpty() ? "Результат" : cn;
                    }
                    int tid = reflectThumbId(r);
                    ro.put("id", rid);
                    ro.put("title", title);
                    ro.put("description", desc);
                    if (tid > 0) ro.put("thumb", "/photo?file_id=td_" + tid);
                    arr.put(ro);
                }
            }
            out.put("results", arr);
        } catch (Exception ignored) {}
        return out;
    }

    public void sendInlineBotResult(long chatId, long threadId, long queryId, String resultId) {
        try {
            callSync(new TdApi.SendInlineQueryResultMessage(chatId, makeTopic(threadId), null, null, queryId, resultId, false), 8000);
        } catch (Exception ignored) {}
    }

    public JSONArray getReplyKeyboard(long chatId) {
        JSONArray rowsArr = new JSONArray();
        try {
            TdApi.Chat c = chats.get(chatId);
            if (c == null) try { c = (TdApi.Chat) callSync(new TdApi.GetChat(chatId), 1500); } catch (Exception ignored) {}
            if (c != null && c.replyMarkupMessageId != 0) {
                TdApi.Message rmMsg = msgCache.get(c.replyMarkupMessageId);
                if (rmMsg == null) {
                    try { rmMsg = (TdApi.Message) callSync(new TdApi.GetMessage(chatId, c.replyMarkupMessageId), 2000); } catch (Exception ignored) {}
                }
                if (rmMsg != null && rmMsg.replyMarkup instanceof TdApi.ReplyMarkupShowKeyboard) {
                    TdApi.ReplyMarkupShowKeyboard sk = (TdApi.ReplyMarkupShowKeyboard) rmMsg.replyMarkup;
                    if (sk.rows != null) {
                        for (TdApi.KeyboardButton[] row : sk.rows) {
                            if (row == null) continue;
                            JSONArray jr = new JSONArray();
                            for (TdApi.KeyboardButton b : row) {
                                if (b == null) continue;
                                JSONObject bo = new JSONObject();
                                bo.put("text", b.text != null ? b.text : "");
                                bo.put("one_time", sk.oneTime);
                                jr.put(bo);
                            }
                            if (jr.length() > 0) rowsArr.put(jr);
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return rowsArr;
    }

    public JSONObject clickInlineButton(long chatId, long msgId, int rowIdx, int colIdx) {
        JSONObject out = new JSONObject();
        try {
            boolean fromCache = false;
            TdApi.Message m = msgCache.get(msgId);
            if (m != null && m.chatId == chatId) {
                fromCache = true;
            } else {
                m = null;
                try {
                    m = (TdApi.Message) callSync(new TdApi.GetMessage(chatId, msgId), 4000);
                    if (m != null) msgCache.put(msgId, m);
                } catch (Exception ignored) {}
            }
            if (m != null && m.replyMarkup instanceof TdApi.ReplyMarkupInlineKeyboard) {
                TdApi.InlineKeyboardButton[][] rows = ((TdApi.ReplyMarkupInlineKeyboard) m.replyMarkup).rows;
                if (rows != null && rowIdx >= 0 && rowIdx < rows.length && rows[rowIdx] != null && colIdx >= 0 && colIdx < rows[rowIdx].length) {
                    TdApi.InlineKeyboardButton btn = rows[rowIdx][colIdx];
                    if (btn != null && btn.type instanceof TdApi.InlineKeyboardButtonTypeCallback) {
                        byte[] data = ((TdApi.InlineKeyboardButtonTypeCallback) btn.type).data;
                        TdApi.CallbackQueryAnswer ans = null;
                        try {
                            ans = (TdApi.CallbackQueryAnswer) callSync(
                                new TdApi.GetCallbackQueryAnswer(chatId, msgId, new TdApi.CallbackQueryPayloadData(data)), 8000);
                        } catch (Exception firstEx) {
                            if (fromCache) {
                                TdApi.Message fresh = null;
                                try {
                                    fresh = (TdApi.Message) callSync(new TdApi.GetMessage(chatId, msgId), 4000);
                                    if (fresh != null) msgCache.put(msgId, fresh);
                                } catch (Exception ignored) {}
                                if (fresh != null && fresh.replyMarkup instanceof TdApi.ReplyMarkupInlineKeyboard) {
                                    TdApi.InlineKeyboardButton[][] fRows = ((TdApi.ReplyMarkupInlineKeyboard) fresh.replyMarkup).rows;
                                    if (fRows != null && rowIdx < fRows.length && fRows[rowIdx] != null && colIdx < fRows[rowIdx].length) {
                                        TdApi.InlineKeyboardButton fBtn = fRows[rowIdx][colIdx];
                                        if (fBtn != null && fBtn.type instanceof TdApi.InlineKeyboardButtonTypeCallback) {
                                            byte[] fData = ((TdApi.InlineKeyboardButtonTypeCallback) fBtn.type).data;
                                            ans = (TdApi.CallbackQueryAnswer) callSync(
                                                new TdApi.GetCallbackQueryAnswer(chatId, msgId, new TdApi.CallbackQueryPayloadData(fData)), 8000);
                                        }
                                    }
                                } else {
                                    throw firstEx;
                                }
                            } else {
                                throw firstEx;
                            }
                        }
                        if (ans != null) {
                            out.put("ok", true);
                            if (ans.text != null && !ans.text.isEmpty()) out.put("alert", ans.text);
                            out.put("show_alert", ans.showAlert);
                            if (ans.url != null && !ans.url.isEmpty()) out.put("url", ans.url);
                            return out;
                        }
                    } else if (btn != null && btn.type instanceof TdApi.InlineKeyboardButtonTypeUrl) {
                        out.put("ok", true);
                        out.put("url", ((TdApi.InlineKeyboardButtonTypeUrl) btn.type).url);
                        return out;
                    } else if (btn != null && btn.type instanceof TdApi.InlineKeyboardButtonTypeSwitchInline) {
                        TdApi.InlineKeyboardButtonTypeSwitchInline sw = (TdApi.InlineKeyboardButtonTypeSwitchInline) btn.type;
                        out.put("ok", true);
                        out.put("switch_query", sw.query != null ? sw.query : "");
                        long buid = m.viaBotUserId;
                        if (buid == 0 && m.senderId instanceof TdApi.MessageSenderUser) {
                            long suid = ((TdApi.MessageSenderUser) m.senderId).userId;
                            if (suid != 0 && suid != myUserId) buid = suid;
                        }
                        if (buid != 0) {
                            TdApi.User bu = users.get(buid);
                            if (bu == null) try { bu = (TdApi.User) callSync(new TdApi.GetUser(buid), 1500); } catch (Exception ignored) {}
                            if (bu != null && bu.type instanceof TdApi.UserTypeBot && bu.usernames != null && bu.usernames.activeUsernames != null && bu.usernames.activeUsernames.length > 0) {
                                out.put("bot_username", bu.usernames.activeUsernames[0]);
                            }
                        }
                        return out;
                    }
                }
            }
        } catch (Exception ex) {
            try {
                String msg = ex.getMessage();
                if (msg != null && msg.contains("DATA_INVALID")) {
                    msg = isEnglish ? "Button expired (DATA_INVALID)" : "Кнопка устарела (данные недействительны)";
                }
                out.put("alert", msg);
            } catch (Exception ignored) {}
        }
        return out;
    }

    public JSONObject votePoll(long chatId, long msgId, String optionsCsv) {
        JSONObject out = new JSONObject();
        try {
            int[] ids;
            if (optionsCsv == null || optionsCsv.trim().isEmpty()) {
                ids = new int[0];
            } else {
                String[] parts = optionsCsv.split(",");
                List<Integer> list = new ArrayList<>();
                for (String pt : parts) {
                    try { list.add(Integer.parseInt(pt.trim())); } catch (Exception ignored) {}
                }
                ids = new int[list.size()];
                for (int i = 0; i < list.size(); i++) ids[i] = list.get(i);
            }
            callSync(new TdApi.SetPollAnswer(chatId, msgId, ids), 6000);
            try {
                TdApi.Message fresh = (TdApi.Message) callSync(new TdApi.GetMessage(chatId, msgId), 4000);
                if (fresh != null) msgCache.put(msgId, fresh);
            } catch (Exception ignored) {}
            out.put("ok", true);
        } catch (Exception ex) {
            try {
                out.put("ok", false);
                out.put("error", ex.getMessage() != null ? ex.getMessage() : "Error");
            } catch (Exception ignored) {}
        }
        return out;
    }

    public JSONObject createPoll(long chatId, long threadId, long replyToId, String payloadJson) {
        JSONObject out = new JSONObject();
        try {
            JSONObject req = new JSONObject(payloadJson);
            String question = req.optString("question", "").trim();
            JSONArray optsJson = req.optJSONArray("options");
            if (question.isEmpty() || optsJson == null || optsJson.length() < 2) {
                out.put("ok", false);
                out.put("error", isEnglish ? "Enter question and at least 2 options" : "Введите вопрос и минимум 2 варианта");
                return out;
            }
            List<TdApi.InputPollOption> optList = new ArrayList<>();
            for (int i = 0; i < optsJson.length(); i++) {
                String ot = optsJson.optString(i, "").trim();
                if (!ot.isEmpty()) {
                    optList.add(new TdApi.InputPollOption(new TdApi.FormattedText(ot, null), null));
                }
            }
            if (optList.size() < 2) {
                out.put("ok", false);
                out.put("error", isEnglish ? "At least 2 non-empty options required" : "Нужно минимум 2 непустых варианта");
                return out;
            }
            boolean isAnon = req.optBoolean("is_anonymous", true);
            boolean allowsMult = req.optBoolean("allows_multiple", false);
            boolean allowAdd = req.optBoolean("allow_adding_options", false) && !isAnon;
            boolean isQuiz = req.optBoolean("is_quiz", false);
            int correctIdx = req.optInt("correct_idx", 0);
            String expl = req.optString("explanation", "").trim();

            TdApi.InputPollType pollType;
            if (isQuiz) {
                if (correctIdx < 0 || correctIdx >= optList.size()) correctIdx = 0;
                TdApi.FormattedText expFt = expl.isEmpty() ? null : new TdApi.FormattedText(expl, null);
                pollType = new TdApi.InputPollTypeQuiz(new int[]{correctIdx}, expFt, null);
                allowsMult = false;
            } else {
                pollType = new TdApi.InputPollTypeRegular(allowAdd);
            }

            TdApi.InputMessageReplyTo rep = replyToId > 0 ? new TdApi.InputMessageReplyToMessage(replyToId, null, 0, "") : null;
            TdApi.InputMessagePoll content = new TdApi.InputMessagePoll(
                new TdApi.FormattedText(question, null),
                optList.toArray(new TdApi.InputPollOption[0]),
                null,
                null,
                isAnon,
                allowsMult,
                !isQuiz,
                false,
                null,
                false,
                false,
                pollType,
                0,
                0,
                false
            );
            callSync(new TdApi.SendMessage(chatId, makeTopic(threadId), rep, null, null, content), 8000);
            out.put("ok", true);
        } catch (Exception ex) {
            try {
                out.put("ok", false);
                out.put("error", ex.getMessage() != null ? ex.getMessage() : "Error");
            } catch (Exception ignored) {}
        }
        return out;
    }

    public JSONObject addPollOption(long chatId, long msgId, String text) {
        JSONObject out = new JSONObject();
        try {
            if (text == null || text.trim().isEmpty()) {
                out.put("ok", false);
                return out;
            }
            TdApi.InputPollOption opt = new TdApi.InputPollOption(new TdApi.FormattedText(text.trim(), null), null);
            callSync(new TdApi.AddPollOption(chatId, msgId, opt), 6000);
            try {
                TdApi.Message fresh = (TdApi.Message) callSync(new TdApi.GetMessage(chatId, msgId), 4000);
                if (fresh != null) msgCache.put(msgId, fresh);
            } catch (Exception ignored) {}
            out.put("ok", true);
        } catch (Exception ex) {
            try {
                out.put("ok", false);
                out.put("error", ex.getMessage() != null ? ex.getMessage() : "Error");
            } catch (Exception ignored) {}
        }
        return out;
    }

    public JSONObject getPollVoters(long chatId, long msgId) {
        JSONObject out = new JSONObject();
        try {
            TdApi.Message m = msgCache.get(msgId);
            if (m == null || m.chatId != chatId || !(m.content instanceof TdApi.MessagePoll)) {
                m = (TdApi.Message) callSync(new TdApi.GetMessage(chatId, msgId), 5000);
                if (m != null) msgCache.put(msgId, m);
            }
            if (m != null && m.content instanceof TdApi.MessagePoll) {
                TdApi.Poll poll = ((TdApi.MessagePoll) m.content).poll;
                if (poll != null) {
                    out.put("question", poll.question != null ? poll.question.text : "");
                    out.put("total_voters", poll.totalVoterCount);
                    out.put("is_anonymous", poll.isAnonymous);
                    out.put("can_get_voters", poll.canGetVoters);
                    out.put("can_see_results", poll.canSeeResults);
                    JSONArray optsArr = new JSONArray();
                    if (poll.options != null) {
                        for (int oi = 0; oi < poll.options.length; oi++) {
                            TdApi.PollOption opt = poll.options[oi];
                            JSONObject oo = new JSONObject();
                            oo.put("text", opt.text != null ? opt.text.text : "");
                            oo.put("count", opt.voterCount);
                            oo.put("percent", opt.votePercentage);
                            oo.put("chosen", opt.isChosen);
                            JSONArray vArr = new JSONArray();
                            if (poll.canGetVoters && opt.voterCount > 0) {
                                try {
                                    TdApi.PollVoters pv = (TdApi.PollVoters) callSync(
                                        new TdApi.GetPollVoters(chatId, msgId, oi, 0, 50), 5000);
                                    if (pv != null && pv.voters != null) {
                                        for (TdApi.PollVoter voter : pv.voters) {
                                            if (voter == null || voter.voterId == null) continue;
                                            JSONObject vo = new JSONObject();
                                            vo.put("name", getSenderName(voter.voterId));
                                            if (voter.voterId instanceof TdApi.MessageSenderUser) {
                                                vo.put("id", String.valueOf(((TdApi.MessageSenderUser) voter.voterId).userId));
                                            } else if (voter.voterId instanceof TdApi.MessageSenderChat) {
                                                vo.put("id", String.valueOf(((TdApi.MessageSenderChat) voter.voterId).chatId));
                                            }
                                            vArr.put(vo);
                                        }
                                    }
                                } catch (Exception ignored) {}
                            }
                            oo.put("voters", vArr);
                            optsArr.put(oo);
                        }
                    }
                    out.put("options", optsArr);
                }
            }
        } catch (Exception ignored) {}
        return out;
    }

    private static TdApi.TextEntity[] parseEntitiesJson(String entitiesJson) {
        if (entitiesJson == null || entitiesJson.isEmpty()) return null;
        try {
            JSONArray arr = new JSONArray(entitiesJson);
            if (arr.length() == 0) return null;
            List<TdApi.TextEntity> list = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                int off = o.optInt("offset", 0);
                int len = o.optInt("length", 0);
                String t = o.optString("type", "");
                if (len <= 0 || off < 0) continue;
                TdApi.TextEntityType tp = null;
                if ("bold".equals(t)) tp = new TdApi.TextEntityTypeBold();
                else if ("italic".equals(t)) tp = new TdApi.TextEntityTypeItalic();
                else if ("underline".equals(t)) tp = new TdApi.TextEntityTypeUnderline();
                else if ("strikethrough".equals(t)) tp = new TdApi.TextEntityTypeStrikethrough();
                else if ("code".equals(t)) tp = new TdApi.TextEntityTypeCode();
                else if ("pre".equals(t)) tp = new TdApi.TextEntityTypePre();
                else if ("pre_code".equals(t)) tp = new TdApi.TextEntityTypePreCode(o.optString("lang", ""));
                else if ("spoiler".equals(t)) tp = new TdApi.TextEntityTypeSpoiler();
                else if ("blockquote".equals(t)) tp = new TdApi.TextEntityTypeBlockQuote();
                else if ("text_url".equals(t)) {
                    String u = o.optString("url", "");
                    if (!u.isEmpty()) tp = new TdApi.TextEntityTypeTextUrl(u);
                }
                if (tp != null) list.add(new TdApi.TextEntity(off, len, tp));
            }
            return list.isEmpty() ? null : list.toArray(new TdApi.TextEntity[0]);
        } catch (Exception ignored) { return null; }
    }

    public void sendText(long chatId, String text, long replyToId) throws Exception {
        sendText(chatId, 0L, text, replyToId, null);
    }
    public void sendText(long chatId, long threadId, String text, long replyToId) throws Exception {
        sendText(chatId, threadId, text, replyToId, null);
    }
    private static TdApi.FormattedText parseBacktickMarkdown(String text) {
        if (text == null || !text.contains("`")) return new TdApi.FormattedText(text, null);
        try {
            StringBuilder clean = new StringBuilder();
            List<TdApi.TextEntity> ents = new ArrayList<>();
            int i = 0, n = text.length();
            while (i < n) {
                if (i + 2 < n && text.charAt(i) == '`' && text.charAt(i + 1) == '`' && text.charAt(i + 2) == '`') {
                    int end = text.indexOf("```", i + 3);
                    if (end > i + 3) {
                        String inner = text.substring(i + 3, end);
                        String lang = "";
                        int nl = inner.indexOf('\n');
                        if (nl > 0 && nl <= 24) {
                            String cand = inner.substring(0, nl).trim();
                            if (cand.matches("[A-Za-z0-9_+.#-]+")) {
                                lang = cand;
                                inner = inner.substring(nl + 1);
                            }
                        } else if (inner.startsWith("\n")) {
                            inner = inner.substring(1);
                        }
                        if (inner.endsWith("\n")) inner = inner.substring(0, inner.length() - 1);
                        int off = clean.length();
                        clean.append(inner);
                        if (inner.length() > 0) {
                            ents.add(new TdApi.TextEntity(off, inner.length(),
                                lang.isEmpty() ? new TdApi.TextEntityTypePre() : new TdApi.TextEntityTypePreCode(lang)));
                        }
                        i = end + 3;
                        continue;
                    }
                }
                if (text.charAt(i) == '`') {
                    int end = text.indexOf('`', i + 1);
                    if (end > i + 1 && text.substring(i + 1, end).indexOf('\n') < 0) {
                        String inner = text.substring(i + 1, end);
                        int off = clean.length();
                        clean.append(inner);
                        ents.add(new TdApi.TextEntity(off, inner.length(), new TdApi.TextEntityTypeCode()));
                        i = end + 1;
                        continue;
                    }
                }
                clean.append(text.charAt(i));
                i++;
            }
            if (!ents.isEmpty()) {
                return new TdApi.FormattedText(clean.toString(), ents.toArray(new TdApi.TextEntity[0]));
            }
        } catch (Exception ignored) {}
        return new TdApi.FormattedText(text, null);
    }

    public void sendText(long chatId, long threadId, String text, long replyToId, String entitiesJson) throws Exception {
        TdApi.InputMessageReplyTo rep = replyToId > 0 ? new TdApi.InputMessageReplyToMessage(replyToId, null, 0, "") : null;
        TdApi.TextEntity[] ents = parseEntitiesJson(entitiesJson);
        TdApi.FormattedText ft = (ents != null) ? new TdApi.FormattedText(text, ents) : parseBacktickMarkdown(text);
        TdApi.InputMessageText content = new TdApi.InputMessageText(ft, null, false);
        callSync(new TdApi.SendMessage(chatId, makeTopic(threadId), rep, null, null, content), 8000);
    }

    public File downloadTdFile(int fileId) {
        return downloadTdFile(fileId, null);
    }

    public File downloadTdFile(int fileId, String expectedUniqueId) {
        try {
            boolean checkUnique = expectedUniqueId != null && !expectedUniqueId.isEmpty() && !expectedUniqueId.startsWith("ce_") && !expectedUniqueId.startsWith("td_") && !expectedUniqueId.matches("\\d+");
            TdApi.File cached = files.get(fileId);
            if (checkUnique && cached != null && cached.remote != null && cached.remote.uniqueId != null
                    && !cached.remote.uniqueId.isEmpty() && !expectedUniqueId.equals(cached.remote.uniqueId)) {
                return null;
            }
            if (cached != null && cached.local != null && cached.local.path != null && !cached.local.path.isEmpty()) {
                File lf = new File(cached.local.path);
                if (lf.exists() && lf.length() > 0 && (cached.local.isDownloadingCompleted || (cached.remote != null && cached.remote.isUploadingActive))) {
                    return lf;
                }
            }
            TdApi.File f = (TdApi.File) callSync(new TdApi.DownloadFile(fileId, 16, 0, 0, true), 35000);
            if (checkUnique && f != null && f.remote != null && f.remote.uniqueId != null
                    && !f.remote.uniqueId.isEmpty() && !expectedUniqueId.equals(f.remote.uniqueId)) {
                return null;
            }
            long dl = System.currentTimeMillis() + 12000;
            while (f != null && f.local != null && !f.local.isDownloadingCompleted && System.currentTimeMillis() < dl) {
                Thread.sleep(150);
                f = (TdApi.File) callSync(new TdApi.GetFile(fileId), 3000);
            }
            if (checkUnique && f != null && f.remote != null && f.remote.uniqueId != null
                    && !f.remote.uniqueId.isEmpty() && !expectedUniqueId.equals(f.remote.uniqueId)) {
                return null;
            }
            if (f != null && f.local != null && f.local.path != null && !f.local.path.isEmpty()) {
                return new File(f.local.path);
            }
        } catch (Exception ignored) {}
        return null;
    }

    public File downloadChatAvatar(long id) {
        TdApi.Chat c = chats.get(id);
        if (c == null) {
            try {
                c = (TdApi.Chat) callSync(new TdApi.GetChat(id), 1500);
                if (c != null) chats.put(c.id, c);
            } catch (Exception ignored) {}
        }
        if (c != null && c.photo != null && c.photo.small != null) {
            return downloadTdFile(c.photo.small.id);
        }
        TdApi.User u = users.get(id);
        if (u == null && id > 0) {
            try {
                u = (TdApi.User) callSync(new TdApi.GetUser(id), 1500);
                if (u != null) users.put(u.id, u);
            } catch (Exception ignored) {}
        }
        if (u != null && u.profilePhoto != null && u.profilePhoto.small != null) {
            return downloadTdFile(u.profilePhoto.small.id);
        }
        return null;
    }

    public JSONObject getMyProfile() {
        JSONObject o = new JSONObject();
        try {
            TdApi.User me = (TdApi.User) callSync(new TdApi.GetMe(), 6000);
            myUserId = me.id;
            users.put(me.id, me);
            o.put("id", String.valueOf(me.id));
            o.put("first_name", me.firstName);
            o.put("last_name", me.lastName);
            String un = (me.usernames != null && me.usernames.activeUsernames.length > 0) ? me.usernames.activeUsernames[0] : "";
            o.put("username", un);
            String bio = "";
            try {
                TdApi.UserFullInfo ufi = (TdApi.UserFullInfo) callSync(new TdApi.GetUserFullInfo(me.id), 3000);
                if (ufi != null && ufi.bio != null) bio = ufi.bio.text;
            } catch (Exception ignored) {}
            o.put("bio", bio);
        } catch (Exception ignored) {}
        return o;
    }

    public void editProfile(String first, String last, String bio) {
        try { callSync(new TdApi.SetName(first != null ? first : "", last != null ? last : ""), 6000); } catch (Exception ignored) {}
        try { callSync(new TdApi.SetBio(bio != null ? bio : ""), 6000); } catch (Exception ignored) {}
    }

    public void forwardMessages(long fromChatId, String msgIdsCsv, String toIdsCsv, String comment) {
        if (toIdsCsv == null || toIdsCsv.isEmpty() || msgIdsCsv == null || msgIdsCsv.isEmpty()) return;
        List<Long> idList = new ArrayList<>();
        for (String p : msgIdsCsv.split(",")) {
            try { long id = Long.parseLong(p.trim()); if (id > 0) idList.add(id); } catch (Exception ignored) {}
        }
        if (idList.isEmpty()) return;
        Collections.sort(idList);
        long[] msgArr = new long[idList.size()];
        for (int i = 0; i < idList.size(); i++) msgArr[i] = idList.get(i);
        for (String part : toIdsCsv.split(",")) {
            try {
                long toId = Long.parseLong(part.trim());
                callSync(new TdApi.ForwardMessages(toId, null, fromChatId, msgArr, null, false, false), 8000);
                if (comment != null && !comment.trim().isEmpty()) {
                    sendText(toId, comment.trim(), 0);
                }
            } catch (Exception ignored) {}
        }
    }

    public JSONObject globalSearch(String q) {
        JSONObject out = new JSONObject();
        JSONArray localArr = new JSONArray(), globalArr = new JSONArray();
        Set<Long> seenLocal = new HashSet<>();
        String ql = q != null ? q.toLowerCase(Locale.ROOT) : "";
        for (TdApi.Chat c : chats.values()) {
            if (c.title != null && c.title.toLowerCase(Locale.ROOT).contains(ql)) {
                if (seenLocal.add(c.id)) {
                    try {
                        JSONObject o = new JSONObject();
                        o.put("cid", String.valueOf(c.id));
                        o.put("title", c.title);
                        o.put("type", chatTypeStr(c));
                        localArr.put(o);
                    } catch (Exception ignored) {}
                }
            }
        }
        try {
            TdApi.Chats local = (TdApi.Chats) callSync(new TdApi.SearchChats(q, null, 20), 4000);
            if (local != null && local.chatIds != null) {
                for (long cid : local.chatIds) {
                    if (seenLocal.add(cid)) {
                        TdApi.Chat c = chats.get(cid);
                        if (c == null) try { c = (TdApi.Chat) callSync(new TdApi.GetChat(cid), 1500); if (c != null) chats.put(c.id, c); } catch (Exception ignored) {}
                        if (c != null) {
                            JSONObject o = new JSONObject();
                            o.put("cid", String.valueOf(c.id));
                            o.put("title", c.title);
                            o.put("type", chatTypeStr(c));
                            localArr.put(o);
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        try {
            TdApi.Chats pub = (TdApi.Chats) callSync(new TdApi.SearchPublicChats(q, null), 5000);
            if (pub != null && pub.chatIds != null) {
                for (long cid : pub.chatIds) {
                    if (!seenLocal.contains(cid)) {
                        TdApi.Chat c = chats.get(cid);
                        if (c == null) try { c = (TdApi.Chat) callSync(new TdApi.GetChat(cid), 1500); if (c != null) chats.put(c.id, c); } catch (Exception ignored) {}
                        if (c != null) {
                            JSONObject o = new JSONObject();
                            o.put("cid", String.valueOf(c.id));
                            o.put("title", c.title);
                            o.put("type", chatTypeStr(c));
                            globalArr.put(o);
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        try {
            out.put("local_chats", localArr);
            out.put("global_peers", globalArr);
        } catch (Exception ignored) {}
        return out;
    }

    private static String chatTypeStr(TdApi.Chat c) {
        if (c == null) return "private";
        if (c.type instanceof TdApi.ChatTypeBasicGroup) return "group";
        if (c.type instanceof TdApi.ChatTypeSupergroup) {
            return ((TdApi.ChatTypeSupergroup) c.type).isChannel ? "channel" : "group";
        }
        return "private";
    }

    public void toggleMute(long chatId, boolean mute) {
        try {
            TdApi.Chat c = chats.get(chatId);
            TdApi.ChatNotificationSettings ns = c != null && c.notificationSettings != null
                ? c.notificationSettings : new TdApi.ChatNotificationSettings();
            ns.useDefaultMuteFor = false;
            ns.muteFor = mute ? 2147483647 : 0;
            callSync(new TdApi.SetChatNotificationSettings(chatId, ns), 6000);
        } catch (Exception ignored) {}
    }

    public JSONObject resolveUsername(String username) {
        JSONObject out = new JSONObject();
        if (username == null || username.trim().isEmpty()) return out;
        String clean = username.trim();
        if (clean.startsWith("@")) clean = clean.substring(1);
        try {
            for (TdApi.User u : users.values()) {
                if (u != null && u.usernames != null && u.usernames.activeUsernames != null) {
                    for (String un : u.usernames.activeUsernames) {
                        if (clean.equalsIgnoreCase(un)) {
                            String name = ((u.firstName != null ? u.firstName : "") + " " + (u.lastName != null ? u.lastName : "")).trim();
                            if (name.isEmpty()) name = "@" + un;
                            out.put("cid", String.valueOf(u.id));
                            out.put("title", name);
                            out.put("type", "private");
                            return out;
                        }
                    }
                }
            }
            TdApi.Chat ch = (TdApi.Chat) callSync(new TdApi.SearchPublicChat(clean), 5000);
            if (ch != null) {
                out.put("cid", String.valueOf(ch.id));
                out.put("title", ch.title != null ? ch.title : ("@" + clean));
                String tp = "private";
                if (ch.type instanceof TdApi.ChatTypeBasicGroup) tp = "group";
                else if (ch.type instanceof TdApi.ChatTypeSupergroup) {
                    tp = ((TdApi.ChatTypeSupergroup) ch.type).isChannel ? "channel" : "supergroup";
                }
                out.put("type", tp);
            }
        } catch (Exception ignored) {}
        return out;
    }

    public JSONObject getChatInfo(long chatId) {
        JSONObject o = new JSONObject();
        try {
            if (chatId == 0) { if (myUserId == 0) getMyProfile(); if (myUserId > 0) chatId = myUserId; }
            TdApi.Chat c = chats.get(chatId);
            if (c == null) c = (TdApi.Chat) callSync(new TdApi.GetChat(chatId), 4000);
            String title = c != null ? c.title : "Чат";
            String subtitle = "";
            String desc = "";
            JSONArray membersArr = new JSONArray();

            if (c != null && c.type instanceof TdApi.ChatTypePrivate) {
                long uid = ((TdApi.ChatTypePrivate) c.type).userId;
                TdApi.User u = users.get(uid);
                if (u == null) try { u = (TdApi.User) callSync(new TdApi.GetUser(uid), 2500); } catch (Exception ignored) {}
                if (u != null && u.usernames != null && u.usernames.activeUsernames.length > 0) {
                    subtitle = "@" + u.usernames.activeUsernames[0];
                }
                try {
                    TdApi.UserFullInfo ufi = (TdApi.UserFullInfo) callSync(new TdApi.GetUserFullInfo(uid), 2500);
                    if (ufi != null && ufi.bio != null) desc = ufi.bio.text;
                } catch (Exception ignored) {}
            } else if (c != null && c.type instanceof TdApi.ChatTypeBasicGroup) {
                long gid = ((TdApi.ChatTypeBasicGroup) c.type).basicGroupId;
                try {
                    TdApi.BasicGroupFullInfo gfi = (TdApi.BasicGroupFullInfo) callSync(new TdApi.GetBasicGroupFullInfo(gid), 3000);
                    if (gfi != null) {
                        desc = gfi.description != null ? gfi.description : "";
                        subtitle = gfi.members.length + (isEnglish ? " members" : " участников");
                        for (TdApi.ChatMember cm : gfi.members) {
                            if (cm.memberId instanceof TdApi.MessageSenderUser) {
                                long muid = ((TdApi.MessageSenderUser) cm.memberId).userId;
                                JSONObject mo = new JSONObject();
                                mo.put("user_id", String.valueOf(muid));
                                mo.put("name", getSenderName(cm.memberId));
                                TdApi.User mu = users.get(muid);
                                String uname = (mu != null && mu.usernames != null && mu.usernames.activeUsernames.length > 0)
                                    ? mu.usernames.activeUsernames[0] : "";
                                mo.put("username", uname);
                                mo.put("role", cm.status instanceof TdApi.ChatMemberStatusCreator ? (isEnglish ? "Owner" : "Владелец") :
                                    (cm.status instanceof TdApi.ChatMemberStatusAdministrator ? (isEnglish ? "Admin" : "Админ") : (isEnglish ? "Member" : "Участник")));
                                membersArr.put(mo);
                                if (membersArr.length() >= 100) break;
                            }
                        }
                    }
                } catch (Exception ignored) {}
            } else if (c != null && c.type instanceof TdApi.ChatTypeSupergroup) {
                TdApi.ChatTypeSupergroup sgType = (TdApi.ChatTypeSupergroup) c.type;
                try {
                    TdApi.SupergroupFullInfo sfi = (TdApi.SupergroupFullInfo) callSync(new TdApi.GetSupergroupFullInfo(sgType.supergroupId), 3000);
                    if (sfi != null) {
                        desc = sfi.description != null ? sfi.description : "";
                        subtitle = sfi.memberCount + (sgType.isChannel ? (isEnglish ? " subscribers" : " подписчиков") : (isEnglish ? " members" : " участников"));
                    }
                } catch (Exception ignored) {}
                if (!sgType.isChannel) {
                    try {
                        TdApi.ChatMembers cms = (TdApi.ChatMembers) callSync(
                            new TdApi.GetSupergroupMembers(sgType.supergroupId, null, 0, 100), 3000);
                        if (cms != null && cms.members != null) {
                            for (TdApi.ChatMember cm : cms.members) {
                                if (cm.memberId instanceof TdApi.MessageSenderUser) {
                                    long muid = ((TdApi.MessageSenderUser) cm.memberId).userId;
                                    JSONObject mo = new JSONObject();
                                    mo.put("user_id", String.valueOf(muid));
                                    mo.put("name", getSenderName(cm.memberId));
                                    TdApi.User mu = users.get(muid);
                                    String uname = (mu != null && mu.usernames != null && mu.usernames.activeUsernames.length > 0)
                                        ? mu.usernames.activeUsernames[0] : "";
                                    mo.put("username", uname);
                                    mo.put("role", cm.status instanceof TdApi.ChatMemberStatusCreator ? (isEnglish ? "Owner" : "Владелец") :
                                        (cm.status instanceof TdApi.ChatMemberStatusAdministrator ? (isEnglish ? "Admin" : "Админ") : (isEnglish ? "Member" : "Участник")));
                                    membersArr.put(mo);
                                }
                            }
                        }
                    } catch (Exception ignored) {}
                }
            }

            o.put("title", title);
            o.put("subtitle", subtitle);
            o.put("description", desc);
            o.put("muted", isChatMuted(c));
            o.put("members", membersArr);
        } catch (Exception ignored) {}
        return o;
    }

    public JSONObject getChatMedia(long chatId, String tab) {
        JSONObject out = new JSONObject();
        JSONArray items = new JSONArray();
        try {
            if (chatId == 0) { if (myUserId == 0) getMyProfile(); if (myUserId > 0) chatId = myUserId; }
            TdApi.SearchMessagesFilter filter = null;
            if ("media".equals(tab)) filter = new TdApi.SearchMessagesFilterPhotoAndVideo();
            else if ("audio".equals(tab)) filter = new TdApi.SearchMessagesFilterAudio();
            else if ("files".equals(tab)) filter = new TdApi.SearchMessagesFilterDocument();
            else if ("links".equals(tab)) filter = new TdApi.SearchMessagesFilterUrl();
            if (filter != null) {
                TdApi.FoundChatMessages res = (TdApi.FoundChatMessages) callSync(
                    new TdApi.SearchChatMessages(chatId, null, "", null, 0, 0, 50, filter), 6000);
                if (res != null && res.messages != null) {
                    for (TdApi.Message m : res.messages) {
                        JSONObject it = new JSONObject();
                        it.put("id", m.id);
                        if ("media".equals(tab)) {
                            if (m.content instanceof TdApi.MessagePhoto) {
                                TdApi.MessagePhoto mp = (TdApi.MessagePhoto) m.content;
                                if (mp.photo != null && mp.photo.sizes.length > 0) {
                                    int fid = mp.photo.sizes[0].photo.id;
                                    it.put("thumb", "/photo?file_id=" + fileUrlParam(mp.photo.sizes[0].photo));
                                    it.put("src", "/photo?file_id=" + fileUrlParam(mp.photo.sizes[mp.photo.sizes.length - 1].photo));
                                    it.put("is_video", false);
                                    items.put(it);
                                }
                            } else if (m.content instanceof TdApi.MessageVideo) {
                                TdApi.MessageVideo mv = (TdApi.MessageVideo) m.content;
                                if (mv.video != null && mv.video.video != null) {
                                    String th = (mv.video.thumbnail != null && mv.video.thumbnail.file != null)
                                        ? ("/photo?file_id=" + fileUrlParam(mv.video.thumbnail.file)) : "";
                                    it.put("thumb", th);
                                    it.put("src", "/video?file_id=td_" + mv.video.video.id);
                                    it.put("is_video", true);
                                    items.put(it);
                                }
                            }
                        } else if ("audio".equals(tab)) {
                            if (m.content instanceof TdApi.MessageAudio) {
                                TdApi.MessageAudio ma = (TdApi.MessageAudio) m.content;
                                if (ma.audio != null) {
                                    String t = (ma.audio.title != null && !ma.audio.title.isEmpty())
                                        ? ma.audio.title
                                        : ((ma.audio.fileName != null && !ma.audio.fileName.isEmpty()) ? ma.audio.fileName : "Аудио");
                                    String perf = ma.audio.performer != null ? ma.audio.performer : "";
                                    it.put("title", perf.isEmpty() ? t : (perf + " — " + t));
                                    it.put("duration", ma.audio.duration);
                                    if (ma.audio.audio != null) {
                                        it.put("audio_url", "/audio?file_id=td_" + ma.audio.audio.id);
                                    }
                                    items.put(it);
                                }
                            }
                        } else if ("files".equals(tab)) {
                            if (m.content instanceof TdApi.MessageDocument) {
                                TdApi.MessageDocument md = (TdApi.MessageDocument) m.content;
                                if (md.document != null && md.document.document != null) {
                                    TdApi.File df = files.get(md.document.document.id);
                                    if (df == null) df = md.document.document;
                                    it.put("file_url", "/file?file_id=td_" + df.id);
                                    it.put("file_name", md.document.fileName != null ? md.document.fileName : "Файл");
                                    it.put("file_size", df.size > 0 ? df.size : df.expectedSize);
                                    it.put("title", md.document.fileName != null ? md.document.fileName : "Файл");
                                    items.put(it);
                                }
                            }
                        } else if ("links".equals(tab)) {
                            String txt = extractContentText(m.content);
                            String foundUrl = "";
                            TdApi.FormattedText ft = null;
                            if (m.content instanceof TdApi.MessageText) ft = ((TdApi.MessageText) m.content).text;
                            else if (m.content instanceof TdApi.MessagePhoto) ft = ((TdApi.MessagePhoto) m.content).caption;
                            else if (m.content instanceof TdApi.MessageVideo) ft = ((TdApi.MessageVideo) m.content).caption;
                            else if (m.content instanceof TdApi.MessageDocument) ft = ((TdApi.MessageDocument) m.content).caption;
                            if (ft != null && ft.entities != null && ft.text != null) {
                                for (TdApi.TextEntity e : ft.entities) {
                                    if (e.type instanceof TdApi.TextEntityTypeTextUrl) {
                                        foundUrl = ((TdApi.TextEntityTypeTextUrl) e.type).url;
                                        break;
                                    } else if (e.type instanceof TdApi.TextEntityTypeUrl && e.offset >= 0 && e.offset + e.length <= ft.text.length()) {
                                        foundUrl = ft.text.substring(e.offset, e.offset + e.length);
                                        break;
                                    }
                                }
                            }
                            if (foundUrl.isEmpty() && txt != null) {
                                java.util.regex.Matcher um = java.util.regex.Pattern.compile("(https?://\\S+|t\\.me/\\S+|www\\.\\S+)").matcher(txt);
                                if (um.find()) foundUrl = um.group(1);
                            }
                            it.put("title", txt != null && !txt.isEmpty() ? txt : foundUrl);
                            if (!foundUrl.isEmpty()) it.put("url", foundUrl);
                            items.put(it);
                        } else {
                            it.put("title", extractContentText(m.content));
                            items.put(it);
                        }
                    }
                }
            } else if ("gifts".equals(tab)) {
                TdApi.MessageSender targetSender = null;
                if (chatId == 0) {
                    if (myUserId == 0) getMyProfile();
                    if (myUserId > 0) targetSender = new TdApi.MessageSenderUser(myUserId);
                } else if (chatId > 0) {
                    targetSender = new TdApi.MessageSenderUser(chatId);
                } else {
                    TdApi.Chat ch = chats.get(chatId);
                    if (ch != null && ch.type instanceof TdApi.ChatTypePrivate) {
                        targetSender = new TdApi.MessageSenderUser(((TdApi.ChatTypePrivate) ch.type).userId);
                    } else {
                        targetSender = new TdApi.MessageSenderChat(chatId);
                    }
                }
                if (targetSender != null) {
                    try {
                        TdApi.Function grgFn = null;
                        try {
                            Class<?> grgCls = Class.forName("org.drinkless.tdlib.TdApi$GetReceivedGifts");
                            for (java.lang.reflect.Constructor<?> ctor : grgCls.getConstructors()) {
                                Class<?>[] pts = ctor.getParameterTypes();
                                if (pts.length == 0) continue;
                                Object[] args = new Object[pts.length];
                                int lastIntIdx = -1;
                                for (int k = 0; k < pts.length; k++) if (pts[k] == int.class) lastIntIdx = k;
                                boolean ok = true;
                                for (int k = 0; k < pts.length; k++) {
                                    if (pts[k].isAssignableFrom(targetSender.getClass())) args[k] = targetSender;
                                    else if (pts[k] == String.class) args[k] = "";
                                    else if (pts[k] == boolean.class) args[k] = false;
                                    else if (pts[k] == int.class) args[k] = (k == lastIntIdx ? 40 : 0);
                                    else if (pts[k] == long.class) args[k] = 0L;
                                    else { ok = false; break; }
                                }
                                if (ok) { grgFn = (TdApi.Function) ctor.newInstance(args); break; }
                            }
                        } catch (Throwable ignored) {}
                        TdApi.Object gRes = grgFn != null ? callSync(grgFn, 6000) : null;
                        if (gRes != null) {
                            java.lang.reflect.Field gf = gRes.getClass().getField("gifts");
                            Object[] giftsArr = (Object[]) gf.get(gRes);
                            if (giftsArr != null) {
                                SimpleDateFormat gsdf = new SimpleDateFormat("dd.MM.yyyy", Locale.US);
                                for (Object rg : giftsArr) {
                                    if (rg == null) continue;
                                    JSONObject it = new JSONObject();
                                    String gTitle = "Подарок";
                                    String gThumb = "";
                                    long stars = 0;
                                    try {
                                        Object sentGift = rg.getClass().getField("gift").get(rg);
                                        Object innerGift = sentGift;
                                        if (sentGift != null) {
                                            try {
                                                Object g2 = sentGift.getClass().getField("gift").get(sentGift);
                                                if (g2 != null) innerGift = g2;
                                            } catch (Throwable ignored) {}
                                        }
                                        if (innerGift != null) {
                                            try {
                                                Object starCnt = innerGift.getClass().getField("starCount").get(innerGift);
                                                if (starCnt instanceof Number) stars = ((Number) starCnt).longValue();
                                            } catch (Throwable ignored) {}
                                            try {
                                                Object upTitle = innerGift.getClass().getField("title").get(innerGift);
                                                if (upTitle instanceof String && !((String) upTitle).isEmpty()) {
                                                    gTitle = String.valueOf(upTitle);
                                                    try {
                                                        Object num = innerGift.getClass().getField("number").get(innerGift);
                                                        if (num instanceof Number && ((Number) num).longValue() > 0) gTitle += " #" + ((Number) num).longValue();
                                                    } catch (Throwable ignored) {}
                                                }
                                            } catch (Throwable ignored) {}
                                            try {
                                                Object stObj = innerGift.getClass().getField("sticker").get(innerGift);
                                                if (stObj instanceof TdApi.Sticker) {
                                                    TdApi.Sticker st = (TdApi.Sticker) stObj;
                                                    int fid = (st.thumbnail != null && st.thumbnail.file != null) ? st.thumbnail.file.id : (st.sticker != null ? st.sticker.id : 0);
                                                    if (fid > 0) gThumb = "/sticker?file_id=td_" + fid;
                                                }
                                            } catch (Throwable ignored) {}
                                            if (gThumb.isEmpty()) {
                                                try {
                                                    Object mdl = innerGift.getClass().getField("model").get(innerGift);
                                                    if (mdl != null) {
                                                        Object stObj = mdl.getClass().getField("sticker").get(mdl);
                                                        if (stObj instanceof TdApi.Sticker) {
                                                            TdApi.Sticker st = (TdApi.Sticker) stObj;
                                                            int fid = (st.thumbnail != null && st.thumbnail.file != null) ? st.thumbnail.file.id : (st.sticker != null ? st.sticker.id : 0);
                                                            if (fid > 0) gThumb = "/sticker?file_id=td_" + fid;
                                                        }
                                                    }
                                                } catch (Throwable ignored) {}
                                            }
                                        }
                                        if (stars > 0) it.put("stars", stars);
                                        try {
                                            Object dtObj = rg.getClass().getField("date").get(rg);
                                            if (dtObj instanceof Number && ((Number) dtObj).longValue() > 0) {
                                                it.put("date", gsdf.format(new Date(((Number) dtObj).longValue() * 1000L)));
                                            }
                                        } catch (Throwable ignored) {}
                                        try {
                                            Object txtObj = rg.getClass().getField("text").get(rg);
                                            if (txtObj instanceof TdApi.FormattedText && ((TdApi.FormattedText) txtObj).text != null && !((TdApi.FormattedText) txtObj).text.isEmpty()) {
                                                gTitle += "\n" + ((TdApi.FormattedText) txtObj).text;
                                            }
                                        } catch (Throwable ignored) {}
                                    } catch (Throwable ignored) {}
                                    it.put("title", gTitle + (stars > 0 ? (" • ⭐ " + stars) : ""));
                                    if (!gThumb.isEmpty()) it.put("thumb", gThumb);
                                    items.put(it);
                                }
                            }
                        }
                    } catch (Throwable ignored) {}
                }
            }
            out.put("items", items);
        } catch (Exception ignored) {}
        return out;
    }

    private JSONObject buildStickerPackHeader(TdApi.StickerSetInfo info) throws Exception {
        JSONObject po = new JSONObject();
        po.put("id", String.valueOf(info.id));
        po.put("title", info.title != null && !info.title.isEmpty() ? info.title : "Стикеры");
        TdApi.File tf = null;
        boolean isTgs = false;
        if (info.thumbnail != null && info.thumbnail.file != null) {
            if (info.thumbnail.format instanceof TdApi.ThumbnailFormatTgs) {
                isTgs = true;
                tf = info.thumbnail.file;
            } else if (!(info.thumbnail.format instanceof TdApi.ThumbnailFormatWebm)) {
                tf = info.thumbnail.file;
            }
        }
        if (tf == null && info.covers != null && info.covers.length > 0 && info.covers[0] != null) {
            TdApi.Sticker cov = info.covers[0];
            if (cov.thumbnail != null && cov.thumbnail.file != null) {
                if (cov.thumbnail.format instanceof TdApi.ThumbnailFormatTgs) {
                    isTgs = true;
                    tf = cov.thumbnail.file;
                } else if (!(cov.thumbnail.format instanceof TdApi.ThumbnailFormatWebm)) {
                    tf = cov.thumbnail.file;
                }
            }
            if (tf == null && cov.sticker != null && !(cov.format instanceof TdApi.StickerFormatWebm)) {
                tf = cov.sticker;
                if (cov.format instanceof TdApi.StickerFormatTgs) isTgs = true;
            }
        }
        String thumbId = tf != null ? ("td_" + tf.id) : "";
        String uniq = (tf != null && tf.remote != null && tf.remote.uniqueId != null && !tf.remote.uniqueId.isEmpty())
            ? tf.remote.uniqueId : thumbId;
        po.put("thumb", thumbId.isEmpty() ? "" : ("/sticker_pack_thumb?id=" + thumbId + "&u=" + uniq));
        po.put("tgs", isTgs);
        po.put("stickers", new JSONArray());
        return po;
    }

    public JSONArray getStickers() {
        JSONArray arr = new JSONArray();
        Set<Long> seenSets = new HashSet<>();
        try {
            TdApi.StickerType[] types = new TdApi.StickerType[]{new TdApi.StickerTypeRegular(), new TdApi.StickerTypeCustomEmoji()};
            for (TdApi.StickerType tp : types) {
                try {
                    TdApi.StickerSets sets = (TdApi.StickerSets) callSync(new TdApi.GetInstalledStickerSets(tp), 6000);
                    if (sets != null && sets.sets != null) {
                        for (TdApi.StickerSetInfo info : sets.sets) {
                            if (info == null || !seenSets.add(info.id)) continue;
                            arr.put(buildStickerPackHeader(info));
                        }
                    }
                } catch (Exception ignored) {}
            }
            if (arr.length() < 4) {
                try {
                    TdApi.TrendingStickerSets tr = (TdApi.TrendingStickerSets) callSync(new TdApi.GetTrendingStickerSets(new TdApi.StickerTypeRegular(), 0, 15), 5000);
                    if (tr != null && tr.sets != null) {
                        for (TdApi.StickerSetInfo info : tr.sets) {
                            if (info == null || !seenSets.add(info.id)) continue;
                            arr.put(buildStickerPackHeader(info));
                        }
                    }
                } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {}
        return arr;
    }

    private static String normEmoji(String e) {
        return e == null ? "" : e.replace("\uFE0F", "").trim();
    }

    private static int classifyEmojiCategory(String emoji) {
        if (emoji == null || emoji.isEmpty()) return 5;
        int cp = emoji.codePointAt(0);
        if ((cp >= 0x1F600 && cp <= 0x1F64F) || (cp >= 0x1F910 && cp <= 0x1F92F) || (cp >= 0x1F970 && cp <= 0x1F97A) || cp == 0x263A || cp == 0x2639) return 0; // Смайлы
        if ((cp >= 0x1F440 && cp <= 0x1F4AA) || (cp >= 0x1F590 && cp <= 0x1F596) || (cp >= 0x1F645 && cp <= 0x1F64F) || (cp >= 0x1F90C && cp <= 0x1F91F) || cp == 0x270A || cp == 0x270B || cp == 0x270C || cp == 0x270D) return 1; // Жесты и люди
        if ((cp >= 0x2764 && cp <= 0x2764) || (cp >= 0x1F493 && cp <= 0x1F49F) || (cp >= 0x1F5A4 && cp <= 0x1F5A4) || cp == 0x2705 || cp == 0x274C || cp == 0x2757 || cp == 0x2753 || cp == 0x1F525 || cp == 0x2B50 || cp == 0x2728 || cp == 0x1F4AF) return 2; // Сердца и символы
        if ((cp >= 0x1F400 && cp <= 0x1F43F) || (cp >= 0x1F980 && cp <= 0x1F9AE) || (cp >= 0x1F330 && cp <= 0x1F344)) return 3; // Животные и природа
        if ((cp >= 0x1F345 && cp <= 0x1F37F) || (cp >= 0x1F950 && cp <= 0x1F96F) || (cp >= 0x1F9C0 && cp <= 0x1F9CB)) return 4; // Еда и напитки
        return 5; // Предметы и остальное
    }

    private JSONObject buildEmojiItemJson(TdApi.Sticker st) throws Exception {
        boolean isTgs = false;
        TdApi.File sf = null;
        if (st.thumbnail != null && st.thumbnail.file != null) {
            if (st.thumbnail.format instanceof TdApi.ThumbnailFormatTgs) {
                isTgs = true;
                sf = st.sticker;
            } else if (!(st.thumbnail.format instanceof TdApi.ThumbnailFormatWebm)) {
                sf = st.thumbnail.file;
            }
        }
        if (sf == null) {
            sf = st.sticker;
            if (st.format instanceof TdApi.StickerFormatTgs) isTgs = true;
        }
        String sThumb = "td_" + sf.id;
        String sUniq = (sf.remote != null && sf.remote.uniqueId != null && !sf.remote.uniqueId.isEmpty())
            ? sf.remote.uniqueId : String.valueOf(sf.id);
        long ceId = (st.fullType instanceof TdApi.StickerFullTypeCustomEmoji)
            ? ((TdApi.StickerFullTypeCustomEmoji) st.fullType).customEmojiId : 0L;
        String url = "/sticker_pack_thumb?id=" + sThumb + "&u=" + sUniq;
        if (st.emoji != null && !st.emoji.isEmpty()) {
            String mapVal = isTgs ? ("tgs:" + url) : url;
            tgEmojiThumbMap.put(normEmoji(st.emoji), mapVal);
            tgEmojiThumbMap.put(st.emoji, mapVal);
        }
        JSONObject it = new JSONObject();
        it.put("thumb", url);
        it.put("tgs", isTgs);
        it.put("emoji", st.emoji != null ? st.emoji : "");
        it.put("custom_emoji_id", ceId);
        return it;
    }

    public JSONObject getEmojiMap() {
        if (tgEmojiThumbMap.isEmpty()) {
            try { getEmojiPacks(); } catch (Exception ignored) {}
        }
        JSONObject out = new JSONObject();
        try {
            for (Map.Entry<String, String> e : tgEmojiThumbMap.entrySet()) {
                out.put(e.getKey(), e.getValue());
            }
        } catch (Exception ignored) {}
        return out;
    }

    public JSONObject getEmojiPacks() {
        JSONObject out = new JSONObject();
        JSONArray packs = new JSONArray();
        Set<Long> seen = new HashSet<>();
        try {
            try {
                TdApi.StickerSet animSet = (TdApi.StickerSet) callSync(new TdApi.SearchStickerSet("AnimatedEmojies", false), 5000);
                if (animSet != null && animSet.stickers != null && animSet.stickers.length > 0) {
                    seen.add(animSet.id);
                    String[] catTitles = {"Смайлы", "Жесты", "Символы", "Природа", "Еда", "Разное"};
                    JSONArray[] catItems = new JSONArray[6];
                    String[] catThumbs = new String[6];
                    for (int c = 0; c < 6; c++) { catItems[c] = new JSONArray(); catThumbs[c] = ""; }
                    for (TdApi.Sticker st : animSet.stickers) {
                        if (st == null || st.sticker == null) continue;
                        JSONObject it = buildEmojiItemJson(st);
                        int cat = classifyEmojiCategory(st.emoji);
                        catItems[cat].put(it);
                        if (catThumbs[cat].isEmpty() && !it.optBoolean("tgs", false)) {
                            catThumbs[cat] = it.optString("thumb", "");
                        }
                    }
                    for (int c = 0; c < 6; c++) {
                        if (catItems[c].length() == 0) continue;
                        JSONObject po = new JSONObject();
                        po.put("id", "std_" + c);
                        po.put("title", catTitles[c]);
                        po.put("thumb", catThumbs[c].isEmpty() ? catItems[c].optJSONObject(0).optString("thumb", "") : catThumbs[c]);
                        po.put("items", catItems[c]);
                        packs.put(po);
                    }
                }
            } catch (Exception ignored) {}

            try {
                TdApi.StickerSets inst = (TdApi.StickerSets) callSync(new TdApi.GetInstalledStickerSets(new TdApi.StickerTypeCustomEmoji()), 5000);
                if (inst != null && inst.sets != null) {
                    for (TdApi.StickerSetInfo info : inst.sets) {
                        if (info == null || !seen.add(info.id)) continue;
                        packs.put(buildEmojiPackHeader(info));
                    }
                }
            } catch (Exception ignored) {}

            try {
                TdApi.TrendingStickerSets tr = (TdApi.TrendingStickerSets) callSync(new TdApi.GetTrendingStickerSets(new TdApi.StickerTypeCustomEmoji(), 0, 20), 5000);
                if (tr != null && tr.sets != null) {
                    for (TdApi.StickerSetInfo info : tr.sets) {
                        if (info == null || !seen.add(info.id)) continue;
                        packs.put(buildEmojiPackHeader(info));
                    }
                }
            } catch (Exception ignored) {}

            out.put("packs", packs);
        } catch (Exception ignored) {}
        return out;
    }

    public JSONObject getEmojiPackItems(long setId) {
        JSONObject out = new JSONObject();
        try {
            TdApi.StickerSet full = (TdApi.StickerSet) callSync(new TdApi.GetStickerSet(setId), 6000);
            if (full != null) {
                return buildEmojiPackJson(full, true);
            }
        } catch (Exception ignored) {}
        return out;
    }

    private JSONObject buildEmojiPackHeader(TdApi.StickerSetInfo info) throws Exception {
        JSONObject po = new JSONObject();
        po.put("id", String.valueOf(info.id));
        po.put("title", info.title != null ? info.title : "Emoji");
        TdApi.File tf = (info.thumbnail != null && info.thumbnail.file != null && !(info.thumbnail.format instanceof TdApi.ThumbnailFormatTgs)) ? info.thumbnail.file : null;
        if (tf == null && info.covers != null && info.covers.length > 0 && info.covers[0] != null) {
            tf = (info.covers[0].thumbnail != null && info.covers[0].thumbnail.file != null && !(info.covers[0].thumbnail.format instanceof TdApi.ThumbnailFormatTgs))
                ? info.covers[0].thumbnail.file : info.covers[0].sticker;
        }
        String thumbId = tf != null ? ("td_" + tf.id) : "";
        String uniq = (tf != null && tf.remote != null && tf.remote.uniqueId != null) ? tf.remote.uniqueId : thumbId;
        po.put("thumb", thumbId.isEmpty() ? "" : ("/sticker_pack_thumb?id=" + thumbId + "&u=" + uniq));
        po.put("items", new JSONArray());
        return po;
    }

    private JSONObject buildEmojiPackJson(TdApi.StickerSet full, boolean includeItems) throws Exception {
        JSONObject po = new JSONObject();
        po.put("id", String.valueOf(full.id));
        po.put("title", full.title != null ? full.title : "Emoji");
        TdApi.File tf = (full.thumbnail != null && full.thumbnail.file != null && !(full.thumbnail.format instanceof TdApi.ThumbnailFormatTgs)) ? full.thumbnail.file : null;
        if (tf == null && full.stickers != null && full.stickers.length > 0 && full.stickers[0] != null) {
            tf = (full.stickers[0].thumbnail != null && full.stickers[0].thumbnail.file != null && !(full.stickers[0].thumbnail.format instanceof TdApi.ThumbnailFormatTgs))
                ? full.stickers[0].thumbnail.file : full.stickers[0].sticker;
        }
        String thumbId = tf != null ? ("td_" + tf.id) : "";
        String uniq = (tf != null && tf.remote != null && tf.remote.uniqueId != null) ? tf.remote.uniqueId : thumbId;
        po.put("thumb", thumbId.isEmpty() ? "" : ("/sticker_pack_thumb?id=" + thumbId + "&u=" + uniq));
        JSONArray items = new JSONArray();
        if (includeItems && full.stickers != null) {
            for (TdApi.Sticker st : full.stickers) {
                if (st == null || st.sticker == null) continue;
                items.put(buildEmojiItemJson(st));
            }
        }
        po.put("items", items);
        return po;
    }

    public JSONObject getStickerSetInfo(long setId) {
        JSONObject out = new JSONObject();
        try {
            TdApi.StickerSet set = (TdApi.StickerSet) callSync(new TdApi.GetStickerSet(setId), 8000);
            if (set != null) {
                out.put("id", String.valueOf(set.id));
                out.put("title", set.title != null ? set.title : "Стикерпак");
                out.put("is_installed", set.isInstalled);
                JSONArray stIds = new JSONArray();
                if (set.stickers != null) {
                    for (TdApi.Sticker st : set.stickers) {
                        if (st.sticker != null) {
                            TdApi.File tf = (st.thumbnail != null && st.thumbnail.file != null) ? st.thumbnail.file : st.sticker;
                            int thumbId = tf.id;
                            String docId = "td_" + st.sticker.id;
                            String u = (tf.remote != null && tf.remote.uniqueId != null && !tf.remote.uniqueId.isEmpty())
                                ? tf.remote.uniqueId : String.valueOf(tf.id);
                            stickerInputs.put(docId, new TdApi.InputFileId(st.sticker.id));
                            stIds.put("td_" + thumbId + "|" + docId + "|" + u);
                        }
                    }
                }
                out.put("stickers", stIds);
            }
        } catch (Exception ignored) {}
        return out;
    }

    public void toggleStickerSet(long setId, boolean install) {
        try {
            callSync(new TdApi.ChangeStickerSet(setId, install, false), 6000);
        } catch (Exception ignored) {}
    }

    public JSONArray getStickerPack(long setId) {
        JSONArray stIds = new JSONArray();
        try {
            TdApi.StickerSet set = (TdApi.StickerSet) callSync(new TdApi.GetStickerSet(setId), 8000);
            if (set != null && set.stickers != null) {
                for (TdApi.Sticker st : set.stickers) {
                    if (st.sticker != null) {
                        TdApi.File tf = (st.thumbnail != null && st.thumbnail.file != null) ? st.thumbnail.file : st.sticker;
                        int thumbId = tf.id;
                        String docId = "td_" + st.sticker.id;
                        String u = (tf.remote != null && tf.remote.uniqueId != null && !tf.remote.uniqueId.isEmpty())
                            ? tf.remote.uniqueId : String.valueOf(tf.id);
                        stickerInputs.put(docId, new TdApi.InputFileId(st.sticker.id));
                        stIds.put("td_" + thumbId + "|" + docId + "|" + u);
                    }
                }
            }
        } catch (Exception ignored) {}
        return stIds;
    }

    public void sendSticker(long chatId, String docId) {
        sendSticker(chatId, 0L, docId);
    }
    public void sendSticker(long chatId, long threadId, String docId) {
        try {
            TdApi.InputFile inf = stickerInputs.get(docId);
            if (inf == null && docId != null && docId.startsWith("td_")) {
                inf = new TdApi.InputFileId(Integer.parseInt(docId.substring(3)));
            }
            if (inf != null) {
                TdApi.InputMessageSticker content = new TdApi.InputMessageSticker(new TdApi.InputSticker(inf, null, 512, 512), "");
                callSync(new TdApi.SendMessage(chatId, makeTopic(threadId), null, null, null, content), 8000);
            }
        } catch (Exception ignored) {}
    }
}
