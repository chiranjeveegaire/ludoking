# Ludo (Offline Android Game)

A lightweight, fully offline, native Android Ludo game built in Kotlin by **CG** with custom Canvas rendering and zero runtime third-party UI or network dependencies.

## Features
- **Classic & Quick Modes:** Play standard 4-token Ludo or fast 1-token Quick Ludo.
- **Offline Play:** Player vs Player (2–4 local players) and Player vs Computer (Easy, Medium, Hard AI).
- **3D Studio Board & Pawns:** Beveled 3D slab board, separated track tiles, 8 safe-zone stars (including neutral dark tiles), minimalist named corner yards, stepped 3D pawns, and toggleable 3D perspective / top-down camera view.
- **Interactive Crimson 3D Dice:** Full 360° 3-axis 3D cube dice that auto-glides to the active corner pod — or can be dragged and flicked anywhere with wall-bounce physics.
- **Classic Rules & Controls:** 6 to unlock, safe star & start squares, optional safe pair stacks, optional 3 consecutive sixes penalty, bonus turns on capture/home finish, optional 12s auto-play timer, and procedural sound effects.
- **Adaptive & Accessible:** Light, Dark, and Eye Safety themes with responsive portrait/landscape layouts.
- **Privacy First:** Zero permissions (no internet, no storage, no ads, no analytics, no accounts).

## Compatibility
- **Package Name:** `com.cg.ludo`
- **Minimum SDK:** API 28 (Android 9)
- **Target / Compile SDK:** API 37 (Android 17)
- **Architecture:** `arm64-v8a`

## Build & CI
GitHub Actions workflow `.github/workflows/android.yml` automatically runs unit tests and builds/verifies `Ludo-arm64-v8a.apk`.

```bash
# Run unit tests
./gradlew :app:testDebugUnitTest

# Build signed release ARM64-v8a APK
KEYSTORE_PATH=/path/to/keystore.jks STORE_PASSWORD=... KEY_PASSWORD=... ./gradlew :app:assembleRelease
```

## Project Structure
- `.github/workflows/android.yml` — GitHub Actions CI & release APK workflow.
- `app/src/main/java/com/cg/ludo/engine/` — Pure Kotlin Ludo rules engine, board geometry, offline strategic AI, and compact state serializer.
- `app/src/main/java/com/cg/ludo/ui/` — Custom Canvas 3D slab Ludo board, crimson 3D physics dice, procedural sound synthesizer, vector icons, backdrop, theme helpers, and screen builders.
- `app/src/main/java/com/cg/ludo/MainActivity.kt` — Edge-to-edge activity controller with predictive back, corner pods, turn timer, and auto-save.
- `app/src/test/java/com/cg/ludo/engine/LudoEngineTest.kt` — Unit tests verifying game mechanics, Quick mode, Safe Pairs, AI, and serialization.

## Attribution
Visual board/dice aesthetics and gameplay flow were inspired by [ludo3-nextJS](https://github.com/anwholesquare/ludo3-nextJS) (MIT) and board path/rule concepts by [LibreLudo](https://github.com/priyanshurav/libreludo) (AGPL-3.0). Independently implemented in native Kotlin.
