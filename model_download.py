from ultralytics import YOLO

# -----------------------------
# Step 1: Load / Download model
# -----------------------------
model = YOLO("yolov8m.pt")   # auto-downloads pretrained model

# -----------------------------
# Step 2: (Optional) Train
# -----------------------------
# Uncomment this if you have your dataset ready (data.yaml)

# model.train(
#     data="data.yaml",   # path to your dataset yaml
#     epochs=50,
#     imgsz=512,
#     batch=16
# )

# -----------------------------
# Step 3: Export to TFLite
# -----------------------------
# If you trained → use "best.pt"
# If not → it will export pretrained yolov8m

model.export(
    format="tflite",
    imgsz=512,
    int8=True  # IMPORTANT for mobile performance
)

print("✅ TFLite model exported successfully!")