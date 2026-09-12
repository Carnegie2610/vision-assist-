# VisionAssist

An Android app that reads printed text aloud for blind and low-vision users. You control it with gestures, and it answers with speech, vibration and sounds, so you don't need to see the screen. Text recognition runs entirely on the phone, with no network connection.

Built as the project for **MCF 684** (Mobile-First Vision Assistant).

## Features

- **Read Aloud (OCR).** Double-tap anywhere to take a photo. Google ML Kit reads the text on the phone and the app speaks it.
- **Smart summaries.** Instead of reading a wall of text, a lightweight regex parser recognises common documents:
  - *Medicine labels:* "This is Ibuprofen, 200mg. Instruction reads: Take 2 tablets."
  - *Menus:* "Chicken Salad is 12 dollars, Soup is 6 dollars."
  - Any other text is read out as-is.
- **Playback control.** Single-tap to pause, resume or replay. Swipe with two fingers to skip or rewind one sentence. Long-press to change the speech speed (normal, fast, very fast, slow).
- **Shake to save.** Shake the phone to save the current reading to a local history (Room database). Browse and replay saved items from the *Saved History* screen.
- **Automatic flashlight.** In dim light (below about 50 lux, measured by the ambient light sensor), the torch turns on for the capture.
- **Battery saver.** After 30 seconds without movement (measured by the gyroscope), the camera drops from 5 FPS to 1 FPS. It returns to full speed with a short click as soon as the phone moves.
- **High-contrast interface** for low-vision users: a true-black background, Safety Yellow (`#FFD700`) and white text, and large bold type (WCAG 2.1 AAA contrast, 7:1 or better). A status bar shows FPS and battery level.

## Gestures

| Screen | Gesture | Action |
|---|---|---|
| Home (menu) | Swipe left / right | Move between *Reader Mode* and *Saved History* (spoken) |
| Home (menu) | Double-tap | Open the selected option |
| Reader Mode | Double-tap | Take a photo and read its text |
| Reader Mode | Single tap | Pause / resume, or replay once the reading has finished |
| Reader Mode | Two-finger swipe left | Skip forward one sentence |
| Reader Mode | Two-finger swipe right | Rewind one sentence |
| Reader Mode | Long-press | Change speech speed |
| Reader Mode | Shake phone | Save the current reading to history |
| Saved History | Swipe left / right | Move between saved items (spoken) |
| Saved History | Double-tap | Replay the selected item |

## Requirements

- **Android Studio** 2024.2 (Ladybug) or newer
- **JDK 17**
- **Android device running Android 8.0 (API 26) or later**, with a camera, gyroscope and accelerometer. An ambient light sensor is optional (it's only used for the automatic flashlight).

> A physical device is strongly recommended. Emulators do not reliably simulate the gyroscope, light sensor, torch or haptics that the app depends on.

### Toolchain versions

The project is pinned to versions supported by Android Studio Ladybug:

| Component | Version |
|---|---|
| Android Gradle Plugin | 8.8.2 |
| Gradle | 8.10.2 (wrapper) |
| Kotlin / KSP | 2.0.21 / 2.0.21-1.0.28 |
| compileSdk / targetSdk | 35 |
| minSdk | 26 |

Upgrade AGP, compileSdk and Android Studio together. Newer releases of AndroidX and CameraX require compileSdk 36+ and AGP 8.9+ (see the note in [app/build.gradle.kts](app/build.gradle.kts)).

## Getting started

```bash
git clone <repo-url>
cd blind-app
```

1. Open the project folder in Android Studio and let Gradle sync. Android Studio creates `local.properties` with your SDK path; this file is not committed.
2. Enable USB debugging on your phone and connect it.
3. Run the **app** configuration, or build from the command line:

```bash
./gradlew assembleDebug          # build the debug APK
./gradlew installDebug           # build and install on a connected device
./gradlew test                   # unit tests
./gradlew connectedAndroidTest   # instrumented tests (device required)
```

The debug APK is written to `app/build/outputs/apk/debug/`.

On first launch the app asks for camera permission. Reader Mode needs it.

## Project structure

```
app/src/main/java/com/visionassist/app/
├── VisionAssistApp.kt            Application class
├── ui/
│   ├── OnboardingActivity.kt     Launcher: swipeable menu (Reader Mode / Saved History)
│   ├── MainActivity.kt           Reader Mode: camera, OCR capture, gestures, power loop
│   ├── SavedHistoryActivity.kt   Browse and replay saved readings
│   └── TwoFingerSwipeDetector.kt Two-finger skip/rewind gesture
├── camera/
│   └── TorchController.kt        Turns on the flashlight when it's dark
├── ocr/
│   ├── TextRecognizerController.kt  ML Kit text recognition wrapper
│   └── DocumentParser.kt            Medicine / menu summary templates
├── feedback/
│   ├── SpeechController.kt       Text-to-speech with pause, rewind, skip and speed control
│   ├── HapticController.kt       Vibration patterns
│   └── SoundEffectController.kt  Shutter, processing tick, end-of-text hum
├── sensors/
│   ├── MotionSensorManager.kt    Gyroscope, accelerometer (shake), light sensor
│   └── BatteryLevelProvider.kt   Battery % for the status bar
└── data/
    ├── AppDatabase.kt            Room database
    ├── SavedDocument.kt          Saved reading entity
    └── SavedDocumentDao.kt       Data access object

specs/          Feature specs, implementation plan and project report
money-samples/  Reference images of Central African CFA franc (XAF) banknotes (for the dropped currency scanner)
```

## Tech stack

| Purpose | Technology |
|---|---|
| Language | Kotlin |
| Camera | CameraX 1.4.2 |
| On-device OCR | Google ML Kit Text Recognition |
| Local storage | Room 2.7.2 (with KSP) |
| Speech | Android `TextToSpeech` |
| Sensors / haptics / torch | `SensorManager`, `Vibrator`, CameraX torch control |
| UI | Android Views with ViewBinding, Material Components |

## Project status and limitations

The app currently has **one mode: Reader Mode**. The details are in [specs/plan.md](specs/plan.md). In short:

- **The currency scanner has been dropped.** The original plan included a banknote scanner for CFA francs, using OpenCV to match notes against the reference images. It was abandoned because the OpenCV native library needs the Android NDK, and the NDK could not be installed in the development environment. The reference images in `money-samples/` are kept in case the feature is picked up again.
- **The image preprocessing that depended on OpenCV is also missing.** This covers straightening angled photos (perspective correction), handling shadows (adaptive thresholding) and rejecting blurry frames. ML Kit processes the camera image unmodified, so hold the document flat, steady and well lit for best results.
- **Rewinding and skipping move one sentence**, not exactly 10 seconds.
- **Summaries are English only**, and menu prices are always read as "dollars".
- **The document templates are simple regex rules**, not real language understanding. Medicine names are guessed from the first capitalised line of text.

## Documentation

- [specs/plan.md](specs/plan.md): implementation plan, tech stack rationale and scope decisions
- [specs/function-2.md](specs/function-2.md): Feature 1, currency scanner (dropped)
- [specs/function-1.md](specs/function-1.md): Feature 2, Read Aloud (OCR and document parsing)
- [specs/function3.md](specs/function3.md): Feature 3, non-visual interaction model
- [specs/function4.md](specs/function4.md): Feature 4, high-contrast visual interface
- [specs/report.md](specs/report.md): project report outline
