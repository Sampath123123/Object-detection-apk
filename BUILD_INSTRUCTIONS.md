# Build YOLOv8 Object Detection POC

**Production-ready Proof of Concept for mobile object detection.**

This Android application demonstrates real-time object detection using a custom YOLOv8 model optimized for mobile deployment.

## What's Included

- **Model**: `yolov8m.tflite` (26MB, INT8 quantized)
- **Classes**: 80 COCO classes (person, car, dog, etc.)
- **Input Size**: 512x512
- **Features**: 
  - Live camera object detection
  - Static image object detection
  - Multiple object tracking

## Prerequisites

1. **Android Studio** (latest version recommended)
2. **Android SDK** with:
   - SDK Platform 31 (Android 12)
   - Build Tools 31.x
   - NDK (optional, for native acceleration)
3. **Java 11** or higher

## Build Steps

### 1. Open in Android Studio

Open Android Studio → File → Open → Select `my-own-apk` folder

### 2. Sync Project

Android Studio will automatically sync the Gradle project. If not:
- Click **File → Sync Project with Gradle Files**
- Or click the **Sync Now** button in the notification bar

### 3. Build Debug APK

**Option A: Via Android Studio**
- Build → Build Bundle(s) / APK(s) → Build APK(s)
- Or press `Ctrl+F9` (Build → Make Project)

**Option B: Via Command Line**
```bash
./gradlew assembleDebug
```

**Option C: Via Gradle Wrapper**
```bash
./gradlew app:assembleDebug
```

### 4. Locate the APK

After successful build:
```
app/build/outputs/apk/debug/app-debug.apk
```

### 5. Install on Device

**Via ADB:**
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

**Or manually:**
- Copy APK to phone
- Enable "Install from Unknown Sources" in Settings
- Tap APK to install

## App Usage

1. **Live Detection**: Opens camera, detects objects in real-time
2. **Static Detection**: Choose image from gallery, detect objects
3. **Settings**: Toggle multiple objects mode, adjust confirmation time

## Model Details

| Property | Value |
|----------|-------|
| Original Model | yolov8m.pt (50MB) |
| TFLite Model | yolov8m.tflite (26MB) |
| Quantization | INT8 (4x smaller, 2-4x faster) |
| Input Size | 512x512 |
| Classes | 80 (COCO dataset) |

## Troubleshooting

### Build Fails with "Cannot find tflite"
The model is already in `app/assets/yolov8m.tflite`. This POC includes the complete quantized model.

### Gradle Sync Issues
```bash
./gradlew clean
./gradlew build
```

### Out of Memory
Increase heap size in `gradle.properties`:
```properties
org.gradle.jvmargs=-Xmx4096m
```

### Model Not Loading
- Ensure `labels.txt` is in `app/assets/`
- Check model path matches in code: `"yolov8m.tflite"`

## Files Modified

1. `LiveObjectDetectionActivity.kt` - Added custom model path
2. `StaticObjectDetectionActivity.kt` - Added custom model path
3. `app/assets/yolov8m.tflite` - Your quantized model
4. `app/assets/labels.txt` - COCO class labels

## Next Steps

- **Retrain model**: Use custom dataset for specific objects
- **Reduce size**: Use yolov8n (nano) for 4MB model
- **Optimize further**: Enable GPU delegate for faster inference

## Package Name

`com.myownapk.objectdetector`
