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
import android.graphics.PointF
import android.graphics.RectF
import com.google.mlkit.md.camera.GraphicOverlay
import com.google.mlkit.md.R

/**
 * A dot to indicate a detected object used by multiple objects detection mode.
 * Adapted for YOLO detections.
 */
internal class YoloObjectDotGraphic(
    overlay: GraphicOverlay,
    private val detectedObject: YoloDetectedObject,
    private val animator: ObjectDotAnimator
) : GraphicOverlay.Graphic(overlay) {

    private val paint: Paint = Paint().apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val labelPaint: Paint = Paint().apply {
        color = Color.WHITE
        textSize = overlay.resources.getDimensionPixelSize(R.dimen.object_text_size).toFloat()
    }

    override fun draw(canvas: Canvas) {
        val box = detectedObject.boundingBox
        val rect = overlay.translateRect(box)
        val centerX = (rect.left + rect.right) / 2f
        val centerY = (rect.top + rect.bottom) / 2f

        // Draw animated dot
        val radius = 12f * animator.radiusScale
        paint.alpha = (255 * animator.alphaScale).toInt()
        canvas.drawCircle(centerX, centerY, radius, paint)

        // Draw label above dot
        val label = detectedObject.detection.label
        val textWidth = labelPaint.measureText(label)
        canvas.drawText(
            label,
            centerX - textWidth / 2f,
            centerY - radius - 8f,
            labelPaint
        )
    }
}
