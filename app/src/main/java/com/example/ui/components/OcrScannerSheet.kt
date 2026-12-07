package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.IndigoSoft
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateInk500
import com.example.ui.theme.SlateInk600
import com.example.ui.theme.SlateInk900
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.SurfaceWhite
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OcrScannerSheet(
    onApplyExtractedTitle: (String) -> Unit,
    onMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val clipboard = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var isScanning by remember { mutableStateOf(false) }
    var recognizedText by remember { mutableStateOf("") }
    var cameraEnabled by remember { mutableStateOf(hasCameraPermission) }

    val recognizer = remember {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    DisposableEffect(Unit) {
        onDispose { runCatching { recognizer.close() } }
    }

    fun runOcrOnBitmap(bitmap: Bitmap) {
        isScanning = true
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(inputImage)
            .addOnSuccessListener { visionText ->
                isScanning = false
                recognizedText = visionText.text.trim()
                if (recognizedText.isBlank()) {
                    onMessage("No readable Dag / text found. Try closer framing.")
                }
            }
            .addOnFailureListener { e ->
                isScanning = false
                onMessage(e.localizedMessage ?: "OCR scan failed")
            }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            hasCameraPermission = granted
            cameraEnabled = granted
            if (!granted) {
                onMessage("Camera permission denied. Use Gallery photo picker to scan Porcha.")
            }
        }
    )

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                val bmp = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                }.getOrNull()
                if (bmp != null) {
                    runOcrOnBitmap(bmp)
                } else {
                    onMessage("Unable to decode selected image")
                }
            }
        }
    )

    val detectedDagTokens = remember(recognizedText) {
        Regex("""\b\d{1,5}(?:/\d{1,4})?\b""")
            .findAll(recognizedText)
            .map { it.value }
            .distinct()
            .take(12)
            .toList()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceWhite,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.DocumentScanner, contentDescription = null, tint = IndigoPrimary)
                Spacer(Modifier.width(8.dp))
                Text("Offline Porcha & Mouza OCR", style = MaterialTheme.typography.headlineSmall, color = SlateInk900)
            }
            Text(
                text = "Scan paper Khatian, Porcha, or Mouza Dag numbers completely offline using Google ML Kit.",
                style = MaterialTheme.typography.bodyMedium,
                color = SlateInk500,
            )

            Spacer(Modifier.height(12.dp))

            if (cameraEnabled && hasCameraPermission) {
                DisposableEffect(lifecycleOwner) {
                    onDispose {
                        runCatching {
                            ProcessCameraProvider.getInstance(context).let { future ->
                                if (future.isDone) future.get().unbindAll()
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SlateSurfaceVariant),
                ) {
                    AndroidView(
                        factory = { ctx ->
                            val previewView = PreviewView(ctx).apply {
                                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            }
                            val providerFuture = ProcessCameraProvider.getInstance(ctx)
                            providerFuture.addListener({
                                val provider = runCatching { providerFuture.get() }.getOrNull() ?: return@addListener
                                val preview = Preview.Builder().build().apply {
                                    setSurfaceProvider(previewView.surfaceProvider)
                                }
                                runCatching {
                                    provider.unbindAll()
                                    provider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview,
                                        imageCapture,
                                    )
                                }
                            }, ContextCompat.getMainExecutor(ctx))
                            previewView
                        },
                        modifier = Modifier.matchParentSize(),
                    )
                    if (isScanning) {
                        CircularProgressIndicator(
                            color = IndigoPrimary,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SlateSurfaceVariant,
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "Start live CameraX viewfinder or pick an existing Porcha / Mouza photo.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateInk600,
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        if (!hasCameraPermission) {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        } else if (!cameraEnabled) {
                            cameraEnabled = true
                        } else {
                            isScanning = true
                            imageCapture.takePicture(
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
                                        if (bmp != null) {
                                            runOcrOnBitmap(bmp)
                                        } else {
                                            isScanning = false
                                            onMessage("Failed to capture frame")
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        isScanning = false
                                        onMessage(exception.localizedMessage ?: "Camera capture error")
                                    }
                                }
                            )
                        }
                    },
                    enabled = !isScanning,
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ocr_camera_scan_button"),
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        when {
                            !hasCameraPermission -> "Enable Camera"
                            !cameraEnabled -> "Open Camera"
                            else -> "Capture & OCR"
                        }
                    )
                }

                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isScanning,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ocr_gallery_scan_button"),
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pick Photo")
                }
            }

            if (detectedDagTokens.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text("Detected Dag / Numbers (tap to use):", style = MaterialTheme.typography.labelLarge, color = IndigoPrimary)
                Spacer(Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    detectedDagTokens.forEach { tok ->
                        SuggestionChip(
                            onClick = {
                                onApplyExtractedTitle("Dag $tok")
                                onDismiss()
                            },
                            label = { Text("Dag $tok") },
                        )
                    }
                }
            }

            if (recognizedText.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = recognizedText,
                    onValueChange = { recognizedText = it },
                    label = { Text("Extracted Text (Editable)") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(recognizedText))
                            onMessage("OCR text copied")
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy Text")
                    }
                    Button(
                        onClick = {
                            val firstLine = recognizedText.lines().firstOrNull { it.isNotBlank() }?.take(60)
                                ?: "Scanned Plot"
                            onApplyExtractedTitle(firstLine)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Use as Title")
                    }
                }
            } else {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = IndigoSoft,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Tip: Hold the phone steady in bright light over printed Dag numbers or Khatian headers.",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateInk900,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
        }
    }
}
