package com.pixeleye.qrscanner

import android.annotation.SuppressLint
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.common.util.concurrent.ListenableFuture
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

@SuppressLint("UnsafeOptInUsageError")
@Composable
fun CameraPreview(
    isTorchEnabled: Boolean,
    onBarcodeDetected: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    var camera by remember { mutableStateOf<Camera?>(null) }
    
    val cameraProvider by produceState<ProcessCameraProvider?>(initialValue = null) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            value = providerFuture.get()
        }, ContextCompat.getMainExecutor(context))
    }

    LaunchedEffect(isTorchEnabled, camera) {
        try {
            camera?.cameraControl?.enableTorch(isTorchEnabled)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    if (cameraProvider != null) {
        AndroidView(
            factory = { ctx ->
                val previewView = PreviewView(ctx)
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }

                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                val barcodeScanner = BarcodeScanning.getClient()

                var lastAnalysisTime = 0L

                imageAnalysis.setAnalyzer(executor) { imageProxy ->
                    val currentTime = System.currentTimeMillis()
                    // Throttle image analysis to once every 330ms (approx 3 frames per second)
                    if (currentTime - lastAnalysisTime < 330L) {
                        imageProxy.close()
                        return@setAnalyzer
                    }

                    val mediaImage = imageProxy.image
                    if (mediaImage != null) {
                        lastAnalysisTime = currentTime
                        val image = InputImage.fromMediaImage(
                            mediaImage,
                            imageProxy.imageInfo.rotationDegrees
                        )

                        barcodeScanner.process(image)
                            .addOnSuccessListener { barcodes ->
                                for (barcode in barcodes) {
                                    val boundingBox = barcode.boundingBox ?: continue
                                    val centerX = (boundingBox.centerX().toFloat() / imageProxy.width)
                                    val centerY = (boundingBox.centerY().toFloat() / imageProxy.height)
                                    
                                    if (centerX in 0.25f..0.75f && centerY in 0.25f..0.75f) {
                                        barcode.rawValue?.let { value ->
                                            onBarcodeDetected(value)
                                        }
                                    }
                                }
                            }
                            .addOnCompleteListener {
                                imageProxy.close()
                            }
                    } else {
                        imageProxy.close()
                    }
                }

                val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

                try {
                    cameraProvider?.unbindAll()
                    camera = cameraProvider?.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        preview,
                        imageAnalysis
                    )
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                previewView
            },
            modifier = Modifier.fillMaxSize()
        )
    }

    val currentCameraProvider by rememberUpdatedState(cameraProvider)

    DisposableEffect(Unit) {
        onDispose {
            try {
                currentCameraProvider?.unbindAll()
            } catch (e: Exception) {
                e.printStackTrace()
            }
            executor.shutdown()
        }
    }
}
