#!/usr/bin/env python3
"""Convert YOLOv8 model to TFLite format."""

from ultralytics import YOLO
import os

# Load the YOLOv8 model
model_path = "yolov8m.pt"
print(f"Loading model: {model_path}")
model = YOLO(model_path)

# Export to TFLite format
# Using int8 quantization for smaller size and faster inference on mobile
print("Converting to TFLite format (this may take a few minutes)...")
model.export(format="tflite", int8=True)

# The exported model will be saved as yolov8m_saved_model/yolov8m_float16.tflite or similar
# Let's find and report the output file
import glob

tflite_files = glob.glob("yolov8m_saved_model/*.tflite")
if tflite_files:
    for f in tflite_files:
        size_mb = os.path.getsize(f) / (1024 * 1024)
        print(f"✓ Created: {f} ({size_mb:.1f} MB)")
else:
    tflite_files = glob.glob("*.tflite")
    for f in tflite_files:
        size_mb = os.path.getsize(f) / (1024 * 1024)
        print(f"✓ Created: {f} ({size_mb:.1f} MB)")

print("\nConversion complete!")
