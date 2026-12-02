# WPgram

Неофициальный Android-клиент Telegram в стиле **Windows Phone 8 (Metro UI)**, написанный целиком на чистой Java поверх TDLib.

Идея проекта — перенести классический интерфейс Windows Phone 8 на Android без WebView, тяжёлых фреймворков и лишних обёрток: панорамные вкладки (Pivot), строгая типографика `sans-serif-light`, плоские тайлы, круглые кнопки в нижней панели и минималистичные переходы, чтобы приложение оставалось лёгким и нормально работало даже на старых устройствах вроде Galaxy Alpha с Android 5.0.

<p align="center">
  <img src="screenshots/home.png" width="230" alt="Chats list" />
  &nbsp;&nbsp;
  <img src="screenshots/chat.png" width="230" alt="Chat screen" />
  &nbsp;&nbsp;
  <img src="screenshots/tablet.png" width="440" alt="Tablet split view" />
</p>

## О проекте

Весь интерфейс собирается нативно из кода без XML-разметки и сторонних UI-библиотек, а логика работы с Telegram завязана напрямую на **TDLib 1.8.56** через встроенный локальный HTTP-мост.

- **Для телефонов и планшетов**: на смартфоне используется классическая одноэкранная навигация в портрете, а на планшетах в горизонтальной ориентации экран автоматически делится на две колонки (список чатов слева и активный чат справа).
- **Минимальные требования**: Android 5.0 (API 21) и выше.
- **Сборка и зависимости**: чистая Java 11, `com.github.tdlibx:td:1.8.56` (TDLib), `lottie` для `.tgs`, `zxing` для входа по QR-коду и `concentus` для воспроизведения голосовых на старых версиях Android.

## Как собрать

1. Открой папку `WPgramJavaTDLib` в **Android Studio**.
2. Дождись синхронизации Gradle.
3. Собери APK через **Build → Build APK(s)** или **Build → Generate Signed Bundle / APK...** (в `release`-сборке включено сжатие R8 и фильтрация под ARM).