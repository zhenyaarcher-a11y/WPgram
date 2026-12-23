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
    public volatile String connectionStateName = "connecting";
    public interface ConnectionStateListener { void onConnectionStateChanged(String stateName); }
    private final CopyOnWriteArrayList<ConnectionStateListener> connListeners = new CopyOnWriteArrayList<>();
    public void addConnectionListener(ConnectionStateListener l) { if (l != null && !connListeners.contains(l)) connListeners.add(l); }
    public void removeConnectionListener(ConnectionStateListener l) { if (l != null) connListeners.remove(l); }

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

    public static synchronized TdLibEngine getIfCreated() {
        return instance;
    }

    public String getConnectionStatusText(boolean upper) {
        String s = "";
        if ("waiting_network".equals(connectionStateName)) {
            s = com.metrogram.app.util.Strings.getLive("waiting_network");
            if ("waiting_network".equals(s)) s = isEnglish ? "waiting for network..." : "ожидание сети...";
        } else if ("connecting_proxy".equals(connectionStateName)) {
            s = isEnglish ? "connecting to proxy..." : "подключение к прокси...";
        } else if ("connecting".equals(connectionStateName)) {
            s = com.metrogram.app.util.Strings.getLive("connecting");
            if ("connecting".equals(s)) s = isEnglish ? "connecting..." : "соединение...";
        } else if ("updating".equals(connectionStateName)) {
            s = com.metrogram.app.util.Strings.getLive("updating");
            if ("updating".equals(s)) s = isEnglish ? "updating..." : "обновление...";
        }
        if (s.isEmpty()) return "";
        return upper ? s.toUpperCase(Locale.getDefault()) : s;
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
            case TdApi.UpdateConnectionState.CONSTRUCTOR: {
                TdApi.ConnectionState cs = ((TdApi.UpdateConnectionState) obj).state;
                if (cs instanceof TdApi.ConnectionStateWaitingForNetwork) connectionStateName = "waiting_network";
                else if (cs instanceof TdApi.ConnectionStateConnectingToProxy) connectionStateName = "connecting_proxy";
                else if (cs instanceof TdApi.ConnectionStateConnecting) connectionStateName = "connecting";
                else if (cs instanceof TdApi.ConnectionStateUpdating) connectionStateName = "updating";
                else if (cs instanceof TdApi.ConnectionStateReady) connectionStateName = "ready";
                for (ConnectionStateListener l : connListeners) {
                    try { l.onConnectionStateChanged(connectionStateName); } catch (Exception ignored) {}
                }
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
                        if (!isChatMember(ch)) break;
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

    private static TdApi.ChatPosition getArchivePos(TdApi.Chat c) {
        if (c == null || c.positions == null) return null;
        for (TdApi.ChatPosition p : c.positions) {
            if (p != null && p.list instanceof TdApi.ChatListArchive) return p;
        }
        return null;
    }

    public JSONObject getArchiveJson() {
        JSONArray arr = new JSONArray();
        try {
            callSync(new TdApi.LoadChats(new TdApi.ChatListArchive(), 60), 2500);
        } catch (Exception ignored) {}
        List<TdApi.Chat> list = new ArrayList<>(chats.values());
        Collections.sort(list, (a, b) -> {
            TdApi.ChatPosition pa = getArchivePos(a);
            TdApi.ChatPosition pb = getArchivePos(b);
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
                TdApi.ChatPosition ap = getArchivePos(c);
                if (ap == null || ap.order == 0) continue;
                String ctype = "private";
                if (c.type instanceof TdApi.ChatTypeBasicGroup) ctype = "group";
                else if (c.type instanceof TdApi.ChatTypeSupergroup) {
                    TdApi.ChatTypeSupergroup st = (TdApi.ChatTypeSupergroup) c.type;
                    ctype = st.isChannel ? "channel" : "group";
                }
                JSONObject o = new JSONObject();
                o.put("cid", String.valueOf(c.id));
                o.put("title", c.title != null ? c.title : (isEnglish ? "Chat" : "Чат"));
                o.put("preview", extractHomePreview(c.lastMessage != null ? c.lastMessage.content : null));
                o.put("type", ctype);
                o.put("unread_count", c.unreadCount);
                o.put("mentions_count", c.unreadMentionCount);
                o.put("pinned", ap.isPinned);
                arr.put(o);
            } catch (Exception ignored) {}
        }
        JSONObject root = new JSONObject();
        try { root.put("chats", arr); } catch (Exception ignored) {}
        return root;
    }

    public void toggleArchiveChat(long chatId, boolean archive) {
        try {
            callSync(new TdApi.AddChatToList(chatId, archive ? new TdApi.ChatListArchive() : new TdApi.ChatListMain()), 5000);
        } catch (Exception ignored) {}
    }

    private final Map<Long, Boolean> channelDiscussionCache = new ConcurrentHashMap<>();
    private final Set<String> commentThreadKeys = ConcurrentHashMap.newKeySet();
    private final Map<String, TdApi.Message[]> commentRootCache = new ConcurrentHashMap<>();

    private boolean isChannelChat(long chatId) {
        TdApi.Chat ch = chats.get(chatId);
        return ch != null && ch.type instanceof TdApi.ChatTypeSupergroup && ((TdApi.ChatTypeSupergroup) ch.type).isChannel;
    }

    private boolean hasChannelDiscussion(long chatId) {
        Boolean cached = channelDiscussionCache.get(chatId);
        if (cached != null) return cached;
        TdApi.Chat ch = chats.get(chatId);
        if (ch != null && ch.type instanceof TdApi.ChatTypeSupergroup && ((TdApi.ChatTypeSupergroup) ch.type).isChannel) {
            long sgId = ((TdApi.ChatTypeSupergroup) ch.type).supergroupId;
            try {
                TdApi.SupergroupFullInfo sfi = (TdApi.SupergroupFullInfo) callSync(new TdApi.GetSupergroupFullInfo(sgId), 1500);
                boolean has = sfi != null && sfi.linkedChatId != 0;
                channelDiscussionCache.put(chatId, has);
                return has;
            } catch (Exception ignored) {}
        }
        return false;
    }

    private boolean isForumChat(long chatId) {
        TdApi.Chat ch = chats.get(chatId);
        if (ch == null) {
            try { ch = (TdApi.Chat) callSync(new TdApi.GetChat(chatId), 1500); if (ch != null) chats.put(ch.id, ch); } catch (Exception ignored) {}
        }
        if (ch != null && ch.type instanceof TdApi.ChatTypeSupergroup) {
            long sgId = ((TdApi.ChatTypeSupergroup) ch.type).supergroupId;
            TdApi.Supergroup sg = supergroups.get(sgId);
            if (sg == null) {
                try { sg = (TdApi.Supergroup) callSync(new TdApi.GetSupergroup(sgId), 1500); if (sg != null) supergroups.put(sgId, sg); } catch (Exception ignored) {}
            }
            return sg != null && sg.isForum;
        }
        if (ch != null && ch.type instanceof TdApi.ChatTypePrivate) {
            long uid = ((TdApi.ChatTypePrivate) ch.type).userId;
            TdApi.User u = users.get(uid);
            if (u == null) {
                try { u = (TdApi.User) callSync(new TdApi.GetUser(uid), 1500); } catch (Exception ignored) {}
            }
            if (u != null && u.type instanceof TdApi.UserTypeBot) {
                try {
                    Object hasT = u.type.getClass().getField("hasTopics").get(u.type);
                    return hasT instanceof Boolean && ((Boolean) hasT).booleanValue();
                } catch (Throwable ignored) {}
            }
        }
        return false;
    }

    public JSONObject getChatMediaPage(long chatId, long fromMsgId, int limit) {
        JSONObject out = new JSONObject();
        JSONArray items = new JSONArray();
        long nextFrom = 0L;
        try {
            if (chatId == 0) { if (myUserId == 0) getMyProfile(); if (myUserId > 0) chatId = myUserId; }
            if (limit <= 0) limit = 50;
            TdApi.FoundChatMessages res = (TdApi.FoundChatMessages) callSync(
                new TdApi.SearchChatMessages(chatId, null, "", null, fromMsgId, 0, limit, new TdApi.SearchMessagesFilterPhotoAndVideo()), 8000);
            if (res != null && res.messages != null) {
                nextFrom = res.nextFromMessageId;
                for (int i = res.messages.length - 1; i >= 0; i--) {
                    TdApi.Message m = res.messages[i];
                    if (m == null || m.content == null) continue;
                    if (fromMsgId > 0 && m.id >= fromMsgId) continue;
                    if (m.selfDestructType != null) continue;
                    String senderName = getSenderName(m.senderId);
                    String cap = "";
                    String url = "";
                    String thumb = "";
                    String kind = "photo";
                    if (m.content instanceof TdApi.MessagePhoto) {
                        TdApi.MessagePhoto mp = (TdApi.MessagePhoto) m.content;
                        if (mp.photo != null && mp.photo.sizes.length > 0) {
                            TdApi.File pf = mp.photo.sizes[mp.photo.sizes.length - 1].photo;
                            TdApi.File lf = files.get(pf.id);
                            if (lf != null) pf = lf;
                            url = "/photo?file_id=" + fileUrlParam(pf);
                            TdApi.File tf = mp.photo.sizes[0].photo;
                            TdApi.File ltf = files.get(tf.id);
                            if (ltf != null) tf = ltf;
                            thumb = "/photo?file_id=" + fileUrlParam(tf);
                            kind = "photo";
                        }
                        if (mp.caption != null && mp.caption.text != null) cap = mp.caption.text;
                    } else if (m.content instanceof TdApi.MessageVideo) {
                        TdApi.MessageVideo mv = (TdApi.MessageVideo) m.content;
                        if (mv.video != null && mv.video.video != null) {
                            TdApi.File vf = files.get(mv.video.video.id);
                            if (vf == null) vf = mv.video.video;
                            url = "/video?file_id=td_" + vf.id;
                            if (mv.video.thumbnail != null && mv.video.thumbnail.file != null) {
                                thumb = "/photo?file_id=" + fileUrlParam(mv.video.thumbnail.file);
                            }
                            kind = "video";
                        }
                        if (mv.caption != null && mv.caption.text != null) cap = mv.caption.text;
                    }
                    if (!url.isEmpty()) {
                        JSONObject it = new JSONObject();
                        it.put("msg_id", m.id);
                        it.put("url", url);
                        it.put("thumb", thumb);
                        it.put("kind", kind);
                        String rep = (senderName != null ? senderName : "") + ": " + cap;
                        if (rep.length() > 140) rep = rep.substring(0, 140);
                        it.put("reply_text", rep);
                        items.put(it);
                    }
                }
            }
            out.put("items", items);
            out.put("next_from_msg_id", nextFrom);
        } catch (Exception ignored) {}
        return out;
    }

    public JSONObject getCommentThread(long chatId, long msgId) {
        JSONObject out = new JSONObject();
        try {
            TdApi.MessageThreadInfo info = (TdApi.MessageThreadInfo) callSync(new TdApi.GetMessageThread(chatId, msgId), 8000);
            if (info != null && info.chatId != 0 && info.messageThreadId != 0) {
                String key = info.chatId + "_" + info.messageThreadId;
                commentThreadKeys.add(key);
                if (info.messages != null && info.messages.length > 0) {
                    commentRootCache.put(key, info.messages);
                }
                client.send(new TdApi.OpenChat(info.chatId), null);
                out.put("ok", true);
                out.put("chat_id", String.valueOf(info.chatId));
                out.put("thread_id", String.valueOf(info.messageThreadId));
                return out;
            }
        } catch (Exception ignored) {}
        try { out.put("ok", false); } catch (Exception ignored) {}
        return out;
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
            root.put("conn_state", connectionStateName);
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

    private TdApi.MessageTopic makeTopic(long chatId, long threadId) {
        if (threadId == 0) return null;
        if (commentThreadKeys.contains(chatId + "_" + threadId) || !isForumChat(chatId)) {
            return new TdApi.MessageTopicThread(threadId);
        }
        return makeTopic(threadId);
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
        return getMessages(chatId, threadId, fromMessageId, limit, false);
    }

    public JSONArray getMessages(long chatId, long threadId, long fromMessageId, int limit, boolean forceCommentThread) {
        JSONArray out = new JSONArray();
        try {
            boolean isComment = forceCommentThread || (threadId != 0 && commentThreadKeys.contains(chatId + "_" + threadId));
            if (isComment) {
                if (threadId <= 0) return out;
                commentThreadKeys.add(chatId + "_" + threadId);
            }
            if (fromMessageId == 0) {
                if (chats.get(chatId) == null) {
                    try {
                        TdApi.Chat ch = (TdApi.Chat) callSync(new TdApi.GetChat(chatId), 1500);
                        if (ch != null) chats.put(ch.id, ch);
                    } catch (Exception ignored) {}
                }
                client.send(new TdApi.OpenChat(chatId), null);
            }
            TdApi.Message[] msgArr = null;
            if (isComment || (threadId != 0 && !isForumChat(chatId))) {
                TdApi.Messages res = null;
                try {
                    res = (TdApi.Messages) callSync(
                        new TdApi.GetMessageThreadHistory(chatId, threadId, fromMessageId, 0, limit), 10000);
                } catch (Exception ignored) {}
                if (fromMessageId == 0 && (res == null || res.messages == null || res.messages.length == 0)) {
                    Thread.sleep(350);
                    try {
                        res = (TdApi.Messages) callSync(
                            new TdApi.GetMessageThreadHistory(chatId, threadId, 0, 0, limit), 10000);
                    } catch (Exception ignored) {}
                }
                if (res != null) msgArr = res.messages;
                if (isComment && fromMessageId == 0) {
                    TdApi.Message[] roots = commentRootCache.get(chatId + "_" + threadId);
                    if (roots != null && roots.length > 0) {
                        List<TdApi.Message> combined = new ArrayList<>();
                        Set<Long> seenRoot = new HashSet<>();
                        if (msgArr != null) {
                            for (TdApi.Message m : msgArr) {
                                if (m != null && seenRoot.add(m.id)) combined.add(m);
                            }
                        }
                        for (TdApi.Message rm : roots) {
                            if (rm != null && seenRoot.add(rm.id)) combined.add(rm);
                        }
                        Collections.sort(combined, (a, b) -> Long.compare(b.id, a.id));
                        msgArr = combined.toArray(new TdApi.Message[0]);
                    }
                }
            } else if (threadId != 0) {
                TdApi.Messages fres = (TdApi.Messages) callSync(
                    new TdApi.GetForumTopicHistory(chatId, (int) threadId, fromMessageId, 0, limit), 10000);
                if (fromMessageId == 0 && (fres == null || fres.messages == null || fres.messages.length == 0)) {
                    Thread.sleep(250);
                    fres = (TdApi.Messages) callSync(
                        new TdApi.GetForumTopicHistory(chatId, (int) threadId, 0, 0, limit), 10000);
                }
                if (fres != null) msgArr = fres.messages;
            } else {
                List<TdApi.Message> collected = new ArrayList<>();
                Set<Long> seen = new HashSet<>();
                long curFrom = fromMessageId;
                int emptyTries = 0;
                for (int pass = 0; pass < 5 && collected.size() < limit; pass++) {
                    int need = Math.max(10, limit - collected.size());
                    TdApi.Messages res = (TdApi.Messages) callSync(new TdApi.GetChatHistory(chatId, curFrom, 0, need, false), 10000);
                    if (res == null || res.messages == null || res.messages.length == 0) {
                        if (emptyTries == 0) {
                            emptyTries++;
                            Thread.sleep(250);
                            continue;
                        }
                        break;
                    }
                    int addedInPass = 0;
                    long minIdInPass = Long.MAX_VALUE;
                    for (TdApi.Message mm : res.messages) {
                        if (mm == null) continue;
                        if (mm.id < minIdInPass) minIdInPass = mm.id;
                        if (fromMessageId > 0 && mm.id >= fromMessageId) continue;
                        if (seen.add(mm.id)) {
                            collected.add(mm);
                            addedInPass++;
                        }
                    }
                    if (minIdInPass <= 1 || minIdInPass == Long.MAX_VALUE) break;
                    if (addedInPass == 0 && res.messages.length == 1 && res.messages[0].id == curFrom) break;
                    curFrom = minIdInPass;
                }
                msgArr = collected.toArray(new TdApi.Message[0]);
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
            String connTxt = getConnectionStatusText(false);
            if (!connTxt.isEmpty()) return connTxt;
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
                if (u.type instanceof TdApi.UserTypeBot) return com.metrogram.app.util.Strings.getLive("bot_word");
                if (u.status instanceof TdApi.UserStatusOnline) return com.metrogram.app.util.Strings.getLive("online_word").toLowerCase(Locale.getDefault());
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

    private boolean isChatMember(TdApi.Chat c) {
        if (c == null) return false;
        if (c.type instanceof TdApi.ChatTypePrivate || c.type instanceof TdApi.ChatTypeSecret) return true;
        if (c.type instanceof TdApi.ChatTypeSupergroup) {
            long sgId = ((TdApi.ChatTypeSupergroup) c.type).supergroupId;
            TdApi.Supergroup sg = supergroups.get(sgId);
            if (sg == null) {
                try { sg = (TdApi.Supergroup) callSync(new TdApi.GetSupergroup(sgId), 1200); } catch (Exception ignored) {}
            }
            if (sg == null) return false;
            if (sg.status instanceof TdApi.ChatMemberStatusRestricted) {
                return ((TdApi.ChatMemberStatusRestricted) sg.status).isMember;
            }
            return !(sg.status instanceof TdApi.ChatMemberStatusLeft || sg.status instanceof TdApi.ChatMemberStatusBanned);
        }
        if (c.type instanceof TdApi.ChatTypeBasicGroup) {
            long bgId = ((TdApi.ChatTypeBasicGroup) c.type).basicGroupId;
            TdApi.BasicGroup bg = basicGroups.get(bgId);
            if (bg == null) {
                try { bg = (TdApi.BasicGroup) callSync(new TdApi.GetBasicGroup(bgId), 1200); } catch (Exception ignored) {}
            }
            if (bg == null) return false;
            if (bg.status instanceof TdApi.ChatMemberStatusRestricted) {
                return ((TdApi.ChatMemberStatusRestricted) bg.status).isMember;
            }
            return !(bg.status instanceof TdApi.ChatMemberStatusLeft || bg.status instanceof TdApi.ChatMemberStatusBanned);
        }
        return false;
    }

    public JSONObject joinChat(long chatId) {
        JSONObject out = new JSONObject();
        try {
            TdApi.Object res = callSync(new TdApi.JoinChat(chatId), 8000);
            if (res instanceof TdApi.Error) {
                out.put("ok", false);
                out.put("error", ((TdApi.Error) res).message);
            } else {
                out.put("ok", true);
                try {
                    TdApi.Chat ch = (TdApi.Chat) callSync(new TdApi.GetChat(chatId), 3000);
                    if (ch != null) chats.put(ch.id, ch);
                } catch (Exception ignored) {}
            }
        } catch (Exception ex) {
            try { out.put("ok", false); out.put("error", ex.getMessage()); } catch (Exception ignored) {}
        }
        return out;
    }

    public JSONObject getChatMeta(long chatId) {
        JSONObject out = new JSONObject();
        try {
            TdApi.Chat c = chats.get(chatId);
            if (c == null) {
                try {
                    c = (TdApi.Chat) callSync(new TdApi.GetChat(chatId), 2000);
                    if (c != null) chats.put(c.id, c);
                } catch (Exception ignored) {}
            }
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
            out.put("is_member", isChatMember(c));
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
                    if (t.isEmpty()) t = isEnglish ? "Pinned message" : "Закреплённое сообщение";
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

    private final Map<Long, Map<Long, TdApi.ChatAdministrator>> chatAdminsCache = new ConcurrentHashMap<>();
    private final Map<Long, Long> chatAdminsCacheTime = new ConcurrentHashMap<>();

    private Map<Long, TdApi.ChatAdministrator> getChatAdminsMap(long chatId) {
        TdApi.Chat ch = chats.get(chatId);
        if (ch == null) return Collections.emptyMap();
        if (ch.type instanceof TdApi.ChatTypeSupergroup) {
            if (((TdApi.ChatTypeSupergroup) ch.type).isChannel) return Collections.emptyMap();
        } else if (!(ch.type instanceof TdApi.ChatTypeBasicGroup)) {
            return Collections.emptyMap();
        }
        Long ts = chatAdminsCacheTime.get(chatId);
        Map<Long, TdApi.ChatAdministrator> cached = chatAdminsCache.get(chatId);
        long now = System.currentTimeMillis();
        if (cached != null && ts != null && (now - ts) < 120_000L) {
            return cached;
        }
        try {
            TdApi.ChatAdministrators res = (TdApi.ChatAdministrators) callSync(new TdApi.GetChatAdministrators(chatId), 1500);
            if (res != null && res.administrators != null) {
                Map<Long, TdApi.ChatAdministrator> map = new ConcurrentHashMap<>();
                for (TdApi.ChatAdministrator adm : res.administrators) {
                    if (adm != null) map.put(adm.userId, adm);
                }
                chatAdminsCache.put(chatId, map);
                chatAdminsCacheTime.put(chatId, now);
                return map;
            }
        } catch (Exception ignored) {}
        return cached != null ? cached : Collections.emptyMap();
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
            String senderName = isEnglish ? "Member" : "Участник";
            String uid = "";
            String senderRole = "";
            String senderTitle = "";
            if (m.senderId instanceof TdApi.MessageSenderUser) {
                long u = ((TdApi.MessageSenderUser) m.senderId).userId;
                uid = String.valueOf(u);
                TdApi.User uo = users.get(u);
                if (uo != null) senderName = (uo.firstName + " " + uo.lastName).trim();
                TdApi.ChatAdministrator adm = getChatAdminsMap(m.chatId).get(u);
                if (adm != null) {
                    senderRole = adm.isOwner ? "owner" : "admin";
                    if (adm.customTitle != null) senderTitle = adm.customTitle.trim();
                }
            } else if (m.senderId instanceof TdApi.MessageSenderChat) {
                long sc = ((TdApi.MessageSenderChat) m.senderId).chatId;
                uid = String.valueOf(sc);
                TdApi.Chat co = chats.get(sc);
                if (co != null) senderName = co.title;
            }
            o.put("sender", senderName);
            o.put("user_id", uid);
            if (!senderRole.isEmpty()) o.put("sender_role", senderRole);
            if (!senderTitle.isEmpty()) o.put("sender_title", senderTitle);
            boolean isSvc = isServiceContent(m.content);
            String txt = isSvc ? formatServiceText(m, senderName, byId) : extractContentText(m.content);
            if (isSvc) {
                o.put("is_service", true);
                if (m.content instanceof TdApi.MessagePinMessage) {
                    o.put("pin_msg_id", ((TdApi.MessagePinMessage) m.content).messageId);
                }
            }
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
                    if (mp.hasSpoiler) o.put("has_spoiler", true);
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
                    if (mv.hasSpoiler) o.put("has_spoiler", true);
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
                    if (ma.hasSpoiler) o.put("has_spoiler", true);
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
                    if (md.document.minithumbnail != null && md.document.minithumbnail.data != null && md.document.minithumbnail.data.length > 0) {
                        o.put("mini_thumb", android.util.Base64.encodeToString(md.document.minithumbnail.data, android.util.Base64.NO_WRAP));
                    }
                    if (md.document.thumbnail != null && md.document.thumbnail.file != null) {
                        TdApi.File tf = files.get(md.document.thumbnail.file.id);
                        if (tf == null) tf = md.document.thumbnail.file;
                        o.put("file_thumb_url", "/photo?file_id=" + fileUrlParam(tf));
                    } else if (md.document.mimeType != null && md.document.mimeType.startsWith("image/") && dSz > 0 && dSz <= 15L * 1024L * 1024L) {
                        o.put("file_thumb_url", "/photo?file_id=" + fileUrlParam(df));
                    }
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
                    fwdFrom = ch != null ? ch.title : (isEnglish ? "Channel" : "Канал");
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
                if (rText.isEmpty()) rText = isEnglish ? "Message" : "Сообщение";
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
            if (isChannelChat(m.chatId) && (hasChannelDiscussion(m.chatId) || (m.interactionInfo != null && m.interactionInfo.replyInfo != null))) {
                int rCnt = (m.interactionInfo != null && m.interactionInfo.replyInfo != null) ? m.interactionInfo.replyInfo.replyCount : 0;
                o.put("has_comments", true);
                o.put("reply_count", rCnt);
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

    private static String maskSpoilersPlain(TdApi.FormattedText ft) {
        if (ft == null || ft.text == null) return "";
        if (ft.entities == null || ft.entities.length == 0) return ft.text;
        char[] chars = ft.text.toCharArray();
        boolean changed = false;
        for (TdApi.TextEntity e : ft.entities) {
            if (e != null && e.type instanceof TdApi.TextEntityTypeSpoiler) {
                int s = Math.max(0, e.offset);
                int end = Math.min(chars.length, e.offset + e.length);
                for (int i = s; i < end; i++) {
                    if (!Character.isWhitespace(chars[i])) {
                        chars[i] = '\u2592';
                        changed = true;
                    }
                }
            }
        }
        return changed ? new String(chars) : ft.text;
    }

    private String extractReplyPreview(TdApi.MessageContent c) {
        if (c == null) return isEnglish ? "Message" : "Сообщение";
        if (c instanceof TdApi.MessageText) {
            return maskSpoilersPlain(((TdApi.MessageText) c).text);
        }
        if (c instanceof TdApi.MessagePhoto) {
            TdApi.MessagePhoto mp = (TdApi.MessagePhoto) c;
            String cap = maskSpoilersPlain(mp.caption);
            String lbl = mp.hasSpoiler ? (isEnglish ? "Photo (spoiler)" : "Фото (спойлер)") : (isEnglish ? "Photo" : "Фото");
            return cap.isEmpty() ? lbl : (lbl + ": " + cap);
        }
        if (c instanceof TdApi.MessageVideo) {
            TdApi.MessageVideo mv = (TdApi.MessageVideo) c;
            String cap = maskSpoilersPlain(mv.caption);
            String lbl = mv.hasSpoiler ? (isEnglish ? "Video (spoiler)" : "Видео (спойлер)") : (isEnglish ? "Video" : "Видео");
            return cap.isEmpty() ? lbl : (lbl + ": " + cap);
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
            TdApi.MessageAnimation ma = (TdApi.MessageAnimation) c;
            String cap = maskSpoilersPlain(ma.caption);
            String lbl = ma.hasSpoiler ? (isEnglish ? "GIF (spoiler)" : "GIF (спойлер)") : "GIF";
            return cap.isEmpty() ? lbl : (lbl + ": " + cap);
        }
        return extractContentText(c);
    }

    private String extractHomePreview(TdApi.MessageContent c) {
        if (c == null) return "";
        if (c instanceof TdApi.MessageText) {
            return maskSpoilersPlain(((TdApi.MessageText) c).text);
        }
        if (c instanceof TdApi.MessagePhoto) {
            TdApi.MessagePhoto mp = (TdApi.MessagePhoto) c;
            String cap = maskSpoilersPlain(mp.caption);
            String lbl = mp.hasSpoiler ? (isEnglish ? "Photo (spoiler)" : "Фото (спойлер)") : (isEnglish ? "Photo" : "Фото");
            return cap.isEmpty() ? lbl : (lbl + ": " + cap);
        }
        if (c instanceof TdApi.MessageVideo) {
            TdApi.MessageVideo mv = (TdApi.MessageVideo) c;
            String cap = maskSpoilersPlain(mv.caption);
            String lbl = mv.hasSpoiler ? (isEnglish ? "Video (spoiler)" : "Видео (спойлер)") : (isEnglish ? "Video" : "Видео");
            return cap.isEmpty() ? lbl : (lbl + ": " + cap);
        }
        if (c instanceof TdApi.MessageVideoNote) return isEnglish ? "Video message" : "Видеосообщение";
        if (c instanceof TdApi.MessageSticker) {
            return isEnglish ? "Sticker" : "Стикер";
        }
        if (c instanceof TdApi.MessageVoiceNote) return isEnglish ? "Voice message" : "Голосовое сообщение";
        if (c instanceof TdApi.MessageAudio) {
            String t = ((TdApi.MessageAudio) c).audio.title;
            return t.isEmpty() ? (isEnglish ? "Audio" : "Аудио") : ((isEnglish ? "Audio: " : "Аудио: ") + t);
        }
        if (c instanceof TdApi.MessageAnimation) {
            TdApi.MessageAnimation ma = (TdApi.MessageAnimation) c;
            String cap = maskSpoilersPlain(ma.caption);
            String lbl = ma.hasSpoiler ? (isEnglish ? "GIF (spoiler)" : "GIF (спойлер)") : "GIF";
            return cap.isEmpty() ? lbl : (lbl + ": " + cap);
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
        if (c instanceof TdApi.MessagePinMessage) return isEnglish ? "Pinned a message" : "Закреплено сообщение";
        if (c instanceof TdApi.MessageCall) return isEnglish ? "Call" : "Звонок";
        if (c instanceof TdApi.MessageChatAddMembers) return isEnglish ? "Joined the group" : "Участник добавлен";
        if (c instanceof TdApi.MessageChatDeleteMember) return isEnglish ? "Left the group" : "Участник вышел";
        if (c instanceof TdApi.MessageChatJoinByLink) return isEnglish ? "Joined via invite link" : "Присоединился по ссылке";
        if (c instanceof TdApi.MessageChatJoinByRequest) return isEnglish ? "Was accepted to the group" : "Принят в группу";
        if (c instanceof TdApi.MessageChatChangeTitle) return (isEnglish ? "Group name changed to " : "Название изменено на ") + ((TdApi.MessageChatChangeTitle) c).title;
        if (c instanceof TdApi.MessageChatChangePhoto) return isEnglish ? "Group photo changed" : "Фото чата обновлено";
        if (c instanceof TdApi.MessageChatDeletePhoto) return isEnglish ? "Group photo removed" : "Фото чата удалено";
        if (c instanceof TdApi.MessageBasicGroupChatCreate) return (isEnglish ? "Group created: " : "Создана группа: ") + ((TdApi.MessageBasicGroupChatCreate) c).title;
        if (c instanceof TdApi.MessageSupergroupChatCreate) return (isEnglish ? "Group created: " : "Создана группа: ") + ((TdApi.MessageSupergroupChatCreate) c).title;
        if (c instanceof TdApi.MessageForumTopicCreated) return (isEnglish ? "Topic created: " : "Создана тема: ") + ((TdApi.MessageForumTopicCreated) c).name;
        if (c instanceof TdApi.MessageForumTopicIsClosedToggled) {
            return ((TdApi.MessageForumTopicIsClosedToggled) c).isClosed
                ? (isEnglish ? "Topic closed" : "Тема закрыта")
                : (isEnglish ? "Topic reopened" : "Тема открыта");
        }
        if (c instanceof TdApi.MessageVideoChatStarted) return isEnglish ? "Video chat started" : "Видеочат начался";
        if (c instanceof TdApi.MessageVideoChatEnded) return isEnglish ? "Video chat ended" : "Видеочат завершился";
        if (c instanceof TdApi.MessageChatSetMessageAutoDeleteTime) {
            int sec = ((TdApi.MessageChatSetMessageAutoDeleteTime) c).messageAutoDeleteTime;
            return sec <= 0
                ? (isEnglish ? "Auto-delete disabled" : "Автоудаление отключено")
                : (isEnglish ? "Auto-delete timer updated" : "Таймер автоудаления обновлён");
        }
        if (c instanceof TdApi.MessageScreenshotTaken) return isEnglish ? "Took a screenshot" : "Сделан скриншот";
        if (c instanceof TdApi.MessageUnsupported) {
            return isEnglish ? "[Unsupported message — update TDLib]" : "[Неподдерживаемое сообщение — обновите TDLib]";
        }
        String richTxt = extractRichFallbackText(c);
        if (!richTxt.isEmpty()) return richTxt;
        return isEnglish ? "[Message]" : "[Сообщение]";
    }

    private boolean isServiceContent(TdApi.MessageContent c) {
        return c instanceof TdApi.MessagePinMessage
            || c instanceof TdApi.MessageChatAddMembers
            || c instanceof TdApi.MessageChatDeleteMember
            || c instanceof TdApi.MessageChatJoinByLink
            || c instanceof TdApi.MessageChatJoinByRequest
            || c instanceof TdApi.MessageChatChangeTitle
            || c instanceof TdApi.MessageChatChangePhoto
            || c instanceof TdApi.MessageChatDeletePhoto
            || c instanceof TdApi.MessageBasicGroupChatCreate
            || c instanceof TdApi.MessageSupergroupChatCreate
            || c instanceof TdApi.MessageChatUpgradeTo
            || c instanceof TdApi.MessageChatUpgradeFrom
            || c instanceof TdApi.MessageForumTopicCreated
            || c instanceof TdApi.MessageForumTopicIsClosedToggled
            || c instanceof TdApi.MessageVideoChatStarted
            || c instanceof TdApi.MessageVideoChatEnded
            || c instanceof TdApi.MessageChatSetMessageAutoDeleteTime
            || c instanceof TdApi.MessageScreenshotTaken;
    }

    private String getUserDisplayName(long uid) {
        if (uid <= 0) return "";
        return getSenderName(new TdApi.MessageSenderUser(uid));
    }

    private String formatServiceText(TdApi.Message m, String actorName, Map<Long, TdApi.Message> byId) {
        TdApi.MessageContent c = m.content;
        String actor = (actorName != null && !actorName.isEmpty()) ? actorName : (isEnglish ? "Someone" : "Кто-то");
        long senderUid = (m.senderId instanceof TdApi.MessageSenderUser) ? ((TdApi.MessageSenderUser) m.senderId).userId : 0L;

        if (c instanceof TdApi.MessagePinMessage) {
            long pid = ((TdApi.MessagePinMessage) c).messageId;
            TdApi.Message pm = (byId != null && byId.containsKey(pid)) ? byId.get(pid) : msgCache.get(pid);
            if (pm == null && pid > 0) {
                try { pm = (TdApi.Message) callSync(new TdApi.GetMessage(m.chatId, pid), 1000); } catch (Exception ignored) {}
            }
            String prev = pm != null ? extractReplyPreview(pm.content) : "";
            if (prev.length() > 40) prev = prev.substring(0, 40) + "...";
            if (!prev.isEmpty()) {
                return isEnglish ? (actor + " pinned «" + prev + "»") : (actor + " закрепил(а) «" + prev + "»");
            }
            return isEnglish ? (actor + " pinned a message") : (actor + " закрепил(а) сообщение");
        }
        if (c instanceof TdApi.MessageChatJoinByLink) {
            return isEnglish ? (actor + " joined the group via invite link") : (actor + " присоединился(ась) по ссылке");
        }
        if (c instanceof TdApi.MessageChatJoinByRequest) {
            return isEnglish ? (actor + " was accepted to the group") : (actor + " принят(а) в группу");
        }
        if (c instanceof TdApi.MessageChatAddMembers) {
            long[] ids = ((TdApi.MessageChatAddMembers) c).memberUserIds;
            if (ids == null || ids.length == 0) {
                return isEnglish ? (actor + " joined the group") : (actor + " вступил(а) в группу");
            }
            if (ids.length == 1 && ids[0] == senderUid) {
                return isEnglish ? (actor + " joined the group") : (actor + " вступил(а) в группу");
            }
            StringBuilder names = new StringBuilder();
            for (int i = 0; i < ids.length; i++) {
                String n = getUserDisplayName(ids[i]);
                if (n.isEmpty()) continue;
                if (names.length() > 0) names.append(", ");
                names.append(n);
                if (i >= 3 && ids.length > 4) {
                    names.append(isEnglish ? (" and " + (ids.length - i - 1) + " more") : (" и ещё " + (ids.length - i - 1)));
                    break;
                }
            }
            String target = names.length() > 0 ? names.toString() : (isEnglish ? "member" : "участника");
            return isEnglish ? (actor + " added " + target) : (actor + " добавил(а) " + target);
        }
        if (c instanceof TdApi.MessageChatDeleteMember) {
            long uid = ((TdApi.MessageChatDeleteMember) c).userId;
            if (uid == senderUid || uid == 0) {
                return isEnglish ? (actor + " left the group") : (actor + " покинул(а) группу");
            }
            String target = getUserDisplayName(uid);
            if (target.isEmpty()) target = isEnglish ? "member" : "участника";
            return isEnglish ? (actor + " removed " + target) : (actor + " удалил(а) " + target);
        }
        if (c instanceof TdApi.MessageChatChangeTitle) {
            String t = ((TdApi.MessageChatChangeTitle) c).title;
            return isEnglish ? (actor + " changed the group name to «" + t + "»") : (actor + " изменил(а) название на «" + t + "»");
        }
        if (c instanceof TdApi.MessageChatChangePhoto) {
            return isEnglish ? (actor + " changed the group photo") : (actor + " обновил(а) фото чата");
        }
        if (c instanceof TdApi.MessageChatDeletePhoto) {
            return isEnglish ? (actor + " removed the group photo") : (actor + " удалил(а) фото чата");
        }
        if (c instanceof TdApi.MessageBasicGroupChatCreate) {
            String t = ((TdApi.MessageBasicGroupChatCreate) c).title;
            return isEnglish ? (actor + " created the group «" + t + "»") : (actor + " создал(а) группу «" + t + "»");
        }
        if (c instanceof TdApi.MessageSupergroupChatCreate) {
            String t = ((TdApi.MessageSupergroupChatCreate) c).title;
            return isEnglish ? (actor + " created the group «" + t + "»") : (actor + " создал(а) группу «" + t + "»");
        }
        if (c instanceof TdApi.MessageForumTopicCreated) {
            String t = ((TdApi.MessageForumTopicCreated) c).name;
            return isEnglish ? (actor + " created topic «" + t + "»") : (actor + " создал(а) тему «" + t + "»");
        }
        if (c instanceof TdApi.MessageForumTopicIsClosedToggled) {
            boolean closed = ((TdApi.MessageForumTopicIsClosedToggled) c).isClosed;
            return closed
                ? (isEnglish ? (actor + " closed the topic") : (actor + " закрыл(а) тему"))
                : (isEnglish ? (actor + " reopened the topic") : (actor + " открыл(а) тему"));
        }
        if (c instanceof TdApi.MessageVideoChatStarted) {
            return isEnglish ? (actor + " started a video chat") : (actor + " начал(а) видеочат");
        }
        if (c instanceof TdApi.MessageVideoChatEnded) {
            return isEnglish ? "Video chat ended" : "Видеочат завершился";
        }
        if (c instanceof TdApi.MessageChatSetMessageAutoDeleteTime) {
            int sec = ((TdApi.MessageChatSetMessageAutoDeleteTime) c).messageAutoDeleteTime;
            if (sec <= 0) return isEnglish ? (actor + " disabled auto-delete") : (actor + " отключил(а) автоудаление");
            return isEnglish ? (actor + " set auto-delete timer") : (actor + " настроил(а) таймер автоудаления");
        }
        if (c instanceof TdApi.MessageScreenshotTaken) {
            return isEnglish ? (actor + " took a screenshot") : (actor + " сделал(а) скриншот");
        }
        return extractContentText(c);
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
            callSync(new TdApi.SendMessageAlbum(chatId, makeTopic(chatId, threadId), replyTo, null, arr), 15000);
        } catch (Exception ex) {
            for (TdApi.InputMessageContent item : arr) {
                try {
                    callSync(new TdApi.SendMessage(chatId, makeTopic(chatId, threadId), replyTo, null, null, item), 10000);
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
                callSync(new TdApi.SendMessage(chatId, makeTopic(chatId, threadId), i == 0 ? replyTo : null, null, null, content), 10000);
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
        sendMedia(chatId, threadId, file, kind, durationSec, replyToMsgId, null);
    }

    public void sendMedia(long chatId, long threadId, File file, String kind, int durationSec, long replyToMsgId, String origFileName) throws Exception {
        File actualFile = file;
        if ("file".equals(kind) && origFileName != null && !origFileName.trim().isEmpty()) {
            String safeName = new File(origFileName.trim()).getName().replaceAll("[\\\\/:*?\"<>|]", "_");
            if (!safeName.isEmpty() && !safeName.equals(file.getName())) {
                File namedDir = new File(file.getParentFile(), "up_" + System.currentTimeMillis());
                if (namedDir.exists() || namedDir.mkdirs()) {
                    File renamed = new File(namedDir, safeName);
                    if (file.renameTo(renamed)) {
                        actualFile = renamed;
                    }
                }
            }
        }
        TdApi.InputFileLocal inf = new TdApi.InputFileLocal(actualFile.getAbsolutePath());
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
        callSync(new TdApi.SendMessage(chatId, makeTopic(chatId, threadId), replyTo, null, null, content), 10000);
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
            callSync(new TdApi.SendInlineQueryResultMessage(chatId, makeTopic(chatId, threadId), null, null, queryId, resultId, false), 8000);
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
            callSync(new TdApi.SendMessage(chatId, makeTopic(chatId, threadId), rep, null, null, content), 8000);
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
        callSync(new TdApi.SendMessage(chatId, makeTopic(chatId, threadId), rep, null, null, content), 8000);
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
            TdApi.File f = (TdApi.File) callSync(new TdApi.DownloadFile(fileId, 16, 0, 0, false), 5000);
            if (f == null) {
                f = (TdApi.File) callSync(new TdApi.GetFile(fileId), 3000);
            }
            if (checkUnique && f != null && f.remote != null && f.remote.uniqueId != null
                    && !f.remote.uniqueId.isEmpty() && !expectedUniqueId.equals(f.remote.uniqueId)) {
                return null;
            }
            long startMs = System.currentTimeMillis();
            long lastProgressMs = startMs;
            long lastBytes = (f != null && f.local != null) ? f.local.downloadedSize : 0L;
            long maxTotalMs = 600_000L; // up to 10 min for large files
            long maxStallMs = 90_000L;  // abort if stalled for 90s
            while (f != null && f.local != null && !f.local.isDownloadingCompleted) {
                long now = System.currentTimeMillis();
                if (now - startMs > maxTotalMs || now - lastProgressMs > maxStallMs) {
                    break;
                }
                Thread.sleep(200);
                TdApi.File upd = files.get(fileId);
                if (upd == null || upd.local == null || !upd.local.isDownloadingCompleted) {
                    upd = (TdApi.File) callSync(new TdApi.GetFile(fileId), 3000);
                }
                if (upd != null) {
                    f = upd;
                    if (f.local != null && f.local.downloadedSize > lastBytes) {
                        lastBytes = f.local.downloadedSize;
                        lastProgressMs = System.currentTimeMillis();
                    }
                }
            }
            if (checkUnique && f != null && f.remote != null && f.remote.uniqueId != null
                    && !f.remote.uniqueId.isEmpty() && !expectedUniqueId.equals(f.remote.uniqueId)) {
                return null;
            }
            if (f != null && f.local != null && f.local.path != null && !f.local.path.isEmpty()) {
                File lf = new File(f.local.path);
                boolean complete = f.local.isDownloadingCompleted || (f.remote != null && f.remote.isUploadingActive);
                if (complete && lf.exists() && lf.length() > 0) {
                    return lf;
                }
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

    private String chatTypeString(TdApi.Chat ch) {
        if (ch == null) return "private";
        if (ch.type instanceof TdApi.ChatTypeBasicGroup) return "group";
        if (ch.type instanceof TdApi.ChatTypeSupergroup) {
            return ((TdApi.ChatTypeSupergroup) ch.type).isChannel ? "channel" : "supergroup";
        }
        return "private";
    }

    public JSONObject resolveLink(String rawUrl) {
        JSONObject out = new JSONObject();
        if (rawUrl == null || rawUrl.trim().isEmpty()) return out;
        if (!"ready".equals(authStateName)) {
            try { out.put("not_ready", true); } catch (Exception ignored) {}
            return out;
        }
        String u = rawUrl.trim();
        if (!u.startsWith("tg:") && !u.contains("://")) u = "https://" + u;
        try {
            android.net.Uri uri = android.net.Uri.parse(u);
            String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.US) : "";
            String host = uri.getHost() != null ? uri.getHost().toLowerCase(Locale.US) : "";
            if ("tg".equals(scheme) && host.isEmpty()) {
                String ssp = uri.getSchemeSpecificPart();
                if (ssp != null && !ssp.isEmpty()) {
                    uri = android.net.Uri.parse("tg://" + ssp.replaceFirst("^/+", ""));
                    host = uri.getHost() != null ? uri.getHost().toLowerCase(Locale.US) : "";
                }
            }
            if (host.startsWith("www.")) host = host.substring(4);

            String username = null;
            String inviteUrl = null;
            String langPackId = null;
            long directChatId = 0;
            long directUserId = 0;
            long postServerId = 0;
            String startParam = uri.getQueryParameter("start");

            if ("tg".equals(scheme)) {
                if ("resolve".equals(host)) {
                    username = uri.getQueryParameter("domain");
                    String p = uri.getQueryParameter("post");
                    if (p != null && p.matches("\\d+")) postServerId = Long.parseLong(p);
                } else if ("setlanguage".equals(host)) {
                    langPackId = uri.getQueryParameter("lang");
                } else if ("join".equals(host)) {
                    String inv = uri.getQueryParameter("invite");
                    if (inv != null && !inv.isEmpty()) inviteUrl = "https://t.me/+" + inv;
                } else if ("privatepost".equals(host)) {
                    String ch = uri.getQueryParameter("channel");
                    String p = uri.getQueryParameter("post");
                    if (ch != null && ch.matches("\\d+")) directChatId = Long.parseLong("-100" + ch);
                    if (p != null && p.matches("\\d+")) postServerId = Long.parseLong(p);
                } else if ("user".equals(host)) {
                    String idStr = uri.getQueryParameter("id");
                    if (idStr != null && idStr.matches("\\d+")) directUserId = Long.parseLong(idStr);
                } else if ("openmessage".equals(host)) {
                    String uidStr = uri.getQueryParameter("user_id");
                    String cidStr = uri.getQueryParameter("chat_id");
                    String midStr = uri.getQueryParameter("message_id");
                    if (cidStr != null && cidStr.matches("-?\\d+")) directChatId = Long.parseLong(cidStr);
                    else if (uidStr != null && uidStr.matches("\\d+")) directUserId = Long.parseLong(uidStr);
                    if (midStr != null && midStr.matches("\\d+")) postServerId = Long.parseLong(midStr);
                }
            } else if ("t.me".equals(host) || "telegram.me".equals(host) || "telegram.dog".equals(host)) {
                java.util.List<String> segs = uri.getPathSegments();
                if (segs != null && !segs.isEmpty()) {
                    String seg0 = segs.get(0);
                    if (seg0 != null && !seg0.isEmpty()) {
                        if ("setlanguage".equalsIgnoreCase(seg0) && segs.size() >= 2) {
                            langPackId = segs.get(1);
                        } else if (seg0.startsWith("+") || "joinchat".equalsIgnoreCase(seg0)) {
                            inviteUrl = "https://t.me/" + seg0 + (segs.size() > 1 ? ("/" + segs.get(1)) : "");
                        } else if ("c".equalsIgnoreCase(seg0) && segs.size() >= 2 && segs.get(1).matches("\\d+")) {
                            directChatId = Long.parseLong("-100" + segs.get(1));
                            if (segs.size() >= 3 && segs.get(2).matches("\\d+")) {
                                postServerId = Long.parseLong(segs.get(2));
                            }
                        } else if ("s".equalsIgnoreCase(seg0) && segs.size() >= 2) {
                            username = segs.get(1);
                            if (segs.size() >= 3 && segs.get(2).matches("\\d+")) {
                                postServerId = Long.parseLong(segs.get(2));
                            }
                        } else if (!"addstickers".equalsIgnoreCase(seg0) && !"addemoji".equalsIgnoreCase(seg0)
                                && !"addtheme".equalsIgnoreCase(seg0) && !"setlanguage".equalsIgnoreCase(seg0)
                                && !"proxy".equalsIgnoreCase(seg0) && !"socks".equalsIgnoreCase(seg0)
                                && !"iv".equalsIgnoreCase(seg0) && !"share".equalsIgnoreCase(seg0)
                                && !"login".equalsIgnoreCase(seg0) && !"bg".equalsIgnoreCase(seg0)) {
                            username = seg0;
                            if (segs.size() >= 2 && segs.get(1).matches("\\d+")) {
                                postServerId = Long.parseLong(segs.get(1));
                            }
                        }
                    }
                }
            }

            if (langPackId != null && !langPackId.isEmpty()) {
                try {
                    callSync(new TdApi.SetOption("localization_target", new TdApi.OptionValueString("android")), 2000);
                } catch (Exception ignored) {}
                TdApi.Object res = callSync(new TdApi.GetLanguagePackInfo(langPackId), 5000);
                if (res instanceof TdApi.LanguagePackInfo) {
                    TdApi.LanguagePackInfo info = (TdApi.LanguagePackInfo) res;
                    out.put("lang_pack_id", info.id);
                    out.put("name", info.name != null ? info.name : info.id);
                    out.put("native_name", info.nativeName != null ? info.nativeName : info.id);
                    out.put("total_count", info.totalStringCount);
                    out.put("translated_count", info.translatedStringCount);
                    out.put("is_official", info.isOfficial);
                }
                return out;
            }

            if (inviteUrl != null) {
                TdApi.Object res = callSync(new TdApi.CheckChatInviteLink(inviteUrl), 5000);
                if (res instanceof TdApi.ChatInviteLinkInfo) {
                    TdApi.ChatInviteLinkInfo info = (TdApi.ChatInviteLinkInfo) res;
                    if (info.chatId != 0) {
                        TdApi.Chat ch = chats.get(info.chatId);
                        if (ch == null) ch = (TdApi.Chat) callSync(new TdApi.GetChat(info.chatId), 4000);
                        out.put("cid", String.valueOf(info.chatId));
                        out.put("title", info.title != null && !info.title.isEmpty() ? info.title : (ch != null ? ch.title : "Чат"));
                        out.put("type", ch != null ? chatTypeString(ch) : "group");
                    } else {
                        out.put("needs_join", true);
                        out.put("invite_url", inviteUrl);
                        out.put("title", info.title != null ? info.title : "");
                        out.put("member_count", info.memberCount);
                    }
                }
                return out;
            }

            if (directUserId > 0) {
                TdApi.Chat ch = (TdApi.Chat) callSync(new TdApi.CreatePrivateChat(directUserId, false), 5000);
                if (ch != null) {
                    out.put("cid", String.valueOf(ch.id));
                    out.put("title", ch.title != null ? ch.title : String.valueOf(directUserId));
                    out.put("type", chatTypeString(ch));
                    if (postServerId > 0) out.put("jump_msg_id", postServerId * 1048576L);
                    if (startParam != null && !startParam.isEmpty()) out.put("start_param", startParam);
                }
                return out;
            }

            if (directChatId != 0) {
                TdApi.Chat ch = chats.get(directChatId);
                if (ch == null) ch = (TdApi.Chat) callSync(new TdApi.GetChat(directChatId), 4000);
                if (ch != null) {
                    out.put("cid", String.valueOf(ch.id));
                    out.put("title", ch.title != null ? ch.title : "Чат");
                    out.put("type", chatTypeString(ch));
                    if (postServerId > 0) out.put("jump_msg_id", postServerId * 1048576L);
                }
                return out;
            }

            if (username != null && !username.isEmpty()) {
                JSONObject res = resolveUsername(username);
                if (res != null && !res.optString("cid", "").isEmpty()) {
                    if (postServerId > 0) res.put("jump_msg_id", postServerId * 1048576L);
                    if (startParam != null && !startParam.isEmpty()) res.put("start_param", startParam);
                    return res;
                }
            }
        } catch (Exception ignored) {}
        return out;
    }

    public JSONObject sendBotStartMessage(long chatId, String parameter) {
        JSONObject out = new JSONObject();
        try {
            if (chatId == 0) {
                out.put("ok", false);
                out.put("error", "Invalid chatId");
                return out;
            }
            String param = parameter != null ? parameter.trim() : "";
            long botUserId = chatId;
            TdApi.Chat ch = chats.get(chatId);
            if (ch == null) {
                try { ch = (TdApi.Chat) callSync(new TdApi.GetChat(chatId), 4000); } catch (Exception ignored) {}
            }
            if (ch != null && ch.type instanceof TdApi.ChatTypePrivate) {
                botUserId = ((TdApi.ChatTypePrivate) ch.type).userId;
            }
            TdApi.Object res = callSync(new TdApi.SendBotStartMessage(botUserId, chatId, param), 6000);
            if (res instanceof TdApi.Message) {
                out.put("ok", true);
                return out;
            }
            String errMsg = (res instanceof TdApi.Error) ? ((TdApi.Error) res).message : "SendBotStartMessage failed";
            if (param.isEmpty()) {
                TdApi.InputMessageContent content = new TdApi.InputMessageText(
                    new TdApi.FormattedText("/start", new TdApi.TextEntity[0]),
                    new TdApi.LinkPreviewOptions(true, "", false, false, false),
                    true
                );
                TdApi.Object fallback = callSync(new TdApi.SendMessage(chatId, null, null, null, null, content), 5000);
                if (fallback instanceof TdApi.Message) {
                    out.put("ok", true);
                    return out;
                }
            }
            out.put("ok", false);
            out.put("error", errMsg);
        } catch (Exception e) {
            try {
                out.put("ok", false);
                out.put("error", e.getMessage() != null ? e.getMessage() : "error");
            } catch (Exception ignored) {}
        }
        return out;
    }

    public JSONObject joinByInviteLink(String inviteUrl) {
        JSONObject out = new JSONObject();
        if (inviteUrl == null || inviteUrl.trim().isEmpty()) return out;
        try {
            TdApi.Object res = callSync(new TdApi.JoinChatByInviteLink(inviteUrl.trim()), 6000);
            if (res instanceof TdApi.ChatJoinResultSuccess) {
                long cid = ((TdApi.ChatJoinResultSuccess) res).chatId;
                TdApi.Chat ch = chats.get(cid);
                if (ch == null) ch = (TdApi.Chat) callSync(new TdApi.GetChat(cid), 4000);
                out.put("ok", true);
                out.put("cid", String.valueOf(cid));
                out.put("title", ch != null && ch.title != null ? ch.title : "Чат");
                out.put("type", chatTypeString(ch));
            } else if (res instanceof TdApi.ChatJoinResultRequestSent) {
                out.put("request_sent", true);
            } else if (res instanceof TdApi.Error) {
                out.put("error", ((TdApi.Error) res).message);
            }
        } catch (Exception e) {
            try { out.put("error", e.getMessage()); } catch (Exception ignored) {}
        }
        return out;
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
            o.put("is_member", isChatMember(c));
            String infoType = "private";
            if (c != null && c.type instanceof TdApi.ChatTypeBasicGroup) infoType = "group";
            else if (c != null && c.type instanceof TdApi.ChatTypeSupergroup) {
                infoType = ((TdApi.ChatTypeSupergroup) c.type).isChannel ? "channel" : "supergroup";
            }
            o.put("type", infoType);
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

    private volatile JSONObject cachedEmojiPacks = null;

    public synchronized JSONObject getEmojiPacks() {
        if (cachedEmojiPacks != null) return cachedEmojiPacks;
        JSONObject out = new JSONObject();
        JSONArray packs = new JSONArray();
        Set<Long> seen = new HashSet<>();
        try {
            // Populate tgEmojiThumbMap from official AnimatedEmojies + GetAnimatedEmoji (never SearchStickers premium packs)
            try {
                TdApi.StickerSet animSet = (TdApi.StickerSet) callSync(new TdApi.SearchStickerSet("AnimatedEmojies", false), 5000);
                if (animSet != null && animSet.stickers != null) {
                    seen.add(animSet.id);
                    for (TdApi.Sticker st : animSet.stickers) {
                        if (st != null && st.sticker != null) buildEmojiItemJson(st);
                    }
                }
            } catch (Exception ignored) {}

            // Only include user's own installed custom emoji packs
            try {
                TdApi.StickerSets inst = (TdApi.StickerSets) callSync(new TdApi.GetInstalledStickerSets(new TdApi.StickerTypeCustomEmoji()), 5000);
                if (inst != null && inst.sets != null) {
                    for (TdApi.StickerSetInfo info : inst.sets) {
                        if (info == null || !seen.add(info.id)) continue;
                        packs.put(buildEmojiPackHeader(info));
                    }
                }
            } catch (Exception ignored) {}

            out.put("packs", packs);
            cachedEmojiPacks = out;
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
                callSync(new TdApi.SendMessage(chatId, makeTopic(chatId, threadId), null, null, null, content), 8000);
            }
        } catch (Exception ignored) {}
    }

    private void ensureLocalizationTarget() {
        try {
            callSync(new TdApi.SetOption("localization_target", new TdApi.OptionValueString("android")), 2000);
        } catch (Exception ignored) {}
    }

    public JSONObject getLanguagePacks() {
        JSONObject out = new JSONObject();
        JSONArray arr = new JSONArray();
        try {
            ensureLocalizationTarget();
            TdApi.Object res = callSync(new TdApi.GetLocalizationTargetInfo(false), 5000);
            if (res instanceof TdApi.LocalizationTargetInfo) {
                TdApi.LocalizationTargetInfo info = (TdApi.LocalizationTargetInfo) res;
                if (info.languagePacks != null) {
                    for (TdApi.LanguagePackInfo p : info.languagePacks) {
                        if (p == null) continue;
                        JSONObject o = new JSONObject();
                        o.put("id", p.id);
                        o.put("base_id", p.baseLanguagePackId != null ? p.baseLanguagePackId : "");
                        o.put("name", p.name != null ? p.name : p.id);
                        o.put("native_name", p.nativeName != null ? p.nativeName : p.id);
                        o.put("is_official", p.isOfficial);
                        o.put("is_installed", p.isInstalled);
                        o.put("total_count", p.totalStringCount);
                        o.put("translated_count", p.translatedStringCount);
                        arr.put(o);
                    }
                }
            }
            out.put("ok", true);
            out.put("packs", arr);
        } catch (Exception e) {
            try { out.put("ok", false); out.put("packs", arr); } catch (Exception ignored) {}
        }
        return out;
    }

    private void putPackStringsIntoJson(String packId, JSONObject dst) {
        if (packId == null || packId.isEmpty()) return;
        try {
            TdApi.Object res = callSync(new TdApi.GetLanguagePackStrings(packId, new String[0]), 6000);
            if (res instanceof TdApi.LanguagePackStrings) {
                TdApi.LanguagePackStrings lps = (TdApi.LanguagePackStrings) res;
                if (lps.strings != null) {
                    for (TdApi.LanguagePackString s : lps.strings) {
                        if (s == null || s.key == null || s.value == null) continue;
                        String val = null;
                        if (s.value instanceof TdApi.LanguagePackStringValueOrdinary) {
                            val = ((TdApi.LanguagePackStringValueOrdinary) s.value).value;
                        } else if (s.value instanceof TdApi.LanguagePackStringValuePluralized) {
                            TdApi.LanguagePackStringValuePluralized pl = (TdApi.LanguagePackStringValuePluralized) s.value;
                            val = (pl.otherValue != null && !pl.otherValue.isEmpty()) ? pl.otherValue
                                : ((pl.fewValue != null && !pl.fewValue.isEmpty()) ? pl.fewValue : pl.oneValue);
                        }
                        if (val != null && !val.isEmpty()) {
                            dst.put(s.key, val);
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    public JSONObject applyLanguagePack(String packId) {
        JSONObject out = new JSONObject();
        try {
            if (packId == null || packId.trim().isEmpty()) {
                out.put("ok", false);
                return out;
            }
            packId = packId.trim();
            if (packId.contains("setlanguage/")) {
                packId = packId.substring(packId.indexOf("setlanguage/") + "setlanguage/".length());
                int q = packId.indexOf('?');
                if (q >= 0) packId = packId.substring(0, q);
                int sl = packId.indexOf('/');
                if (sl >= 0) packId = packId.substring(0, sl);
            } else if (packId.contains("lang=")) {
                packId = packId.substring(packId.indexOf("lang=") + 5);
                int amp = packId.indexOf('&');
                if (amp >= 0) packId = packId.substring(0, amp);
            }
            ensureLocalizationTarget();
            TdApi.Object infoObj = callSync(new TdApi.GetLanguagePackInfo(packId), 5000);
            if (!(infoObj instanceof TdApi.LanguagePackInfo)) {
                out.put("ok", false);
                return out;
            }
            TdApi.LanguagePackInfo info = (TdApi.LanguagePackInfo) infoObj;
            if (!info.isOfficial && !info.isInstalled) {
                callSync(new TdApi.AddCustomServerLanguagePack(info.id), 4000);
            }
            callSync(new TdApi.SynchronizeLanguagePack(info.id), 5000);
            callSync(new TdApi.SetOption("language_pack_id", new TdApi.OptionValueString(info.id)), 3000);

            JSONObject stringsMap = new JSONObject();
            if (info.baseLanguagePackId != null && !info.baseLanguagePackId.isEmpty()) {
                putPackStringsIntoJson(info.baseLanguagePackId, stringsMap);
            }
            putPackStringsIntoJson(info.id, stringsMap);

            out.put("ok", true);
            out.put("id", info.id);
            out.put("base_id", info.baseLanguagePackId != null ? info.baseLanguagePackId : "");
            out.put("name", info.name != null ? info.name : info.id);
            out.put("native_name", info.nativeName != null ? info.nativeName : info.id);
            out.put("strings", stringsMap);
        } catch (Exception e) {
            try { out.put("ok", false); } catch (Exception ignored) {}
        }
        return out;
    }

    public JSONObject deleteLanguagePack(String packId) {
        JSONObject out = new JSONObject();
        try {
            if (packId != null && !packId.isEmpty()) {
                callSync(new TdApi.DeleteLanguagePack(packId), 4000);
            }
            out.put("ok", true);
        } catch (Exception e) {
            try { out.put("ok", false); } catch (Exception ignored) {}
        }
        return out;
    }
}
