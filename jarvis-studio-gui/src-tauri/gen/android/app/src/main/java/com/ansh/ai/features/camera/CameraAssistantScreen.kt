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
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ansh.ai.core.components.AnshSurfaceCard
import com.ansh.ai.core.components.AnshTopBar
import com.ansh.ai.data.models.AnshUiState

/**
 * Explicit user-activated CameraX visual assistant.
 * - Camera runs ONLY while this screen is visible & permission is granted.
 * - Never silently captures or saves photos to disk.
 * - Captures a frame only on explicit tap -> ML Kit OCR + Gemini Vision explanation.
 */
@Composable
fun CameraAssistantScreen(
    uiState: AnshUiState,
    onBack: () -> Unit,
    onRequestCameraPermission: () -> Unit,
    onAnalyzeBitmap: (Bitmap, String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var lensFacing by remember { mutableStateOf(CameraSelector.LENS_FACING_BACK) }
    var flashOn by remember { mutableStateOf(false) }
    var question by remember { mutableStateOf("What is in front of me? Read any text or explain.") }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var bindError by remember { mutableStateOf<String?>(null) }

    val previewView = remember { PreviewView(context) }

    LaunchedEffect(uiState.permissions.camera, lensFacing) {
        if (!uiState.permissions.camera) return@LaunchedEffect
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            runCatching {
                val provider = future.get()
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
            runCatching {
                val provider = ProcessCameraProvider.getInstance(context).get()
                provider.unbindAll()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        AnshTopBar(
            title = "Camera Vision",
            subtitle = "Explicit capture · Never saved to disk",
            onBack = onBack,
        )

        if (!uiState.permissions.camera) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AnshSurfaceCard {
                    Text("Camera permission required", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "ANSH opens the camera only when you visit this screen and analyzes a frame only when you tap Capture.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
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
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp)
                    .clip(RoundedCornerShape(22.dp)),
            ) {
                AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)) {
                        IconButton(onClick = {
                            flashOn = !flashOn
                            camera?.cameraControl?.enableTorch(flashOn && lensFacing == CameraSelector.LENS_FACING_BACK)
                        }) {
                            Icon(
                                imageVector = if (flashOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                                contentDescription = "Toggle flash",
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            val cap = imageCapture ?: return@Surface
                            cap.takePicture(
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageCapturedCallback() {
                                    override fun onCaptureSuccess(image: ImageProxy) {
                                        val bmp = runCatching {
                                            val raw = image.toBitmap()
                                            val rot = image.imageInfo.rotationDegrees
                                            if (rot == 0) raw else {
                                                val m = Matrix().apply { postRotate(rot.toFloat()) }
                                                Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
                                            }
                                        }.getOrNull()
                                        image.close()
                                        if (bmp != null) onAnalyzeBitmap(bmp, question)
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        bindError = exception.message ?: "Capture failed."
                                    }
                                },
                            )
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(60.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = "Capture and analyze",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }

                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)) {
                        IconButton(onClick = {
                            flashOn = false
                            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                CameraSelector.LENS_FACING_FRONT
                            } else {
                                CameraSelector.LENS_FACING_BACK
                            }
                        }) {
                            Icon(Icons.Rounded.Cameraswitch, contentDescription = "Switch camera")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = question,
                onValueChange = { question = it },
                label = { Text("Ask about what the camera sees") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            bindError?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            if (uiState.cameraAnalysis.isAnalyzing) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Running OCR & visual analysis...", style = MaterialTheme.typography.bodySmall)
                }
            }

            if (uiState.cameraAnalysis.lastAnswer.isNotBlank() || uiState.cameraAnalysis.lastOcrText.isNotBlank()) {
                AnshSurfaceCard {
                    Text("Analysis", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    if (uiState.cameraAnalysis.lastAnswer.isNotBlank()) {
                        Text(uiState.cameraAnalysis.lastAnswer, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (uiState.cameraAnalysis.lastOcrText.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text("Detected text (OCR)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        Text(uiState.cameraAnalysis.lastOcrText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            uiState.cameraAnalysis.error?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text("Close camera")
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
