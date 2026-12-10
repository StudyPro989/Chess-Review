# Chess Analyzer

**Chess Analyzer** is a native Kotlin & Jetpack Compose Android application (Android 8.0+ / API 26+) that delivers an offline, Chess.com-inspired Game Review experience powered by a local Stockfish NNUE engine, `chesslib` PGN parsing, Room persistence, and an animated 2D anime-style chess coach using Android `TextToSpeech`.

## Key Features

- **Home Dashboard & PGN Import**: Upload single or multi-game `.pgn` files via Android Storage Access Framework (or paste PGN text), choose Stockfish analysis presets (**Fast Review**, **Balanced**, **Deep Analysis**) or custom depth, and track total games, average accuracy, and best accuracy.
- **Local Stockfish UCI Engine**: Runs genuine Stockfish locally via bundled JNI native libraries (`arm64-v8a`, `armeabi-v7a`, `x86_64`) with embedded NNUE evaluation—no paid APIs or internet connection required.
- **Move Classification & Accuracy**: Context-aware classification (**Brilliant !!**, **Great !**, **Best**, **Excellent**, **Good**, **Book**, **Inaccuracy ?!**, **Mistake ?**, **Blunder ??**, **Missed Win**) and separate White/Black CAPS-style accuracy percentages.
- **Animated 2D Anime Coach & Voice**: Rigged transparent Compose Canvas character in a dark hoodie with a glowing cyan knight emblem, 7 facial expressions, blinking, idle breathing/head movement, and real-time lip-sync driven by Android `TextToSpeech` with Auto-Review mode.
- **Interactive Chessboard & Advanced Analysis**: Drag-and-drop and tap-to-move validation, legal/check/checkmate highlights, board flipping, 4 board themes, 3 piece styles, interactive evaluation graph, Multi-PV engine lines (up to 3), best-move arrows, and temporary variation exploration.
- **Room Game History & Export**: Searchable, date-sortable game archive with PGN and Analysis JSON export.

## Building & Installing the APK

### Prerequisites
- JDK 17+
- Android SDK Platform 36 (`compileSdk = 36`, `minSdk = 26`, `targetSdk = 36`)

### Build Debug APK locally
```bash
./gradlew :app:assembleDebug
```
Output APK path:
```text
app/build/outputs/apk/debug/app-debug.apk
```

### Build Release APK
Set keystore environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) and run:
```bash
./gradlew :app:assembleRelease
```

### Run Unit & Robolectric Tests
```bash
./gradlew :app:testDebugUnitTest
```

### GitHub Actions CI
This repository includes `.github/workflows/android-apk.yml` to automatically run unit tests and build Debug and Release APKs on push, pull requests, or manual workflow dispatch, uploading the resulting APKs as workflow artifacts.

### Installing on an Android Device
1. Transfer `app-debug.apk` to an Android 8.0+ device (or run `adb install app/build/outputs/apk/debug/app-debug.apk`).
2. Allow installation from your file manager/browser if prompted.
3. Launch **Chess Analyzer**, tap **Upload PGN**, and select a `.pgn` file to begin Game Review.
