package com.metrogram.app.util;

import android.content.Context;

public class Strings {
    public static boolean isEn(Context c) {
        return "en".equals(ThemeManager.getLang(c));
    }

    public static String get(Context c, String key) {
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
            case "notifications": return en ? "Notifications" : "Уведомления";
            case "notif_title": return en ? "NOTIFICATIONS" : "УВЕДОМЛЕНИЯ";
            case "notif_enable": return en ? "Enable notifications" : "Включить уведомления";
            case "notif_mentions": return en ? "Mentions & replies in muted chats" : "Упоминания и ответы в заглушенных чатах";
            case "notif_sound_hdr": return en ? "NOTIFICATION SOUND (WINDOWS MOBILE 8.X)" : "ЗВУК УВЕДОМЛЕНИЙ (WINDOWS MOBILE 8.X)";
            case "ui_scale": return en ? "Interface scale" : "Размер интерфейса";
            case "ui_scale_sub": return en ? "%d%% (tap to choose)" : "%d%% (нажмите для выбора)";
            case "scale_compact": return en ? "85% (Compact)" : "85% (Компактный)";
            case "scale_normal": return en ? "100% (Normal)" : "100% (Обычный)";
            case "scale_large": return en ? "115% (Large)" : "115% (Крупный)";
            case "scale_xlarge": return en ? "130% (Extra large)" : "130% (Очень крупный)";
            case "logout": return en ? "Log out" : "Выйти из аккаунта";
            case "logout_sub": return en ? "Reset current session" : "Сбросить текущую сессию";
            case "logout_confirm": return en ? "Log out of your account?" : "Выйти из аккаунта?";
            case "delete_selected_chats": return en ? "Delete selected chats?" : "Удалить выбранные чаты?";
            case "yes": return en ? "Yes" : "Да";
            case "cancel": return en ? "Cancel" : "Отмена";
            case "write_msg": return en ? "Write a message..." : "Напишите сообщение...";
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
            case "chat_settings": return en ? "Chat settings" : "Настройки чатов";
            case "chat_settings_sub": return en ? "Themes, UI scale, camera, Enter" : "Темы, размер интерфейса, камера, Enter";
            case "video_rear_cam": return en ? "Start video message with rear camera" : "Начинать видеосообщение с задней камеры";
            case "send_on_enter": return en ? "Send by Enter" : "Отправка по Enter";
            case "separate_attach_btn": return en ? "Separate attach button near Send" : "Кнопка скрепки отдельно у отправки";
            case "check_updates": return en ? "Check for updates" : "Проверить обновления";
            default: return key;
        }
    }
}
