package com.google.mlkit.md.objectdetection

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.util.Log
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.roundToInt

/**
 * Direct TFLite YOLO detector that reads tensor metadata from the bundled model instead of relying
 * on hardcoded assumptions about tensor type or output scaling.
 */
class YoloObjectDetector(context: Context, modelPath: String = "yolov8m.tflite") {

    private val interpreter: Interpreter
    private val labels: List<String>
    private val inputWidth: Int
    private val inputHeight: Int
    private val inputType: DataType
    private val outputType: DataType
    private val outputChannels: Int
    private val outputAnchors: Int
    private val inputScale: Float
    private val inputZeroPoint: Int
    private val outputScale: Float
    private val outputZeroPoint: Int
    private val outputValues: FloatArray
    private val inputPixels: IntArray

    private val confidenceThreshold = 0.35f
    private val iouThreshold = 0.45f
    private val maxResults = 20

    init {
        val options = Interpreter.Options().apply {
            setNumThreads(Runtime.getRuntime().availableProcessors().coerceIn(2, 4))
        }
        interpreter = Interpreter(loadModelFile(context, modelPath), options)
        labels = loadLabels(context)

        val inputTensor = interpreter.getInputTensor(0)
        val outputTensor = interpreter.getOutputTensor(0)
        val inputShape = inputTensor.shape()
        val outputShape = outputTensor.shape()

        inputHeight = inputShape[1]
        inputWidth = inputShape[2]
        inputType = inputTensor.dataType()
        outputType = outputTensor.dataType()
        outputChannels = outputShape[1]
        outputAnchors = outputShape[2]
        inputScale = inputTensor.quantizationParams().scale
        inputZeroPoint = inputTensor.quantizationParams().zeroPoint
        outputScale = outputTensor.quantizationParams().scale
        outputZeroPoint = outputTensor.quantizationParams().zeroPoint
        outputValues = FloatArray(outputChannels * outputAnchors)
        inputPixels = IntArray(inputWidth * inputHeight)

        Log.d(
            TAG,
            "Loaded YOLO model ${inputWidth}x${inputHeight}, input=$inputType, output=$outputType, channels=$outputChannels, anchors=$outputAnchors"
        )
    }

    @Throws(IOException::class)
    private fun loadModelFile(context: Context, modelPath: String): MappedByteBuffer {
        val fileDescriptor = context.assets.openFd(modelPath)
        FileInputStream(fileDescriptor.fileDescriptor).use { inputStream ->
            val fileChannel = inputStream.channel
            return fileChannel.map(
                FileChannel.MapMode.READ_ONLY,
                fileDescriptor.startOffset,
                fileDescriptor.declaredLength
            )
        }
    }

    private fun loadLabels(context: Context): List<String> =
        context.assets.open("labels.txt").bufferedReader().use { it.readLines() }

    fun detect(bitmap: Bitmap): List<DetectionResult> {
        val resizedBitmap = Bitmap.createScaledBitmap(bitmap, inputWidth, inputHeight, true)
        val inputBuffer = preprocessImage(resizedBitmap)
        val outputBuffer = ByteBuffer.allocateDirect(outputValues.size * byteSizeOf(outputType))
            .order(ByteOrder.nativeOrder())

        outputBuffer.rewind()
        interpreter.run(inputBuffer, outputBuffer)
        outputBuffer.rewind()
        readOutput(outputBuffer)

        return applyNms(decodeDetections(bitmap.width, bitmap.height))
    }

    private fun preprocessImage(bitmap: Bitmap): ByteBuffer {
        val inputBuffer = ByteBuffer.allocateDirect(inputWidth * inputHeight * 3 * byteSizeOf(inputType))
            .order(ByteOrder.nativeOrder())

        bitmap.getPixels(inputPixels, 0, inputWidth, 0, 0, inputWidth, inputHeight)
        for (pixelValue in inputPixels) {
            val red = (pixelValue shr 16 and 0xFF) / 255f
            val green = (pixelValue shr 8 and 0xFF) / 255f
            val blue = (pixelValue and 0xFF) / 255f
            writeInputValue(inputBuffer, red)
            writeInputValue(inputBuffer, green)
            writeInputValue(inputBuffer, blue)
        }
        inputBuffer.rewind()
        return inputBuffer
    }

    private fun writeInputValue(buffer: ByteBuffer, normalizedValue: Float) {
        when (inputType) {
            DataType.FLOAT32 -> buffer.putFloat(normalizedValue)
            DataType.INT8 -> buffer.put(quantizeInt8(normalizedValue, inputScale, inputZeroPoint))
            DataType.UINT8 -> buffer.put(quantizeUInt8(normalizedValue, inputScale, inputZeroPoint))
            else -> throw IllegalStateException("Unsupported input type: $inputType")
        }
    }

    private fun readOutput(buffer: ByteBuffer) {
        for (index in outputValues.indices) {
            outputValues[index] = when (outputType) {
                DataType.FLOAT32 -> buffer.float
                DataType.INT8 -> dequantize(buffer.get().toInt(), outputScale, outputZeroPoint)
                DataType.UINT8 -> dequantize(buffer.get().toInt() and 0xFF, outputScale, outputZeroPoint)
                else -> throw IllegalStateException("Unsupported output type: $outputType")
            }
        }
    }

