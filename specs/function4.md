## FEATURE 4: Visual UI/UX Design & High-Contrast Interface

An accessible interface must be visually optimized. While completely blind users rely on audio and haptics, **low-vision users** benefit from highly specific visual interfaces designed to WCAG 2.1 AAA contrast guidelines. Furthermore, this provides a highly polished visual display for class presentations and grading.

### 1. The Design Philosophy & Visual Mechanics

#### A. Color Palette (WCAG 2.1 AAA Compliant Contrast)

- **Background:** True Black (`#000000`). This maximizes battery savings on OLED smartphone displays and provides the ultimate background contrast.
- **Primary Interactive Elements:** High-intensity "Safety Yellow" (`#FFD700`) and pure white (`#FFFFFF`). Yellow is the last color wavelength lost in many visual deterioration conditions.
- **System Status Cues:** High-luminosity Green (`#39FF14`) for success states and Neon Red (`#FF3131`) for errors or alignment failures.
- **Contrast Ratio:** Every element maintains at least a $7:1$ **contrast ratio** against the solid black background, exceeding the standard accessibility regulations.

#### B. Dynamic & Scalable Typography

- **Font Choice:** Clean, high-legibility, geometric Sans-Serif (e.g., *SF Pro Display* on iOS or *Roboto* on Android).
- **Font Weight:** Bold (`700`) and Extra Bold (`900`) only. Thin fonts disappear under blurred vision.
- **Sizing Constraints:** Body text is locked at a minimum of `24pt`, with system headers scaling up to `36pt` to support natural low-vision readability.

### 2. Live Screen Interface Mockup

Below is the layout of the app's interface when active. The screen acts as a single large gestural trackpad while displaying massive, high-contrast visual cues.

```
+-------------------------------------------------------------+
| [O] STATUS: ONLINE (5 FPS)                  (Battery: 94%)  | <-- (High-Contrast Status Bar)
+-------------------------------------------------------------+
|                                                             |
|                         [  CAM  ]                           |
|                                                             |
|                 +-----------------------+                   |
|                 |                       |                   |
|                 |     CURRENCY MODE     |                   | <-- (Camera Viewfinder with massive
|                 |                       |                   |      Safety-Yellow dotted outline)
|                 |     [ SCAN ZONE ]     |                   |
|                 |                       |                   |
|                 +-----------------------+                   |
|                                                             |
|   CURRENT SCAN:                                             |
|   "TEN DOLLARS"                                             | <-- (36pt Extra Bold Output Banner)
|                                                             |
+-------------------------------------------------------------+
|                                                             |
|   SESSION TOTAL: $10.00                                     | <-- (Persistent dynamic running total)
|                                                             |
+-------------------------------------------------------------+
|      <<< SWIPE UP FOR OCR / READER COMPANION MODE >>>       | <-- (Massive touch targeting guidance)
+-------------------------------------------------------------+
```

### 3. Visual Feedback Overlays (Computer Vision Highlights)

The app draws visual indicators over the live camera stream for low-vision users and grading displays.

#### A. Currency Scanner Highlights

- **Keypoint Glow:** When the ORB algorithm matches keypoints on a banknote, a swarm of small **Neon Green dots** cluster over the detected bill.
- **The Target Box:** A bounding box is drawn around the currency. If the bill is angled or wrinkled, the box warps dynamically to fit the homography coordinate projection $H$, showing the user the exact region being analyzed.

#### B. OCR "Read Aloud" Scanner Highlights

- **Character Highlight Strip:** As the OCR text parsing process runs, the detected text is highlighted in real-time with a translucent yellow strip.
- **Reading Progress bar:** A massive green progress bar advances along the bottom of the viewfinder, matching the audio playback position, so low-vision readers can follow along.

## Academic Value-Adds (Impressing Your Professor)

To present this as a highly academic, master's-level MCF 684 project, you can outline these technical components:

1. **Dual-Pipeline Architecture:** Present a diagram showing how the local camera frame queue feeds into two independent, lightweight processing threads (an ORB-based matcher for currency, and an adaptive binarizer + OCR engine for text).
2. **Color Space Invariance (HSV/CIELAB):** Explain how converting color channels allows you to isolate banknotes (using HSV color distribution matching) and detect dress shirt colors (using CIELAB Euclidean color distance) independently of changing ambient shadows.
3. **Real-Time Optimization Metrics:** Include an evaluation section in your report comparing local performance metrics: frame rate (FPS), latency (ms), and CPU/battery consumption when running full-resolution frames versus downsampled, gyro-gated frames.