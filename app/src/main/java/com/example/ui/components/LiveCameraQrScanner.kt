package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.QrCodeHelper
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SolarYellow
import java.util.concurrent.Executors

@Composable
fun LiveCameraQrScanner(
    onQrDetected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var lastDecodedValue by remember { mutableStateOf<String?>(null) }
    val latestCallback by rememberUpdatedState(onQrDetected)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            cameraError = "Permissão de câmera negada. Use 'Imagem QR' ou a busca manual abaixo."
        } else {
            cameraError = null
        }
    }

    if (!hasCameraPermission) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ObsidianBlack,
            border = BorderStroke(1.dp, SolarYellow.copy(alpha = 0.45f)),
            modifier = modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.QrCodeScanner,
                    contentDescription = null,
                    tint = SolarYellow,
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    text = "Scanner ao Vivo na Porta da Baia",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = cameraError ?: "Libere a câmera para ler a etiqueta QR da baia automaticamente.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFD4D4D8),
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SolarYellow,
                        contentColor = ObsidianBlack
                    ),
                    modifier = Modifier.testTag("grant_camera_qr_btn")
                ) {
                    Icon(Icons.Rounded.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ativar Câmera QR", fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }

    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(lifecycleOwner, previewView) {
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        var boundProvider: ProcessCameraProvider? = null

        cameraProviderFuture.addListener({
            runCatching {
                val provider = cameraProviderFuture.get()
                boundProvider = provider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { analysis ->
                        analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                            try {
                                val plane = imageProxy.planes.firstOrNull()
                                if (plane != null) {
                                    val buffer = plane.buffer
                                    val bytes = ByteArray(buffer.remaining())
                                    buffer.get(bytes)
                                    val decoded = QrCodeHelper.decodeQrFromYuvPlane(
                                        yBytes = bytes,
                                        width = imageProxy.width,
                                        height = imageProxy.height,
                                        rowStride = plane.rowStride
                                    )
                                    if (!decoded.isNullOrBlank() && decoded != lastDecodedValue) {
                                        lastDecodedValue = decoded
                                        mainExecutor.execute {
                                            latestCallback(decoded)
                                        }
                                    }
                                }
                            } catch (e: Exception) {
                                Log.w("LiveCameraQrScanner", "QR frame decode failed", e)
                            } finally {
                                imageProxy.close()
                            }
                        }
                    }

                provider.unbindAll()
                provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageAnalysis
                )
            }.onFailure { err ->
                Log.w("LiveCameraQrScanner", "CameraX bind failed", err)
                cameraError = "Câmera ao vivo indisponível neste dispositivo. Use 'Imagem QR' ou a lista abaixo."
            }
        }, mainExecutor)

        onDispose {
            runCatching { boundProvider?.unbindAll() }
            runCatching { analysisExecutor.shutdown() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(ObsidianBlack)
            .border(1.5.dp, SolarYellow.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            .testTag("live_camera_qr_preview"),
        contentAlignment = Alignment.Center
    ) {
        if (cameraError != null) {
            Text(
                text = cameraError!!,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFFDE68A),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(16.dp)
            )
        } else {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )
            // Viewfinder reticle
            Box(
                modifier = Modifier
                    .size(132.dp)
                    .border(2.dp, SolarYellow, RoundedCornerShape(16.dp))
            )
            Surface(
                color = ObsidianBlack.copy(alpha = 0.72f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
            ) {
                Text(
                    text = "Aponte para o QR Code da baia",
                    style = MaterialTheme.typography.labelSmall,
                    color = SolarYellow,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}
