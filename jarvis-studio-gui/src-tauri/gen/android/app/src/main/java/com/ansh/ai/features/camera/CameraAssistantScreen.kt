package com.ansh.ai.features.camera

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ansh.ai.core.components.AnshBrandPill
import com.ansh.ai.core.components.AnshSurfaceCard
import com.ansh.ai.core.components.AnshTopBar
import com.ansh.ai.core.theme.AnshAmber
import com.ansh.ai.core.theme.AnshError
import com.ansh.ai.core.theme.AnshLavender
import com.ansh.ai.data.models.AnshUiState

/**
 * Explicit user-activated CameraX visual assistant matching Figma `10 · Camera Vision.png`.
 * Camera runs ONLY while this screen is visible & permission is granted.
 */
@Composable
fun CameraAssistantScreen(
    uiState: AnshUiState,
    onBack: () -> Unit,
    onRequestCameraPermission: () -> Unit,
    onAnalyzeBitmap: (Bitmap, String, Boolean) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var lensFacing by remember { mutableStateOf(CameraSelector.LENS_FACING_BACK) }
    var flashOn by remember { mutableStateOf(false) }
    var speakReply by remember { mutableStateOf(true) }
    var question by remember { mutableStateOf("Isme kya dikh raha hai?") }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var bindError by remember { mutableStateOf<String?>(null) }

    val previewView = remember { PreviewView(context) }
    val captureAndAnalyze: () -> Unit = {
        val cap = imageCapture
        if (cap != null) {
            cap.takePicture(
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(image: ImageProxy) {
                        val bmp = runCatching {
                            val raw = image.toBitmap()
                            val rot = image.imageInfo.rotationDegrees
                            if (rot == 0) raw else {
                                val m = Matrix().apply { postRotate(rot.toFloat()) }
                                try {
                                    val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
                                    if (rotated !== raw) raw.recycle()
                                    rotated
                                } catch (t: Throwable) {
                                    raw.recycle()
                                    throw t
                                }
                            }
                        }.getOrNull()
                        image.close()
                        if (bmp != null) {
                            onAnalyzeBitmap(
                                bmp,
                                question.trim().ifBlank { "Describe what you see in front of the camera naturally like Gemini (e.g. 'Haan, mujhe camera me ... dikh raha hai')." },
                                speakReply,
                            )
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        bindError = exception.message ?: "Capture failed."
                    }
                },
            )
        }
    }

    LaunchedEffect(uiState.permissions.camera, lensFacing) {
        if (!uiState.permissions.camera) return@LaunchedEffect
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            runCatching {
                val provider = future.get()
                cameraProvider = provider
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                val selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
                provider.unbindAll()
                val bound = provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                camera = bound
                imageCapture = capture
                bound.cameraControl.enableTorch(flashOn && lensFacing == CameraSelector.LENS_FACING_BACK)
                bindError = null
            }.onFailure { err ->
                bindError = err.message ?: "Camera unavailable."
            }
        }, ContextCompat.getMainExecutor(context))
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { cameraProvider?.unbindAll() }
            cameraProvider = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        AnshTopBar(
            title = "Camera Vision",
            subtitle = "Point at something and ask ANSH.",
            breadcrumb = if (lensFacing == CameraSelector.LENS_FACING_BACK) "CAMERAX / REAR" else "CAMERAX / FRONT",
            onBack = onBack,
            trailing = {
                if (uiState.permissions.camera) {
                    AnshBrandPill(active = true, label = "CAMERA ACTIVE")
                } else {
                    Text(
                        text = "CAMERAX",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.4.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )

        if (!uiState.permissions.camera) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AnshSurfaceCard {
                    Text("Camera permission required", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "ANSH opens the camera only when you visit this screen and analyzes a frame only when you tap Send.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = onRequestCameraPermission) {
                        Text("Allow Camera")
                    }
                }
            }
            return
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Viewfinder with amber L-shaped corner brackets matching Figma 10
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(330.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color(0xFF0A0B0D)),
            ) {
                AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

                // Amber reticle corner brackets
                Canvas(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(width = 176.dp, height = 166.dp),
                ) {
                    val len = 26.dp.toPx()
                    val stroke = 2.6.dp.toPx()
                    val w = size.width
                    val h = size.height
                    // Top-left
                    drawLine(AnshAmber, Offset(0f, 0f), Offset(len, 0f), strokeWidth = stroke, cap = StrokeCap.Round)
                    drawLine(AnshAmber, Offset(0f, 0f), Offset(0f, len), strokeWidth = stroke, cap = StrokeCap.Round)
                    // Top-right
                    drawLine(AnshAmber, Offset(w, 0f), Offset(w - len, 0f), strokeWidth = stroke, cap = StrokeCap.Round)
                    drawLine(AnshAmber, Offset(w, 0f), Offset(w, len), strokeWidth = stroke, cap = StrokeCap.Round)
                    // Bottom-left
                    drawLine(AnshAmber, Offset(0f, h), Offset(len, h), strokeWidth = stroke, cap = StrokeCap.Round)
                    drawLine(AnshAmber, Offset(0f, h), Offset(0f, h - len), strokeWidth = stroke, cap = StrokeCap.Round)
                    // Bottom-right
                    drawLine(AnshAmber, Offset(w, h), Offset(w - len, h), strokeWidth = stroke, cap = StrokeCap.Round)
                    drawLine(AnshAmber, Offset(w, h), Offset(w, h - len), strokeWidth = stroke, cap = StrokeCap.Round)
                }

                // LIVE · 1x top-left pill
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xCC101114),
                    border = BorderStroke(1.dp, Color(0x33FFFFFF)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(14.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "LIVE  ·  1×",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.sp,
                            ),
                            color = Color.White,
                        )
                    }
                }

                // Flash toggle top-right (rear lens only)
                if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xCC101114),
                        border = BorderStroke(1.dp, Color(0x33FFFFFF)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(14.dp)
                            .size(40.dp),
                    ) {
                        IconButton(onClick = {
                            flashOn = !flashOn
                            camera?.cameraControl?.enableTorch(flashOn)
                        }) {
                            Icon(
                                imageVector = if (flashOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                                contentDescription = "Toggle flash",
                                tint = if (flashOn) AnshAmber else Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                // Switch camera circular button bottom-right
                Surface(
                    shape = CircleShape,
                    color = Color(0xCC101114),
                    border = BorderStroke(1.dp, Color(0x33FFFFFF)),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(14.dp)
                        .size(44.dp),
                ) {
                    IconButton(onClick = {
                        flashOn = false
                        lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                            CameraSelector.LENS_FACING_FRONT
                        } else {
                            CameraSelector.LENS_FACING_BACK
                        }
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.Cameraswitch,
                            contentDescription = "Switch camera",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // Question pill composer + amber Send/Capture button
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DocumentScanner,
                        contentDescription = null,
                        tint = AnshLavender,
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .size(20.dp),
                    )
                    OutlinedTextField(
                        value = question,
                        onValueChange = { question = it },
                        placeholder = {
                            Text("Ask about what the camera sees", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        onClick = captureAndAnalyze,
                        enabled = !uiState.cameraAnalysis.isAnalyzing,
                        shape = CircleShape,
                        color = AnshAmber,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (uiState.cameraAnalysis.isAnalyzing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color(0xFF161106),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Capture and analyze",
                                    tint = Color(0xFF161106),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            bindError?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = AnshError)
            }

            // Combined OCR + AI ANSWER card matching Figma 10
            AnshSurfaceCard(contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "OCR  ·  DETECTED TEXT",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.2.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        onClick = { speakReply = !speakReply },
                        shape = RoundedCornerShape(999.dp),
                        color = if (speakReply) Color(0xFF3A2B11) else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, if (speakReply) AnshAmber.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Text(
                            text = if (speakReply) "VOICE ON" else "VOICE OFF",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.sp,
                            ),
                            color = if (speakReply) AnshAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = uiState.cameraAnalysis.lastOcrText.ifBlank {
                        "Tap the amber send button to capture & read text."
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.6.sp,
                        color = if (uiState.cameraAnalysis.lastOcrText.isNotBlank()) {
                            AnshLavender
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    ),
                )
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "ANSH  ·  AI ANSWER",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.2.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = when {
                        uiState.cameraAnalysis.isAnalyzing -> "Analyzing frame with ML Kit OCR & Vision..."
                        uiState.cameraAnalysis.lastAnswer.isNotBlank() -> uiState.cameraAnalysis.lastAnswer
                        else -> "Nothing captured yet. Frames are analyzed in memory and never saved to disk."
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Normal),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                uiState.cameraAnalysis.error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = AnshError)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
