package com.krdrx.camcalc.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.RectF
import android.util.Log
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.Camera
import androidx.camera.core.FocusMeteringActionSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.krdrx.camcalc.domain.ScannedItem
import com.krdrx.camcalc.util.BitmapCropper
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import java.util.concurrent.Executors

val TealPrimary = Color(0xFF00BFA5)
val DarkBg = Color(0xFF0E1114)
val CardSurface = Color(0xFF181D23)
val BorderSubtle = Color(0xFF28303A)

fun formatIdrNumber(value: Double): String {
    val symbols = DecimalFormatSymbols(Locale("id", "ID"))
    val formatter = DecimalFormat("#,##0.##", symbols)
    return formatter.format(value)
}

@Composable
fun CamCalcApp(vm: ScannerViewModel = viewModel()) {
    val context = LocalContext.current
    val items by vm.items.collectAsStateWithLifecycle()
    val total by vm.totalAmount.collectAsStateWithLifecycle()
    val isScanning by vm.isScanning.collectAsStateWithLifecycle()
    val statusMsg by vm.statusMessage.collectAsStateWithLifecycle()

    var editingItem by remember { mutableStateOf<ScannedItem?>(null) }
    var manualInput by remember { mutableStateOf("") }

    LaunchedEffect(statusMsg) {
        statusMsg?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            vm.clearMessage()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBg)
    ) {
        // Bagian Atas (46% layar): Kamera + Kotak Pemandu
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.58f)
        ) {
            CameraViewport(
                isProcessing = isScanning,
                onBitmapCropped = { bitmap -> vm.processCapturedImage(bitmap) }
            )
        }

        // Bagian Bawah (54% layar): Sticky Total + Daftar Menurun (TallyList)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.42f)
                .background(DarkBg)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Header Total & Aksi Cepat
            Surface(
                color = CardSurface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, TealPrimary.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "TOTAL (${items.size} BARIS)",
                            color = TealPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = formatIdrNumber(total),
                            color = Color.White,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val textToCopy = buildString {
                                    items.forEach { appendLine("${it.label}: ${formatIdrNumber(it.value)}") }
                                    append("Total: ${formatIdrNumber(total)}")
                                }
                                clipboard.setPrimaryClip(ClipData.newPlainText("CamCalc", textToCopy))
                                Toast.makeText(context, "Hasil disalin ke clipboard", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .background(DarkBg, CircleShape)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Salin", tint = TealPrimary, modifier = Modifier.size(20.dp))
                        }

                        IconButton(
                            onClick = { vm.clearAll() },
                            modifier = Modifier
                                .size(40.dp)
                                .background(DarkBg, CircleShape)
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = "Hapus Semua", tint = Color(0xFFEF5350), modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Input Manual ala Chat (Daftar Menurun)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = manualInput,
                    onValueChange = { manualInput = it },
                    placeholder = { Text("Tambah manual (misal: 15000 kopi atau -5000)", fontSize = 13.sp, color = Color.Gray) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TealPrimary,
                        unfocusedBorderColor = BorderSubtle,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        cursorColor = TealPrimary
                    ),
                    shape = RoundedCornerShape(10.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        vm.addManualEntry(manualInput)
                        manualInput = ""
                    }),
                    modifier = Modifier.weight(1f)
                )

                IconButton(
                    onClick = {
                        vm.addManualEntry(manualInput)
                        manualInput = ""
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .background(TealPrimary, RoundedCornerShape(10.dp))
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Tambah", tint = Color.Black)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Daftar Menurun + Running Total per Baris
            if (items.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Arahkan kotak hijau ke daftar angka lalu tekan tombol kamera",
                        color = Color.Gray,
                        fontSize = 13.sp
                    )
                }
            } else {
                var running = 0.0
                val runningTotals = items.map {
                    running += it.value
                    running
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CardSurface, RoundedCornerShape(10.dp))
                                .clickable { editingItem = item }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.label,
                                    color = Color(0xFF9BA6B2),
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = formatIdrNumber(item.value),
                                    color = if (item.value < 0) Color(0xFFEF5350) else Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "= ${formatIdrNumber(runningTotals[index])}",
                                    color = TealPrimary,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }

                            IconButton(
                                onClick = { vm.removeItem(item.id) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Hapus baris",
                                    tint = Color.Gray,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Dialog Koreksi Angka Jika Hasil OCR Meleset
    editingItem?.let { item ->
        var editValText by remember(item) { mutableStateOf(item.value.toBigDecimal().stripTrailingZeros().toPlainString()) }
        AlertDialog(
            onDismissRequest = { editingItem = null },
            containerColor = CardSurface,
            title = { Text("Koreksi Nominal", color = Color.White, fontSize = 16.sp) },
            text = {
                OutlinedTextField(
                    value = editValText,
                    onValueChange = { editValText = it },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TealPrimary,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    editValText.toDoubleOrNull()?.let { vm.updateItemValue(item.id, it) }
                    editingItem = null
                }) {
                    Text("Simpan", color = TealPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingItem = null }) {
                    Text("Batal", color = Color.Gray)
                }
            }
        )
    }
}

