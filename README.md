# Ludo (Offline Android Game)

A lightweight, fully offline, native Android Ludo game built in Kotlin with custom Canvas rendering and zero runtime third-party UI or network dependencies.

## Features
- **Offline Play:** Player vs Player (2–4 local players) and Player vs Computer (Easy, Medium, Hard AI).
- **Custom Token Colours:** Choose unique colours (`Blue`, `Red`, `Green`, `Yellow`) and player names.
- **Classic Rules:** 6 to unlock, safe star & start squares, capturing, optional 3 consecutive sixes penalty, bonus turns on capture/home finish, and exact finishing count.
- **Auto-Save:** Match state and settings persist locally using `SharedPreferences`.
- **Ultra-Lightweight:** Native Android SDK + Canvas rendering, R8 code shrinking, resource shrinking, and ARM64-v8a target — well under 1 MB.
- **Privacy First:** Zero permissions (no internet, no storage, no ads, no analytics, no accounts).

## Compatibility
- **Package Name:** `com.cg.ludo`
- **Minimum SDK:** API 28 (Android 9)
- **Target / Compile SDK:** API 37 (Android 17)
- **Architecture:** `arm64-v8a`

## Build Instructions
```bash
# Run unit tests
./gradlew :app:testDebugUnitTest

# Build signed release ARM64-v8a APK
KEYSTORE_PATH=/path/to/keystore.jks STORE_PASSWORD=... KEY_PASSWORD=... ./gradlew :app:assembleRelease
```

## Project Structure
- `app/src/main/java/com/cg/ludo/engine/` — Pure Kotlin Ludo rules engine, board geometry, offline strategic AI, and compact state serializer.
- `app/src/main/java/com/cg/ludo/ui/` — Custom Canvas Ludo board, animated dice, vector icons, backdrop, theme helpers, and screen builders.
- `app/src/main/java/com/cg/ludo/MainActivity.kt` — Edge-to-edge activity controller with predictive back and auto-save.
- `app/src/test/java/com/cg/ludo/engine/LudoEngineTest.kt` — Unit tests verifying game mechanics, AI, and serialization.

## Attribution
Board geometry, safe-cell layout, and core rule concepts were inspired by [LibreLudo](https://github.com/priyanshurav/libreludo) (AGPL-3.0). This project is an independent native Kotlin Android implementation with custom Canvas drawing and original visual styling.
