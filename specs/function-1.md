## FEATURE 2: "Read Aloud" Companion (OCR & Document Parsing)

The text reading system must handle unpredictable, non-ideal environmental conditions and turn raw text into conversational, structured audio.

### 1. Technical & Video Processing Challenges

#### A. Perspective Distortion & Skew Correction

- **The Challenge:** Visually impaired users rarely hold a document, bottle, or sign perfectly flat or parallel to the phone’s camera sensor. This results in severe perspective warping.
- **What to Account For:**
    - We must apply a 4-point **Perspective Transform** to warp the captured text region back to a flat, orthographic, top-down view prior to passing it to the OCR engine.
    - *Mathematical Model:* We determine a $3 \times 3$ transformation matrix $M$ using four source coordinate pairs $(u_i, v_i)$ and four destination coordinate pairs $(x_i, y_i)$:$$s \begin{bmatrix} x \\ y \\ 1 \end{bmatrix} = M \begin{bmatrix} u \\ v \\ 1 \end{bmatrix}$$
        
        where $s$ is a scaling factor. Applying $M^{-1}$ warps the skewed perspective back to a neat rectangular plane, dramatically improving OCR character accuracy.
        

```
       [ Skewed Camera View ]                         [ Warped/Corrected View ]
       +--------------------+                          +--------------------+
       |   /~~~~~~~~~~~~\   |                          |  ================  |
       |  /  TEXT BLOCK  \  |  --Perspective Warp-->   |  ================  |
       | /________________\ |       (Matrix M)         |  ================  |
       +--------------------+                          +--------------------+
```

#### B. Shadow Mitigation & Adaptive Binarization

- **The Challenge:** Handheld cameras cast phone shadows onto reading materials, and uneven room lighting makes text illegible to standard, global-threshold OCR systems.
- **What to Account For:**
    - **Adaptive Thresholding:** Instead of applying a single global brightness cutoff, we compute local thresholds. For each pixel $(x,y)$, we set the threshold $T(x,y)$ based on a local neighborhood (e.g., a Gaussian or mean block of size $k \times k$):$$T(x,y) = \text{mean}(I_{\text{local}}) - C$$
        
        where $C$ is a constant. This cleanly isolates black text on a white background, even when half of the page is covered in shadow.
        

#### C. Blur Detection & Stabilization

- **The Challenge:** Shaky hands cause motion blur, which scatters OCR engine recognition.
- **What to Account For:**
    - **Laplacian Variance Method:** We measure the "sharpness" of an incoming frame by calculating the variance of the Laplacian operator over the grayscale image $I$:$$\text{Blur Score} = \text{Var}(\nabla^2 I)$$
        
        If the variance is below a predefined threshold $\text{Blur}_{\text{threshold}}$, the image is too blurry. The app silently discards the frame and waits for a sharper frame rather than speaking incorrect gibberish.
        

### 2. IoT & Sensor Fusion Integration

#### A. Smart Illumination (Lux Sensor Feedback Loop)

- **The Challenge:** In low-light environments, OCR accuracy plummets.
- **The IoT Mechanism:**
    - The app continuously polls the phone’s hardware ambient light sensor to measure illuminance $L$ (in Lux).
    - If the system detects a text-scanning trigger and $L < L_{\text{threshold}}$ (typically $\approx 50\text{ lux}$), the app programmatically toggles the phone’s LED flashlight on at a medium brightness setting to illuminate the target document without causing harsh glare spots on glossy paper.

#### B. Gyroscopic Gating

- **The Sensor Role:** The phone's onboard gyroscope tracks angular velocity $\omega$ on three axes ($x, y, z$).
- **The Logic:**
    - When the user triggers a "Read" command, the app checks if $\sqrt{\omega_x^2 + \omega_y^2 + \omega_z^2} > \omega_{\text{motion_limit}}$.
    - If the phone is moving too fast, the app pulses a short warning haptic pattern (e.g., "slow down") and delays capturing the frame until the gyroscope reads a steady state. This prevents useless CPU processing on smeared frames.

### 3. Smart Parsing & Conversational NLP

#### A. Bypassing the "Wall of Text"

- **The Challenge:** Reading out raw OCR blocks (such as formatting boilerplate, page numbers, or ingredient listings) causes immediate "auditory fatigue."
- **What to Account For:**
    - We parse raw OCR strings through structured semantic rules or a lightweight local NLP parser.
    - **Contextual Templates:**
        - *Medicine Bottle:* Isolate key regex strings like `\d+mg` or instructions like `Take \d+`. Summarize to: *"This is Ibuprofen, 200mg. Take 2 tablets."*
        - *Restaurant Menu:* Parse item names and matching prices, ignoring column filler characters. Summarize to: *"Chicken Salad is 12 dollars, Vegetable Soup is 8 dollars."*