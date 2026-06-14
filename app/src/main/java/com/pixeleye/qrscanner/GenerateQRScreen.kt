package com.pixeleye.qrscanner

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.pixeleye.qrscanner.ui.theme.*
enum class QRColor(val label: String, val composeColor: Color, val androidColor: Int) {
    BLACK("Black", Color(0xFF000000), AndroidColor.BLACK),
    BLUE("Blue", Color(0xFF1E88E5), AndroidColor.rgb(30, 136, 229)),
    PURPLE("Purple", Color(0xFF8E24AA), AndroidColor.rgb(142, 36, 170)),
    GREEN("Green", Color(0xFF43A047), AndroidColor.rgb(67, 160, 71)),
    RED("Red", Color(0xFFE53935), AndroidColor.rgb(229, 57, 53)),
    ORANGE("Orange", Color(0xFFF57C00), AndroidColor.rgb(245, 124, 0))
}

enum class QRType(val label: String) {
    TEXT("Text / Link"),
    WIFI("Wi-Fi"),
    CONTACT("Contact"),
    EMAIL("Email"),
    SMS("SMS"),
    CALENDAR("Calendar")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenerateQRScreen(
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 0.dp
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    var qrType by remember { mutableStateOf(QRType.TEXT) }
    var textInput by remember { mutableStateOf("") }
    
    // Wi-Fi inputs
    var wifiSsid by remember { mutableStateOf("") }
    var wifiPassword by remember { mutableStateOf("") }
    var wifiSecurity by remember { mutableStateOf("WPA") }
    var passwordVisible by remember { mutableStateOf(false) }

    // Contact/vCard inputs
    var contactName by remember { mutableStateOf("") }
    var contactPhone by remember { mutableStateOf("") }
    var contactEmail by remember { mutableStateOf("") }
    var contactOrg by remember { mutableStateOf("") }

    // Email inputs
    var emailTo by remember { mutableStateOf("") }
    var emailSubject by remember { mutableStateOf("") }
    var emailBody by remember { mutableStateOf("") }

    // SMS inputs
    var smsPhone by remember { mutableStateOf("") }
    var smsMessage by remember { mutableStateOf("") }

    // Calendar inputs
    var calTitle by remember { mutableStateOf("") }
    var calLocation by remember { mutableStateOf("") }
    var calDesc by remember { mutableStateOf("") }
    
    // M3 DatePicker State variables
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }

