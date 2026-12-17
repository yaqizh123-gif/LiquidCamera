package com.example.liquidcamera

import android.Manifest
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.camera.view.PreviewView
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {

    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeRecording: Recording? = null
    private var activeCamera: Camera? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            var hasPermission by remember {
                mutableStateOf(
                    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
                        PackageManager.PERMISSION_GRANTED
                )
            }

            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) { perms ->
                hasPermission = perms[Manifest.permission.CAMERA] == true
            }

            LaunchedEffect(Unit) {
                if (!hasPermission) {
                    permissionLauncher.launch(
                        arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                    )
                }
            }

            if (hasPermission) {
                CameraHost()
            }
        }
    }

    @Composable
    private fun CameraHost() {
        val previewView = remember {
            PreviewView(this).apply {
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
        }

        var features by remember { mutableStateOf(DeviceCameraFeatures()) }
        var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
        var flashMode by remember { mutableIntStateOf(0) } // 0=OFF, 1=ON, 2=AUTO
        var timerSeconds by remember { mutableIntStateOf(0) }
        var exposureIndex by remember { mutableIntStateOf(0) }
        var aspectRatioOption by remember { mutableStateOf(AspectRatioOption.RATIO_4_3) }
        var showGrid by remember { mutableStateOf(true) }
        var showLevel by remember { mutableStateOf(false) }
        var isNightMode by remember { mutableStateOf(false) }
        var isBokehMode by remember { mutableStateOf(false) }
        var isRecording by remember { mutableStateOf(false) }
        var useHeif by remember { mutableStateOf(false) }
        var use4K by remember { mutableStateOf(false) }
        var currentMode by remember { mutableStateOf("PHOTO") }
        var currentZoom by remember { mutableFloatStateOf(1f) }
        var lastPhotoUri by remember { mutableStateOf<Uri?>(null) }
        var countdownValue by remember { mutableStateOf<Int?>(null) }

        fun bindCamera() {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
            cameraProviderFuture.addListener({
                val provider = cameraProviderFuture.get()
                val extensionsFuture = ExtensionsManager.getInstanceAsync(this, provider)

                extensionsFuture.addListener({
                    val extensionsManager = try {
                        extensionsFuture.get()
                    } catch (e: Exception) {
                        null
                    }

                    val baseSelector = CameraSelector.Builder()
                        .requireLensFacing(lensFacing)
                        .build()

                    val finalSelector = when {
                        currentMode == "PHOTO" && isNightMode &&
                            extensionsManager?.isExtensionAvailable(baseSelector, ExtensionMode.NIGHT) == true -> {
                            extensionsManager.getExtensionEnabledCameraSelector(baseSelector, ExtensionMode.NIGHT)
                        }
                        currentMode == "PHOTO" && isBokehMode &&
                            extensionsManager?.isExtensionAvailable(baseSelector, ExtensionMode.BOKEH) == true -> {
                            extensionsManager.getExtensionEnabledCameraSelector(baseSelector, ExtensionMode.BOKEH)
                        }
                        else -> baseSelector
                    }

                    val ratio = if (aspectRatioOption == AspectRatioOption.RATIO_16_9) {
                        AspectRatio.RATIO_16_9
                    } else {
                        AspectRatio.RATIO_4_3
                    }

                    val preview = Preview.Builder()
                        .setTargetAspectRatio(ratio)
                        .build()
                        .also { it.setSurfaceProvider(previewView.surfaceProvider) }

                    // ImageCapture dengan sinkronisasi Flash anti-bug
                    val flashConst = when (flashMode) {
                        1 -> ImageCapture.FLASH_MODE_ON
                        2 -> ImageCapture.FLASH_MODE_AUTO
                        else -> ImageCapture.FLASH_MODE_OFF
                    }
                    imageCapture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .setTargetAspectRatio(ratio)
                        .setFlashMode(flashConst)
                        .build()

                    // VideoCapture (4K hanya dipakai jika didukung device)
                    val targetQuality = if (use4K && features.supports4K) Quality.UHD else Quality.FHD
                    val recorder = Recorder.Builder()
                        .setQualitySelector(
                            QualitySelector.from(
                                targetQuality,
                                FallbackStrategy.lowerQualityOrHigherThan(Quality.HD)
                            )
                        )
                        .build()
                    videoCapture = VideoCapture.withOutput(recorder)

                    try {
                        provider.unbindAll()
                        activeCamera = if (currentMode == "PHOTO") {
                            provider.bindToLifecycle(this, finalSelector, preview, imageCapture)
                        } else {
                            provider.bindToLifecycle(this, finalSelector, preview, videoCapture)
                        }
                        activeCamera?.let { cam ->
                            features = CameraCapabilities.detect(cam, extensionsManager, baseSelector)
                            cam.cameraControl.setZoomRatio(currentZoom.coerceIn(features.minZoom, features.maxZoom))
                            if (features.supportsExposureCompensation) {
                                cam.cameraControl.setExposureCompensationIndex(
                                    exposureIndex.coerceIn(features.minExposureIndex, features.maxExposureIndex)
                                )
                            }
                        }
                    } catch (e: Exception) {
                        Toast.makeText(this, "Gagal memuat kamera: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }, ContextCompat.getMainExecutor(this))
            }, ContextCompat.getMainExecutor(this))
        }

        LaunchedEffect(lensFacing, currentMode, isNightMode, isBokehMode, aspectRatioOption, use4K) {
            bindCamera()
        }

        fun takePhotoNow() {
            val capture = imageCapture ?: return
            // Update flash mode tepat sebelum jepret agar tidak ada bug frame gelap
            capture.flashMode = when (flashMode) {
                1 -> ImageCapture.FLASH_MODE_ON
                2 -> ImageCapture.FLASH_MODE_AUTO
                else -> ImageCapture.FLASH_MODE_OFF
            }

            val name = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "IMG_$name")
                put(MediaStore.MediaColumns.MIME_TYPE, if (useHeif) "image/heif" else "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "DCIM/LiquidCamera")
                }
            }

            val outputOptions = ImageCapture.OutputFileOptions.Builder(
                contentResolver,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                contentValues
            ).build()

            capture.takePicture(
                outputOptions,
                ContextCompat.getMainExecutor(this),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                        lastPhotoUri = output.savedUri
                        Toast.makeText(this@MainActivity, "Foto tersimpan", Toast.LENGTH_SHORT).show()
                    }

                    override fun onError(exc: ImageCaptureException) {
                        Toast.makeText(this@MainActivity, "Gagal mengambil foto: ${exc.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }

        fun toggleVideoRecording() {
            val vc = videoCapture ?: return
            if (activeRecording != null) {
                activeRecording?.stop()
                activeRecording = null
                isRecording = false
                return
            }

            val name = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "VID_$name")
                put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "DCIM/LiquidCamera")
                }
            }

            val mediaStoreOutput = MediaStoreOutputOptions.Builder(
                contentResolver,
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            ).setContentValues(contentValues).build()

            val hasAudio = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED

            activeRecording = vc.output
                .prepareRecording(this, mediaStoreOutput)
                .apply { if (hasAudio) withAudioEnabled() }
                .start(ContextCompat.getMainExecutor(this)) { event ->
                    when (event) {
                        is VideoRecordEvent.Start -> isRecording = true
                        is VideoRecordEvent.Finalize -> {
                            isRecording = false
                            if (!event.hasError()) {
                                lastPhotoUri = event.outputResults.outputUri
                                Toast.makeText(this, "Video tersimpan", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
        }

        LiquidCameraScreen(
            features = features,
            previewView = previewView,
            flashMode = flashMode,
            timerSeconds = timerSeconds,
            exposureIndex = exposureIndex,
            aspectRatio = aspectRatioOption,
            showGrid = showGrid,
            showLevel = showLevel,
            isNightMode = isNightMode,
            isBokehMode = isBokehMode,
            isRecording = isRecording,
            useHeif = useHeif,
            use4K = use4K,
            currentMode = currentMode,
            currentZoom = currentZoom,
            lastPhotoUri = lastPhotoUri,
            countdownValue = countdownValue,
            onToggleFlash = { flashMode = (flashMode + 1) % 3 },
            onCycleTimer = {
                timerSeconds = when (timerSeconds) {
                    0 -> 3
                    3 -> 10
                    else -> 0
                }
            },
            onExposureChange = { ev ->
                exposureIndex = ev
                activeCamera?.cameraControl?.setExposureCompensationIndex(ev)
            },
            onToggleAspectRatio = {
                aspectRatioOption = if (aspectRatioOption == AspectRatioOption.RATIO_4_3) {
                    AspectRatioOption.RATIO_16_9
                } else {
                    AspectRatioOption.RATIO_4_3
                }
            },
            onToggleGrid = { showGrid = !showGrid },
            onToggleLevel = { showLevel = !showLevel },
            onToggleNightMode = { isNightMode = !isNightMode },
            onToggleBokeh = { isBokehMode = !isBokehMode },
            onToggleFormat = { useHeif = !useHeif },
            onToggle4K = { use4K = !use4K },
            onZoomChange = { zoom ->
                currentZoom = zoom
                activeCamera?.cameraControl?.setZoomRatio(zoom.coerceIn(features.minZoom, features.maxZoom))
            },
            onModeChange = { currentMode = it },
            onSwitchCamera = {
                lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                    CameraSelector.LENS_FACING_FRONT
                } else {
                    CameraSelector.LENS_FACING_BACK
                }
                currentZoom = 1f
            },
            onCapture = {
                if (currentMode == "VIDEO") {
                    toggleVideoRecording()
                } else if (timerSeconds > 0) {
                    lifecycleScope.launch {
                        for (i in timerSeconds downTo 1) {
                            countdownValue = i
                            delay(1000L)
                        }
                        countdownValue = null
                        takePhotoNow()
                    }
                } else {
                    takePhotoNow()
                }
            },
            onOpenGallery = {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    type = "image/*"
                }
                startActivity(intent)
            }
        )
    }
}
