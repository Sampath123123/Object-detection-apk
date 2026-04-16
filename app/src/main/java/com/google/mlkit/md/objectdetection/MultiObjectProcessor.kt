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

import android.graphics.PointF
import android.util.Log
import android.util.SparseArray
import androidx.annotation.MainThread
import androidx.core.util.forEach
import androidx.core.util.set
import com.google.mlkit.md.camera.CameraReticleAnimator
import com.google.mlkit.md.camera.GraphicOverlay
import com.google.mlkit.md.R
import com.google.mlkit.md.camera.WorkflowModel
import com.google.mlkit.md.camera.FrameProcessorBase
import com.google.mlkit.md.InputInfo
import com.google.mlkit.vision.common.InputImage
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import java.io.IOException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.hypot

/** A processor to run YOLOv8 object detector in multi-objects mode.  */
class MultiObjectProcessor(
    graphicOverlay: GraphicOverlay,
    private val workflowModel: WorkflowModel,
    private val customModelPath: String? = null
) :
    FrameProcessorBase<List<YoloObjectDetector.DetectionResult>>() {
    private val confirmationController: ObjectConfirmationController = ObjectConfirmationController(graphicOverlay)
    private val cameraReticleAnimator: CameraReticleAnimator = CameraReticleAnimator(graphicOverlay)
    private val objectSelectionDistanceThreshold: Int = graphicOverlay
        .resources
        .getDimensionPixelOffset(R.dimen.object_selection_distance_threshold)
    private val yoloDetector: YoloObjectDetector?
    private val detectionExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    // Each new tracked object plays appearing animation exactly once.
    private val objectDotAnimatorArray = SparseArray<ObjectDotAnimator>()

    init {
        yoloDetector = if (customModelPath != null) {
            try {
                YoloObjectDetector(graphicOverlay.context, customModelPath)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize YOLO detector", e)
                null
            }
        } else {
            null
        }
    }

    override fun stop() {
        super.stop()
        detectionExecutor.shutdown()
        try {
            yoloDetector?.close()
        } catch (e: IOException) {
            Log.e(TAG, "Failed to close object detector!", e)
        }
    }

    override fun detectInImage(
        inputInfo: InputInfo,
        image: InputImage
    ): Task<List<YoloObjectDetector.DetectionResult>> {
        return Tasks.call(detectionExecutor) {
            yoloDetector?.detect(inputInfo.getBitmap()) ?: emptyList()
        }
    }

    @MainThread
    override fun onSuccess(
        inputInfo: InputInfo,
        results: List<YoloObjectDetector.DetectionResult>,
        graphicOverlay: GraphicOverlay
    ) {
        if (!workflowModel.isCameraLive) {
            return
        }

        Log.d(TAG, "Detected ${results.size} objects")

        removeAnimatorsFromUntrackedObjects(results)

        graphicOverlay.clear()

        var selectedObject: YoloDetectedObject? = null
        for (i in results.indices) {
            val result = results[i]
            val trackingId = result.trackingId()
            if (selectedObject == null && shouldSelectObject(graphicOverlay, result)) {
                selectedObject = YoloDetectedObject(result, i, inputInfo, trackingId)
                confirmationController.confirming(trackingId)
                graphicOverlay.add(ObjectConfirmationGraphic(graphicOverlay, confirmationController))
                graphicOverlay.add(
                    YoloObjectGraphicInMultiMode(
                        graphicOverlay, selectedObject, confirmationController
                    )
                )
            } else {
                if (confirmationController.isConfirmed) {
                    continue
                }
                val objectDotAnimator = objectDotAnimatorArray.get(trackingId) ?: let {
                    ObjectDotAnimator(graphicOverlay).apply {
                        start()
                        objectDotAnimatorArray[trackingId] = this
                    }
                }
                graphicOverlay.add(
                    YoloObjectDotGraphic(
                        graphicOverlay,
                        YoloDetectedObject(result, i, inputInfo, trackingId),
                        objectDotAnimator
                    )
                )
            }
        }

        if (selectedObject == null) {
            confirmationController.reset()
            graphicOverlay.add(ObjectReticleGraphic(graphicOverlay, cameraReticleAnimator))
            cameraReticleAnimator.start()
            workflowModel.setWorkflowState(
                if (results.isEmpty()) {
                    WorkflowModel.WorkflowState.DETECTING
                } else {
                    WorkflowModel.WorkflowState.DETECTED
                }
            )
        } else {
            cameraReticleAnimator.cancel()
            workflowModel.confirmingObject(selectedObject, confirmationController.progress)
        }

        graphicOverlay.invalidate()
    }

    private fun removeAnimatorsFromUntrackedObjects(detectedObjects: List<YoloObjectDetector.DetectionResult>) {
        val trackingIds = detectedObjects.map { it.trackingId() }.toSet()
        val removedTrackingIds = ArrayList<Int>()
        objectDotAnimatorArray.forEach { key, value ->
            if (key !in trackingIds) {
                value.cancel()
                removedTrackingIds.add(key)
            }
        }
        removedTrackingIds.forEach {
            objectDotAnimatorArray.remove(it)
        }
    }

    private fun shouldSelectObject(graphicOverlay: GraphicOverlay, detection: YoloObjectDetector.DetectionResult): Boolean {
        val box = graphicOverlay.translateRect(detection.boundingBox.toRect())
        val objectCenter = PointF((box.left + box.right) / 2f, (box.top + box.bottom) / 2f)
        val reticleCenter = PointF(graphicOverlay.width / 2f, graphicOverlay.height / 2f)
        val distance = hypot((objectCenter.x - reticleCenter.x).toDouble(), (objectCenter.y - reticleCenter.y).toDouble())
        return distance < objectSelectionDistanceThreshold
    }

    override fun onFailure(e: Exception) {
        Log.e(TAG, "Object detection failed!", e)
    }

    companion object {
        private const val TAG = "MultiObjectProcessor"
    }
}
