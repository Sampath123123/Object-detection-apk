package com.google.mlkit.md.objectdetection

import android.graphics.RectF
import android.util.Log
import androidx.annotation.MainThread
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.md.InputInfo
import com.google.mlkit.md.R
import com.google.mlkit.md.camera.CameraReticleAnimator
import com.google.mlkit.md.camera.FrameProcessorBase
import com.google.mlkit.md.camera.GraphicOverlay
import com.google.mlkit.md.camera.WorkflowModel
import com.google.mlkit.md.camera.WorkflowModel.WorkflowState
import com.google.mlkit.md.settings.PreferenceUtils
import com.google.mlkit.vision.common.InputImage
import java.io.IOException
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** A processor to run YOLOv8 in prominent-object mode. */
class ProminentObjectProcessor(
    graphicOverlay: GraphicOverlay,
    private val workflowModel: WorkflowModel,
    customModelPath: String? = null
) : FrameProcessorBase<List<YoloObjectDetector.DetectionResult>>() {

    private val detector = YoloObjectDetector(
        graphicOverlay.context,
        customModelPath ?: "yolov8m.tflite"
    )
    private val confirmationController = ObjectConfirmationController(graphicOverlay)
    private val cameraReticleAnimator = CameraReticleAnimator(graphicOverlay)
    private val reticleOuterRingRadius: Int = graphicOverlay
        .resources
        .getDimensionPixelOffset(R.dimen.object_reticle_outer_ring_stroke_radius)
    private val detectionExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    override fun stop() {
        super.stop()
        detectionExecutor.shutdown()
        try {
            detector.close()
        } catch (e: IOException) {
            Log.e(TAG, "Failed to close object detector!", e)
        }
    }

    override fun detectInImage(
        inputInfo: InputInfo,
        image: InputImage
    ): Task<List<YoloObjectDetector.DetectionResult>> {
        return Tasks.call(detectionExecutor) { detector.detect(inputInfo.getBitmap()) }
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

        val prominentDetection = results.firstOrNull()
        val hasValidObject = prominentDetection != null
        if (!hasValidObject) {
            confirmationController.reset()
            workflowModel.setWorkflowState(WorkflowState.DETECTING)
        } else {
            val detection = prominentDetection ?: return
            val yoloObject = YoloDetectedObject(
                detection,
                objectIndex = 0,
                inputInfo = inputInfo,
                objectId = detection.trackingId()
            )
            if (objectBoxOverlapsConfirmationReticle(graphicOverlay, yoloObject)) {
                confirmationController.confirming(yoloObject.objectId)
                workflowModel.confirmingObject(yoloObject, confirmationController.progress)
            } else {
                confirmationController.reset()
                workflowModel.setWorkflowState(WorkflowState.DETECTED)
            }
        }

        graphicOverlay.clear()
        if (!hasValidObject) {
            graphicOverlay.add(ObjectReticleGraphic(graphicOverlay, cameraReticleAnimator))
            cameraReticleAnimator.start()
        } else {
            val yoloObject = YoloDetectedObject(
                prominentDetection!!,
                objectIndex = 0,
                inputInfo = inputInfo,
                objectId = prominentDetection.trackingId()
            )
            if (objectBoxOverlapsConfirmationReticle(graphicOverlay, yoloObject)) {
                cameraReticleAnimator.cancel()
                graphicOverlay.add(
                    YoloObjectGraphicInProminentMode(
                        graphicOverlay,
                        yoloObject,
                        confirmationController
                    )
                )
                if (!confirmationController.isConfirmed &&
                    PreferenceUtils.isAutoSearchEnabled(graphicOverlay.context)
                ) {
                    graphicOverlay.add(ObjectConfirmationGraphic(graphicOverlay, confirmationController))
                }
            } else {
                graphicOverlay.add(
                    YoloObjectGraphicInProminentMode(
                        graphicOverlay,
                        yoloObject,
                        confirmationController
                    )
                )
                graphicOverlay.add(ObjectReticleGraphic(graphicOverlay, cameraReticleAnimator))
                cameraReticleAnimator.start()
            }
        }
        graphicOverlay.invalidate()
    }

    private fun objectBoxOverlapsConfirmationReticle(
        graphicOverlay: GraphicOverlay,
        detectedObject: YoloDetectedObject
    ): Boolean {
        val boxRect = graphicOverlay.translateRect(detectedObject.boundingBox)
        val reticleCenterX = graphicOverlay.width / 2f
        val reticleCenterY = graphicOverlay.height / 2f
        val reticleRect = RectF(
            reticleCenterX - reticleOuterRingRadius,
            reticleCenterY - reticleOuterRingRadius,
            reticleCenterX + reticleOuterRingRadius,
            reticleCenterY + reticleOuterRingRadius
        )
        return reticleRect.intersect(boxRect)
    }

    override fun onFailure(e: Exception) {
        Log.e(TAG, "Object detection failed!", e)
    }

    companion object {
        private const val TAG = "ProminentObjProcessor"
    }
}
