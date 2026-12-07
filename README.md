# TMSO Air Gesture

**Touchless Motion System Operations** — a lightweight, privacy-first Android application for on-device camera-based hand tracking and system-wide touchless pointer, 2D Smart Glide scrolling, and system gesture control.

**Current Release:** `V0.6 — Core Interaction Correction & Intelligent Control`

---

## Visual Identity — Samurai Elegance

TMSO maintains a calm, disciplined minimalist product design:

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

## Honest Implementation Status

| Capability | Status | Details |
| --- | --- | --- |
| **Smooth Air Cursor (`AdaptiveCursorFilter`)** | Implemented & Unit-Tested (hardware feel requires physical device validation) | Velocity-adaptive EMA smoothing, micro-jitter deadband (`0.0022f`), border stability damping, pre-click pinch-squeeze damping, and 5-frame tracking recovery interpolation after hand loss. |
| **Smart Pinch & Drag (`SmartPinchStateMachine`)** | Implemented & Unit-Tested | Hand-scale ratio with hysteresis, jitter stability check, click debounce, continued-stroke drag priority protection, and safe cancellation on tracking loss. |
| **Smart Glide — Advanced 2D Scroll (`SmartGlideStateMachine`)** | Implemented & Unit-Tested (hardware ergonomics require physical validation) | Automatic entry when Index + Middle extend together (or optional legacy Hold mode), vertical/horizontal/diagonal 2D strokes inside safe screen interior bounds, stillness stop in dead zone, index-behind-middle temporal occlusion preservation, and Return-Movement Intelligence. |
| **Natural Return-Movement Intelligence** | Implemented & Unit-Tested | Suppresses accidental counter-scrolls while hand repositions back toward stroke origin; re-arms on hand stillness stabilization, envelope overshoot, timeout, or decisive fast reverse. |
| **Notification Shade & Quick Settings (`SystemGestureRecognizer`)** | Implemented & Unit-Tested (OEM Accessibility behavior varies by ROM) | Open relaxed palm stabilized + deliberate downward sweep triggers `GLOBAL_ACTION_NOTIFICATIONS`; follow-up downward sweep opens `GLOBAL_ACTION_QUICK_SETTINGS`. Guarded against triggering when exiting Smart Glide. |
| **Centralized Gesture State Machine (`ContextAwareGestureEngine`)** | Implemented & Unit-Tested | Coordinates `TRACKING`, `CURSOR`, `PINCH`, `DRAG`, `SMART_GLIDE`, `NOTIFICATION`, `QUICK_SETTINGS`, `SYSTEM_ACTION`, `TEMPORARY_LOST`, and `NEUTRAL_COOLDOWN` with strict drag/scroll priority isolation. |
| **Smart Like 1-Hand (`SmartLikeStateMachine` & `AccessibilityLikeNodeMatcher`)** | Implemented & Unit-Tested | Thumb-to-Middle Snap or Thumb Up with per-app node matching for Instagram Reels, TikTok, and YouTube Shorts, plus fallback action options for other apps. |
| **Screen Off Hold (`GLOBAL_ACTION_LOCK_SCREEN`)** | **Experimental (API 28+, off by default)** | Steady middle-finger-only hold with mandatory neutral hand reset and cooldown; requires Android 9.0 (API 28)+ and user opt-in in Gesture Studio. |
| **Two-Hand Heart Smart Like (`TWO_HAND_HEART`)** | **Experimental (opt-in)** | Dynamically enables `numHands = 2` in `HandLandmarkerProcessor` with nearest-wrist primary-hand association only when Two-Hand Heart is selected in Gesture Studio. |
| **Two-Finger Back Navigation (`gesture_flick_back`)** | Not Implemented (Planned V0.6) | Intentionally deferred to keep 2D horizontal Smart Glide scrolling free of gesture conflicts. |
| **Dwell Auto-Click (`gesture_dwell_click`)** | Not Implemented (Planned V0.6) | Listed cleanly as Planned in Gesture Catalog. |

---

## Known Android & Accessibility Limitations

- **Screen Off (`GLOBAL_ACTION_LOCK_SCREEN`):** Supported only on Android 9.0 (API 28+) via `AccessibilityService.performGlobalAction`. Devices running Android 8.0/8.1 (API 26–27) or custom OEM lock policies may ignore the action; TMSO surfaces honest feedback when unavailable.
- **Accessibility UI Node Visibility:** Some apps obfuscate view IDs, render Likes inside custom OpenGL/SurfaceView canvases without accessibility nodes, or mark windows as `FLAG_SECURE` / DRM-protected. TMSO explicitly reports unconfirmed short-video double-tap fallback rather than claiming node confirmation.
- **System Gestures & Safe Dispatch Zone:** `TmsoAccessibilityService` constrains dispatched 2D scroll strokes to the safe interior screen band (`20%..80%` width, `22%..78%` height) so horizontal/vertical Smart Glide sweeps do not collide with Android system edge Back gestures or status bar pulls.
- **Two-Hand Tracking Cost:** Keeping `numHands = 1` by default preserves low latency and battery life; `numHands = 2` activates only while `TWO_HAND_HEART` is actively selected.
- **Hardware Validation Requirement:** CameraX + MediaPipe landmark inference and Android `AccessibilityService` dispatch require a physical Android device (API 26+) with a front-facing camera and cannot be physically exercised in headless JVM/Robolectric builds.

