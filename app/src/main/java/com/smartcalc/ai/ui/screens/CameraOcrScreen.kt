package com.smartcalc.ai.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.smartcalc.ai.engine.AiSolution
import com.smartcalc.ai.engine.HistoryCategory
import com.smartcalc.ai.engine.MathEngine
import com.smartcalc.ai.engine.SmartAiEngine
import com.smartcalc.ai.ui.components.OfflineBadge
import com.smartcalc.ai.ui.components.SolutionCard
import java.io.File

@Composable
fun CameraOcrScreen(
    useDegrees: Boolean,
    currencyRates: Map<String, Double>,
    onSaveScanResult: (query: String, result: String) -> Unit,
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

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    var isProcessing by remember { mutableStateOf(false) }
    var recognizedText by remember { mutableStateOf("") }
    var ocrError by remember { mutableStateOf<String?>(null) }
    var solution by remember { mutableStateOf<AiSolution?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }

    val recognizer = remember {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    DisposableEffect(Unit) {
        onDispose { recognizer.close() }
    }

    fun runOcr(image: InputImage) {
        isProcessing = true
        ocrError = null
        recognizer.process(image)
            .addOnSuccessListener { result ->
                isProcessing = false
                val cleaned = MathEngine.cleanOcrText(result.text)
                if (cleaned.isBlank()) {
                    ocrError = "لم يتم العثور على نص أو أرقام واضحة في الصورة. جرّب إضاءة أفضل."
                } else {
                    recognizedText = cleaned
                    val solved = SmartAiEngine.solve(cleaned, useDegrees, currencyRates)
                        .copy(category = HistoryCategory.CAMERA)
                    solution = solved
                    if (solved.isSuccess && solved.result.isNotBlank()) {
                        onSaveScanResult(cleaned, solved.result)
                    }
                }
            }
            .addOnFailureListener { err ->
                isProcessing = false
                ocrError = "تعذّر تحليل الصورة محلياً: ${err.localizedMessage ?: "خطأ غير معروف"}"
            }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                InputImage.fromFilePath(context, uri)
            }.onSuccess { runOcr(it) }
                .onFailure { ocrError = "تعذّر قراءة الصورة المختارة." }
        }
    }

    fun captureAndScan() {
        val capture = imageCapture ?: return
        val tempFile = File.createTempFile("ocr_scan_", ".jpg", context.cacheDir)
        val outputOptions = ImageCapture.OutputFileOptions.Builder(tempFile).build()
        isProcessing = true
        ocrError = null

        capture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    runCatching {
                        InputImage.fromFilePath(context, Uri.fromFile(tempFile))
                    }.onSuccess { img ->
                        runOcr(img)
                    }.onFailure {
                        isProcessing = false
                        ocrError = "تعذّر تحميل الصورة الملتقطة."
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    isProcessing = false
                    ocrError = "فشل التقاط الصورة: ${exception.localizedMessage ?: "حاول مجدداً"}"
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "مسح المسائل بالكاميرا",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            OfflineBadge()
        }

        // Camera Preview / Permission prompt
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (hasCameraPermission) {
                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx)
                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                        cameraProviderFuture.addListener({
                            runCatching {
                                val provider = cameraProviderFuture.get()
                                val preview = Preview.Builder().build().also {
                                    it.setSurfaceProvider(previewView.surfaceProvider)
                                }
                                val capture = ImageCapture.Builder()
                                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                    .build()
                                imageCapture = capture
                                provider.unbindAll()
                                provider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    capture
                                )
                            }.onFailure {
                                ocrError = "تعذّر تشغيل الكاميرا على هذا الجهاز."
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Framing guide
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .height(92.dp)
                        .border(
                            width = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(14.dp)
                        )
                )

                if (isProcessing) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.65f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Text("جارٍ قراءة المسألة محلياً...", color = MaterialTheme.colorScheme.onBackground)
                        }
                    }
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(20.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "اسمح بالوصول إلى الكاميرا لتصوير المعادلات وحلها بدون إنترنت",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                        Text("منح إذن الكاميرا")
                    }
                }
            }
        }

        // Actions Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { captureAndScan() },
                enabled = hasCameraPermission && !isProcessing,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("تصوير وحل")
            }
            FilledTonalButton(
                onClick = { galleryLauncher.launch("image/*") },
                enabled = !isProcessing,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("من المعرض")
            }
        }

        if (ocrError != null) {
            Text(
                text = ocrError!!,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }

        // Manual edit / review box for OCR text
        OutlinedTextField(
            value = recognizedText,
            onValueChange = { recognizedText = it },
            label = { Text("النص المكتشف (يمكنك تعديله قبل الحل)") },
            placeholder = { Text("مثال: 2x + 5 = 15 أو 12 * 8 + 4") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            singleLine = true,
            trailingIcon = {
                IconButton(
                    onClick = {
                        if (recognizedText.isNotBlank()) {
                            val solved = SmartAiEngine.solve(recognizedText, useDegrees, currencyRates)
                                .copy(category = HistoryCategory.CAMERA)
                            solution = solved
                            if (solved.isSuccess && solved.result.isNotBlank()) {
                                onSaveScanResult(recognizedText, solved.result)
                            }
                        }
                    }
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = "حل النص")
                }
            }
        )

        if (solution != null) {
            SolutionCard(solution = solution!!)
        }

        Text(
            text = "ملاحظة: يستخدم الماسح محرك ML Kit المدمج داخل التطبيق للتعرّف على الأرقام والمعادلات المطبوعة باللاتينية بدون إنترنت. للحصول على أفضل دقة، وجّه الكاميرا نحو خط مطبوع واضح في إضاءة جيدة.",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
