# Driver Fatigue Detection Android App

A real-time, offline Android application built with **Jetpack Compose**, **CameraX**, and **ML Kit Face Mesh Detection** to monitor driver alertness.

## 🚀 Overview
This app uses the front-facing camera to analyze the driver's face and detect signs of fatigue such as:
- **Eye Closure**: Continuous eye closure for a specific duration.
- **Yawning**: Detection of wide mouth opening.
- **Head Drooping**: Detection of downward head tilt (pitch).

The app provides visual, audio, and haptic alerts to warn the driver.

---

## 🛠 Tech Stack
- **Language**: Kotlin
- **UI Framework**: Jetpack Compose
- **Camera Engine**: CameraX (v1.3.1)
- **ML Engine**: Google ML Kit Face Mesh Detection (v16.0.0-beta1)
- **Architecture**: MVVM (Model-View-ViewModel)

---

## 🧠 How It Works (For Freshers)

### 1. The Detection Pipeline
1. **Camera Stream**: CameraX captures the live camera feed and provides frames to an `ImageAnalysis` analyzer.
2. **Face Mesh**: ML Kit processes each frame to detect a 468-point 3D face mesh. This is much more precise than traditional face detection.
3. **Feature Extraction**: We extract specific landmark points (indices) for the eyes, mouth, and head orientation.

### 2. Core Algorithms

#### **Eye Aspect Ratio (EAR)**
Used to detect if eyes are open or closed.
- It calculates the ratio between the vertical distance and horizontal distance of eye landmarks.
- **Formula**: `EAR = (||p2-p6|| + ||p3-p5||) / (2 × ||p1-p4||)`
- If EAR falls below **0.25**, the eye is considered closed.

#### **Mouth Aspect Ratio (MAR)**
Used to detect yawning.
- Similar to EAR, it measures the vertical opening of the mouth.
- If MAR exceeds a threshold (e.g., **0.5**), it triggers a yawn warning.

#### **Head Pitch Estimation**
Used to detect if the driver's head is nodding off (drooping).
- We compare the distance between the forehead-to-nose and nose-to-chin.
- If the ratio changes significantly (nose getting closer to chin in 2D space), we detect a head droop.

### 3. Alert States
- **NORMAL**: Safe driving (Green HUD).
- **WARNING**: Drowsiness detected for ~1 second (Yellow HUD).
- **CRITICAL**: Fatigue detected for ~2 seconds (Red HUD + Sound + Vibration).
- **YAWNING**: Repeated yawning detected (Orange HUD).
- **HEAD DOWN**: Head tilted down for too long (Red HUD + Alert).

---

## 📂 Project Structure
- `com.ramesh.fatiguepoc.ml`: Contains `EarCalculator` (math logic) and `FatigueAnalyzer` (state machine).
- `com.ramesh.fatiguepoc.camera`: Contains `FatigueDetectionAnalyzer` which bridges CameraX and ML Kit.
- `com.ramesh.fatiguepoc.ui`: Contains `MainActivity` (UI) and `FatigueViewModel` (state management).

---

## 📖 How to Use
1. **Permissions**: Grant Camera permission when prompted.
2. **Mounting**: Place your phone on a dashboard mount facing you directly.
3. **Calibration**:
   - Tap the **CALIBRATE** button.
   - Keep your eyes wide open and look straight ahead.
   - Tap **FINISH CALIBRATION** to set your personal baseline.
4. **Monitoring**:
   - The HUD at the bottom shows real-time EAR, MAR, and Pitch values.
   - If you close your eyes or tilt your head down, the HUD will turn Red and an alarm will sound.

---

## ⚠️ Requirements
- Android Device (API 24+)
- Front-facing camera
- Good lighting for optimal face mesh detection

---

## 🛠 Installation
1. Clone the repository.
2. Open in **Android Studio (Ladybug or newer)**.
3. Build and Run on a physical device (Emulators may not support CameraX/ML Kit effectively).
