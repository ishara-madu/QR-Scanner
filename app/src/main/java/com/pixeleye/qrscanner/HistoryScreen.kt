package com.pixeleye.qrscanner

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.ui.res.painterResource
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixeleye.qrscanner.data.ScanHistoryEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.pixeleye.qrscanner.ui.theme.*
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    viewModel: QRScannerViewModel,
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 0.dp
) {
    val context = LocalContext.current
    val historyList by viewModel.historyList.collectAsState()
    
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilterTab by remember { mutableStateOf(0) } // 0: All, 1: Favorites
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }

    // Filter items based on search and tab selection
    val filteredList = remember(historyList, searchQuery, selectedFilterTab) {
        historyList.filter { item ->
            val matchesSearch = item.title.contains(searchQuery, ignoreCase = true) ||
                    item.content.contains(searchQuery, ignoreCase = true)
            val matchesTab = selectedFilterTab == 0 || item.isFavorite
            matchesSearch && matchesTab
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Text(
                        "Scan History",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    ) 
                },
                actions = {
                    if (filteredList.isNotEmpty()) {
                        IconButton(onClick = { showDeleteConfirmDialog = true }) {
                            Icon(
                                painter = painterResource(id = R.drawable.delete_all),
                                contentDescription = "Clear History",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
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
                .padding(horizontal = 16.dp)
        ) {
            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search scanned items...") },
                leadingIcon = { Icon(painter = painterResource(id = R.drawable.search), contentDescription = null, modifier = Modifier.size(20.dp)) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                painter = painterResource(id = R.drawable.x__1_),
                                contentDescription = "Clear Search",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                )
            )

            // Tabs for Filtering (All vs Favorites)
            TabRow(
                selectedTabIndex = selectedFilterTab,
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(bottom = 16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            ) {
                Tab(
                    selected = selectedFilterTab == 0,
                    onClick = { selectedFilterTab = 0 },
                    text = { Text("All Scans", fontWeight = FontWeight.SemiBold) }
                )
                Tab(
                    selected = selectedFilterTab == 1,
                    onClick = { selectedFilterTab = 1 },
                    text = { 
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                painter = painterResource(id = if (selectedFilterTab == 1) R.drawable.star_filled else R.drawable.star),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Favorites", fontWeight = FontWeight.SemiBold)
                        }
                    }
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (filteredList.isEmpty()) {
                    EmptyHistoryState(
                        isFilterFavorites = selectedFilterTab == 1,
                        isSearch = searchQuery.isNotEmpty()
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(
                            items = filteredList,
                            key = { it.id }
                        ) { item ->
                            HistoryCard(
                                item = item,
                                onFavoriteToggle = { viewModel.toggleFavorite(item) },
                                onDelete = { viewModel.deleteScan(item) },
                                context = context
                            )
                        }
                    }
                }
            }

            // Persisted Ad Banner at the bottom of History Screen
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

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text("Clear History") },
            text = { Text("Are you sure you want to delete all entries from your scan history? This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val activity = context.findActivity()
                        if (activity != null) {
                            AdManager.showInterstitialAd(activity) {
                                viewModel.clearAllHistory()
                            }
                        } else {
                            viewModel.clearAllHistory()
                        }
                        showDeleteConfirmDialog = false
                    }
                ) {
                    Text("Clear All", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun HistoryCard(
    item: ScanHistoryEntity,
    onFavoriteToggle: () -> Unit,
    onDelete: () -> Unit,
    context: Context
) {
    val dateFormat = remember { SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault()) }
    val formattedDate = remember(item.timestamp) { dateFormat.format(Date(item.timestamp)) }
    
    // Choose icon based on type
    val iconRes = when (item.type) {
        "URL" -> R.drawable.earth
        "WIFI" -> R.drawable.wifi
        "CONTACT" -> R.drawable.user
        "EMAIL" -> R.drawable.mail
        "PHONE" -> R.drawable.phone
        "PRODUCT" -> R.drawable.barcode
        else -> R.drawable.file
    }

    val iconContainerColor = when (item.type) {
        "URL" -> Color(0xFF3B82F6).copy(alpha = 0.15f)
        "WIFI" -> Color(0xFF10B981).copy(alpha = 0.15f)
        "CONTACT" -> Color(0xFFEC4899).copy(alpha = 0.15f)
        "EMAIL" -> Color(0xFFF59E0B).copy(alpha = 0.15f)
        "PHONE" -> Color(0xFF8B5CF6).copy(alpha = 0.15f)
        "PRODUCT" -> Color(0xFF6366F1).copy(alpha = 0.15f)
        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
    }

    val iconColor = when (item.type) {
        "URL" -> Color(0xFF3B82F6)
        "WIFI" -> Color(0xFF10B981)
        "CONTACT" -> Color(0xFFEC4899)
        "EMAIL" -> Color(0xFFF59E0B)
        "PHONE" -> Color(0xFF8B5CF6)
        "PRODUCT" -> Color(0xFF6366F1)
        else -> MaterialTheme.colorScheme.primary
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .neumorphicShadow(elevation = 4.dp, cornerRadius = 24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSystemInDarkTheme()) Color(0xFF1D2026) else Color.White
        ),
        shape = RoundedCornerShape(24.dp),
        border = CardBorder(item.isFavorite)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Type Icon
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(iconContainerColor)
                ) {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = item.type,
                        tint = iconColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Title and Date
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }

                // Star Toggle
                IconButton(onClick = onFavoriteToggle) {
                    if (item.isFavorite) {
                        Icon(
                            painter = painterResource(id = R.drawable.star_filled),
                            contentDescription = "Favorite",
                            tint = Color(0xFFFFB300)
                        )
                    } else {
                        Icon(
                            painter = painterResource(id = R.drawable.star),
                            contentDescription = "Favorite",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Raw Text Content
            Text(
                text = item.content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f))
                    .padding(8.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Action Row
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Delete
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.trash),
                        contentDescription = "Delete",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                        modifier = Modifier.size(20.dp)
                    )
                }
                
                Spacer(modifier = Modifier.width(8.dp))

                // Copy
                TextButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = ClipData.newPlainText("QR Code", item.content)
                        clipboard.setPrimaryClip(clip)
                        Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.height(36.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.copy),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Copy", fontSize = 13.sp)
                }

                if (item.type == "URL") {
                    Spacer(modifier = Modifier.width(8.dp))
                    // Open URL
                    Button(
                        onClick = {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(item.content))
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                Toast.makeText(context, "Invalid URL link", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.height(36.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.external_link),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Open", fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun CardBorder(isFavorite: Boolean) = if (isFavorite) {
    androidx.compose.foundation.BorderStroke(
        width = 1.dp,
        color = Color(0xFFFFB300).copy(alpha = 0.5f)
    )
} else {
    null
}

@Composable
fun EmptyHistoryState(
    isFilterFavorites: Boolean,
    isSearch: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        val titleText = when {
            isSearch -> "No Results Found"
            isFilterFavorites -> "No Favorite Scans"
            else -> "Your History is Empty"
        }
        
        val descriptionText = when {
            isSearch -> "We couldn't find matches for your search. Try different terms."
            isFilterFavorites -> "Tap the star icon on any scan entry to add it to your favorites."
            else -> "Scanned barcodes and QR codes will appear here."
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
        ) {
            if (isSearch) {
                Icon(
                    painter = painterResource(id = R.drawable.search),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp)
                )
            } else if (isFilterFavorites) {
                Icon(
                    painter = painterResource(id = R.drawable.star),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp)
                )
            } else {
                Icon(
                    painter = painterResource(id = R.drawable.empty_history),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = titleText,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = descriptionText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
    }
}
