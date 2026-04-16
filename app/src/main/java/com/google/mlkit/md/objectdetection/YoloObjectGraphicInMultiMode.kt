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

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Paint.Style
import android.graphics.Rect
import android.graphics.RectF
import com.google.mlkit.md.camera.GraphicOverlay
import com.google.mlkit.md.R

/**
 * Graphic instance for rendering object detection results in multi-object mode.
 * Adapted for YOLO detections.
 */
internal class YoloObjectGraphicInMultiMode(
    overlay: GraphicOverlay,
    private val detectedObject: YoloDetectedObject,
    private val confirmationController: ObjectConfirmationController
) : GraphicOverlay.Graphic(overlay) {

    private val boxPaint: Paint = Paint().apply {
        color = Color.WHITE
        style = Style.STROKE
        strokeWidth = overlay.resources.getDimensionPixelOffset(R.dimen.object_border_width).toFloat()
    }

    private val textPaint: Paint = Paint().apply {
        color = Color.WHITE
        textSize = overlay.resources.getDimensionPixelSize(R.dimen.object_text_size).toFloat()
    }

    private val labelPaint: Paint = Paint().apply {
        color = Color.BLACK
        style = Style.FILL
        alpha = 160
    }

    override fun draw(canvas: Canvas) {
        val box = detectedObject.boundingBox
        val rect = overlay.translateRect(box)

        // Draw bounding box
        val boxRect = RectF(rect)
        canvas.drawRect(boxRect, boxPaint)

        // Draw label background
        val label = "${detectedObject.detection.label} ${(detectedObject.detection.confidence * 100).toInt()}%"
        val textWidth = textPaint.measureText(label)
        val textHeight = textPaint.fontMetrics.bottom - textPaint.fontMetrics.top

        val labelRect = RectF(
            boxRect.left,
            boxRect.top - textHeight - 8f,
            boxRect.left + textWidth + 16f,
            boxRect.top
        )
        canvas.drawRect(labelRect, labelPaint)

        // Draw label text
        canvas.drawText(label, labelRect.left + 8f, labelRect.bottom - 8f, textPaint)
    }
}
