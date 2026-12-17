package com.metrogram.app.util;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import org.json.JSONObject;

public class Strings {
    private static volatile Context appCtx = null;
    private static volatile String cachedPackId = null;
    private static volatile Map<String, String> cachedCustomMap = null;
    private static final java.util.Set<String> LOWER_KEYS = new java.util.HashSet<>(java.util.Arrays.asList(
        "chats", "groups", "channels", "profile", "settings", "theme", "language", "storage",
        "accounts", "notifications", "ui_scale", "logout", "chat_settings", "report_bug",
        "check_updates", "typing", "reply", "edit", "forward", "pin", "delete",
        "qr_title", "phone_title", "code_title", "2fa_title", "bot_title"
    ));
    private static final java.util.Set<String> UPPER_KEYS = new java.util.HashSet<>(java.util.Arrays.asList(
        "notif_title", "notif_sound_hdr", "delete_upper", "info", "clear_cache", "save",
        "stories", "posts", "gifts", "gallery", "file", "camera", "video_badge",
        "emoji_tab", "stickers_tab", "player", "track_queue", "tab_members", "tab_media",
        "tab_audio", "tab_files", "tab_links", "tab_gifts", "profile_hdr", "forward_to",
        "global_search", "auto_dl_hdr", "save_gallery_hdr", "streaming_hdr",
        "custom_lang_builtin", "custom_lang_packs"
    ));
    private static final Map<String, String[]> TG_KEY_MAP = new HashMap<>();
    static {
        TG_KEY_MAP.put("chats", new String[]{"FilterChats", "Chats", "ChatsList"});
        TG_KEY_MAP.put("groups", new String[]{"FilterGroups", "Groups"});
        TG_KEY_MAP.put("channels", new String[]{"FilterChannels", "Channels"});
        TG_KEY_MAP.put("profile", new String[]{"Profile", "SettingsProfile"});
        TG_KEY_MAP.put("settings", new String[]{"Settings"});
        TG_KEY_MAP.put("theme", new String[]{"Theme"});
        TG_KEY_MAP.put("theme_dark", new String[]{"ThemeDark", "AutoNightThemeDark"});
        TG_KEY_MAP.put("theme_light", new String[]{"ThemeLight"});
        TG_KEY_MAP.put("language", new String[]{"Language"});
        TG_KEY_MAP.put("storage", new String[]{"DataSettings"});
        TG_KEY_MAP.put("notifications", new String[]{"Notifications", "NotificationsAndSounds"});
        TG_KEY_MAP.put("logout", new String[]{"LogOut"});
        TG_KEY_MAP.put("yes", new String[]{"OK", "Yes"});
        TG_KEY_MAP.put("close", new String[]{"Close"});
        TG_KEY_MAP.put("cancel", new String[]{"Cancel"});
        TG_KEY_MAP.put("write_msg", new String[]{"Message"});
        TG_KEY_MAP.put("search_chat", new String[]{"Search"});
        TG_KEY_MAP.put("typing", new String[]{"Typing"});
        TG_KEY_MAP.put("reply", new String[]{"Reply"});
        TG_KEY_MAP.put("edit", new String[]{"Edit"});
        TG_KEY_MAP.put("forward", new String[]{"Forward"});
        TG_KEY_MAP.put("pin", new String[]{"PinMessage"});
        TG_KEY_MAP.put("delete", new String[]{"Delete"});
        TG_KEY_MAP.put("save", new String[]{"Save"});
        TG_KEY_MAP.put("empty", new String[]{"NoResult", "Empty"});
        TG_KEY_MAP.put("gallery", new String[]{"Gallery"});
        TG_KEY_MAP.put("file", new String[]{"AttachDocument"});
        TG_KEY_MAP.put("camera", new String[]{"AttachPhoto"});
        TG_KEY_MAP.put("pinned_msg", new String[]{"PinnedMessage"});
        TG_KEY_MAP.put("pinned_msgs", new String[]{"PinnedMessages"});
        TG_KEY_MAP.put("loading", new String[]{"Loading"});
        TG_KEY_MAP.put("clear_cache", new String[]{"ClearCache"});
        TG_KEY_MAP.put("first_name", new String[]{"FirstName"});
        TG_KEY_MAP.put("last_name", new String[]{"LastName"});
        TG_KEY_MAP.put("bio", new String[]{"UserBio"});
        TG_KEY_MAP.put("forward_to", new String[]{"ForwardTo"});
        TG_KEY_MAP.put("voice_msg", new String[]{"AttachAudio", "VoiceMessage"});
        TG_KEY_MAP.put("photo", new String[]{"AttachPhoto", "Photo"});
        TG_KEY_MAP.put("video", new String[]{"AttachVideo", "Video"});
        TG_KEY_MAP.put("video_note", new String[]{"AttachVideoMessage"});
        TG_KEY_MAP.put("sticker", new String[]{"AttachSticker"});
        TG_KEY_MAP.put("file_word", new String[]{"AttachDocument"});
        TG_KEY_MAP.put("chat_settings", new String[]{"ChatSettings"});
        TG_KEY_MAP.put("auto_dl_hdr", new String[]{"AutoDownloadMedia"});
        TG_KEY_MAP.put("auto_dl_mobile", new String[]{"WhenUsingMobileData"});
        TG_KEY_MAP.put("auto_dl_wifi", new String[]{"WhenConnectedOnWiFi"});
        TG_KEY_MAP.put("auto_dl_roaming", new String[]{"WhenRoaming"});
        TG_KEY_MAP.put("reset_dl_settings", new String[]{"ResetAutomaticMediaDownload"});
        TG_KEY_MAP.put("save_gallery_hdr", new String[]{"SaveToGallery"});
        TG_KEY_MAP.put("save_gal_private", new String[]{"AutodownloadPrivateChats"});
        TG_KEY_MAP.put("save_gal_groups", new String[]{"AutodownloadGroupChats"});
        TG_KEY_MAP.put("save_gal_channels", new String[]{"AutodownloadChannels"});
        TG_KEY_MAP.put("streaming_hdr", new String[]{"Streaming"});
        TG_KEY_MAP.put("streaming_toggle", new String[]{"StreamingTitle", "EnableStreaming"});
        TG_KEY_MAP.put("streaming_desc", new String[]{"StreamingInfo"});
        TG_KEY_MAP.put("accounts", new String[]{"Account", "SettingsAccount"});
        TG_KEY_MAP.put("chat_settings_sub", new String[]{"Theme", "ChatBackground"});
        TG_KEY_MAP.put("notif_title", new String[]{"Notifications", "NotificationsAndSounds"});
        TG_KEY_MAP.put("notif_enable", new String[]{"Notifications", "EnableNotifications"});
        TG_KEY_MAP.put("notif_mentions", new String[]{"Mentions"});
        TG_KEY_MAP.put("logout_confirm", new String[]{"AreYouSureLogout"});
        TG_KEY_MAP.put("delete_selected_chats", new String[]{"AreYouSureDeleteFewChats", "DeleteChatUser"});
        TG_KEY_MAP.put("search_global", new String[]{"SearchForPeopleAndGroups", "Search"});
        TG_KEY_MAP.put("delete_upper", new String[]{"Delete"});
        TG_KEY_MAP.put("info", new String[]{"Info"});
        TG_KEY_MAP.put("stories", new String[]{"Stories"});
        TG_KEY_MAP.put("posts", new String[]{"Posts"});
        TG_KEY_MAP.put("gifts", new String[]{"Gifts"});
        TG_KEY_MAP.put("emoji_tab", new String[]{"Emoji"});
        TG_KEY_MAP.put("stickers_tab", new String[]{"StickersName", "Stickers"});
        TG_KEY_MAP.put("tab_members", new String[]{"ChannelMembers", "Members"});
        TG_KEY_MAP.put("tab_media", new String[]{"SharedMediaTab2", "SharedMedia"});
        TG_KEY_MAP.put("tab_audio", new String[]{"AudioTab", "Music"});
        TG_KEY_MAP.put("tab_files", new String[]{"FilesTab", "Files"});
        TG_KEY_MAP.put("tab_links", new String[]{"LinksTab", "Links"});
        TG_KEY_MAP.put("tab_gifts", new String[]{"Gifts"});
        TG_KEY_MAP.put("no_members", new String[]{"NoResult"});
        TG_KEY_MAP.put("load_failed", new String[]{"ErrorOccurred"});
        TG_KEY_MAP.put("history_cleared", new String[]{"HistoryCleared"});
        TG_KEY_MAP.put("delete_chat_q", new String[]{"DeleteChatUser", "AreYouSureDeleteAndExit"});
        TG_KEY_MAP.put("muted_on", new String[]{"NotificationsOff"});
        TG_KEY_MAP.put("muted_off", new String[]{"NotificationsOn"});
        TG_KEY_MAP.put("profile_hdr", new String[]{"Profile"});
        TG_KEY_MAP.put("comment_opt", new String[]{"AddComment", "Caption"});
        TG_KEY_MAP.put("forwarded", new String[]{"ForwardedMessage"});
        TG_KEY_MAP.put("global_search", new String[]{"Search"});
        TG_KEY_MAP.put("voice_audio", new String[]{"AudioTitle", "AttachAudio"});
        TG_KEY_MAP.put("saved_messages", new String[]{"SavedMessages"});
        TG_KEY_MAP.put("new_group", new String[]{"NewGroup"});
        TG_KEY_MAP.put("new_channel", new String[]{"NewChannel"});
        TG_KEY_MAP.put("create_word", new String[]{"Create"});
        TG_KEY_MAP.put("online_word", new String[]{"Online"});
        TG_KEY_MAP.put("bot_word", new String[]{"Bot"});
        TG_KEY_MAP.put("waiting_network", new String[]{"WaitingForNetwork"});
        TG_KEY_MAP.put("connecting", new String[]{"Connecting"});
        TG_KEY_MAP.put("updating", new String[]{"Updating"});
        TG_KEY_MAP.put("lately", new String[]{"Lately"});
        TG_KEY_MAP.put("within_week", new String[]{"WithinAWeek"});
        TG_KEY_MAP.put("within_month", new String[]{"WithinAMonth"});
    }