@Composable
fun CameraViewport(
    isProcessing: Boolean,
    onBitmapCropped: (Bitmap) -> Unit
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> hasCameraPermission = granted }
    )

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    if (!hasCameraPermission) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Button(
                onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                colors = ButtonDefaults.buttonColors(containerColor = TealPrimary)
            ) {
                Text("Izinkan Kamera", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        }
        return
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }

    var camera by remember { mutableStateOf<Camera?>(null) }
    var isTorchOn by remember { mutableStateOf(false) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    DisposableEffect(Unit) {
        onDispose { cameraExecutor.shutdown() }
    }

    val guideBoxRect by remember(containerSize) {
        derivedStateOf {
            val w = containerSize.width.toFloat()
            val h = containerSize.height.toFloat()
            if (w <= 0f || h <= 0f) {
                RectF(0f, 0f, 1f, 1f)
            } else {
                val boxW = w * 0.90f
                val boxH = h * 0.72f
                val left = (w - boxW) / 2f
                val top = (h - boxH) * 0.22f
                RectF(left, top, left + boxW, top + boxH)
            }
        }
    }

    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val pv = previewViewRef ?: return@detectTapGestures
                    val cam = camera ?: return@detectTapGestures
                    val point = pv.meteringPointFactory.createPoint(offset.x, offset.y)
                    val action = FocusMeteringAction.Builder(point).build()
                    cam.cameraControl.startFocusAndMetering(action)
                }
            }
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val previewView = PreviewView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }

                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener({
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    try {
                        cameraProvider.unbindAll()
                        camera = cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            imageCapture
                        )
                    } catch (e: Exception) {
                        Log.e("CamCalc", "Camera bind failed", e)
                    }
                }, ContextCompat.getMainExecutor(ctx))

                previewViewRef = previewView
                previewView
            }
        )

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        ) {
            drawRect(color = Color.Black.copy(alpha = 0.60f))
            if (containerSize.width > 0 && containerSize.height > 0) {
                val topLeft = Offset(guideBoxRect.left, guideBoxRect.top)
                val boxSize = Size(guideBoxRect.width(), guideBoxRect.height())
                val radius = CornerRadius(14.dp.toPx(), 14.dp.toPx())

                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = topLeft,
                    size = boxSize,
                    cornerRadius = radius,
                    blendMode = BlendMode.Clear
                )
                drawRoundRect(
                    color = TealPrimary,
                    topLeft = topLeft,
                    size = boxSize,
                    cornerRadius = radius,
                    style = Stroke(width = 2.5.dp.toPx())
                )
            }
        }

        // Kontrol Kamera (Flash & Shutter)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 14.dp, start = 28.dp, end = 28.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (camera?.cameraInfo?.hasFlashUnit() == true) {
                        val next = !isTorchOn
                        camera?.cameraControl?.enableTorch(next)
                        isTorchOn = next
                    }
                },
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        color = if (isTorchOn) TealPrimary else Color.Black.copy(alpha = 0.65f),
                        shape = CircleShape
                    )
                    .border(1.dp, TealPrimary.copy(alpha = 0.6f), CircleShape)
            ) {
                Icon(
                    imageVector = if (isTorchOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                    contentDescription = "Flash",
                    tint = if (isTorchOn) Color.Black else Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }

            Button(
                onClick = {
                    if (isProcessing || containerSize.width == 0) return@Button
                    imageCapture.takePicture(
                        cameraExecutor,
                        object : ImageCapture.OnImageCapturedCallback() {
                            override fun onCaptureSuccess(imageProxy: ImageProxy) {
                                try {
                                    val cropped = BitmapCropper.cropToGuideBox(
                                        imageProxy = imageProxy,
                                        previewWidth = containerSize.width.toFloat(),
                                        previewHeight = containerSize.height.toFloat(),
                                        guideBoxInPreview = guideBoxRect
                                    )
                                    onBitmapCropped(cropped)
                                } finally {
                                    imageProxy.close()
                                }
                            }

                            override fun onError(exception: ImageCaptureException) {
                                Log.e("CamCalc", "Capture error", exception)
                            }
                        }
                    )
                },
                enabled = !isProcessing,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = TealPrimary),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.size(62.dp)
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(
                        color = Color.Black,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = "Pindai",
                        tint = Color.Black,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.size(44.dp))
        }
    }
}
