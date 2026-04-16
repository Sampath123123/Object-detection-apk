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
import android.graphics.Bitmap.CompressFormat
import android.graphics.Rect
import android.util.Log
import com.google.mlkit.md.InputInfo
import com.google.mlkit.vision.objects.DetectedObject
import java.io.ByteArrayOutputStream
import java.io.IOException

interface SearchableObjectInfo {
    val objectId: Int?
    val objectIndex: Int
    val boundingBox: Rect
    val imageData: ByteArray?
    val displayTitle: String
    val displaySubtitle: String

    fun getBitmap(): Bitmap
}

/**
 * Holds the detected object and its related image info.
 */
class DetectedObjectInfo(
    private val detectedObject: DetectedObject,
    override val objectIndex: Int,
    private val inputInfo: InputInfo
) : SearchableObjectInfo {

    private var bitmap: Bitmap? = null
    private var jpegBytes: ByteArray? = null

    override val objectId: Int? = detectedObject.trackingId
    override val boundingBox: Rect = detectedObject.boundingBox
    val labels: List<DetectedObject.Label> = detectedObject.labels
    override val displayTitle: String
        get() = labels.firstOrNull()?.text ?: "Detected object"
    override val displaySubtitle: String
        get() {
            val confidence = labels.firstOrNull()?.confidence ?: 0f
            return if (confidence > 0f) {
                "Confidence ${(confidence * 100).toInt()}%"
            } else {
                "Detected by model"
            }
        }

    override val imageData: ByteArray?
        @Synchronized get() {
            if (jpegBytes == null) {
                try {
                    ByteArrayOutputStream().use { stream ->
                        getBitmap().compress(CompressFormat.JPEG, /* quality= */ 100, stream)
                        jpegBytes = stream.toByteArray()
                    }
                } catch (e: IOException) {
                    Log.e(TAG, "Error getting object image data!")
                }
            }
            return jpegBytes
        }

    @Synchronized
    override fun getBitmap(): Bitmap {
        return bitmap ?: let {
            val boundingBox = detectedObject.boundingBox
            val createdBitmap = Bitmap.createBitmap(
                inputInfo.getBitmap(),
                boundingBox.left,
                boundingBox.top,
                boundingBox.width(),
                boundingBox.height()
            )
            if (createdBitmap.width > MAX_IMAGE_WIDTH) {
                val dstHeight = (MAX_IMAGE_WIDTH.toFloat() / createdBitmap.width * createdBitmap.height).toInt()
                Bitmap.createScaledBitmap(createdBitmap, MAX_IMAGE_WIDTH, dstHeight, /* filter= */ false)
                    .also { bitmap = it }
            } else {
                bitmap = createdBitmap
            }
            bitmap!!
        }
    }

    companion object {
        private const val TAG = "DetectedObject"
        private const val MAX_IMAGE_WIDTH = 640
        private const val INVALID_LABEL = "N/A"

        fun hasValidLabels(detectedObject: DetectedObject): Boolean {
            return detectedObject.labels.isNotEmpty() &&
                    detectedObject.labels.none { label -> label.text == INVALID_LABEL }
        }
    }
}
