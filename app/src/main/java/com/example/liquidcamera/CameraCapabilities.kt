package com.example.liquidcamera

import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector

data class DeviceCameraFeatures(
    val hasFlash: Boolean = false,
    val supports4K: Boolean = false,
    val supportsNightMode: Boolean = false,
    val supportsBokeh: Boolean = false,
    val supportsExposureCompensation: Boolean = false,
    val minExposureIndex: Int = 0,
    val maxExposureIndex: Int = 0,
    val minZoom: Float = 1f,
    val maxZoom: Float = 1f,
    val availableZoomSteps: List<Float> = listOf(1f),
    val supportedQualities: List<Quality> = listOf(Quality.HD)
)

object CameraCapabilities {
    fun detect(
        camera: Camera,
        extensionsManager: ExtensionsManager?,
        selector: CameraSelector
    ): DeviceCameraFeatures {
        val info = camera.cameraInfo
        val zoomState = info.zoomState.value
        val minZoom = zoomState?.minZoomRatio ?: 1f
        val maxZoom = zoomState?.maxZoomRatio ?: 1f

        val steps = mutableListOf<Float>()
        if (minZoom <= 0.6f) steps.add(0.5f)
        steps.add(1.0f)
        if (maxZoom >= 2.0f) steps.add(2.0f)
        if (maxZoom >= 5.0f) steps.add(5.0f)

        val qualities = try {
            QualitySelector.getSupportedQualities(info)
        } catch (e: Exception) {
            listOf(Quality.HD)
        }
        val supports4K = qualities.contains(Quality.UHD)

        val supportsNight = extensionsManager?.isExtensionAvailable(selector, ExtensionMode.NIGHT) == true
        val supportsBokeh = extensionsManager?.isExtensionAvailable(selector, ExtensionMode.BOKEH) == true

        val exposureState = info.exposureState
        val supportsExposure = exposureState.isExposureCompensationSupported
        val minEv = if (supportsExposure) exposureState.exposureCompensationRange.lower else 0
        val maxEv = if (supportsExposure) exposureState.exposureCompensationRange.upper else 0

        return DeviceCameraFeatures(
            hasFlash = info.hasFlashUnit(),
            supports4K = supports4K,
            supportsNightMode = supportsNight,
            supportsBokeh = supportsBokeh,
            supportsExposureCompensation = supportsExposure,
            minExposureIndex = minEv,
            maxExposureIndex = maxEv,
            minZoom = minZoom,
            maxZoom = maxZoom,
            availableZoomSteps = steps,
            supportedQualities = qualities
        )
    }
}
