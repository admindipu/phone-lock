package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.enterprise.QrProvisionerUtils
import com.example.ui.theme.BrushedGoldLight
import com.example.ui.theme.MatteCharcoal
import com.example.ui.theme.MetallicGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SilverSecondary
import com.example.ui.theme.SubtleBorder
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun QrBarcodeScannerDialog(
    title: String,
    subtitle: String,
    onScanned: (String) -> Unit,
    onDismiss: () -> Unit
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

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            color = MatteCharcoal,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, MetallicGold.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleLarge, color = BrushedGoldLight)
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SilverSecondary)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("scanner_close_button")) {
                        Icon(Icons.Filled.Close, contentDescription = "Close scanner", tint = SilverSecondary)
                    }
                }

                if (!hasCameraPermission) {
                    Surface(
                        color = ObsidianBlack,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, SubtleBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.QrCodeScanner,
                                contentDescription = null,
                                tint = MetallicGold,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = "Camera permission is required to scan QR codes and IMEI barcodes.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SilverSecondary,
                                textAlign = TextAlign.Center
                            )
                            GoldPrimaryButton(
                                text = "Allow Camera Access",
                                onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("grant_camera_permission_button")
                            )
                        }
                    }
                } else {
                    val executor = remember { Executors.newSingleThreadExecutor() }
                    val delivered = remember { AtomicBoolean(false) }
                    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .clip(RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                val previewView = PreviewView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                }
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                cameraProviderFuture.addListener({
                                    try {
                                        val cameraProvider = cameraProviderFuture.get()
                                        val preview = Preview.Builder().build().apply {
                                            surfaceProvider = previewView.surfaceProvider
                                        }
                                        val analyzer = ImageAnalysis.Builder()
                                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                            .build()
                                            .also { analysis ->
                                                analysis.setAnalyzer(executor) { imageProxy ->
                                                    try {
                                                        if (delivered.get()) return@setAnalyzer
                                                        val plane = imageProxy.planes.firstOrNull() ?: return@setAnalyzer
                                                        val width = imageProxy.width
                                                        val height = imageProxy.height
                                                        val rowStride = plane.rowStride
                                                        val buffer = plane.buffer
                                                        val yBytes = ByteArray(width * height)
                                                        if (rowStride == width) {
                                                            buffer.get(yBytes, 0, width * height)
                                                        } else {
                                                            val rowBuffer = ByteArray(rowStride)
                                                            for (row in 0 until height) {
                                                                val remaining = buffer.remaining()
                                                                val toRead = minOf(rowStride, remaining)
                                                                if (toRead <= 0) break
                                                                buffer.get(rowBuffer, 0, toRead)
                                                                System.arraycopy(rowBuffer, 0, yBytes, row * width, minOf(width, toRead))
                                                            }
                                                        }
                                                        val decoded = QrProvisionerUtils.decodeBarcodeYuv(yBytes, width, height)
                                                        if (!decoded.isNullOrBlank() && delivered.compareAndSet(false, true)) {
                                                            mainExecutor.execute { onScanned(decoded) }
                                                        }
                                                    } finally {
                                                        imageProxy.close()
                                                    }
                                                }
                                            }
                                        cameraProvider.unbindAll()
                                        cameraProvider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            analyzer
                                        )
                                    } catch (e: Exception) {
                                        cameraError = e.localizedMessage ?: "Camera unavailable on this device."
                                    }
                                }, mainExecutor)
                                previewView
                            }
                        )

                        // Corner viewfinder frame
                        Surface(
                            color = ObsidianBlack.copy(alpha = 0f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(2.dp, MetallicGold.copy(alpha = 0.85f)),
                            modifier = Modifier.size(210.dp)
                        ) {}
                    }

                    DisposableEffect(Unit) {
                        onDispose {
                            runCatching {
                                ProcessCameraProvider.getInstance(context).get().unbindAll()
                            }
                            executor.shutdown()
                        }
                    }

                    if (cameraError != null) {
                        Text(
                            text = cameraError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        Text(
                            text = "Hold the QR code or IMEI barcode steady inside the gold frame.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                ObsidianSecondaryButton(
                    text = "Cancel",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
