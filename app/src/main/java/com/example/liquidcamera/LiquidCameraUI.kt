package com.example.liquidcamera

import android.net.Uri
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.abs

enum class AspectRatioOption(val label: String) {
    RATIO_4_3("4:3"),
    RATIO_16_9("16:9")
}

data class GlassMenuItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val isActive: Boolean = false
)

@Composable
fun LiquidCameraScreen(
    features: DeviceCameraFeatures,
    previewView: PreviewView,
    flashMode: Int, // 0=OFF, 1=ON, 2=AUTO
    timerSeconds: Int, // 0, 3, 10
    exposureIndex: Int,
    aspectRatio: AspectRatioOption,
    showGrid: Boolean,
    showLevel: Boolean,
    isNightMode: Boolean,
    isBokehMode: Boolean,
    isRecording: Boolean,
    useHeif: Boolean,
    use4K: Boolean,
    currentMode: String, // "VIDEO", "PHOTO"
    currentZoom: Float,
    lastPhotoUri: Uri?,
    countdownValue: Int?,
    onToggleFlash: () -> Unit,
    onCycleTimer: () -> Unit,
    onExposureChange: (Int) -> Unit,
    onToggleAspectRatio: () -> Unit,
    onToggleGrid: () -> Unit,
    onToggleLevel: () -> Unit,
    onToggleNightMode: () -> Unit,
    onToggleBokeh: () -> Unit,
    onToggleFormat: () -> Unit,
    onToggle4K: () -> Unit,
    onZoomChange: (Float) -> Unit,
    onModeChange: (String) -> Unit,
    onSwitchCamera: () -> Unit,
    onCapture: () -> Unit,
    onOpenGallery: () -> Unit
) {
    var showGlassMenu by remember { mutableStateOf(false) }
    var showExposureSlider by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // 1. Viewfinder
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Grid 3x3 Overlay
        if (showGrid) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val stroke = Color.White.copy(alpha = 0.35f)
                drawLine(stroke, Offset(w / 3f, 0f), Offset(w / 3f, h), 1.5f)
                drawLine(stroke, Offset(w * 2f / 3f, 0f), Offset(w * 2f / 3f, h), 1.5f)
                drawLine(stroke, Offset(0f, h / 3f), Offset(w, h / 3f), 1.5f)
                drawLine(stroke, Offset(0f, h * 2f / 3f), Offset(w, h * 2f / 3f), 1.5f)
            }
        }

        // 3. Level Indicator (Horizon)
        if (showLevel) {
            Row(
                modifier = Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.width(42.dp).height(1.5.dp).background(Color(0xFFFFD60A)))
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .border(1.5.dp, Color(0xFFFFD60A), CircleShape)
                )
                Box(modifier = Modifier.width(42.dp).height(1.5.dp).background(Color(0xFFFFD60A)))
            }
        }

        // 4. Countdown Overlay
        if (countdownValue != null && countdownValue > 0) {
            Text(
                text = countdownValue.toString(),
                color = Color.White,
                fontSize = 86.sp,
                fontWeight = FontWeight.Light,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // 5. Top Status Bar (Liquid Glass Pill)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 48.dp, start = 20.dp, end = 20.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassPill {
                if (currentMode == "PHOTO") {
                    Text(
                        text = if (useHeif) "HEIF" else "JPEG",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable { onToggleFormat() }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                } else if (features.supports4K) {
                    Text(
                        text = if (use4K) "4K" else "HD",
                        color = if (use4K) Color(0xFFFFD60A) else Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable { onToggle4K() }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                if (features.hasFlash) {
                    Icon(
                        imageVector = when (flashMode) {
                            1 -> Icons.Rounded.FlashOn
                            2 -> Icons.Rounded.FlashAuto
                            else -> Icons.Rounded.FlashOff
                        },
                        contentDescription = "Flash",
                        tint = if (flashMode == 1) Color(0xFFFFD60A) else Color.White,
                        modifier = Modifier
                            .size(22.dp)
                            .clickable { onToggleFlash() }
                            .padding(horizontal = 2.dp)
                    )
                }

                if (timerSeconds > 0) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${timerSeconds}s",
                        color = Color(0xFFFFD60A),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { onCycleTimer() }
                    )
                }

                if (features.supportsNightMode) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Rounded.DarkMode,
                        contentDescription = "Night Mode",
                        tint = if (isNightMode) Color(0xFFFFD60A) else Color.White,
                        modifier = Modifier
                            .size(19.dp)
                            .clickable { onToggleNightMode() }
                    )
                }
            }
        }

        // 6. Exposure Slider Popup
        AnimatedVisibility(
            visible = showExposureSlider && features.supportsExposureCompensation && !showGlassMenu,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 275.dp, start = 48.dp, end = 48.dp)
        ) {
            GlassPill(modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Exposure, null, tint = Color(0xFFFFD60A), modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Slider(
                    value = exposureIndex.toFloat(),
                    onValueChange = { onExposureChange(it.toInt()) },
                    valueRange = features.minExposureIndex.toFloat()..features.maxExposureIndex.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = Color(0xFFFFD60A),
                        activeTrackColor = Color(0xFFFFD60A)
                    ),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 7. Zoom Selector (.5, 1, 2x, 5)
        if (!showGlassMenu) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 220.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                features.availableZoomSteps.forEach { zoom ->
                    val isSelected = abs(currentZoom - zoom) < 0.15f
                    val label = if (zoom == 0.5f) ".5" else if (isSelected) "${zoom.toInt()}x" else "${zoom.toInt()}"
                    Box(
                        modifier = Modifier
                            .size(if (isSelected) 38.dp else 32.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) Color.Black.copy(alpha = 0.58f)
                                else Color.Black.copy(alpha = 0.28f)
                            )
                            .border(
                                width = 0.8.dp,
                                color = if (isSelected) Color(0xFFFFD60A) else Color.White.copy(alpha = 0.28f),
                                shape = CircleShape
                            )
                            .clickable { onZoomChange(zoom) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) Color(0xFFFFD60A) else Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // 8. Bottom Controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 36.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Depth / Aperture button (f)
                GlassIconButton(
                    icon = Icons.Rounded.Camera,
                    tint = if (isBokehMode) Color(0xFFFFD60A) else Color.White,
                    enabled = features.supportsBokeh,
                    onClick = onToggleBokeh
                )

                // Shutter Button
                Box(
                    modifier = Modifier
                        .size(78.dp)
                        .clip(CircleShape)
                        .border(3.5.dp, Color.White, CircleShape)
                        .padding(6.dp)
                        .clip(if (isRecording) RoundedCornerShape(10.dp) else CircleShape)
                        .background(if (currentMode == "VIDEO") Color(0xFFFF3B30) else Color.White)
                        .clickable { onCapture() }
                )

                // Grid Menu Button (⋮⋮)
                GlassIconButton(
                    icon = Icons.Rounded.Apps,
                    tint = if (showGlassMenu) Color(0xFFFFD60A) else Color.White,
                    enabled = true,
                    onClick = { showGlassMenu = !showGlassMenu }
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Bottom Bar: Gallery | Mode Pill | Switch Camera
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(
                    icon = if (lastPhotoUri != null) Icons.Rounded.PhotoLibrary else Icons.Rounded.Image,
                    enabled = true,
                    onClick = onOpenGallery
                )

                GlassPill {
                    listOf("VIDEO", "PHOTO").forEach { mode ->
                        val active = currentMode == mode
                        Text(
                            text = mode,
                            color = if (active) Color(0xFFFFD60A) else Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (active) Color.White.copy(alpha = 0.16f) else Color.Transparent)
                                .clickable { onModeChange(mode) }
                                .padding(horizontal = 18.dp, vertical = 8.dp)
                        )
                    }
                }

                GlassIconButton(
                    icon = Icons.Rounded.Cameraswitch,
                    enabled = true,
                    onClick = onSwitchCamera
                )
            }
        }

        // 9. Liquid Glass Popup Menu Sheet (100% sesuai gambar kedua)
        AnimatedVisibility(
            visible = showGlassMenu,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 16.dp)
        ) {
            val menuItems = buildList {
                if (features.hasFlash) {
                    add(GlassMenuItem("flash", "FLASH", Icons.Rounded.FlashAuto, flashMode != 0))
                }
                if (features.supportsBokeh) {
                    add(GlassMenuItem("depth", "DEPTH", Icons.Rounded.BlurOn, isBokehMode))
                }
                add(GlassMenuItem("timer", "TIMER", Icons.Rounded.Timer, timerSeconds > 0))
                if (features.supportsExposureCompensation) {
                    add(GlassMenuItem("exposure", "EXPOSURE", Icons.Rounded.Exposure, exposureIndex != 0))
                }
                add(GlassMenuItem("aspect", "ASPECT", Icons.Rounded.AspectRatio, aspectRatio == AspectRatioOption.RATIO_16_9))
                if (features.supportsNightMode) {
                    add(GlassMenuItem("night", "NIGHT MODE", Icons.Rounded.DarkMode, isNightMode))
                }
                add(GlassMenuItem("grid", "GRID", Icons.Rounded.Grid3x3, showGrid))
                add(GlassMenuItem("level", "LEVEL", Icons.Rounded.LinearScale, showLevel))
                add(GlassMenuItem("format", if (useHeif) "HEIF" else "JPEG", Icons.Rounded.HighQuality, useHeif))
                if (features.supports4K) {
                    add(GlassMenuItem("4k", "4K VIDEO", Icons.Rounded.Videocam, use4K))
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(36.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xCC2C2C2E),
                                Color(0xE61C1C1E)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(36.dp)
                    )
                    .padding(horizontal = 20.dp, vertical = 22.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // Handle bar
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.35f))
                            .clickable { showGlassMenu = false }
                    )
                    Spacer(modifier = Modifier.height(18.dp))

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.heightIn(max = 360.dp)
                    ) {
                        items(menuItems) { item ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.clickable {
                                    when (item.id) {
                                        "flash" -> onToggleFlash()
                                        "depth" -> onToggleBokeh()
                                        "timer" -> onCycleTimer()
                                        "exposure" -> {
                                            showExposureSlider = !showExposureSlider
                                            showGlassMenu = false
                                        }
                                        "aspect" -> onToggleAspectRatio()
                                        "night" -> onToggleNightMode()
                                        "grid" -> onToggleGrid()
                                        "level" -> onToggleLevel()
                                        "format" -> onToggleFormat()
                                        "4k" -> onToggle4K()
                                    }
                                }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(58.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (item.isActive) Color.White.copy(alpha = 0.22f)
                                            else Color.White.copy(alpha = 0.10f)
                                        )
                                        .border(
                                            width = 0.8.dp,
                                            color = if (item.isActive) Color(0xFFFFD60A) else Color.White.copy(alpha = 0.18f),
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.label,
                                        tint = if (item.isActive) Color(0xFFFFD60A) else Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = item.label,
                                    color = if (item.isActive) Color(0xFFFFD60A) else Color.White.copy(alpha = 0.88f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "TUTUP",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { showGlassMenu = false }
                            .padding(horizontal = 24.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun GlassPill(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(Color.Black.copy(alpha = 0.42f))
            .border(0.8.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(28.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    tint: Color = Color.White,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = if (enabled) 0.42f else 0.18f))
            .border(0.8.dp, Color.White.copy(alpha = if (enabled) 0.22f else 0.08f), CircleShape)
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) tint else Color.White.copy(alpha = 0.35f),
            modifier = Modifier.size(22.dp)
        )
    }
}
