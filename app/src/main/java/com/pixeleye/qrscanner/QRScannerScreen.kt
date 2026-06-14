package com.pixeleye.qrscanner

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.ui.res.painterResource
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.PermissionState
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.pixeleye.qrscanner.ui.theme.*
@OptIn(ExperimentalPermissionsApi::class, ExperimentalMaterial3Api::class)
@Composable
fun QRScannerScreen(
    viewModel: QRScannerViewModel = viewModel()
) {
    val context = LocalContext.current
    val currentTab by viewModel.currentTab.collectAsState()
    val scanResult by viewModel.scanResult.collectAsState()

    val cameraPermissionState = rememberPermissionState(
        android.Manifest.permission.CAMERA
    )

    // Automatically request camera permission on launch if on scanning screen
    LaunchedEffect(currentTab) {
        if (currentTab == 0 && !cameraPermissionState.status.isGranted) {
            cameraPermissionState.launchPermissionRequest()
        }
    }

    // Bottom sheet state for scan results
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true
    )

    LaunchedEffect(scanResult) {
        if (scanResult != null) {
            sheetState.show()
        }
    }

    Scaffold(
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                val isDark = isSystemInDarkTheme()
                val backgroundColor = if (isDark) Color(0xFF16181D) else Color.White
                val borderStrokeColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.04f)

                val gradientBrush = remember {
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFA199FF), // soft purple
                            Color(0xFF4FC3F7)  // soft sky blue
                        )
                    )
                }
                val selectedTextColor = if (isDark) Color(0xFF4FC3F7) else Color(0xFF1A73E8)
                val unselectedColor = if (isDark) Color(0xFF7C8491) else Color(0xFF8E9AA6)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .shadow(
                            elevation = 16.dp,
                            shape = RoundedCornerShape(28.dp),
                            ambientColor = Color.Black.copy(alpha = if (isDark) 0.5f else 0.15f),
                            spotColor = Color.Black.copy(alpha = if (isDark) 0.6f else 0.2f),
                            clip = false
                        )
                        .background(backgroundColor, RoundedCornerShape(28.dp))
                        .border(1.dp, borderStrokeColor, RoundedCornerShape(28.dp))
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val tabs = listOf(
                        Triple(0, R.drawable.scan_qr_code, "Scan"),
                        Triple(1, R.drawable.history, "History"),
                        Triple(2, R.drawable.layers_plus, "Create")
                    )

                    tabs.forEach { (index, iconRes, label) ->
                        val selected = currentTab == index
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { viewModel.setTab(index) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) gradientBrush else SolidColor(Color.Transparent)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = iconRes),
                                    contentDescription = label,
                                    tint = if (selected) Color.White else unselectedColor,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(0.dp))
                            Text(
                                text = label,
                                color = if (selected) selectedTextColor else unselectedColor,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        // Draw content full screen (without padding(innerPadding) at the bottom) so CameraPreview goes under bottom bar
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            when (currentTab) {
                0 -> {
                    if (cameraPermissionState.status.isGranted) {
                        ScannerView(
                            viewModel = viewModel,
                            cameraPermissionState = cameraPermissionState,
                            bottomPadding = innerPadding.calculateBottomPadding()
                        )
                    } else {
                        PermissionRequestScreen(cameraPermissionState)
                    }
                }
                1 -> HistoryScreen(viewModel = viewModel, bottomPadding = innerPadding.calculateBottomPadding())
                2 -> GenerateQRScreen(bottomPadding = innerPadding.calculateBottomPadding())
            }

            // Bottom sheet for scan results
            if (scanResult != null) {
                ModalBottomSheet(
                    onDismissRequest = {
                        val activity = context.findActivity()
                        if (activity != null) {
                            AdManager.showInterstitialAd(activity) {
                                viewModel.dismissResult()
                            }
                        } else {
                            viewModel.dismissResult()
                        }
                    },
                    sheetState = sheetState,
                    containerColor = if (isSystemInDarkTheme()) Color(0xFF16181D) else Color(0xFFF5F7FA),
                    tonalElevation = 0.dp,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    dragHandle = null
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp)
                    ) {
                        // Custom drag handle
                        Box(
                            modifier = Modifier
                                .width(40.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                                .align(Alignment.CenterHorizontally)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        ScanResultContent(
                            result = scanResult!!,
                            viewModel = viewModel,
                            onDismiss = {
                                val activity = context.findActivity()
                                if (activity != null) {
                                    AdManager.showInterstitialAd(activity) {
                                        viewModel.dismissResult()
                                    }
                                } else {
                                    viewModel.dismissResult()
                                }
                            },
                            context = context
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun ScannerView(
    viewModel: QRScannerViewModel,
    cameraPermissionState: PermissionState,
    bottomPadding: Dp = 0.dp
) {
    val context = LocalContext.current
    val isScanning by viewModel.isScanning.collectAsState()
    val isTorchEnabled by viewModel.isTorchEnabled.collectAsState()

    // Activity Result Launcher for Scan from Gallery
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val image = InputImage.fromFilePath(context, uri)
                val scanner = BarcodeScanning.getClient()
                scanner.process(image)
                    .addOnSuccessListener { barcodes ->
                        if (barcodes.isNotEmpty()) {
                            val rawValue = barcodes[0].rawValue
                            if (rawValue != null) {
                                viewModel.onBarcodeDetected(rawValue)
                                // Vibrate on detection
                                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                                vibrator?.vibrate(200)
                            }
                        } else {
                            Toast.makeText(context, "No QR Code or barcode found in this image", Toast.LENGTH_SHORT).show()
                        }
                    }
                    .addOnFailureListener {
                        Toast.makeText(context, "Failed to scan image", Toast.LENGTH_SHORT).show()
                    }
            } catch (e: Exception) {
                Toast.makeText(context, "Error loading image", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        CameraPreview(
            isTorchEnabled = isTorchEnabled,
            onBarcodeDetected = { barcode ->
                if (isScanning) {
                    viewModel.onBarcodeDetected(barcode)
                    // Vibrate on detection
                    val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? android.os.Vibrator
                    vibrator?.vibrate(200)
                }
            }
        )

        // Scanning overlay with laser sweep
        ScanningOverlay(bottomPadding = bottomPadding)

        // Floating utility overlay bar at the top
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 28.dp, start = 20.dp, end = 20.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black.copy(alpha = 0.5f))
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Live Scanner",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // Torch toggle button
                IconButton(
                    onClick = { viewModel.toggleTorch() },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (isTorchEnabled) Color.White.copy(alpha = 0.25f) else Color.Transparent)
                ) {
                    Icon(
                        painter = painterResource(id = if (isTorchEnabled) R.drawable.flash else R.drawable.flash_off),
                        contentDescription = "Flashlight",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Gallery scan button
                IconButton(
                    onClick = { galleryLauncher.launch("image/*") },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.image),
                        contentDescription = "Import from gallery",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Add Banner Ad above bottom bar
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = bottomPadding + 12.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            AdBanner()
        }
    }
}

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun PermissionRequestScreen(permissionState: PermissionState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.camera),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "Camera Permission Required",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "To scan QR codes and barcodes, this app needs access to your device's camera.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = { permissionState.launchPermissionRequest() },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text("Grant Permission", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun ScanningOverlay(bottomPadding: Dp = 0.dp) {
    val infiniteTransition = rememberInfiniteTransition(label = "laser")

    // Animate laser line from top to bottom
    val laserYOffset by infiniteTransition.animateFloat(
        initialValue = 0.05f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laserPosition"
    )

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        // Semi-transparent background masking
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.5f))
        )

        // Scanning Target Frame
        Box(
            modifier = Modifier
                .size(280.dp)
                .border(
                    width = 2.dp,
                    color = Color.White.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(24.dp)
                )
                .background(Color.Transparent)
        ) {
            // Neon cyan animated laser line
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .align(Alignment.TopCenter)
                    .offset {
                        IntOffset(0, (280.dp.toPx() * laserYOffset).toInt())
                    }
                    .padding(horizontal = 12.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0xFF00E5FF),
                                Color(0xFF00E5FF),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        // Instruction text
        Text(
            text = "Center the code in the frame",
            color = Color.White.copy(alpha = 0.8f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomPadding + 22.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = 0.4f))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

// Extension extension modifier to draw customized neon corners
fun Modifier.drawCorner(isTop: Boolean, isLeft: Boolean, thickness: Dp, color: Color): Modifier = this.drawWithContent {
    drawContent()
    val w = size.width
    val h = size.height
    val t = thickness.toPx()

    // Horizontal line
    val hY = if (isTop) 0f else h - t
    drawRect(
        color = color,
        topLeft = androidx.compose.ui.geometry.Offset(0f, hY),
        size = androidx.compose.ui.geometry.Size(w, t)
    )

    // Vertical line
    val vX = if (isLeft) 0f else w - t
    drawRect(
        color = color,
        topLeft = androidx.compose.ui.geometry.Offset(vX, 0f),
        size = androidx.compose.ui.geometry.Size(t, h)
    )
}

@Composable
fun ScanResultContent(
    result: ScanResult,
    viewModel: QRScannerViewModel,
    onDismiss: () -> Unit,
    context: Context
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, bottom = 32.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 16.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = result.type,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Scanned Result",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        // Security Warn Check for URLs
        if (result.type == "URL") {
            val isSafe = remember(result.text) { viewModel.isUrlSafe(result.text) }
            if (!isSafe) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                        .neumorphicShadow(elevation = 4.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.triangle_alert),
                            contentDescription = "Warning",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Warning: This link is unencrypted (HTTP) or contains suspicious phishing elements. Proceed with caution.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 20.dp)
                .neumorphicShadow(elevation = 4.dp, cornerRadius = 16.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isSystemInDarkTheme()) Color(0xFF1D2026) else Color.White
            ),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(
                text = result.text,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(16.dp),
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        // Action Options
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            // Smart Action buttons based on scanned content types
            when (result.type) {
                "URL" -> {
                    Button(
                        onClick = {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(result.text))
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                Toast.makeText(context, "Invalid website link", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(painter = painterResource(id = R.drawable.earth), contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open Website", fontWeight = FontWeight.Bold)
                    }
                }
                "CONTACT" -> {
                    Button(
                        onClick = { addContact(context, result.text) },
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(painter = painterResource(id = R.drawable.user), contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Add to Contacts", fontWeight = FontWeight.Bold)
                    }
                }
                "EMAIL" -> {
                    Button(
                        onClick = { sendEmail(context, result.text) },
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(painter = painterResource(id = R.drawable.mail), contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Send Email", fontWeight = FontWeight.Bold)
                    }
                }
                "SMS" -> {
                    Button(
                        onClick = { sendSms(context, result.text) },
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(painter = painterResource(id = R.drawable.message_square_text), contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Send SMS", fontWeight = FontWeight.Bold)
                    }
                }
                "CALENDAR" -> {
                    Button(
                        onClick = { addCalendarEvent(context, result.text) },
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(painter = painterResource(id = R.drawable.calendar_days), contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Add to Calendar", fontWeight = FontWeight.Bold)
                    }
                }
                "PHONE" -> {
                    Button(
                        onClick = { dialPhone(context, result.text) },
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(painter = painterResource(id = R.drawable.phone), contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Call Number", fontWeight = FontWeight.Bold)
                    }
                }
                "PRODUCT" -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { searchProduct(context, result.text, useShopping = true) },
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(painter = painterResource(id = R.drawable.barcode), contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Compare Prices", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { searchProduct(context, result.text, useShopping = false) },
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(painter = painterResource(id = R.drawable.search), contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Search Web", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                "WIFI" -> {
                    val ssidMatch = Regex("S:([^;]+)", RegexOption.IGNORE_CASE).find(result.text)
                    val ssid = ssidMatch?.groupValues?.get(1) ?: ""
                    val passMatch = Regex("P:([^;]+)", RegexOption.IGNORE_CASE).find(result.text)
                    val password = passMatch?.groupValues?.get(1) ?: ""
                    val typeMatch = Regex("T:([^;]+)", RegexOption.IGNORE_CASE).find(result.text)
                    val authType = typeMatch?.groupValues?.get(1) ?: "WPA"

                    Button(
                        onClick = { connectToWifi(context, ssid, password, authType) },
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(painter = painterResource(id = R.drawable.wifi), contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Connect to Network", fontWeight = FontWeight.Bold)
                    }

                    if (password.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = ClipData.newPlainText("Wi-Fi Password", password)
                                clipboard.setPrimaryClip(clip)
                                Toast.makeText(context, "Copied password for $ssid", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(painter = painterResource(id = R.drawable.wifi), contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Copy Password")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Copy to clipboard
                OutlinedButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = ClipData.newPlainText("QR Code", result.text)
                        clipboard.setPrimaryClip(clip)
                        Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                ) {
                    Icon(painter = painterResource(id = R.drawable.copy), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy Raw")
                }

                // Close bottom sheet
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                ) {
                    Text("Close")
                }
            }
        }
    }
}

// Helpers for smart actions
private fun connectToWifi(context: Context, ssid: String, preSharedKey: String, securityType: String) {
    try {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val builder = android.net.wifi.WifiNetworkSpecifier.Builder()
                .setSsid(ssid)

            if (preSharedKey.isNotEmpty()) {
                builder.setWpa2Passphrase(preSharedKey)
            }

            val networkRequest = android.net.NetworkRequest.Builder()
                .addTransportType(android.net.NetworkCapabilities.TRANSPORT_WIFI)
                .setNetworkSpecifier(builder.build())
                .build()

            val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
            val networkCallback = object : android.net.ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: android.net.Network) {
                    super.onAvailable(network)
                    connectivityManager.bindProcessToNetwork(network)
                }
            }
            connectivityManager.requestNetwork(networkRequest, networkCallback)
            Toast.makeText(context, "Requesting connection to $ssid...", Toast.LENGTH_SHORT).show()
        } else {
            val wifiConfig = android.net.wifi.WifiConfiguration().apply {
                this.SSID = "\"$ssid\""
                if (preSharedKey.isNotEmpty()) {
                    this.preSharedKey = "\"$preSharedKey\""
                } else {
                    this.allowedKeyManagement.set(android.net.wifi.WifiConfiguration.KeyMgmt.NONE)
                }
            }
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as android.net.wifi.WifiManager
            val netId = wifiManager.addNetwork(wifiConfig)
            wifiManager.disconnect()
            wifiManager.enableNetwork(netId, true)
            wifiManager.reconnect()
            Toast.makeText(context, "Connecting to $ssid...", Toast.LENGTH_SHORT).show()
        }
    } catch (e: Exception) {
        Toast.makeText(context, "Connection trigger failed: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}

private fun parseVCard(vCardText: String): Map<String, String> {
    val map = mutableMapOf<String, String>()
    vCardText.lines().forEach { line ->
        val clean = line.trim()
        when {
            clean.startsWith("FN:", ignoreCase = true) -> map["name"] = clean.substringAfter(":")
            clean.startsWith("TEL:", ignoreCase = true) -> map["phone"] = clean.substringAfter(":")
            clean.startsWith("EMAIL:", ignoreCase = true) -> map["email"] = clean.substringAfter(":")
            clean.startsWith("ORG:", ignoreCase = true) -> map["org"] = clean.substringAfter(":")
        }
    }
    return map
}

private fun addContact(context: Context, vCardText: String) {
    try {
        val parsed = parseVCard(vCardText)
        val intent = Intent(Intent.ACTION_INSERT).apply {
            type = android.provider.ContactsContract.RawContacts.CONTENT_TYPE
            putExtra(android.provider.ContactsContract.Intents.Insert.NAME, parsed["name"] ?: "")
            putExtra(android.provider.ContactsContract.Intents.Insert.PHONE, parsed["phone"] ?: "")
            putExtra(android.provider.ContactsContract.Intents.Insert.EMAIL, parsed["email"] ?: "")
            putExtra(android.provider.ContactsContract.Intents.Insert.COMPANY, parsed["org"] ?: "")
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "Cannot open contacts editor", Toast.LENGTH_SHORT).show()
    }
}

private fun sendEmail(context: Context, emailCode: String) {
    try {
        val intent = if (emailCode.startsWith("MATMSG:", ignoreCase = true)) {
            val to = Regex("TO:([^;]+)", RegexOption.IGNORE_CASE).find(emailCode)?.groupValues?.get(1) ?: ""
            val sub = Regex("SUB:([^;]+)", RegexOption.IGNORE_CASE).find(emailCode)?.groupValues?.get(1) ?: ""
            val body = Regex("BODY:([^;]+)", RegexOption.IGNORE_CASE).find(emailCode)?.groupValues?.get(1) ?: ""
            Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:")
                putExtra(Intent.EXTRA_EMAIL, arrayOf(to))
                putExtra(Intent.EXTRA_SUBJECT, sub)
                putExtra(Intent.EXTRA_TEXT, body)
            }
        } else {
            val email = emailCode.substringAfter("mailto:").substringBefore("?")
            val subject = if (emailCode.contains("subject=")) emailCode.substringAfter("subject=").substringBefore("&") else ""
            val body = if (emailCode.contains("body=")) emailCode.substringAfter("body=").substringBefore("&") else ""
            Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:")
                putExtra(Intent.EXTRA_EMAIL, arrayOf(Uri.decode(email)))
                if (subject.isNotEmpty()) putExtra(Intent.EXTRA_SUBJECT, Uri.decode(subject))
                if (body.isNotEmpty()) putExtra(Intent.EXTRA_TEXT, Uri.decode(body))
            }
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "No email client installed", Toast.LENGTH_SHORT).show()
    }
}

private fun sendSms(context: Context, smsCode: String) {
    try {
        val clean = smsCode.removePrefix("smsto:").removePrefix("SMS:").removePrefix("sms:")
        val parts = clean.split(":", limit = 2)
        val phone = parts.getOrNull(0) ?: ""
        val message = parts.getOrNull(1) ?: ""
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:$phone")
            putExtra("sms_body", message)
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "No messaging client installed", Toast.LENGTH_SHORT).show()
    }
}

private fun addCalendarEvent(context: Context, calCode: String) {
    try {
        var title = ""
        var description = ""
        var location = ""
        var startTime: Long = 0
        var endTime: Long = 0

        val format = java.text.SimpleDateFormat("yyyyMMdd'T'HHmmss", java.util.Locale.US)
        val fallbackFormat = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US)

        for (line in calCode.lines()) {
            val clean = line.trim()
            when {
                clean.startsWith("SUMMARY:", ignoreCase = true) -> title = clean.substringAfter(":")
                clean.startsWith("DESCRIPTION:", ignoreCase = true) -> description = clean.substringAfter(":")
                clean.startsWith("LOCATION:", ignoreCase = true) -> location = clean.substringAfter(":")
                clean.startsWith("DTSTART:", ignoreCase = true) -> {
                    val rawDate = clean.substringAfter(":").removeSuffix("Z")
                    startTime = try { format.parse(rawDate)?.time ?: 0 } catch (e: Exception) {
                        try { fallbackFormat.parse(rawDate)?.time ?: 0 } catch (ex: Exception) { 0 }
                    }
                }
                clean.startsWith("DTEND:", ignoreCase = true) -> {
                    val rawDate = clean.substringAfter(":").removeSuffix("Z")
                    endTime = try { format.parse(rawDate)?.time ?: 0 } catch (e: Exception) {
                        try { fallbackFormat.parse(rawDate)?.time ?: 0 } catch (ex: Exception) { 0 }
                    }
                }
            }
        }

        if (startTime == 0L) startTime = System.currentTimeMillis()
        if (endTime == 0L) endTime = startTime + 60 * 60 * 1000

        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = android.provider.CalendarContract.Events.CONTENT_URI
            putExtra(android.provider.CalendarContract.Events.TITLE, title)
            putExtra(android.provider.CalendarContract.Events.DESCRIPTION, description)
            putExtra(android.provider.CalendarContract.Events.EVENT_LOCATION, location)
            putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, startTime)
            putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME, endTime)
        }
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "Cannot open calendar app", Toast.LENGTH_SHORT).show()
    }
}

private fun dialPhone(context: Context, phoneUri: String) {
    try {
        val phone = phoneUri.removePrefix("tel:")
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "Cannot open phone dialer", Toast.LENGTH_SHORT).show()
    }
}

private fun searchProduct(context: Context, query: String, useShopping: Boolean) {
    try {
        val url = if (useShopping) {
            "https://www.google.com/search?tbm=shop&q=$query"
        } else {
            "https://www.google.com/search?q=$query"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "Browser opening failed", Toast.LENGTH_SHORT).show()
    }
}

fun Context.findActivity(): android.app.Activity? {
    var currentContext = this
    while (currentContext is android.content.ContextWrapper) {
        if (currentContext is android.app.Activity) {
            return currentContext
        }
        currentContext = currentContext.baseContext
    }
    return null
}
