# Helmet Model Requirements

When your helmet model is ready, provide these items:

1. Model file
- A TensorFlow Lite model file: `*.tflite`

2. Labels
- A label file or clear class list in order
- Example:
  - `helmet`
  - `no_helmet`

3. Model type
- Tell me which kind of model it is:
  - Image classification model
  - Object detection model

4. Input details
- Expected input image size, for example `224x224` or `320x320`
- Whether the model expects RGB images
- Whether the model is float or uint8

5. Output meaning
- For classification:
  - Which output tensor contains class scores
- For detection:
  - Which outputs contain boxes, classes, scores, and count

6. Confidence rule
- The minimum confidence you want to treat as a valid result
- Example: `0.60`

7. Test samples
- At least 10 to 20 real sample images or short video frames from your use case
- Include both:
  - rider with helmet
  - rider without helmet

Recommended model choice:
- If you only want to classify a cropped rider/head image: use an image classification model.
- If you want the app to directly find riders/heads in a full traffic frame: use an object detection model.

For your bike-rider traffic use case, the better final path is usually:
- object detection model that directly predicts `helmet` and `no_helmet`

If you do not have that yet, the fallback path is:
- first detect rider/head region
- then run a classifier on the cropped region
