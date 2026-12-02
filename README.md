# WPgram

[English](#wpgram) • [Русский](#wpgram-ru) • [Releases](https://github.com/zhenyaarcher-a11y/WPgram/releases)

An unofficial Telegram client for Android styled after **Windows Phone 8 (Metro UI)**, written in pure Java on top of TDLib.

The goal of the project is to bring the classic Windows Phone 8 look and feel to Android without WebView, heavy frameworks, or extra wrappers: panoramic Pivot tabs, `sans-serif-light` typography, flat tiles, circular bottom AppBar buttons, and clean animations—light enough to run smoothly even on older hardware like a Galaxy Alpha on Android 5.0.

| Chats | Chat | Tablet |
| :---: | :---: | :---: |
| ![Chats](screenshots/home.png) | ![Chat](screenshots/chat.png) | ![Tablet](screenshots/tablet.png) |

### About the project

All UI is built natively in Java code without XML layouts or third-party UI kits, and Telegram networking runs directly through **TDLib 1.8.56** via a built-in local HTTP bridge.

- **Phone & Tablet**: phones use the classic single-screen portrait layout, while tablets in landscape automatically switch to a two-pane split view (chat list on the left, active chat on the right).
- **Requirements**: Android 5.0 (API 21) and newer.
- **Download**: ready-to-install APKs are available on the [Releases](https://github.com/zhenyaarcher-a11y/WPgram/releases) page.
- **Stack**: Java 11, `com.github.tdlibx:td:1.8.56` (TDLib), `lottie` for `.tgs` stickers, `zxing` for QR login, and `concentus` for Opus voice playback on older Android versions.

### Building

1. Open `WPgramJavaTDLib` in **Android Studio**.
2. Wait for Gradle to sync dependencies.
3. Build via **Build → Build APK(s)** or **Build → Generate Signed Bundle / APK...** (`release` enables R8 shrinking and ARM-only ABI filtering).

---

<a id="wpgram-ru"></a>
# WPgram (RU)

Неофициальный Android-клиент Telegram в стиле **Windows Phone 8 (Metro UI)**, написанный целиком на чистой Java поверх TDLib.

Идея проекта — перенести классический интерфейс Windows Phone 8 на Android без WebView, тяжёлых фреймворков и лишних обёрток: панорамные вкладки (Pivot), строгая типографика `sans-serif-light`, плоские тайлы, круглые кнопки в нижней панели и минималистичные переходы, чтобы приложение оставалось лёгким и нормально работало даже на старых устройствах вроде Galaxy Alpha с Android 5.0.

| Чаты | Чат | Планшет |
| :---: | :---: | :---: |
| ![Чаты](screenshots/home.png) | ![Чат](screenshots/chat.png) | ![Планшет](screenshots/tablet.png) |

### О проекте

Весь интерфейс собирается нативно из кода без XML-разметки и сторонних UI-библиотек, а логика работы с Telegram завязана напрямую на **TDLib 1.8.56** через встроенный локальный HTTP-мост.

- **Для телефонов и планшетов**: на смартфоне используется классическая одноэкранная навигация в портрете, а на планшетах в горизонтальной ориентации экран автоматически делится на две колонки (список чатов слева и активный чат справа).
- **Минимальные требования**: Android 5.0 (API 21) и выше.
- **Скачать APK**: готовые сборки выкладываются в разделе [Releases](https://github.com/zhenyaarcher-a11y/WPgram/releases).
- **Сборка и зависимости**: чистая Java 11, `com.github.tdlibx:td:1.8.56` (TDLib), `lottie` для `.tgs`, `zxing` для входа по QR-коду и `concentus` для воспроизведения голосовых на старых версиях Android.

### Как собрать

1. Открой папку `WPgramJavaTDLib` в **Android Studio**.
2. Дождись синхронизации Gradle.
3. Собери APK через **Build → Build APK(s)** или **Build → Generate Signed Bundle / APK...** (в `release`-сборке включено сжатие R8 и фильтрация под ARM).