    public static void init(Context c) {
        if (c != null) appCtx = c.getApplicationContext();
    }

    public static String getLive(String key) {
        if (appCtx != null) return get(appCtx, key);
        return key;
    }

    private static String applyKeyCase(String key, String val) {
        if (val == null || val.isEmpty()) return val;
        if (LOWER_KEYS.contains(key)) {
            return val.toLowerCase(java.util.Locale.getDefault());
        }
        if (UPPER_KEYS.contains(key)) {
            return val.toUpperCase(java.util.Locale.getDefault());
        }
        return val;
    }

    public static void invalidateCache() {
        cachedPackId = null;
        cachedCustomMap = null;
    }

    public static void saveCustomPackStrings(Context c, String packId, JSONObject mapObj) {
        if (c == null || packId == null || packId.isEmpty() || mapObj == null) return;
        SharedPreferences sp = c.getSharedPreferences("metrogram_custom_lang", Context.MODE_PRIVATE);
        sp.edit().putString("pack_" + packId, mapObj.toString()).apply();
        invalidateCache();
    }

    private static synchronized Map<String, String> getCustomMap(Context c) {
        if (c == null) return null;
        String pid = ThemeManager.getCustomLangId(c);
        if (pid == null || pid.isEmpty()) return null;
        if (pid.equals(cachedPackId) && cachedCustomMap != null) return cachedCustomMap;
        SharedPreferences sp = c.getSharedPreferences("metrogram_custom_lang", Context.MODE_PRIVATE);
        String raw = sp.getString("pack_" + pid, "");
        Map<String, String> m = new java.util.concurrent.ConcurrentHashMap<>();
        if (!raw.isEmpty()) {
            try {
                JSONObject o = new JSONObject(raw);
                Iterator<String> it = o.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    String v = o.optString(k, "");
                    if (!v.isEmpty()) m.put(k, v);
                }
            } catch (Exception ignored) {}
        }
        cachedPackId = pid;
        cachedCustomMap = m;
        return m;
    }

    private static boolean hasFormatPlaceholder(String s) {
        if (s == null) return false;
        return s.contains("%d") || s.contains("%s") || s.contains("%1$") || s.contains("%2$")
            || s.contains("%D") || s.contains("%S") || s.contains("{");
    }

    public static boolean isEn(Context c) {
        return "en".equals(ThemeManager.getLang(c));
    }

    public static String get(Context c, String key) {
        if (c != null && appCtx == null) appCtx = c.getApplicationContext();
        Map<String, String> cm = getCustomMap(c);
        if (cm != null && !cm.isEmpty()) {
            String direct = cm.get(key);
            if (direct != null && !direct.isEmpty()) return applyKeyCase(key, direct);
            String wpDirect = cm.get("wpgram_" + key);
            if (wpDirect != null && !wpDirect.isEmpty()) return applyKeyCase(key, wpDirect);
            String[] tgKeys = TG_KEY_MAP.get(key);
            if (tgKeys != null) {
                for (String tk : tgKeys) {
                    String tv = cm.get(tk);
                    if (tv != null && !tv.isEmpty() && !hasFormatPlaceholder(tv)) {
                        return applyKeyCase(key, tv);
                    }
                }
            }
        }
        boolean en = isEn(c);
        switch (key) {
            case "chats": return en ? "chats" : "чаты";
            case "groups": return en ? "groups" : "группы";
            case "channels": return en ? "channels" : "каналы";
            case "profile": return en ? "profile" : "профиль";
            case "settings": return en ? "settings" : "настройки";
            case "theme": return en ? "theme" : "тема";
            case "theme_dark": return en ? "Dark" : "Тёмная";
            case "theme_light": return en ? "Light" : "Светлая";
            case "language": return en ? "language" : "язык";
            case "storage": return en ? "storage" : "память";
            case "storage_sub": return en ? "Device cache (25 GB limit)" : "Кэш устройства (лимит 25 ГБ)";
            case "accounts": return en ? "email+accounts" : "почта+учетные записи";
            case "accounts_sub": return en ? "Telegram connected (tap to switch)" : "Telegram подключен (сменить аккаунт)";
            case "notifications": return en ? "notifications" : "уведомления";
            case "notif_title": return en ? "NOTIFICATIONS" : "УВЕДОМЛЕНИЯ";
            case "notif_enable": return en ? "Enable notifications" : "Включить уведомления";
            case "notif_mentions": return en ? "Mentions & replies in muted chats" : "Упоминания и ответы в заглушенных чатах";
            case "notif_sound_hdr": return en ? "NOTIFICATION SOUND (WINDOWS MOBILE 8.X)" : "ЗВУК УВЕДОМЛЕНИЙ (WINDOWS MOBILE 8.X)";
            case "ui_scale": return en ? "interface scale" : "размер интерфейса";
            case "ui_scale_sub": return en ? "%d%% (tap to choose)" : "%d%% (нажмите для выбора)";
            case "scale_compact": return en ? "85% (Compact)" : "85% (Компактный)";
            case "scale_normal": return en ? "100% (Normal)" : "100% (Обычный)";
            case "scale_large": return en ? "115% (Large)" : "115% (Крупный)";
            case "scale_xlarge": return en ? "130% (Extra large)" : "130% (Очень крупный)";
            case "logout": return en ? "log out" : "выйти из аккаунта";
            case "logout_sub": return en ? "Reset current session" : "Сбросить текущую сессию";
            case "logout_confirm": return en ? "Log out of your account?" : "Выйти из аккаунта?";
            case "delete_selected_chats": return en ? "Delete selected chats?" : "Удалить выбранные чаты?";
            case "yes": return en ? "Yes" : "Да";
            case "close": return en ? "Close" : "Закрыть";
            case "cancel": return en ? "Cancel" : "Отмена";
            case "write_msg": return en ? "write a message..." : "напишите сообщение...";
            case "search_chat": return en ? "Search in chat..." : "Поиск в чате...";
            case "search_global": return en ? "Search chats, @users, messages..." : "Поиск чатов, @username, сообщений...";
            case "typing": return en ? "typing..." : "печатает...";
            case "reply": return en ? "reply" : "ответить";
            case "edit": return en ? "edit" : "редактировать";
            case "forward": return en ? "forward" : "переслать";
            case "pin": return en ? "pin" : "закрепить";
            case "delete": return en ? "delete" : "удалить";
            case "delete_upper": return en ? "DELETE" : "УДАЛИТЬ";
            case "info": return en ? "INFO" : "ИНФОРМАЦИЯ";
            case "clear_cache": return en ? "CLEAR MEDIA CACHE" : "ОЧИСТИТЬ КЭШ МЕДИА";
            case "save": return en ? "SAVE" : "СОХРАНИТЬ";
            case "qr_title": return en ? "qr code login" : "вход по qr-коду";
            case "phone_title": return en ? "phone login" : "вход по номеру";
            case "code_title": return en ? "enter code" : "ввод кода";
            case "2fa_title": return en ? "2fa password" : "облачный пароль (2fa)";
            case "bot_title": return en ? "connect bot" : "подключение бота";
            case "stories": return en ? "STORIES" : "ИСТОРИИ";
            case "posts": return en ? "POSTS" : "ПУБЛИКАЦИИ";
            case "gifts": return en ? "GIFTS" : "ПОДАРКИ";
            case "empty": return en ? "Empty" : "Пусто";
            case "gallery": return en ? "GALLERY" : "ГАЛЕРЕЯ";
            case "file": return en ? "FILE" : "ФАЙЛ";
            case "camera": return en ? "CAMERA" : "КАМЕРА";
            case "video_badge": return en ? "▶ VIDEO" : "▶ ВИДЕО";
            case "emoji_tab": return en ? "EMOJI" : "СМАЙЛЫ";
            case "stickers_tab": return en ? "STICKERS" : "СТИКЕРЫ";
            case "pinned_msg": return en ? "Pinned message" : "Закреплённое сообщение";
            case "pinned_msgs": return en ? "Pinned messages" : "Закреплённые сообщения";
            case "rec_hint": return en ? "  ← cancel   ↑ lock" : "  ← отмена   ↑ замок";
            case "rec_locked": return en ? "  Recording..." : "  Запись...";
            case "player": return en ? "PLAYER" : "ПЛЕЕР";
            case "track_queue": return en ? "TRACK QUEUE" : "ОЧЕРЕДЬ ТРЕКОВ";
            case "nothing_playing": return en ? "Nothing playing" : "Ничего не играет";
            case "loading": return en ? "Loading..." : "Загрузка...";
            case "tracks_in_queue": return en ? "Tracks in queue: " : "Треков в очереди: ";
            case "tab_members": return en ? "MEMBERS" : "УЧАСТНИКИ";
            case "tab_media": return en ? "MEDIA" : "МЕДИА";
            case "tab_audio": return en ? "AUDIO" : "АУДИО";
            case "tab_files": return en ? "FILES" : "ФАЙЛЫ";
            case "tab_links": return en ? "LINKS" : "ССЫЛКИ";
            case "tab_gifts": return en ? "GIFTS" : "ПОДАРКИ";
            case "no_members": return en ? "No members list" : "Нет списка участников";
            case "load_failed": return en ? "Failed to load" : "Не удалось загрузить";
            case "clear_history_q": return en ? "Clear chat history?" : "Очистить историю чата?";
            case "history_cleared": return en ? "History cleared" : "История очищена";
            case "delete_chat_q": return en ? "Delete / leave chat?" : "Удалить / покинуть чат?";
            case "muted_on": return en ? "Chat notifications muted" : "Уведомления чата отключены";
            case "muted_off": return en ? "Chat notifications enabled" : "Уведомления чата включены";
            case "profile_hdr": return en ? "PROFILE" : "ПРОФИЛЬ";
            case "first_name": return en ? "First name" : "Имя";
            case "last_name": return en ? "Last name" : "Фамилия";
            case "bio": return en ? "Bio" : "О себе";
            case "forward_to": return en ? "FORWARD TO..." : "ПЕРЕСЛАТЬ В...";
            case "comment_opt": return en ? "Comment (optional)..." : "Комментарий (необязательно)...";
            case "select_one_chat": return en ? "Select at least one chat" : "Выберите хотя бы один чат";
            case "forwarded": return en ? "Forwarded" : "Переслано";
            case "global_search": return en ? "GLOBAL SEARCH" : "ГЛОБАЛЬНЫЙ ПОИСК";
            case "voice_audio": return en ? "Voice / Audio" : "Голосовое / Аудио";
            case "voice_msg": return en ? "Voice message" : "Голосовое сообщение";
            case "photo": return en ? "Photo" : "Фото";
            case "video": return en ? "Video" : "Видео";
            case "video_note": return en ? "Video message" : "Видеосообщение";
            case "sticker": return en ? "Sticker" : "Стикер";
            case "file_word": return en ? "File" : "Файл";
            case "chat_settings": return en ? "chat settings" : "настройки чатов";
            case "chat_settings_sub": return en ? "Themes, UI scale, camera, Enter" : "Темы, размер интерфейса, камера, Enter";
            case "video_rear_cam": return en ? "Start video message with rear camera" : "Начинать видеосообщение с задней камеры";
            case "send_on_enter": return en ? "Send by Enter" : "Отправка по Enter";
            case "separate_attach_btn": return en ? "Separate attach button near Send" : "Кнопка скрепки отдельно у отправки";
            case "legacy_anims": return en ? "Legacy animations" : "Старый режим анимаций";
            case "report_bug": return en ? "report a bug" : "сообщить об ошибке";
            case "report_bug_sub": return en ? "Open GitHub Issues" : "Открыть GitHub Issues";
            case "check_updates": return en ? "check for updates" : "проверить обновления";
            case "auto_dl_hdr": return en ? "AUTO-DOWNLOAD MEDIA" : "АВТОЗАГРУЗКА МЕДИА";
            case "auto_dl_mobile": return en ? "When using mobile data" : "Через мобильную сеть";
            case "auto_dl_mobile_sub": return en ? "Photos, Videos (10 MB), Files (1 MB)" : "Фото, Видео (10 MB), Файлы (1 MB)";
            case "auto_dl_wifi": return en ? "When connected on Wi-Fi" : "Через сети Wi-Fi";
            case "auto_dl_wifi_sub": return en ? "Photos, Videos (15 MB), Files (3 MB)" : "Фото, Видео (15 MB), Файлы (3 MB)";
            case "auto_dl_roaming": return en ? "When roaming" : "В роуминге";
            case "auto_dl_roaming_sub": return en ? "Photos" : "Фото";
            case "reset_dl_settings": return en ? "Reset auto-download settings" : "Сбросить настройки";
            case "reset_dl_done": return en ? "Settings reset" : "Настройки сброшены";
            case "save_gallery_hdr": return en ? "SAVE TO GALLERY" : "СОХРАНЯТЬ В ГАЛЕРЕЕ";
            case "save_gal_private": return en ? "Private chats" : "Личные чаты";
            case "save_gal_groups": return en ? "Groups" : "Группы";
            case "save_gal_channels": return en ? "Channels" : "Каналы";
            case "no_word": return en ? "Off" : "Нет";
            case "yes_word": return en ? "On" : "Да";
            case "streaming_hdr": return en ? "STREAMING" : "СТРИМИНГ";
            case "streaming_toggle": return en ? "Stream videos and audio" : "Стриминг аудиофайлов и видео";
            case "streaming_desc": return en ? "When possible, the app will stream videos and music before they finish downloading." : "Когда это возможно, приложение будет воспроизводить видеозаписи и музыку, не дожидаясь завершения загрузки.";
            case "custom_lang_install": return en ? "Install custom language (link or ID)" : "Установить кастомный язык (ссылка или ID)";
            case "custom_lang_hint": return en ? "https://t.me/setlanguage/..." : "https://t.me/setlanguage/... или код";
            case "custom_lang_builtin": return en ? "BUILT-IN" : "ВСТРОЕННЫЕ";
            case "custom_lang_packs": return en ? "TELEGRAM LANGUAGE PACKS" : "ЯЗЫКОВЫЕ ПАКЕТЫ TELEGRAM";
            case "custom_lang_applied": return en ? "Language applied" : "Язык применён";
            case "custom_lang_err": return en ? "Failed to load language pack" : "Не удалось загрузить языковой пакет";
            case "saved_messages": return en ? "Saved Messages" : "Избранное";
            case "new_group": return en ? "New Group" : "Создать группу";
            case "new_channel": return en ? "New Channel" : "Создать канал";
            case "create_word": return en ? "Create" : "Создать";
            case "select_chat_hint": return en ? "Select a chat to start messaging" : "Выберите чат слева";
            case "online_word": return en ? "online" : "в сети";
            case "bot_word": return en ? "bot" : "бот";
            case "waiting_network": return en ? "waiting for network..." : "ожидание сети...";
            case "connecting": return en ? "connecting..." : "соединение...";
            case "updating": return en ? "updating..." : "обновление...";
            case "lately": return en ? "last seen recently" : "был(а) недавно";
            case "within_week": return en ? "last seen within a week" : "был(а) на этой неделе";
            case "within_month": return en ? "last seen within a month" : "был(а) в этом месяце";
            case "wp8_accent_bubbles": return en ? "Accent color for both chat bubbles (WP8)" : "Оба пузыря чата в цвет акцента (WP8)";
            case "chat_style": return en ? "chat style" : "стиль чата";
            case "chat_style_default": return en ? "Default (Telegram)" : "По умолчанию (Telegram)";
            case "chat_style_wm": return "Windows Mobile";
            default: return key;
        }
    }
}
