Build a Driver Fatigue Detection Android app from scratch with the following requirements:

OVERVIEW:
Real-time driver drowsiness detection using the front camera.
Fully offline, no cloud calls. Built with Jetpack Compose UI.

TECH STACK:
- ML Kit Face Mesh Detection (com.google.mlkit:face-mesh-detection:16.0.0-beta1)
- CameraX (camera-core, camera-camera2, camera-lifecycle, camera-view — version 1.3.1)
- Jetpack Compose (BOM 2024.02.00)
- MVVM with StateFlow + collectAsState()
- Kotlin Coroutines
- Min SDK 24, Compile SDK 34, Kotlin DSL build files

PACKAGE NAME: com.ramesh.fatiguepoc

FOLDER STRUCTURE:
com.ramesh.fatiguepoc/
├── ml/EarCalculator.kt
├── ml/FatigueAnalyzer.kt
├── camera/FatigueDetectionAnalyzer.kt
├── ui/FatigueViewModel.kt
└── ui/MainActivity.kt  ← setContent { FatigueApp() }

CORE ALGORITHM — Eye Aspect Ratio (EAR):
EAR = (||p2-p6|| + ||p3-p5||) / (2 × ||p1-p4||)
- Left eye indices:  [33, 160, 158, 133, 153, 144]
- Right eye indices: [362, 385, 387, 263, 373, 380]
- EAR threshold: 0.25
- WARNING: 24 consecutive closed frames (~1 sec)
- CRITICAL: 48 consecutive closed frames (~2 sec)

COMPOSE UI REQUIREMENTS:
- Use Box to layer CameraX PreviewView (via AndroidView) fullscreen
- Overlay a HUD at the bottom using a semi-transparent Surface or Box
- Use animateColorAsState() to smoothly transition alert colors
- Collect FatigueState from ViewModel using collectAsState()
- No XML layouts at all — everything in Compose

HUD shows:
- Alert status (animated color: Green / Yellow / Red)
- Left EAR and Right EAR values
- Closed frame count
- Average inference latency ms

ALERTS:
- NORMAL  → Green, "● ALERT"
- WARNING → Yellow, "⚠ DROWSY — Focus!"
- CRITICAL → Red, "🚨 FATIGUE DETECTED" + haptic feedback

KEY IMPLEMENTATION RULES:
1. imageProxy.close() must be in addOnCompleteListener only
2. STRATEGY_KEEP_ONLY_LATEST on ImageAnalysis
3. DEFAULT_FRONT_CAMERA for CameraX
4. face.allPoints for the 478-point landmark list
5. FLAG_KEEP_SCREEN_ON in MainActivity
6. Runtime CAMERA permission using rememberLauncherForActivityResult
7. Dark background #000000, automotive-style monospace font for EAR values

MANIFEST:
- CAMERA permission only (no internet needed)
- screenOrientation = fullSensor