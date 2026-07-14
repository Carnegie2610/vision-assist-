# roject Description

# Core Feature Design & Engineering Guide

This unified document serves as the conceptual and technical blueprint for the core functionalities of the Mobile-First Vision Assistant. It bridges real-world accessibility requirements with the advanced computer vision and IoT concepts required for **MCF 684**.

## FEATURE 1: Smart Currency & Bill Scanner

Focusing on on-device currency scanning introduces specific design challenges when users are visually impaired. Below is how we address these technical and user experience hurdles.

### 1. Technical & Video Processing Challenges

#### A. Handling Deformation, Wrinkles, and Occlusion

- **The Challenge:** Visually impaired users will often hold the bill with their fingers, covering parts of it. The bill might also be crumpled, folded in half, or dirty.
- **What to Account For:**
    - Traditional template matching (comparing pixel-to-pixel) will fail completely.
    - We must use local feature descriptors (like **ORB** or **SIFT**) that detect robust "keypoints" (edges, corners, distinct markings).
    - To map a wrinkled or angled bill back to a flat reference template, we use a Homography matrix $H$:$$\begin{bmatrix} x' \\ y' \\ 1 \end{bmatrix} = H \begin{bmatrix} x \\ y \\ 1 \end{bmatrix} = \begin{bmatrix} h_{11} & h_{12} & h_{13} \\ h_{21} & h_{22} & h_{23} \\ h_{31} & h_{32} & h_{33} \end{bmatrix} \begin{bmatrix} x \\ y \\ 1 \end{bmatrix}$$
    - Using **RANSAC** (Random Sample Consensus) helps filter out "outliers" (like the user's fingers, background clutter, or desk textures) so the algorithm only matches the bill itself.

#### B. Frame-Rate vs. Battery Optimization on Mobile

- **The Challenge:** Extracting feature points (especially SIFT) on every single live video frame at 30 FPS will overheat the phone and drain the battery within minutes.
- **What to Account For:**
    - **Feature Selection:** Use **ORB** (Oriented FAST and Rotated BRIEF) instead of SIFT. ORB is specifically optimized for mobile platforms and is up to two orders of magnitude faster.
    - **Intermittent Inference:** Instead of processing all 30 frames per second, run the detection algorithm only $2$ to $3$ times per second (every 10–15 frames) or only when the accelerometer detects the phone has held still.

#### C. The "Double Count" Problem (State Machine Tracking)

- **The Challenge:** If a user holds a $10 bill in front of the camera, the app will recognize it. If they keep holding it there, the app might keep announcing "Ten dollars... Ten dollars" and continuously add to a running total.
- **What to Account For:**
    - We need a state machine to track "Temporal Continuity".
    - Once a bill of denomination $D$ is detected, the app must wait until that bill completely leaves the video frame (or when matched keypoints drop to near zero) before it allows another bill to be added to the running total.
    - *Tracking Logic:* Use optical flow (tracking the motion of keypoints across consecutive frames) to detect when a bill is being pulled away.

### 2. User Experience & Accessibility (UX)

#### A. Guiding the User to Frame the Bill

- **The Challenge:** A blind user cannot see the screen to know if they are holding the bill too close, too far, or completely out of the camera's field of view.
- **What to Account For:**
    - **Tactile Guidance:** If the camera detects "blurry paper" but cannot find keypoints, use a slow haptic vibration to guide the user to move the bill further away.
    - **No-Contrast Warnings:** If the background matches the bill color (e.g., a green bill on a green tablecloth), the app should verbally suggest placing the bill on a dark or contrasting surface.

#### B. The Currency "Fold" Test

- **The Challenge:** Many blind individuals fold different denominations in specific ways to keep track of them in their physical wallets.
- **What to Account For:**
    - Our image library must include templates of folded bills (e.g., a $20 bill folded in half) so the app can recognize it even when it is not fully laid flat.