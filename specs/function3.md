## FEATURE 3: Non-Visual User Flow & Interaction Model

To ensure accessibility, the physical interaction design is built entirely around gestural, haptic, and acoustic feedback loops. Screen layouts are completely bypassed.

### 1. Global Navigation Gesture Flow

Instead of looking for buttons, the user sweeps their finger across the screen or tilts the physical device to move between the features.

```
                  [ Swipe Up ]
            +----------------------+
            |  OCR / "READ ALOUD"  |
            +----------------------+
                     ^    |
          Swipe Down |    | Swipe Up
                     |    v
            +----------------------+
            |   CURRENCY SCANNER   | <--- (Default Mode on Launch)
            +----------------------+
```

- **On Launch:** The app opens in the **Currency Scanner** mode. The phone produces a distinct double-vibe pulse (2 quick buzzes) and speaks: *"Currency Mode active. Ready to scan cash."*
- **Changing Modes:** Swiping up switches to **OCR Mode**. The phone responds with a single long, smooth vibration and speaks: *"Reader Mode active."* Swiping down returns to Currency Mode.

### 2. Detailed Interaction Walkthroughs

#### Flow A: Scanning a Banknote (Currency Mode)

```
[User holds cash] -> [Dynamic Checks] -> [ORB Feature Match] -> [Spoken Value] -> [State Reset]
                          |
             +------------+------------+
             |                         |
       (Low Contrast)             (Too Blurry)
             |                         |
     [Voice Warning]            [Slow Haptic Pulse]
```

1. **Trigger:** The user points the camera toward a surface holding their money. They do not need to press a capture button; the pipeline runs continuously.
2. **Environment & Framing Feedback:**
    - *If the room is dark:* The lux sensor triggers the LED flash.
    - *If the paper is out of frame/too close:* The camera registers a high blur rating without keypoints. The app produces a **slow, pulsing haptic pattern** (60 BPM) signifying *"pull back your phone."*
    - *If the background matches the bill:* The system detects minimal edge contrast surrounding the bill shape. It speaks: *"Try placing the cash on a darker surface."*
3. **Detection and Speech Output:**
    - Once matched keypoints surpass a confidence threshold (e.g., ORB matches $\ge 40$ inliers under RANSAC), the app reads out the denomination instantly: *"Ten dollars."*
    - The app registers this bill in the temporal state tracker. If the user holds the bill still, the app remains silent to prevent auditory clutter.
4. **Running Total Loop:**
    - The user swipes two fingers left. The app reads the running session total: *"Session total: Ten dollars."*
    - The user sweeps the current bill away and presents a new one. The tracker detects the frame clear state and resets, waiting to read the next bill.

#### Flow B: Reading a Document (OCR Mode)

```
[Double-Tap Screen] -> [Gyroscope Check] -> [Camera Click Sound] -> [Warp & OCR] -> [Smart NLP Summary]
                             |
                      (Moving too fast)
                             |
                     [Fast Haptic Buzz]
```

1. **Trigger:** The user points their camera at a document (e.g., a medicine bottle or menu) and **double-taps anywhere** on the touchscreen.
2. **Motion Verification:**
    - The phone checks gyroscope values.
    - *If moving too fast:* The phone emits a **fast, sharp buzz** (180 BPM) to signal unsteady hands. It speaks: *"Holding steady... please wait."*
    - *Once steady:* The app instantly fires a simulated "Camera Shutter Click" sound effect to confirm the frame was successfully captured.
3. **Processing Phase:**
    - The phone plays a low, rhythmic ticking sound (like a quiet metronome) to signal that background processing (Perspective Transform -> Adaptive Binarization -> OCR) is currently occurring.
4. **Intelligent Reading & Navigation Output:**
    - The system bypasses formatting boilerplate and speaks only the parsed, simplified result: *"This is Ibuprofen, 200mg. Instruction reads: Take 2 tablets every 6 hours."*
    - **Review Gestures:**
        - *Single Tap:* Pauses or resumes the audio readout.
        - *Two-Finger swipe right:* Rewinds 10 seconds.
        - *Two-Finger swipe left:* Skips forward 10 seconds.

### 3. Post-Task Behavior & State Recovery (The "What Happens Next?" Loop)

To prevent the user from being stranded in an ambiguous state, both modes have structured exit and standby behaviors:

```
            +--------------------------------------------+
            |             TASK COMPLETION                |
            +--------------------------------------------+
                     |                          |
             [ Currency Mode ]             [ OCR Mode ]
                     |                          |
         No cash seen for 10s              Readout ends
                     |                          |
            [ Session Summary ]            [ Standby Hum ]
            "Total transaction:            "End of text."
               Thirty Dollars"             - Swipe to save
                     |                     - Tap to replay
                     +------------+-------------+
                                  |
                        [ IoT Idle State ]
                   (30 seconds of inactivity)
                                  v
                      Camera FPS drops (5 -> 1)
                      To save CPU & battery
```

#### A. In Currency Mode (After Scan Complete)

1. **The "Idle Transaction" Timeout:**
    - When a bill is scanned, the app adds it to the running session total. If the camera detects **no bills in frame for 10 consecutive seconds**, the app assumes the cash-counting session is complete.
    - **The Output:** The app plays a soft "bell chime" and speaks a natural summary: *"Session complete. Total transaction is thirty dollars. Ready for next scan."*
2. **Auto-Reset State:**
    - The running total resets to $0 only when a new bill is introduced or if the user performs a **two-finger double-tap** to clear the memory.

#### B. In OCR / Read Aloud Mode (After Reading Complete)

1. **The Task End Notification:**
    - When the text readout reaches the very end of the parsed summary, the app speaks: *"End of text."* followed by a brief, low-frequency acoustic hum. This lets the user know the system didn't freeze.
2. **The Post-Read Actions:**
    - **Save Document (Shake to Save):** If the user wants to keep this text (e.g., a food recipe or instruction card), they physically **shake the phone**. The accelerometer registers the shake, plays a "folder slide" sound effect, and saves the text to a local history database.
    - **Replay Document:** A simple **single-tap** on the screen replays the entire text from the beginning without running the camera/OCR process again.
    - **New Capture Standby:** The app remains in a listening standby state. If the user double-taps, it instantly overwrites the current buffer and scans a new document.

#### C. IoT Power Preservation Loop (Both Modes)

Because continuous video processing is incredibly resource-heavy on phones:

1. **Sensor Gating (Continuous Check):** If the gyroscope detects the phone has been placed flat on a table (face down or face up) or remains absolutely still for **30 seconds**:
2. **CPU Throttling:** The app automatically ramps down the camera capture thread from **5 FPS to 1 FPS**, reducing CPU usage by 80% to save battery.
3. **Waking Up:** As soon as the gyroscope detects the user picking up or tilting the phone, the system instantly ramps the capture thread back to full speed, notifying the user with a subtle click.