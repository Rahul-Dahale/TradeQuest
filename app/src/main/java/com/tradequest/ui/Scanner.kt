package com.tradequest.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.tradequest.R
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private fun qrOptions() = BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()

/** Reads a QR code from a picture chosen from the gallery. */
private fun decodeImage(ctx: Context, uri: Uri, ok: (String) -> Unit, fail: () -> Unit) {
    try {
        val sc = BarcodeScanning.getClient(qrOptions())
        sc.process(InputImage.fromFilePath(ctx, uri))
            .addOnSuccessListener { l -> val v = l.firstOrNull { it.rawValue != null }?.rawValue; if (v != null) ok(v) else fail() }
            .addOnFailureListener { fail() }
            .addOnCompleteListener { sc.close() }
    } catch (e: Exception) { fail() }
}

/** Full-screen camera QR scanner: dark frame, animated corners and scan line, flashlight and gallery buttons. */
@Composable
fun QrScannerScreen(onResult: (String) -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var denied by remember { mutableStateOf(false) }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it; denied = !it }
    LaunchedEffect(Unit) { if (!granted) perm.launch(Manifest.permission.CAMERA) }
    var torch by remember { mutableStateOf(false) }
    var hasTorch by remember { mutableStateOf(true) }
    var note by remember { mutableStateOf<String?>(null) }
    val found = remember { AtomicBoolean(false) }
    val deliver: (String) -> Unit = { v -> if (found.compareAndSet(false, true)) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onResult(v) } }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) decodeImage(ctx, uri, deliver) { note = "No QR code found in that picture" }
    }
    val inf = rememberInfiniteTransition(label = "scan")
    val ly by inf.animateFloat(.06f, .94f, infiniteRepeatable(tween(1900, easing = LinearEasing), RepeatMode.Reverse), label = "line")

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (granted) CameraPreview(torch, { hasTorch = it }, deliver)
        Canvas(Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
            val side = size.width * .7f; val left = (size.width - side) / 2; val top = size.height * .27f; val rr = 52f
            drawRect(Color.Black.copy(alpha = .62f))
            drawRoundRect(Color.Transparent, Offset(left, top), Size(side, side), CornerRadius(rr), blendMode = BlendMode.Clear)
            val len = side * .17f; val st = Stroke(9f, cap = StrokeCap.Round); val col = Color.White
            fun ln(a: Offset, b: Offset) = drawLine(col, a, b, 9f, StrokeCap.Round)
            val r2 = Size(rr * 2, rr * 2); val right = left + side; val bottom = top + side
            drawArc(col, 180f, 90f, false, Offset(left, top), r2, style = st); ln(Offset(left + rr, top), Offset(left + rr + len, top)); ln(Offset(left, top + rr), Offset(left, top + rr + len))
            drawArc(col, 270f, 90f, false, Offset(right - 2 * rr, top), r2, style = st); ln(Offset(right - rr, top), Offset(right - rr - len, top)); ln(Offset(right, top + rr), Offset(right, top + rr + len))
            drawArc(col, 0f, 90f, false, Offset(right - 2 * rr, bottom - 2 * rr), r2, style = st); ln(Offset(right - rr, bottom), Offset(right - rr - len, bottom)); ln(Offset(right, bottom - rr), Offset(right, bottom - rr - len))
            drawArc(col, 90f, 90f, false, Offset(left, bottom - 2 * rr), r2, style = st); ln(Offset(left + rr, bottom), Offset(left + rr + len, bottom)); ln(Offset(left, bottom - rr), Offset(left, bottom - rr - len))
            if (granted) drawLine(Color(0xFF7CF5C4), Offset(left + side * .08f, top + side * ly), Offset(left + side * .92f, top + side * ly), 7f, StrokeCap.Round)
        }
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClose) { Icon(Icons.Filled.Close, null, tint = Color.White) }
                Text("Scan any QR code", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.weight(1f))
            if (!granted) Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (denied) "Camera permission is turned off. Allow it in Settings to scan QR codes." else "Allow camera access to scan QR codes.", color = Color.White, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Button({ if (denied) ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))) else perm.launch(Manifest.permission.CAMERA) }) { Text(if (denied) "Open settings" else "Allow camera") }
            }
            note?.let { Text(it, color = Color(0xFFFFD1D6), modifier = Modifier.align(Alignment.CenterHorizontally).padding(8.dp)) }
            Text("Point the camera at a QR code", color = Color.White.copy(alpha = .9f), modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 16.dp))
            Row(Modifier.fillMaxWidth().padding(bottom = 36.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                if (hasTorch) RoundAction(R.drawable.ic_flash, "Flashlight", torch) { torch = !torch }
                RoundAction(R.drawable.ic_image, "Gallery", false) { note = null; gallery.launch("image/*") }
            }
        }
    }
}

@Composable
private fun RoundAction(icon: Int, label: String, on: Boolean, onClick: () -> Unit) =
    Column(Modifier.clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(58.dp).clip(CircleShape).background(if (on) Color.White else Color.White.copy(alpha = .2f)), Alignment.Center) {
            Icon(painterResource(icon), null, tint = if (on) Color(0xFF0F766E) else Color.White, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(6.dp)); Text(label, color = Color.White, fontSize = 12.sp)
    }

@androidx.annotation.OptIn(ExperimentalGetImage::class)
@Composable
private fun CameraPreview(torch: Boolean, onTorch: (Boolean) -> Unit, onCode: (String) -> Unit) {
    val owner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember { BarcodeScanning.getClient(qrOptions()) }
    val holder = remember { arrayOfNulls<ProcessCameraProvider>(1) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    DisposableEffect(Unit) { onDispose { holder[0]?.unbindAll(); executor.shutdown(); scanner.close() } }
    LaunchedEffect(torch, camera) { camera?.cameraControl?.enableTorch(torch) }
    AndroidView(modifier = Modifier.fillMaxSize(), factory = { c ->
        val pv = PreviewView(c).apply { scaleType = PreviewView.ScaleType.FILL_CENTER; implementationMode = PreviewView.ImplementationMode.COMPATIBLE }
        val future = ProcessCameraProvider.getInstance(c)
        future.addListener({
            val provider = future.get(); holder[0] = provider
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(pv.surfaceProvider) }
            val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
            analysis.setAnalyzer(executor) { proxy ->
                val media = proxy.image
                if (media == null) proxy.close()
                else scanner.process(InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees))
                    .addOnSuccessListener { list -> list.firstOrNull { it.rawValue != null }?.rawValue?.let { v -> ContextCompat.getMainExecutor(c).execute { onCode(v) } } }
                    .addOnCompleteListener { proxy.close() }
            }
            try {
                provider.unbindAll()
                val cam = provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                camera = cam; onTorch(cam.cameraInfo.hasFlashUnit())
            } catch (e: Exception) { }
        }, ContextCompat.getMainExecutor(c))
        pv
    })
}
