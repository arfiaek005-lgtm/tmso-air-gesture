# TMSO Air Gesture

**Touchless Motion System Operations** — a lightweight, privacy-first Android application for on-device camera-based hand tracking and system-wide touchless pointer, scroll, and smart gesture control.

**Current Release:** `V0.4 — Smart Gesture & Air Scroll Pro`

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

### Implemented in V0.4 Smart Gesture & Air Scroll Pro
- **Air Scroll Pro — Hybrid Mode (`AirScrollStateMachine`):**
  - Dedicated stateful vertical scrolling entered via a deliberate configurable hold posture (**Two-Finger Hold** default or **Three-Finger Hold**) and exited via a separate hold posture (**Open Palm Hold** default or **Closed Fist Hold**).
  - Applies EMA vertical smoothing, configurable dead zone (stops reliably when the hand becomes still), and non-linear adaptive sensitivity + acceleration (gentle precision scrolling for reading comments vs. faster sweeps for feed browsing).
  - Automatically suppresses cursor pointing and pinch clicks while active so scrolling and clicking never interfere, and displays a distinct directional **Air Scroll** cursor badge in `SamuraiFloatingCursorView`.
- **Smart Like Gesture (`SmartLikeStateMachine` & `AccessibilityLikeNodeMatcher`):**
  - Configurable trigger (**Thumb-to-Middle Snap** default with index finger separated, or **Thumb Up**) kept distinct from ordinary thumb-index pinch.
  - Enforces stability hold, single trigger per gesture, mandatory clear release before re-arming, and cooldown suppression.
  - Queries the active window hierarchy strictly on-demand to locate Like controls in **Instagram Reels**, **TikTok**, and **YouTube Shorts** (`AccessibilityNodeInfo.ACTION_CLICK`) and checks `isSelected` / `isChecked` / `"Unlike"` states to avoid accidental double-likes.
  - Falls back to a controlled interior double-tap **only** on short-video apps when no clickable Like node is exposed, and surfaces honest confirmation feedback (**"Like confirmed via UI node"** vs. **"Double-tap dispatched (unconfirmed by app UI)"**).
  - In other apps, executes the user's configured action from Gesture Studio (`Tap at Cursor`, `Double-Tap at Cursor`, `Navigate Back`, or custom package rule).
- **Smart Pinch Pro (`SmartPinchStateMachine`):**
  - Adaptive hand-scale distance ratio with hysteresis (separate enter and release thresholds), short stability validation against jitter, debounce cooldown, and continuous Accessibility continued-stroke drag + long-press support.
- **Context-Aware Gesture Engine (`ContextAwareGestureEngine`):**
  - Coordinates Air Scroll Pro, Smart Like, Smart Pinch Pro, and pointer movement with strict priority rules plus per-app and custom package rules persisted in DataStore Preferences.
- **Extended Gesture Studio (`GestureStudioScreen` & `GestureStudioComponents`):**
  - Enable/disable individual gestures, tune thresholds/sensitivities/holds, configure per-app actions (including custom package names), test gestures live with the **Gesture Test Bench** before committing, and **Save**, **Revert**, or **Reset Defaults**.

### Remaining Placeholders (Planned for Future Versions)
- **Two-Finger Flick Back (`gesture_flick_back`)** — marked as *Planned* in Gesture Catalog (swipe-back can still be triggered via Smart Like's `Navigate Back` action mapping in other apps).
- **Dwell Auto-Click (`gesture_dwell_click`)** — marked as *Planned* in Gesture Catalog.

---

## Known Android & Accessibility Limitations

- **Accessibility UI Node Visibility:** Some apps obfuscate view IDs, render Likes inside custom OpenGL/SurfaceView canvases without accessibility nodes, or mark windows as `FLAG_SECURE` / DRM-protected. When an app does not expose a clickable Like node, TMSO clearly reports when a short-video double-tap fallback was dispatched unconfirmed rather than claiming a confirmed Like.
- **System Gestures & Edge Areas:** `TmsoAccessibilityService` constrains dispatched scroll swipes and video double-taps inside a safe central screen band so strokes do not accidentally pull down the notification shade or trigger edge Back navigation.
- **On-Device Execution Environment:** CameraX + MediaPipe tracking and `AccessibilityService` dispatch require a physical Android device (API 26+) with a front camera and cannot be verified in headless JVM builds.

---

## Architecture Overview

Source code under `app/src/main/java/com/example/`:

- `camera/` — `CameraPermissionHelper`, `CameraHandTracker`, `AirMouseTrackingService` (headless camera foreground service driving `ContextAwareGestureEngine`).
- `tracking/` — `HandLandmarkerProcessor`, `HandSkeleton` (on-device MediaPipe 21-landmark detection).
- `cursor/` — `CursorConfigController`, `CursorCoordinateMapper`.
- `gestures/` — `HandPostureMetrics`, `SmartPinchStateMachine`, `AirScrollStateMachine`, `SmartLikeStateMachine`, `ContextAwareGestureEngine`, `PinchTapStateMachine`, `GestureRecognizer`, `GestureCatalog`.
- `accessibility/` — `AccessibilityStatusHelper`, `AccessibilityLikeNodeMatcher`, `TmsoAccessibilityService` (`TYPE_ACCESSIBILITY_OVERLAY` cursor + tap, continued-stroke drag, vertical scroll, Smart Like UI node lookup), `SamuraiFloatingCursorView`.
- `data/` — `TmsoModels`, `AirMouseRuntimeBridge`, `TmsoSettingsRepository` (DataStore Preferences + JSON config serializer), `LocaleHelper`.
- `navigation/` — `TmsoDestination`, `TmsoNavHost`.
- `ui/` — `TmsoViewModel`, Samurai Elegance `theme/`, reusable `components/`, and `screens/`.

---

## Privacy Guarantees

- **100% On-Device Processing:** All MediaPipe hand landmark inference runs locally on the device.
- **Zero Network Access:** `AndroidManifest.xml` explicitly removes `INTERNET` and `ACCESS_NETWORK_STATE`; camera frames never leave the device.
- **Explicit Consent Only:** Camera permission and Accessibility Service opt-in are never enabled automatically.
- **On-Demand Accessibility Lookup Only:** `tmso_accessibility_service_config.xml` enables window content retrieval strictly for on-demand Smart Like node lookup (`typeWindowStateChanged` only — no passive keystroke, text-input, or background content logging).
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

---

## Manual Physical Device Testing Guide

1. Install `app-debug.apk` on a physical Android 8.0+ device with a front-facing camera.
2. Open **Gesture Studio**, tap **Start Live Test Bench**, grant Camera permission, and verify:
   - **Thumb + Index pinch** registers `Smart Pinch Tap` (brief jitter ignored; dragging moves cursor cleanly).
   - **Two-Finger Hold** switches telemetry mode badge to **Air Scroll Pro**, moving the hand up/down scrolls smoothly with velocity acceleration, holding the hand still stops motion inside the dead zone, and **Open Palm Hold** returns to **Pointer Mode**.
   - **Thumb-to-Middle Snap** (keeping index finger separated) triggers **Smart Like** once per snap without firing a pinch tap until cleanly released.
3. On **Home**, tap **Start System Control**, enable **TMSO Air Gesture** in Android Accessibility Settings when prompted, and start tracking.
4. Test across **Instagram Reels**, **TikTok**, **YouTube Shorts**, and a feed/browser app (such as Chrome or Settings) to verify floating cursor control, Air Scroll Pro vertical reading/feed speed, and Smart Like confirmation feedback.
