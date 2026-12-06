# TMSO Air Gesture

**Touchless Motion System Operations** — a lightweight, privacy-first Android application for on-device camera-based hand tracking and system-wide touchless pointer control.

**Current Release:** `V0.3 — System-Wide Air Mouse`

---

## Visual Identity — Samurai Elegance

TMSO uses a calm, disciplined minimalist design:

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

### Implemented in V0.3 System-Wide Air Mouse
- **Headless Camera Foreground Service (`AirMouseTrackingService`):** Runs CameraX `ImageAnalysis` + on-device MediaPipe `HandLandmarkerProcessor` inside a `foregroundServiceType="camera"` foreground service while you use other Android apps, displaying a persistent notification with an immediate **Stop Tracking** action.
- **Opt-In Accessibility Overlay & System Tap Dispatch (`TmsoAccessibilityService`):** Uses `TYPE_ACCESSIBILITY_OVERLAY` (no `SYSTEM_ALERT_WINDOW`) to render a small, non-focusable, non-touchable Samurai Red floating cursor across apps and dispatches single system taps via `dispatchGesture()` on thumb-index pinch transitions.
- **Edge-Triggered Pinch Tap State Machine (`PinchTapStateMachine`):** Fires a single tap on the pinch rising edge and suppresses repeated taps while fingers remain pinched or during cooldown.
- **Diagnostic In-App Camera View:** Available behind an explicit toggle on the Air Mouse screen to inspect front-camera framing and the 21-point hand landmark skeleton (hidden during normal system-wide operation).
- **Live Calibration & Preferences:** Sensitivity (`0.5x`–`2.5x`), cursor diameter (`18–52 dp`), EMA jitter smoothing (`0%`–`90%`), theme, and language persist locally via DataStore.

### Planned (Future Milestones)
- **Pinch and Hold to Drag**
- **Vertical & Horizontal Scroll**
- **Two-Finger Flick Back**
- **Open Palm Pause**
- **Dwell Auto-Click**

---

## Architecture Overview

Source code under `app/src/main/java/com/example/`:

- `camera/` — `CameraPermissionHelper`, `CameraHandTracker` (headless and diagnostic CameraX management), `AirMouseTrackingService` (camera foreground service + persistent notification).
- `tracking/` — `HandLandmarkerProcessor`, `HandSkeleton` (on-device MediaPipe 21-landmark detection).
- `cursor/` — `CursorConfigController`, `CursorCoordinateMapper` (front-camera X mirroring, normalization, sensitivity scaling, EMA jitter smoothing, inset-aware screen pixel mapping).
- `gestures/` — `GestureRecognizer`, `PinchGestureRecognizer`, `PinchTapStateMachine`, `GesturePipeline`, `GestureCatalog`.
- `accessibility/` — `AccessibilityStatusHelper`, `TmsoAccessibilityService` (`TYPE_ACCESSIBILITY_OVERLAY` floating cursor + `dispatchGesture()` single-tap executor), `SamuraiFloatingCursorView`.
- `data/` — `TmsoModels`, `AirMouseRuntimeBridge`, `TmsoSettingsRepository` (DataStore Preferences + in-memory test implementation), `LocaleHelper`.
- `navigation/` — `TmsoDestination`, `TmsoNavHost` (`TmsoAppScaffold` with adaptive `NavigationBar` / `NavigationRail`).
- `ui/` — `TmsoViewModel`, Samurai Elegance `theme/`, reusable `components/`, and `screens/` (`HomeDashboardScreen`, `AirMouseScreen`, `GestureStudioScreen`, `SettingsScreen`).

---

## Privacy Guarantees

- **100% On-Device Processing:** All MediaPipe hand landmark inference runs locally on the device.
- **Zero Network Access:** `AndroidManifest.xml` explicitly removes `INTERNET` and `ACCESS_NETWORK_STATE`; camera frames never leave the device.
- **Explicit Consent Only:** Camera permission and Accessibility Service opt-in are never enabled automatically.
- **No Screen Content Reading:** `tmso_accessibility_service_config.xml` sets `canRetrieveWindowContent="false"`.
- **Transparent System Indicators:** Active foreground tracking always shows Android's camera privacy indicator and a persistent Stop notification.

---

## Installation & Build

### Requirements
- Android Studio (AGP 9.1.1 / Gradle 9.x / JDK 17+)
- Physical Android device running **Android 8.0 (API 26)** or higher (front camera required for real tracking)

### Build & Test Commands
```bash
# Run local JVM unit and Robolectric tests
./gradlew --no-daemon :app:testDebugUnitTest

# Build the Debug APK
./gradlew --no-daemon :app:assembleDebug
```

Debug APK output location:
`app/build/outputs/apk/debug/app-debug.apk`