    val startDateState = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())
    val endDateState = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis() + 60 * 60 * 1000)

    val displayFormatter = remember { java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault()) }
    val displayStartDate = remember(startDateState.selectedDateMillis) {
        startDateState.selectedDateMillis?.let { displayFormatter.format(java.util.Date(it)) } ?: ""
    }
    val displayEndDate = remember(endDateState.selectedDateMillis) {
        endDateState.selectedDateMillis?.let { displayFormatter.format(java.util.Date(it)) } ?: ""
    }

    var selectedColor by remember { mutableStateOf(QRColor.BLACK) }
    var generatedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    
    var logoUri by remember { mutableStateOf<Uri?>(null) }
    val logoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        logoUri = uri
    }
    val logoThumbnail = remember(logoUri) {
        logoUri?.let { uri -> loadBitmapFromUri(context, uri) }
    }

    var isLogoOverlayUnlocked by remember { mutableStateOf(false) }
    var showRewardedAdUnlockDialog by remember { mutableStateOf(false) }

    // Combine inputs to get final QR raw content
    val qrContent = remember(
        qrType, textInput, wifiSsid, wifiPassword, wifiSecurity,
        contactName, contactPhone, contactEmail, contactOrg,
        emailTo, emailSubject, emailBody,
        smsPhone, smsMessage,
        calTitle, calLocation, calDesc, startDateState.selectedDateMillis, endDateState.selectedDateMillis
    ) {
        when (qrType) {
            QRType.TEXT -> textInput
            QRType.WIFI -> {
                if (wifiSsid.isNotEmpty()) {
                    "WIFI:S:$wifiSsid;T:$wifiSecurity;P:$wifiPassword;;"
                } else {
                    ""
                }
            }
            QRType.CONTACT -> {
                if (contactName.isNotEmpty()) {
                    "BEGIN:VCARD\nVERSION:3.0\nFN:$contactName\nTEL:$contactPhone\nEMAIL:$contactEmail\nORG:$contactOrg\nEND:VCARD"
                } else {
                    ""
                }
            }
            QRType.EMAIL -> {
                if (emailTo.isNotEmpty()) {
                    "MATMSG:TO:$emailTo;SUB:$emailSubject;BODY:$emailBody;;"
                } else {
                    ""
                }
            }
            QRType.SMS -> {
                if (smsPhone.isNotEmpty()) {
                    "SMSTO:$smsPhone:$smsMessage"
                } else {
                    ""
                }
            }
            QRType.CALENDAR -> {
                if (calTitle.isNotEmpty()) {
                    val sdf = java.text.SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", java.util.Locale.US).apply {
                        timeZone = java.util.TimeZone.getTimeZone("UTC")
                    }
                    val startStr = startDateState.selectedDateMillis?.let { sdf.format(java.util.Date(it)) } ?: ""
                    val endStr = endDateState.selectedDateMillis?.let { sdf.format(java.util.Date(it)) } ?: ""
                    "BEGIN:VEVENT\nSUMMARY:$calTitle\nLOCATION:$calLocation\nDESCRIPTION:$calDesc\nDTSTART:$startStr\nDTEND:$endStr\nEND:VEVENT"
                } else {
                    ""
                }
            }
        }
    }

    // Automatically regenerate QR code when input, color, or logo changes
    LaunchedEffect(qrContent, selectedColor, logoUri) {
        if (qrContent.isNotEmpty()) {
            delay(300) // Debounce fast typing
            val bitmap = withContext(Dispatchers.Default) {
                val baseQr = generateQRCode(
                    content = qrContent,
                    size = 512,
                    color = selectedColor.androidColor,
                    errorCorrectionHigh = logoUri != null
                )
                if (baseQr != null && logoUri != null) {
                    val logoBitmap = loadBitmapFromUri(context, logoUri!!)
                    if (logoBitmap != null) {
                        addLogoToQRCode(baseQr, logoBitmap)
                    } else {
                        baseQr
                    }
                } else {
                    baseQr
                }
            }
            generatedBitmap = bitmap
        } else {
            generatedBitmap = null
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Create QR Code", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize()
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(bottom = bottomPadding)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .verticalScroll(scrollState),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            val isDark = isSystemInDarkTheme()
            val activeTabColor = if (isDark) Color(0xFF4FC3F7) else Color(0xFF1A73E8)
            val inactiveTabColor = if (isDark) Color(0xFF7C8491) else Color(0xFF8E9AA6)

            // Scrollable Tab Row for QR Type
            ScrollableTabRow(
                selectedTabIndex = qrType.ordinal,
                containerColor = Color.Transparent,
                edgePadding = 0.dp,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[qrType.ordinal]),
                        color = activeTabColor
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp)
                    .glassmorphismBackground(cornerRadius = 16.dp)
            ) {
                QRType.values().forEach { type ->
                    val selected = qrType == type
                    Tab(
                        selected = selected,
                        onClick = { qrType = type },
                        selectedContentColor = activeTabColor,
                        unselectedContentColor = inactiveTabColor,
                        text = { 
                            Text(
                                type.label, 
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                            ) 
                        }
                    )
                }
            }

            // Input Fields Card
            Card(
                modifier = Modifier.fillMaxWidth().neumorphicShadow(elevation = 6.dp, cornerRadius = 24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSystemInDarkTheme()) Color(0xFF1D2026) else Color.White
                ),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    when (qrType) {
                        QRType.TEXT -> {
                            OutlinedTextField(
                                value = textInput,
                                onValueChange = { textInput = it },
                                label = { Text("Enter Text or URL") },
                                placeholder = { Text("https://example.com") },
                                modifier = Modifier.fillMaxWidth(),
                                maxLines = 4,
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                        QRType.WIFI -> {
                            OutlinedTextField(
                                value = wifiSsid,
                                onValueChange = { wifiSsid = it },
                                label = { Text("Network SSID (Name)") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = wifiPassword,
                                onValueChange = { wifiPassword = it },
                                label = { Text("Password") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                        Icon(
                                            painter = painterResource(id = if (passwordVisible) R.drawable.eye else R.drawable.eye_closed__1_),
                                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(12.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            
                            // Security choice chips
                            Text(
                                "Security Type",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("WPA", "WEP", "nopass").forEach { security ->
                                    val isSelected = wifiSecurity == security
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { wifiSecurity = security },
                                        label = { 
                                            Text(
                                                when(security) {
                                                    "nopass" -> "None"
                                                    else -> security
                                                }
                                            )
                                        }
                                    )
                                }
                            }
                        }
                        QRType.CONTACT -> {
                            OutlinedTextField(
                                value = contactName,
                                onValueChange = { contactName = it },
                                label = { Text("Full Name") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = contactPhone,
                                onValueChange = { contactPhone = it },
                                label = { Text("Phone Number") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = contactEmail,
                                onValueChange = { contactEmail = it },
                                label = { Text("Email Address") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = contactOrg,
                                onValueChange = { contactOrg = it },
                                label = { Text("Organization / Company") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                        QRType.EMAIL -> {
                            OutlinedTextField(
                                value = emailTo,
                                onValueChange = { emailTo = it },
                                label = { Text("To Email") },
                                placeholder = { Text("test@example.com") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = emailSubject,
                                onValueChange = { emailSubject = it },
                                label = { Text("Subject") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = emailBody,
                                onValueChange = { emailBody = it },
                                label = { Text("Message Body") },
                                modifier = Modifier.fillMaxWidth(),
                                maxLines = 4,
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                        QRType.SMS -> {
                            OutlinedTextField(
                                value = smsPhone,
                                onValueChange = { smsPhone = it },
                                label = { Text("Recipient Phone Number") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = smsMessage,
                                onValueChange = { smsMessage = it },
                                label = { Text("SMS Text Message") },
                                modifier = Modifier.fillMaxWidth(),
                                maxLines = 4,
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                        QRType.CALENDAR -> {
                            OutlinedTextField(
                                value = calTitle,
                                onValueChange = { calTitle = it },
                                label = { Text("Event Title") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = calLocation,
                                onValueChange = { calLocation = it },
                                label = { Text("Event Location") },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = calDesc,
                                onValueChange = { calDesc = it },
                                label = { Text("Event Description") },
                                modifier = Modifier.fillMaxWidth(),
                                maxLines = 3,
                                shape = RoundedCornerShape(12.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            
                            // Start Date Picker (Clickable field)
                            OutlinedTextField(
                                value = displayStartDate,
                                onValueChange = {},
                                label = { Text("Start Date") },
                                readOnly = true,
                                trailingIcon = {
                                    IconButton(onClick = { showStartDatePicker = true }) {
                                        Icon(painter = painterResource(id = R.drawable.calendar_days), contentDescription = "Select Start Date", modifier = Modifier.size(20.dp))
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showStartDatePicker = true },
                                shape = RoundedCornerShape(12.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            
                            // End Date Picker (Clickable field)
                            OutlinedTextField(
                                value = displayEndDate,
                                onValueChange = {},
                                label = { Text("End Date") },
                                readOnly = true,
                                trailingIcon = {
                                    IconButton(onClick = { showEndDatePicker = true }) {
                                        Icon(painter = painterResource(id = R.drawable.calendar_days), contentDescription = "Select End Date", modifier = Modifier.size(20.dp))
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showEndDatePicker = true },
                                shape = RoundedCornerShape(12.dp)
                            )

                            // M3 DatePickerDialog Composables
                            if (showStartDatePicker) {
                                DatePickerDialog(
                                    onDismissRequest = { showStartDatePicker = false },
                                    confirmButton = {
                                        TextButton(onClick = { showStartDatePicker = false }) {
                                            Text("OK")
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { showStartDatePicker = false }) {
                                            Text("Cancel")
                                        }
                                    }
                                ) {
                                    DatePicker(state = startDateState)
                                }
                            }

                            if (showEndDatePicker) {
                                DatePickerDialog(
                                    onDismissRequest = { showEndDatePicker = false },
                                    confirmButton = {
                                        TextButton(onClick = { showEndDatePicker = false }) {
                                            Text("OK")
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { showEndDatePicker = false }) {
                                            Text("Cancel")
                                        }
                                    }
                                ) {
                                    DatePicker(state = endDateState)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Bento Grid Row for Color & Logo
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Color Customizer Card (Left Bento Box)
                Card(
                    modifier = Modifier.weight(1f).neumorphicShadow(elevation = 6.dp, cornerRadius = 24.dp),
                    colors = CardDefaults.cardColors(containerColor = if (isSystemInDarkTheme()) Color(0xFF1D2026) else Color.White),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Color",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                QRColor.values().take(3).forEach { color ->
                                    val isSelected = selectedColor == color
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(color.composeColor)
                                            .border(
                                                width = if (isSelected) 2.dp else 0.dp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                shape = CircleShape
                                            )
                                            .clickable { selectedColor = color }
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.check),
                                                contentDescription = "Selected",
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                QRColor.values().drop(3).forEach { color ->
                                    val isSelected = selectedColor == color
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(color.composeColor)
                                            .border(
                                                width = if (isSelected) 2.dp else 0.dp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                shape = CircleShape
                                            )
                                            .clickable { selectedColor = color }
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.check),
                                                contentDescription = "Selected",
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Logo Overlay Card (Right Bento Box)
                Card(
                    modifier = Modifier.weight(1f).neumorphicShadow(elevation = 6.dp, cornerRadius = 24.dp),
                    colors = CardDefaults.cardColors(containerColor = if (isSystemInDarkTheme()) Color(0xFF1D2026) else Color.White),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Logo",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        if (logoThumbnail != null) {
                            Image(
                                bitmap = logoThumbnail.asImageBitmap(),
                                contentDescription = "Selected logo",
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { logoUri = null },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.height(32.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Text("Remove", fontSize = 12.sp)
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    if (isLogoOverlayUnlocked) {
                                        logoPickerLauncher.launch("image/*")
                                    } else {
                                        showRewardedAdUnlockDialog = true
                                    }
                                },
                                modifier = Modifier.size(46.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), CircleShape)
                            ) {
                                 Icon(painter = painterResource(id = R.drawable.image_plus), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Add Icon", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Generated QR Display Frame
            Card(
                modifier = Modifier
                    .size(260.dp)
                    .neumorphicShadow(elevation = 8.dp, cornerRadius = 24.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(24.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    if (generatedBitmap != null) {
                        Image(
                            bitmap = generatedBitmap!!.asImageBitmap(),
                            contentDescription = "Generated QR Code",
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp)
                        )
                    } else {
                        // QR Placeholder UI
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.qr_code),
                                contentDescription = null,
                                tint = Color.LightGray,
                                modifier = Modifier.size(100.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "Enter inputs above to generate QR Code",
                                color = Color.Gray,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Action Buttons
            AnimatedVisibility(
                visible = generatedBitmap != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 80.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Save to Gallery
                    OutlinedButton(
                        onClick = {
                            generatedBitmap?.let { bitmap ->
                                val success = saveBitmapToGallery(context, bitmap)
                                if (success) {
                                    Toast.makeText(context, "Saved to Gallery", Toast.LENGTH_SHORT).show()
                                    val activity = context.findActivity()
                                    if (activity != null) {
                                        AdManager.showInterstitialAd(activity) {}
                                    }
                                } else {
                                    Toast.makeText(context, "Failed to save QR", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(painter = painterResource(id = R.drawable.download), contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Code")
                    }

                    // Share
                    Button(
                        onClick = {
                            generatedBitmap?.let { bitmap ->
                                shareBitmap(context, bitmap)
                                val activity = context.findActivity()
                                if (activity != null) {
                                    AdManager.showInterstitialAd(activity) {}
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(painter = painterResource(id = R.drawable.share), contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share Code")
                    }
                }
            }
            }
            
            // Persistent Ad Banner at the bottom of Create QR Screen
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                AdBanner()
            }
        }
    }

    if (showRewardedAdUnlockDialog) {
        AlertDialog(
            onDismissRequest = { showRewardedAdUnlockDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(id = R.drawable.gem),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Unlock Custom Logos")
                }
            },
            text = {
                Text("Place your custom brand image, icon, or logo inside the center of your generated QR Code! Watch a quick video to unlock this premium customization feature.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRewardedAdUnlockDialog = false
                        val activity = context.findActivity()
                        if (activity != null) {
                            AdManager.showRewardedAd(
                                activity = activity,
                                onRewardGranted = {
                                    isLogoOverlayUnlocked = true
                                    logoPickerLauncher.launch("image/*")
                                },
                                onAdClosed = {}
                            )
                        } else {
                            isLogoOverlayUnlocked = true
                            logoPickerLauncher.launch("image/*")
                        }
                    }
                ) {
                    Icon(painter = painterResource(id = R.drawable.play), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Watch Ad & Unlock")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRewardedAdUnlockDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// ZXing generation function
private fun generateQRCode(content: String, size: Int, color: Int, errorCorrectionHigh: Boolean): Bitmap? {
    if (content.isEmpty()) return null
    return try {
        val writer = QRCodeWriter()
        val hints = HashMap<com.google.zxing.EncodeHintType, Any>()
        if (errorCorrectionHigh) {
            hints[com.google.zxing.EncodeHintType.ERROR_CORRECTION] = com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.H
        } else {
            hints[com.google.zxing.EncodeHintType.ERROR_CORRECTION] = com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.M
        }
        val bitMatrix = writer.encode(content, BarcodeFormat.QR_CODE, size, size, hints)
        val width = bitMatrix.width
        val height = bitMatrix.height
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        for (x in 0 until width) {
            for (y in 0 until height) {
                bitmap.setPixel(x, y, if (bitMatrix.get(x, y)) color else AndroidColor.WHITE)
            }
        }
        bitmap
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}

// Share QR bitmap helper using FileProvider
private fun shareBitmap(context: Context, bitmap: Bitmap) {
    try {
        val cachePath = File(context.cacheDir, "images")
        cachePath.mkdirs()
        val imagePath = File(cachePath, "image.png")
        val stream = FileOutputStream(imagePath)
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        stream.close()

        val contentUri = FileProvider.getUriForFile(
            context,
            "com.pixeleye.qrscanner.fileprovider",
            imagePath
        )

        if (contentUri != null) {
            val shareIntent = Intent().apply {
                action = Intent.ACTION_SEND
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                putExtra(Intent.EXTRA_STREAM, contentUri)
                type = "image/png"
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share QR Code"))
        }
    } catch (e: Exception) {
        e.printStackTrace()
        Toast.makeText(context, "Failed to share QR: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}

// Save QR bitmap helper using MediaStore
private fun saveBitmapToGallery(context: Context, bitmap: Bitmap): Boolean {
    val filename = "QR_${System.currentTimeMillis()}.png"
    var fos: OutputStream? = null
    var imageUri: Uri? = null
    val contentResolver = context.contentResolver

    try {
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/QRScanner")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }

        imageUri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
        if (imageUri != null) {
            fos = contentResolver.openOutputStream(imageUri)
            if (fos != null) {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                contentResolver.update(imageUri, contentValues, null, null)
            }
            return true
        }
    } catch (e: Exception) {
        e.printStackTrace()
        if (imageUri != null) {
            contentResolver.delete(imageUri, null, null)
        }
    } finally {
        fos?.close()
    }
    return false
}

// Draw logo on top of QR code bitmap helper
private fun addLogoToQRCode(qrBitmap: Bitmap, logoBitmap: Bitmap): Bitmap {
    val size = qrBitmap.width
    val result = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(result)
    canvas.drawBitmap(qrBitmap, 0f, 0f, null)

    // Calculate maximum logo size (20% of QR code size)
    val scaleFactor = 0.20f
    val logoSize = (size * scaleFactor).toInt()
    val scaledLogo = Bitmap.createScaledBitmap(logoBitmap, logoSize, logoSize, true)

    val left = (size - logoSize) / 2
    val top = (size - logoSize) / 2

    // Draw white card background for the logo so it has contrast
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    paint.color = android.graphics.Color.WHITE
    
    // Add white padding card around the logo (12% padding of logo size)
    val padding = logoSize * 0.12f
    val rect = android.graphics.RectF(
        left - padding,
        top - padding,
        left + logoSize + padding,
        top + logoSize + padding
    )
    canvas.drawRoundRect(rect, padding, padding, paint)

    canvas.drawBitmap(scaledLogo, left.toFloat(), top.toFloat(), null)
    return result
}

// Load bitmap safely from content resolver Uri
private fun loadBitmapFromUri(context: Context, uri: Uri): Bitmap? {
    return try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            android.graphics.BitmapFactory.decodeStream(stream)
        }
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}
