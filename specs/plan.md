# Implementation Plan — Mobile-First Vision Assistant

## Scope Decision: Phase 2 (Currency Scanner) Abandoned

**Status as of this decision:** OpenCV native library integration is blocked — `libopencv_java5.so` (from the official OpenCV 5.0.0 Android SDK, vendored locally at `:opencv`) requires `libc++_shared.so`, which only ships inside the Android NDK. Multiple attempts to install the NDK (via `sdkmanager` CLI and Android Studio's SDK Manager GUI) failed with "Not in GZIP format" — a download corruption error that persisted across both tools and multiple retries, despite confirmed working connectivity to Google's servers otherwise. A scavenged `libc++_shared.so` from an older cached AAR was tried as a workaround but caused a different crash (`__emutls_get_address` symbol not found) due to ABI mismatch between NDK toolchain generations.

**Decision:** Rather than continue sinking time into this infrastructure problem, Phase 2 (Currency Scanner — ORB, homography, RANSAC, the double-count state machine, HSV contrast detection) and Phase 3 steps 15-17 (perspective transform, adaptive thresholding, Laplacian blur detection — all OpenCV-dependent) are **abandoned for this build**. The code for Phase 2 (`CurrencyMatcher.kt`, `FrameAnalyzer.kt`) remains in the repo, verified to compile correctly against the OpenCV 5.x API, and is guarded so its runtime failure doesn't crash the app — but it is not a working feature.

**Focus going forward:** polish and complete every feature that does not depend on OpenCV — this covers all of Phase 1 (done), Phase 3's ML Kit OCR + NLP parsing (done, core flow working), Phase 4 (gestures/navigation), and Phase 5 (visual UI), plus Phase 6 testing/profiling scoped to the OCR/Read Aloud flow only. The camera overlay's currency-side visuals (keypoint glow, warped bounding box) are dropped along with Phase 2; the OCR-side overlay (text highlight strip, reading progress bar) is unaffected and still in scope.

**Further scope cut:** Currency Mode is removed entirely, not kept as a placeholder — the app is now Reader/Read-Aloud Mode only, with no mode-switching UI. This drops the swipe up/down mode-switch gesture and the two-finger-double-tap "clear currency total" gesture from Phase 4 scope (nothing to switch to or clear). Remaining Phase 4 scope: double-tap (OCR capture, already wired), single-tap (pause/resume, already wired), two-finger swipe left/right (rewind/skip 10s), shake (save to history), and the IoT power-preservation FPS throttle loop.

**To revisit later:** if the NDK download issue is resolved (e.g. via a different network, VPN, or manually transferring the NDK zip from another machine), Phase 2 code is already written and just needs `libc++_shared.so` copied into `opencv/src/main/jniLibs/<abi>/` to potentially start working — see the git history / this section for context.

## Currency Scope (Feature 1) — historical, superseded by the abandonment above

**Target currency:** Central African CFA franc (XAF, BEAC-issued — Cameroon, Gabon, Chad, Congo, etc.), not USD as shown in the original spec examples.

**Denominations for initial build:** 500 and 1000 franc notes only. Additional denominations (2000, 5000, 10000) can be added later once the reference-template pipeline is validated on these two.

**Spoken output:** English TTS, with the currency unit swapped to francs (e.g., "Five hundred francs" / "One thousand francs" instead of the spec's "Ten dollars" examples). No minor/decimal subunit handling needed — CFA francs have no practical cents equivalent, simplifying running-total logic versus USD.

**Downstream impact:** All ORB/homography reference bill templates (flat + folded, per Feature 1 spec's fold test) must be built from real or accurately reproduced XAF 500/1000 notes — the spec's USD examples are illustrative only and do not transfer.

**Reference images status:** Clean, flat, front-facing reference scans for all 5 BEAC denominations (500/1000/2000/5000/10000 francs) are available in `money-samples/` (~579×314px PNG). These are sufficient to start Phase 2 ORB/homography integration and prove the pipeline works. Still needed before Phase 6 testing: (a) folded/wrinkled variants per the spec's fold test, (b) back-of-note images if back-side scanning is in scope, (c) real phone-camera captures (not clean reference scans) at varied angles/lighting/occlusion for realistic pipeline validation. Higher-resolution originals of the flat templates would also help ORB keypoint density if available.

---

## Tech Stack Decision (Summary)

**Platform:** Native Android only (Kotlin) — no iOS, no Flutter/React Native.

**Rationale:**
- The core of this app is real-time computer vision (ORB feature matching, homography, RANSAC, adaptive thresholding, Laplacian blur detection) and tight sensor fusion (gyroscope, accelerometer, ambient light sensor, haptics, torch control) — not a typical CRUD/UI app.
- OpenCV Android SDK integrates directly into Kotlin with no bridging layer, official docs, and the most mature ecosystem for exactly these algorithms (ORB, homography, RANSAC, adaptive threshold are all built in).
- CameraX gives direct, low-latency control over frame-rate gating (processing every 10-15th frame, dropping FPS 5→1 on stillness) — the kind of frame-level control that is harder to get right through a cross-platform camera plugin/bridge.
- SensorManager, VibrationEffect, CameraManager torch control, and TextToSpeech are all first-party Android APIs in the same process — no cross-language handoff, no platform-channel latency, single-stack debugging.
- **Hard platform blocker for iOS:** iOS does not expose a public ambient light sensor API (`SensorManager.TYPE_LIGHT` is Android-only). Feature 1's "lux sensor triggers flashlight" requirement cannot be implemented on iOS as specified. This alone rules out a dual-platform requirement without dropping/faking that feature on iOS.
- Flutter was seriously considered (OpenCV via Dart FFI to a shared C++ core, `camera`/`sensors_plus`/`flutter_tts` plugins) and is a legitimate option if dual-platform were required, but it adds a second language boundary (Dart ↔ C++ FFI), less mature community OpenCV bindings than the official Android SDK, and no mainstream ambient-light-sensor plugin. Since Android-only is acceptable here, native Android is simpler on every axis: setup, debugging, package maturity, and mental model.

**Rejected paths:**
- React Native — camera frame data over the JS bridge at even 2-3 fps full-resolution risks latency/memory issues unless very carefully engineered with raw buffers; no meaningful advantage over Flutter for this workload.
- Flutter — viable but not chosen, since Android-only was accepted and native removes an entire language-boundary (FFI) from the riskiest part of the project.
- Two native codebases (Android + iOS) — rejected because iOS can't fulfill Feature 1's lux-sensor requirement anyway, so dual-platform doesn't pay for itself here.

---

## Software / SDK Requirements

- **Android Studio** — latest stable release
- **Android SDK Platform 34+**, **minSdk 26** (Android 8.0 — required for stable CameraX + modern sensor APIs)
- **Kotlin** (bundled with Android Studio)
- **Gradle** (bundled)
- **Physical Android device strongly recommended for all testing** — emulator sensor simulation (gyroscope, ambient light, torch) is unreliable/unsupported for this app's core interactions. Device needs: gyroscope, accelerometer, ambient light sensor, torch-capable camera, Android 8+.

## Key Dependencies (Gradle)

| Purpose | Library | Notes |
|---|---|---|
| Camera pipeline | `androidx.camera:camera-camera2`, `camera-lifecycle`, `camera-view` (CameraX) | Frame-rate gating, exposure/torch control |
| Computer vision | `org.opencv:opencv-android` | ORB, homography, RANSAC, adaptive threshold, Laplacian variance |
| On-device OCR | `com.google.mlkit:text-recognition` | Free, on-device, no network required |
| Text-to-speech | `android.speech.tts.TextToSpeech` | Built-in, no package needed |
| Sensors (gyro/accel/light) | `android.hardware.SensorManager` | Built-in, no package needed |
| Haptics | `android.os.VibrationEffect` / `Vibrator` | Built-in, no package needed |
| Flashlight/torch | `CameraManager.setTorchMode()` | Built-in, no package needed |
| Local storage (saved documents) | `androidx.room` | For "shake to save" history (Feature 3) |

## Expected App Size

- OpenCV Android SDK: ~15-25MB added to APK (trimmable via ABI splitting)
- ML Kit on-device text recognition models: ~10-20MB
- **Estimated installed size: 40-70MB**

---

## Build Plan

Ordered by dependency and risk: infrastructure first, then the riskiest unknowns (CV accuracy, sensor gating) early so failures surface with time to adjust, UI polish last.

### Phase 0 — Project Setup
1. Create Android Studio project (Kotlin, minSdk 26, targetSdk 34)
2. Add core dependencies: CameraX, OpenCV Android SDK, ML Kit Text Recognition, Room
3. Set up permissions (camera, vibrate) and runtime permission request flow
4. Verify a bare CameraX preview renders correctly on a physical device

### Phase 1 — Sensor & Feedback Foundation
5. Wire up SensorManager listeners: gyroscope, accelerometer, ambient light sensor
6. Implement haptic patterns: double-vibe pulse (mode launch), slow 60 BPM pulse ("pull back"), fast 180 BPM buzz ("moving too fast")
7. Implement TTS wrapper: speak, pause/resume, rewind/skip 10s semantics for playback review gestures
8. Implement torch control gated on lux threshold (~50 lux), medium brightness setting to avoid glare on glossy paper

### Phase 2 — Currency Scanner Core (Feature 1) — highest technical risk, build first
9. Integrate OpenCV: ORB keypoint detection running on gated frames (2-3/sec, not full 30fps)
10. Implement homography matrix (H) + RANSAC matching against reference bill templates (XAF 500 & 1000 franc notes), including folded-bill templates (e.g., 1000 franc note folded in half)
11. Build the "double-count" state machine: temporal continuity tracking, detect bill removal via keypoint-drop / optical flow, block re-counting the same bill
12. Add low-contrast detection (HSV color distribution matching between bill and background) → verbal "place on darker surface" warning
13. Add blur/out-of-frame detection (no keypoints found + high blur score) → slow 60 BPM haptic guidance pulse
14. Wire spoken denomination output ("Five hundred francs" / "One thousand francs") on ORB match ≥40 inliers under RANSAC; running session total via two-finger-left-swipe query; 10s no-bill-in-frame idle timeout → spoken session summary + bell chime; two-finger double-tap to manually clear total

### Phase 3 — OCR / Read Aloud Core (Feature 2)
15. Implement 4-point perspective transform (matrix M) to warp skewed capture to flat orthographic view before OCR
16. Implement adaptive thresholding (local mean/Gaussian block, threshold T(x,y) = mean(I_local) − C) for shadow-robust binarization
17. Implement Laplacian variance blur detection (Var(∇²I)); discard frame and wait for a sharper one if below threshold
18. Integrate ML Kit Text Recognition on the processed (warped + binarized) frame
19. Build lightweight NLP/regex parser for contextual templates:
    - Medicine bottle: extract `\d+mg`, `Take \d+` patterns → "This is Ibuprofen, 200mg. Take 2 tablets."
    - Restaurant menu: extract item names + matching prices, ignore filler characters → "Chicken Salad is 12 dollars..."
20. Wire audio/haptic cues: simulated shutter click on capture, low rhythmic ticking sound during processing, "End of text" + low-frequency hum on readout completion; shake-to-save (accelerometer-triggered, Room-backed history), single-tap replay from buffer (no re-scan), double-tap to overwrite buffer with new capture

### Phase 4 — Interaction & Navigation Layer (Feature 3)
21. Implement global gesture recognizer: swipe up/down (mode switch), double-tap (trigger OCR capture), single tap (pause/resume), two-finger swipe left/right (skip/rewind 10s), two-finger double-tap (clear currency total), shake (save document)
22. Wire mode transition feedback: double-vibe pulse + "Currency Mode active" on launch/swipe-down; single long smooth vibration + "Reader Mode active" on swipe-up
23. Implement IoT power-preservation loop: gyroscope-detected stillness (flat on table or motionless) for 30s → throttle capture thread from 5 FPS to 1 FPS; motion detected → ramp back to full speed with a subtle click notification

### Phase 5 — Visual UI Layer (Feature 4)
24. Build high-contrast layout: true black (#000000) background, Safety Yellow (#FFD700) + white (#FFFFFF) primary interactive elements, high-luminosity green (#39FF14) success / neon red (#FF3131) error cues — maintain ≥7:1 contrast ratio (WCAG 2.1 AAA)
25. Implement scalable typography: geometric sans-serif (Roboto), Bold(700)/Extra Bold(900) only, body text minimum 24pt, headers up to 36pt
26. Build camera overlay: neon green keypoint-glow dots (currency ORB matches), dynamically warped bounding box (homography-projected), translucent yellow text-highlight strip (OCR), green reading-progress bar synced to audio playback position
27. Build persistent status bar (live FPS indicator, battery percentage) and dynamic session total display banner

### Phase 6 — Integration, Testing, Battery/Perf Validation
28. End-to-end test both flows on-device: real bills (flat, wrinkled, folded, partially occluded), real documents (medicine bottles, menus) under varied lighting (dark room, glare, shadowed)
29. Profile with Android Studio Profiler: FPS vs. battery/CPU consumption comparing full-resolution vs. downsampled/gyro-gated frame processing
30. Collect real-time optimization metrics (FPS, latency in ms, CPU/battery draw) into a comparison table for the academic write-up (MCF 684)
31. Accessibility validation pass — ideally with an actual blind or low-vision tester, or at minimum a sighted tester with eyes closed relying solely on audio/haptic feedback
