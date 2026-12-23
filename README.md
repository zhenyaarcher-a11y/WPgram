# WPgram

[English](#wpgram) • [Русский](#wpgram-ru) • [Releases](https://github.com/zhenyaarcher-a11y/WPgram/releases)

An unofficial Telegram client for Android styled after **Windows Phone 8 (Metro UI)**, written in pure Java on top of TDLib.

The goal of the project is to bring the classic Windows Phone 8 look and feel to Android without WebView, heavy frameworks, or extra wrappers: panoramic Pivot tabs, `sans-serif-light` typography, flat tiles, lifting WP8 AppBar menus, Turnstile/Continuum transitions, and subtle Tilt feedback — light enough to run smoothly even on older hardware like a Samsung Galaxy Alpha on Android 5.0.

| Chats | Chat | Tablet |
| :---: | :---: | :---: |
| ![Chats](screenshots/home.png) | ![Chat](screenshots/chat.png) | ![Tablet](screenshots/tablet.png) |

### Key features

- **Authentic WP8 Pivot navigation**: panoramic horizontal tabs on the main screen (`chats`, `groups`, `channels`, `profile`, `settings`) and in Chat Info (`profile`, `members`, `media`, `audio`, `files`, `links`, `gifts`).
- **Windows Phone 8 Messaging UI**: clean uppercase `sans-serif-light` chat header without a back circle button, classic WP8 rectangular `ToggleSwitch` with `On`/`Off` labels, bordered dropdown pickers for theme/chat style/notification sound, and a lifting WP8 AppBar with 4 centered icons + `···` menu drawer (`delete`, `block`, `report spam`) in Chat Info.
- **WP8 Motion**: synchronized 3D Turnstile enter/exit transitions, Continuum curved-arc chat open/return animation, and subtle per-corner 3D Tilt effect on touch (with API ≤ 22 optimizations for older Mali GPUs).
- **Windows Mobile chat style** *(experimental)*: optional scrollable input bubble with inline reply preview inside the bubble and light/dark theme contrast support.
- **Customization & extras**: Light/Dark themes with custom accent color wheel, UI scaling, Demo Mode, QR login, `.tgs` animated stickers, Opus voice playback, and built-in update checker.

### About the project

All UI is built natively in Java code without XML layouts or third-party UI kits. Telegram networking runs directly through a **bundled local TDLib** (`org.drinkless.tdlib` + native `jniLibs` for `armeabi-v7a` and `arm64-v8a`) exposed via an internal local bridge.

- **Phone & Tablet**: phones use the classic single-screen portrait layout, while tablets in landscape automatically switch to a two-pane split view (chat list on the left, active chat on the right).
- **Requirements**: Android 5.0 (API 21) and newer.
- **Current version**: `0.7.5_2` (`compileSdk 34`, `targetSdk 34`, Java 11).
- **Download**: ready-to-install APKs are available on the [Releases](https://github.com/zhenyaarcher-a11y/WPgram/releases) page.
- **Dependencies**: bundled TDLib (`org.drinkless.tdlib` + `jniLibs`), `com.airbnb.android:lottie:6.4.0` (`.tgs` stickers), `com.google.zxing:core:3.5.3` (QR login), `io.github.jaredmdobson:concentus:1.0.2` (Opus voice decoding on older Android), and `androidx.core:core:1.12.0`.

### Building

1. Open `WPgramJavaTDLib` in **Android Studio**.
2. Make sure the bundled `org/drinkless/tdlib` sources and `jniLibs` (`armeabi-v7a` / `arm64-v8a`) are present in `app/src/main/`.
3. Wait for Gradle to sync dependencies.
4. Build via **Build → Build APK(s)** or **Build → Generate Signed Bundle / APK...** (`release` enables R8 shrinking and ARM-only ABI filtering).

---

<a id="wpgram-ru"></a>
# WPgram (RU)

Неофициальный Android-клиент Telegram в стиле **Windows Phone 8 (Metro UI)**, написанный целиком на чистой Java поверх TDLib.

Идея проекта — перенести классический интерфейс Windows Phone 8 на Android без WebView, тяжёлых фреймворков и лишних обёрток: панорамные вкладки (Pivot), строгая типографика `sans-serif-light`, плоские тайлы, выдвижной серый AppBar, анимации Turnstile/Continuum и мягкий эффект наклона Tilt — чтобы приложение оставалось лёгким и нормально работало даже на старых устройствах вроде Samsung Galaxy Alpha с Android 5.0.

| Чаты | Чат | Планшет |
| :---: | :---: | :---: |
| ![Чаты](screenshots/home.png) | ![Чат](screenshots/chat.png) | ![Планшет](screenshots/tablet.png) |

### Основные возможности

- **Навигация в стиле WP8 Pivot**: панорамные горизонтальные вкладки на главном экране (`chats`, `groups`, `channels`, `profile`, `settings`) и в информации о чате (`profile`, `members`, `media`, `audio`, `files`, `links`, `gifts`).
- **Интерфейс Windows Phone 8 Messaging**: верхний заголовок чата тонким шрифтом `sans-serif-light` без круглой кнопки «назад», классические прямоугольные переключатели WP8 с подписями `Вкл`/`Выкл`, выпадающие списки выбора темы/стиля чата/звука и поднимающийся серый AppBar (4 круглые иконки по центру + меню `···` с пунктами `удалить`, `заблокировать`, `пожаловаться на спам`) в Chat Info.
- **Фирменные анимации WP8**: синхронизированные 3D-переходы Turnstile, круговая дуга Continuum для названия чата при входе/выходе и мягкий 3D-наклон Tilt прямо в месте нажатия (с оптимизациями для Android 5.0 / старых GPU Mali).
- **Стиль чата Windows Mobile** *(экспериментальный)*: прокручиваемое поле ввода как отдельный бабл со встроенным цитированием и корректными цветами для светлой и тёмной тем.
- **Настройки и доп. функции**: светлая и тёмная темы с палитрой акцента, масштабирование интерфейса, демо-режим, вход по QR-коду, анимированные стикеры `.tgs`, воспроизведение голосовых Opus и встроенная проверка обновлений.

### О проекте

Весь интерфейс собирается нативно из Java-кода без XML-разметки и сторонних UI-библиотек. Работа с Telegram идёт напрямую через **встроенный локальный TDLib** (`org.drinkless.tdlib` + нативные `jniLibs` для `armeabi-v7a` и `arm64-v8a`).

- **Для телефонов и планшетов**: на смартфоне используется классическая одноэкранная навигация в портрете, а на планшетах в горизонтальной ориентации экран автоматически делится на две колонки (список чатов слева и активный чат справа).
- **Минимальные требования**: Android 5.0 (API 21) и выше.
- **Текущая версия**: `0.7.5_2` (`compileSdk 34`, `targetSdk 34`, Java 11).
- **Скачать APK**: готовые сборки выкладываются в разделе [Releases](https://github.com/zhenyaarcher-a11y/WPgram/releases).
- **Зависимости**: локальный TDLib (`org.drinkless.tdlib` + `jniLibs`), `com.airbnb.android:lottie:6.4.0` (`.tgs`), `com.google.zxing:core:3.5.3` (QR-вход), `io.github.jaredmdobson:concentus:1.0.2` (декодирование голосовых Opus на старых Android) и `androidx.core:core:1.12.0`.

### Как собрать

1. Открой папку `WPgramJavaTDLib` в **Android Studio**.
2. Убедись, что исходники `org/drinkless/tdlib` и нативные библиотеки `jniLibs` (`armeabi-v7a` / `arm64-v8a`) лежат в `app/src/main/`.
3. Дождись синхронизации Gradle.
4. Собери APK через **Build → Build APK(s)** или **Build → Generate Signed Bundle / APK...** (в `release`-сборке включено сжатие R8 и фильтрация под ARM).