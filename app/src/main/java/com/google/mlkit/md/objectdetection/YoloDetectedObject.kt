/*
 * Copyright 2020 Google LLC
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.google.mlkit.md.objectdetection

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.mlkit.md.InputInfo
import java.io.ByteArrayOutputStream

/**
 * Holds YOLO detection info with image data - standalone class that doesn't depend on ML Kit
 */
class YoloDetectedObject(
    val detection: YoloObjectDetector.DetectionResult,
    override val objectIndex: Int,
    private val inputInfo: InputInfo,
    override val objectId: Int? = objectIndex
) : SearchableObjectInfo {
    private var bitmap: Bitmap? = null
    private var jpegBytes: ByteArray? = null

    override val boundingBox: Rect = detection.boundingBox.toRect()
    val label: String = detection.label
    val confidence: Float = detection.confidence
    val classIndex: Int = detection.classIndex
    override val displayTitle: String
        get() = label
    override val displaySubtitle: String
        get() = "Confidence ${(confidence * 100).toInt()}%"

    override val imageData: ByteArray?
        @Synchronized get() {
            if (jpegBytes == null) {
                jpegBytes = try {
                    ByteArrayOutputStream().use { stream ->
                        getBitmap().compress(Bitmap.CompressFormat.JPEG, 90, stream)
                        stream.toByteArray()
                    }
                } catch (e: Exception) {
                    null
                }
            }
            return jpegBytes
        }

    @Synchronized
    override fun getBitmap(): Bitmap {
        return bitmap ?: let {
            val sourceBitmap = inputInfo.getBitmap()
            val left = boundingBox.left.coerceIn(0, sourceBitmap.width - 1)
            val top = boundingBox.top.coerceIn(0, sourceBitmap.height - 1)
            val width = boundingBox.width().coerceAtMost(sourceBitmap.width - left)
            val height = boundingBox.height().coerceAtMost(sourceBitmap.height - top)
            require(width > 0 && height > 0) { "Invalid crop for detection." }

            val croppedBitmap = Bitmap.createBitmap(sourceBitmap, left, top, width, height)
            val maxWidth = 640
            bitmap = if (croppedBitmap.width > maxWidth) {
                val dstHeight = (maxWidth.toFloat() / croppedBitmap.width * croppedBitmap.height).toInt()
                Bitmap.createScaledBitmap(croppedBitmap, maxWidth, dstHeight, false)
            } else {
                croppedBitmap
            }
            bitmap!!
        }
    }
}

fun android.graphics.RectF.toRect(): Rect {
    return Rect(left.toInt(), top.toInt(), right.toInt(), bottom.toInt())
}