---

## Architecture Overview

Source code under `app/src/main/java/com/example/`:

- `camera/` — `CameraPermissionHelper`, `CameraHandTracker`, `AirMouseTrackingService` (headless foreground tracking service coordinating `ContextAwareGestureEngine`).
- `tracking/` — `HandLandmarkerProcessor` (primary-hand wrist-tracking lock + opt-in 2-hand support), `HandSkeleton`.
- `cursor/` — `CursorConfigController`, `CursorCoordinateMapper`, `AdaptiveCursorFilter`.
- `gestures/` — `HandPostureMetrics`, `SmartPinchStateMachine`, `SmartGlideStateMachine`, `AirScrollStateMachine`, `SystemGestureRecognizer`, `SmartLikeStateMachine`, `ContextAwareGestureEngine`, `PinchTapStateMachine`, `GestureRecognizer`, `GestureCatalog`.
- `accessibility/` — `AccessibilityStatusHelper`, `AccessibilityLikeNodeMatcher`, `TmsoAccessibilityService` (floating cursor overlay, tap, continued-stroke drag, 2D interior scroll, Notification/Quick Settings/Lock Screen global actions, Smart Like lookup), `SamuraiFloatingCursorView`.
- `data/` — `TmsoModels`, `AirMouseRuntimeBridge`, `TmsoSettingsRepository` (DataStore Preferences + `GestureConfigSerializer`), `LocaleHelper`.
- `navigation/` — `TmsoDestination`, `TmsoNavHost`.
- `ui/` — `TmsoViewModel`, Samurai Elegance `theme/`, reusable `components/`, and `screens/`.

---

## Privacy Guarantees

- **100% On-Device Processing:** All MediaPipe hand landmark inference runs locally on the device.
- **Zero Network Access:** `AndroidManifest.xml` explicitly removes `INTERNET` and `ACCESS_NETWORK_STATE`; camera frames never leave the device.
- **Explicit Consent Only:** Camera permission, Accessibility Service opt-in, and Experimental features (Screen Off Hold, Two-Hand Heart) are never enabled without user action.
- **On-Demand Accessibility Lookup Only:** `tmso_accessibility_service_config.xml` enables window content retrieval strictly for on-demand Smart Like node lookup (`typeWindowStateChanged` only — no passive keystroke, text-input, or background content logging).
- **Transparent System Indicators:** Active foreground tracking always shows Android's camera privacy indicator and a persistent Stop notification.

---

## Build & Local Verification Commands

```bash
# Run local JVM unit and Robolectric Compose/serializer tests
gradle --no-daemon :app:testDebugUnitTest

# Build the Debug APK
gradle --no-daemon :app:assembleDebug
```

Debug APK output location:
`app/build/outputs/apk/debug/app-debug.apk`

---

## Manual Physical Device Validation Plan

1. **Install & Permissions**
   - Install `app-debug.apk` on a physical Android 8.0+ device (use an Android 9.0+ device to test Experimental Screen Off).
   - Verify Arabic RTL and English LTR layouts across Home, Air Mouse, Gesture Studio, and Settings without truncated headers or clipped chips.
2. **Smooth Cursor & Pinch / Drag Stability**
   - Hold index fingertip steady over a small icon or slider: confirm zero micro-jitter drift, smooth squeeze damping right before pinch clicks, and clean drag-and-drop without snapping back on brief hand loss (`TEMPORARY_LOST`).
3. **Smart Glide 2D, Occlusion & Return-Movement Intelligence**
   - Extend Index + Middle fingers together in a browser/feed app or Gesture Studio Live Test Bench: confirm automatic `SMART_GLIDE` activation without needing a separate trigger hold.
   - Test slow vertical reading scrolls, fast feed sweeps, stillness stop inside dead zone, horizontal carousels/galleries, and diagonal canvas panning.
   - Partially tuck/align index finger behind middle finger briefly while scrolling: confirm `Occlusion Hold` preserves Smart Glide instead of dropping abruptly into cursor mode.
   - Perform an upward scroll stroke and gently return your hand downward toward center: verify `Return Suppressed` prevents reverse counter-scrolling, then pause briefly (or perform a fast decisive swipe) and verify re-arming works cleanly.
4. **System Gestures & Experimental Opt-Ins**
   - Open relaxed palm steady -> deliberate downward sweep: confirm Notification Shade opens once.
   - Follow with a second downward sweep inside ~2.5s: confirm Quick Settings expands.
   - Exit Smart Glide directly into an open palm: confirm Notification Shade does **not** falsely trigger during transition.
   - Enable **Screen Off (Experimental)** in Gesture Studio on API 28+, hold middle finger steady (~0.5s): confirm screen locks once and requires neutral reset before re-arming.
5. **Smart Like & Two-Hand Heart**
   - Test **Thumb-to-Middle Snap** on Instagram Reels / TikTok / YouTube Shorts and confirm honest feedback status (`Like confirmed` vs `unconfirmed fallback`).
   - Optionally select **Two-Hand Heart** in Gesture Studio and verify two-hand pose detection without stealing primary cursor tracking when moving back to one hand.
