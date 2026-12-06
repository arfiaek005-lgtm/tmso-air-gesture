# TMSO Air Gesture

**Touchless Motion System Operations** — a lightweight, privacy-first Android application for on-device camera-based hand tracking and touchless pointer control.

**Current Release:** `V0.2 Preview — Samurai Elegance Edition`

---

## Visual Identity — Samurai Elegance

TMSO V0.2 replaces the V0.1 prototype aesthetic with a calm, disciplined Japanese-inspired product design:

- **Light Ivory Theme (Default):** Warm ivory background (`#F5F5F2`), soft stone surfaces (`#E8E8E5`), near-black ink (`#171717`), and deep samurai red (`#A51F2B`) focal accents.
- **Dark Charcoal Theme (Optional):** Deep charcoal background (`#171717`), dark gray surfaces (`#252525`), warm white typography (`#F5F5F2`), and the same samurai red (`#A51F2B`) accent.
- **Typography:** `Noto Serif` and `Plus Jakarta Sans` for English, paired with `IBM Plex Sans Arabic` for crisp Arabic rendering.

---

## Bilingual Support (English & Arabic)

- Full localization in **English (`values/strings.xml`)** and **Arabic (`values-ar/strings.xml`)**.
- Automatic **RTL** layout mirroring for Arabic and **LTR** for English.
- Automatic first-launch selection: starts in Arabic when the device language is Arabic, or English otherwise.
- Manual language switcher in **Settings**, persisted across app restarts via DataStore Preferences.

---

## Honest Feature Status

### Implemented in V0.2 Preview
- **On-Device CameraX Preview & Analysis:** Front-camera preview (`PreviewView`) and frame analysis (`ImageAnalysis`) activated only when the user explicitly starts Air Mouse and grants camera permission. Automatically stops and releases resources when stopped or when leaving the Air Mouse screen.
- **Real 21-Landmark Hand Detection:** Powered locally on-device by MediaPipe Hand Landmarker (`com.google.mediapipe:tasks-vision` + bundled `hand_landmarker.task` asset).
- **Live 21-Point Landmark Overlay:** Real-time skeletal overlay aligned to the mirrored front-camera preview, highlighting the index fingertip and thumb tip, with an on/off toggle.
- **Real-Time In-App Cursor Preview:** Maps normalized index fingertip coordinates (`#8`) through `CursorCoordinateMapper` with active-zone calibration, adjustable sensitivity (`0.5x`–`2.5x`), cursor size (`18–52 dp`), and EMA jitter smoothing (`0%`–`90%`).
- **Modular Gesture Pipeline + Live Pinch Detection:** `GestureRecognizer` / `GesturePipeline` architecture with a working `PinchGestureRecognizer` (thumb tip `#4` to index tip `#8` normalized by palm span) displayed live inside the Air Mouse preview.
- **Localization & Theming:** English/Arabic switching with RTL/LTR mirroring and Light Ivory / Dark Charcoal themes persisted via DataStore.

### Partially Implemented
- **Gesture Execution:** Precision pinch and index-pointer tracking are detected live **inside the Air Mouse preview only**; they do not yet dispatch taps or pointer events to other Android apps.
- **Quick Calibration:** Sensitivity, smoothing, and cursor size calibration affect the in-app Air Mouse preview cursor immediately and persist locally for future releases.

### Planned (Future Milestones)
- **V0.3 — System-Wide Accessibility Control:** Opt-in `AccessibilityService` gesture dispatch for cross-app taps, **Pinch and Hold to Drag**, **Vertical & Horizontal Scroll**, and **Two-Finger Flick Back**.
- **V0.4 — Extended Hands-Free Controls:** **Open Palm Pause** and **Dwell Auto-Click**.

---

## Architecture Overview

Source code under `app/src/main/java/com/example/`:

- `camera/` — `CameraPermissionHelper`, `CameraHandTracker` (CameraX `Preview` + `ImageAnalysis` lifecycle management and graceful fallback/error reporting).
- `tracking/` — `HandLandmarkerProcessor`, `HandSkeleton` (on-device MediaPipe 21-landmark detection).
- `cursor/` — `CursorConfigController`, `CursorCoordinateMapper` (normalization, sensitivity scaling, EMA jitter smoothing).
- `gestures/` — `GestureRecognizer`, `PinchGestureRecognizer`, `GesturePipeline`, `GestureCatalog`.
- `accessibility/` — `AccessibilityStatusHelper` (reports status and explains future opt-in requirement; no auto-enabled service in V0.2).
- `data/` — `TmsoModels`, `TmsoSettingsRepository` (DataStore Preferences + in-memory test implementation), `LocaleHelper`.
- `navigation/` — `TmsoDestination`, `TmsoNavHost` (`TmsoAppScaffold` with adaptive `NavigationBar` / `NavigationRail`).
- `ui/` — `TmsoViewModel`, Samurai Elegance `theme/`, reusable `components/`, and `screens/` (`HomeDashboardScreen`, `AirMouseScreen`, `GestureStudioScreen`, `SettingsScreen`).

---

## Privacy Guarantees

- **100% On-Device Processing:** All MediaPipe hand landmark inference runs locally on the device.
- **Zero Network Access:** `AndroidManifest.xml` does not request `INTERNET`; camera frames are never uploaded or saved.
- **Explicit Consent Only:** Camera permission is requested only when the user taps **Start**, and camera capture never runs in the background.
- **No Silent Accessibility:** TMSO never enables or registers an Accessibility Service automatically.

---

## Installation & Build

### Requirements
- Android Studio (AGP 9.1.1 / Gradle 9.x / JDK 21)
- Android device or emulator running **Android 8.0 (API 26)** or higher

### Build & Test Commands
```bash
# Run local JVM unit and Robolectric tests
./gradlew :app:testDebugUnitTest

# Build the Debug APK
./gradlew :app:assembleDebug
```

Debug APK output location:
`app/build/outputs/apk/debug/app-debug.apk`

---

## Version History

- **V0.2 Preview — Samurai Elegance Edition**
  - Complete visual redesign (Light Ivory default & Dark Charcoal optional themes with Samurai Red `#A51F2B` accent).
  - Full English (LTR) and Arabic (RTL) localization with persistent language selector and device-locale auto-detection.
  - Real CameraX front-camera preview and MediaPipe 21-point hand landmark detection.
  - Live index fingertip cursor preview with sensitivity scaling, EMA smoothing, and live in-app pinch detection.
- **V0.1 — Foundation**
  - Initial modular Kotlin / Jetpack Compose single-activity architecture, four core screens, permission readiness UI, and unit tests.
