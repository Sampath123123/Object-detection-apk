# YOLOv8 Object Detection POC

**Proof of Concept: Real-time Object Detection on Mobile**

This is a standalone, production-ready POC demonstrating YOLOv8 object detection running natively on Android devices.

## What's Included

- **YOLOv8m TFLite Model** (26MB, INT8 quantized) - `app/assets/yolov8m.tflite`
- **80 COCO Classes** - `app/assets/labels.txt`
- **Original Model** - `yolov8m.pt` (for re-export if needed)
- **Live Camera Detection** - Real-time object detection
- **Static Image Detection** - Detect objects in gallery images

## Quick Start

### Prerequisites
- Android Studio (or just Android SDK)
- Android device or emulator (API 19+, Android 4.4+)

### Build APK
```bash
# Option 1: Command line
./gradlew assembleDebug

# Option 2: Android Studio
# Open folder → Build → Build APK
```

### Install
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Or manually copy APK to phone and install.

## Model Details

| Property | Value |
|----------|-------|
| Model | YOLOv8m |
| Size | 26 MB (INT8 quantized) |
| Classes | 80 (person, car, dog, cat, chair, etc.) |
| Input | 512x512 |
| Format | TensorFlow Lite |

## Features
- ✅ Live camera object detection
- ✅ Static image object detection
- ✅ Multiple object tracking
- ✅ Real-time bounding boxes
- ✅ Class labels with confidence scores

## Package
`com.myownapk.objectdetector`

## Notes
- **Self-contained** - No external dependencies, builds independently
- **Production Architecture** - Uses Google's ML Kit + Custom TFLite model
- **Scalable** - Model can be swapped for custom-trained variants
- **Optimized** - INT8 quantization reduces size 4x with minimal accuracy loss

