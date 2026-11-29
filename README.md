# WPgram

A pure-Java native Android Telegram client crafted in authentic **Windows Phone 8 / Metro** design, powered directly by **TDLib 1.8.56** — with zero WebView and zero Python runtime.

## Features

### Windows Phone 8 / Metro UI

* **Metro Pivot Navigation**: Clean panorama-style tabs for Chats, Groups, Channels, Profile, and Settings.

* **Themes & Scaling**: Light and Dark modes, classic WP8 accent color tiles, and adjustable UI scaling.

* **Fluid Gestures**: Finger-following swipe-back navigation across screens (automatically disabled over horizontal scrollers) and swipe-left-to-reply on any message.

* **Authentic Audio & Loaders**: Custom-drawn `Win10DotsLoaderView`, synthesized Windows Phone 8 notification chimes, and subtle in-chat send/receive sounds (respecting system silent mode).

### Messaging & Rich Content

* **Full Telegram Messaging**: Send, edit (with live `edited` indicator), delete, forward with comments, pin messages (with Telegram-style pin bar & all-pinned list), react with emoji, and vote in polls.

* **Rich Text & Smart Links**: Bold, italic, underline, strikethrough, monospace, mentions, clickable URLs, and native in-app resolution for `t.me/` & `tg://` links.

* **Supergroups (Forum Topics)**: Horizontal topic switcher bar inside forum supergroups for jumping between sub-channels.

* **Global Search**: Search local chats and public Telegram peers with cached chat avatars.

### Media, Stickers & Bots

* **Inline Gallery & Albums**: Slide-out gallery below the input bar with multi-select, horizontal preview pager, captions, and grouped album bubbles with real-time upload progress.

* **Self-Destructing Photos**: Send view-once or timed (`5s`, `10s`, `30s`) secret photos and view incoming ones with `FLAG_SECURE` and a live countdown timer.

* **Animated Stickers & GIFs**: Vector `.tgs` stickers (via Lottie), looping `.webm` video stickers, and auto-playing GIFs with instant inline `minithumbnail` previews.

* **Voice, Video Notes & Files**: Hold-to-record voice messages and circular video notes (with live audio-reactive equalizer/ring, 3D camera flip, and rear/front default setting), plus a WP8-styled file downloader showing live MB progress and cancel support.

* **Bot Ecosystem**: Full support for inline message buttons (`url`, `callback`, `switch_inline`), `@bot query` inline mode (with 3×N square media grid and long-press fullscreen preview), and custom bot reply keyboards below the input bar.

### Background Notifications

* Foreground sync service (`MetrogramNotifyService`) with inline **Reply** (`RemoteInput`) and **Mark as Read** actions directly in the notification shade.

* Optional `@mention` / reply bypass for muted chats, plus automatic suppression for the currently open chat.

## Tech Stack

* **Language**: Pure Java (Android SDK)

* **Min / Target SDK**: `minSdk 21` (Android 5.0) / `targetSdk 34` (Android 14)

* **Libraries**:

  * `com.github.tdlibx:td:1.8.56` (TDLib)

  * `com.google.zxing:core:3.5.3` (QR code login)

  * `com.airbnb.android:lottie:6.4.0` (`.tgs` animated stickers)

## Building

1. Open the `WPgramJavaTDLib` project in **Android Studio**.

2. Let Gradle sync dependencies (requires JitPack & Maven Central).

3. Build via **Build → Build APK(s)** or **Build → Generate Signed Bundle / APK...** for a release build.