    private fun decodeDetections(imageWidth: Int, imageHeight: Int): List<DetectionResult> {
        val detections = ArrayList<DetectionResult>()
        val normalizedCoordinates = usesNormalizedCoordinates()
        val classCount = (outputChannels - 4).coerceAtMost(labels.size)

        for (anchor in 0 until outputAnchors) {
            var bestClassIndex = -1
            var bestScore = 0f
            for (classIndex in 0 until classCount) {
                val score = outputValue(channel = classIndex + 4, anchor = anchor)
                if (score > bestScore) {
                    bestScore = score
                    bestClassIndex = classIndex
                }
            }

            if (bestClassIndex < 0 || bestScore < confidenceThreshold) {
                continue
            }

            val cx = outputValue(channel = 0, anchor = anchor)
            val cy = outputValue(channel = 1, anchor = anchor)
            val width = outputValue(channel = 2, anchor = anchor)
            val height = outputValue(channel = 3, anchor = anchor)

            val centerX = scaleX(cx, imageWidth, normalizedCoordinates)
            val centerY = scaleY(cy, imageHeight, normalizedCoordinates)
            val boxWidth = scaleX(width, imageWidth, normalizedCoordinates)
            val boxHeight = scaleY(height, imageHeight, normalizedCoordinates)

            val left = (centerX - boxWidth / 2f).coerceIn(0f, imageWidth.toFloat())
            val top = (centerY - boxHeight / 2f).coerceIn(0f, imageHeight.toFloat())
            val right = (centerX + boxWidth / 2f).coerceIn(0f, imageWidth.toFloat())
            val bottom = (centerY + boxHeight / 2f).coerceIn(0f, imageHeight.toFloat())
            if (right <= left || bottom <= top) {
                continue
            }

            detections.add(
                DetectionResult(
                    boundingBox = RectF(left, top, right, bottom),
                    label = labels.getOrElse(bestClassIndex) { "Unknown" },
                    confidence = bestScore,
                    classIndex = bestClassIndex
                )
            )
        }

        return detections.sortedByDescending { it.confidence }
    }

    private fun usesNormalizedCoordinates(): Boolean {
        var maxCoordinate = 0f
        for (anchor in 0 until outputAnchors) {
            maxCoordinate = maxOf(maxCoordinate, outputValue(0, anchor))
            maxCoordinate = maxOf(maxCoordinate, outputValue(1, anchor))
            maxCoordinate = maxOf(maxCoordinate, outputValue(2, anchor))
            maxCoordinate = maxOf(maxCoordinate, outputValue(3, anchor))
        }
        return maxCoordinate <= 2f
    }

    private fun scaleX(value: Float, imageWidth: Int, normalizedCoordinates: Boolean): Float =
        if (normalizedCoordinates) value * imageWidth else value * imageWidth / inputWidth

    private fun scaleY(value: Float, imageHeight: Int, normalizedCoordinates: Boolean): Float =
        if (normalizedCoordinates) value * imageHeight else value * imageHeight / inputHeight

    private fun applyNms(detections: List<DetectionResult>): List<DetectionResult> {
        val selected = ArrayList<DetectionResult>()
        for (candidate in detections) {
            val overlaps = selected.any {
                it.classIndex == candidate.classIndex &&
                    calculateIoU(it.boundingBox, candidate.boundingBox) > iouThreshold
            }
            if (!overlaps) {
                selected.add(candidate)
                if (selected.size >= maxResults) {
                    break
                }
            }
        }
        return selected
    }

    private fun calculateIoU(box1: RectF, box2: RectF): Float {
        val left = maxOf(box1.left, box2.left)
        val top = maxOf(box1.top, box2.top)
        val right = minOf(box1.right, box2.right)
        val bottom = minOf(box1.bottom, box2.bottom)
        if (right <= left || bottom <= top) {
            return 0f
        }

        val intersection = (right - left) * (bottom - top)
        val union = box1.width() * box1.height() + box2.width() * box2.height() - intersection
        return if (union <= 0f) 0f else intersection / union
    }

    private fun outputValue(channel: Int, anchor: Int): Float =
        outputValues[channel * outputAnchors + anchor]

    fun close() {
        interpreter.close()
    }

    data class DetectionResult(
        val boundingBox: RectF,
        val label: String,
        val confidence: Float,
        val classIndex: Int
    ) {
        fun trackingId(): Int {
            val quantizedX = (boundingBox.centerX() / 32f).roundToInt().coerceIn(0, 255)
            val quantizedY = (boundingBox.centerY() / 32f).roundToInt().coerceIn(0, 255)
            return ((classIndex and 0x7F) shl 16) or (quantizedX shl 8) or quantizedY
        }
    }

    companion object {
        private const val TAG = "YoloObjectDetector"

        private fun quantizeInt8(value: Float, scale: Float, zeroPoint: Int): Byte {
            val quantized = (value / scale + zeroPoint).roundToInt().coerceIn(-128, 127)
            return quantized.toByte()
        }

        private fun quantizeUInt8(value: Float, scale: Float, zeroPoint: Int): Byte {
            val quantized = (value / scale + zeroPoint).roundToInt().coerceIn(0, 255)
            return quantized.toByte()
        }

        private fun dequantize(value: Int, scale: Float, zeroPoint: Int): Float =
            (value - zeroPoint) * scale

        private fun byteSizeOf(dataType: DataType): Int = when (dataType) {
            DataType.FLOAT32 -> 4
            DataType.INT8, DataType.UINT8 -> 1
            else -> throw IllegalStateException("Unsupported tensor type: $dataType")
        }
    }
}
