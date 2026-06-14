package com.pixeleye.qrscanner

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pixeleye.qrscanner.data.ScanDatabase
import com.pixeleye.qrscanner.data.ScanHistoryEntity
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Date

data class ScanResult(
    val text: String,
    val isUrl: Boolean,
    val type: String
)

class QRScannerViewModel(application: Application) : AndroidViewModel(application) {
    private val database = ScanDatabase.getDatabase(application)
    private val dao = database.dao

    // History and Favorites flows
    val historyList: StateFlow<List<ScanHistoryEntity>> = dao.getAllScans()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteList: StateFlow<List<ScanHistoryEntity>> = dao.getFavoriteScans()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _scanResult = MutableStateFlow<ScanResult?>(null)
    val scanResult: StateFlow<ScanResult?> = _scanResult.asStateFlow()

    private val _isScanning = MutableStateFlow(true)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    // Navigation Tab state (0 = Scan, 1 = History, 2 = Generate)
    private val _currentTab = MutableStateFlow(0)
    val currentTab: StateFlow<Int> = _currentTab.asStateFlow()

    // Torch (Flashlight) state
    private val _isTorchEnabled = MutableStateFlow(false)
    val isTorchEnabled: StateFlow<Boolean> = _isTorchEnabled.asStateFlow()

    fun setTab(index: Int) {
        _currentTab.value = index
        if (index == 0) {
            _isScanning.value = true
        } else {
            _isScanning.value = false
            _isTorchEnabled.value = false // Turn off torch when leaving scanning screen
        }
    }

    fun toggleTorch() {
        _isTorchEnabled.value = !_isTorchEnabled.value
    }

    fun setTorchEnabled(enabled: Boolean) {
        _isTorchEnabled.value = enabled
    }

    fun onBarcodeDetected(text: String) {
        viewModelScope.launch {
            if (_isScanning.value) {
                _isScanning.value = false
                val type = determineType(text)
                val isUrl = type == "URL"
                _scanResult.value = ScanResult(text, isUrl, type)
                
                // Save to database history
                val title = createDisplayTitle(text, type)
                val entity = ScanHistoryEntity(
                    content = text,
                    type = type,
                    timestamp = Date().time,
                    title = title
                )
                dao.insertScan(entity)
            }
        }
    }

    fun dismissResult() {
        _scanResult.value = null
        _isScanning.value = true
    }

    fun toggleFavorite(entity: ScanHistoryEntity) {
        viewModelScope.launch {
            dao.updateFavoriteStatus(entity.id, !entity.isFavorite)
        }
    }

    fun deleteScan(entity: ScanHistoryEntity) {
        viewModelScope.launch {
            dao.deleteScan(entity)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            dao.clearHistory()
        }
    }

    private fun determineType(text: String): String {
        return when {
            text.startsWith("http://", ignoreCase = true) || 
            text.startsWith("https://", ignoreCase = true) ||
            text.startsWith("www.", ignoreCase = true) -> "URL"
            text.startsWith("WIFI:", ignoreCase = true) -> "WIFI"
            text.startsWith("BEGIN:VCARD", ignoreCase = true) -> "CONTACT"
            text.startsWith("BEGIN:VEVENT", ignoreCase = true) || text.startsWith("BEGIN:VCALENDAR", ignoreCase = true) -> "CALENDAR"
            text.startsWith("mailto:", ignoreCase = true) || text.startsWith("MATMSG:", ignoreCase = true) -> "EMAIL"
            text.startsWith("tel:", ignoreCase = true) -> "PHONE"
            text.startsWith("smsto:", ignoreCase = true) || text.startsWith("sms:", ignoreCase = true) -> "SMS"
            text.matches(Regex("^[0-9]{8,14}$")) -> "PRODUCT"
            else -> "TEXT"
        }
    }

    private fun createDisplayTitle(text: String, type: String): String {
        return when (type) {
            "URL" -> {
                val clean = text.removePrefix("https://").removePrefix("http://").removePrefix("www.")
                if (clean.length > 30) clean.take(27) + "..." else clean
            }
            "WIFI" -> {
                val ssidMatch = Regex("S:([^;]+)", RegexOption.IGNORE_CASE).find(text)
                val ssid = ssidMatch?.groupValues?.get(1) ?: "Unknown Wi-Fi"
                "Wi-Fi: $ssid"
            }
            "CONTACT" -> {
                val nameMatch = Regex("FN:([^\\n\\r;]+)", RegexOption.IGNORE_CASE).find(text)
                val name = nameMatch?.groupValues?.get(1) ?: "Contact Card"
                "Contact: $name"
            }
            "CALENDAR" -> {
                val summaryMatch = Regex("SUMMARY:([^\\n\\r]+)", RegexOption.IGNORE_CASE).find(text)
                val summary = summaryMatch?.groupValues?.get(1) ?: "Calendar Event"
                "Event: $summary"
            }
            "EMAIL" -> {
                val email = if (text.startsWith("MATMSG:", ignoreCase = true)) {
                    Regex("TO:([^;]+)", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1) ?: ""
                } else {
                    text.substringAfter("mailto:").substringBefore("?")
                }
                "Email: $email"
            }
            "SMS" -> {
                val clean = text.removePrefix("smsto:").removePrefix("SMS:").removePrefix("sms:")
                val phone = clean.substringBefore(":")
                "SMS to: $phone"
            }
            "PHONE" -> "Phone: " + text.removePrefix("tel:")
            "PRODUCT" -> "Barcode: $text"
            else -> if (text.length > 25) text.take(22) + "..." else text
        }
    }

    fun isUrlSafe(url: String): Boolean {
        val cleanUrl = url.lowercase().trim()
        if (cleanUrl.startsWith("http://")) return false // Unencrypted connections are deemed unsafe
        
        val uri = try { android.net.Uri.parse(url) } catch(e: Exception) { null }
        val host = uri?.host ?: ""
        
        // Host is direct IP address
        if (host.matches(Regex("^[0-9]{1,3}\\.[0-9]{1,3}\\.[0-9]{1,3}\\.[0-9]{1,3}$"))) {
            return false
        }
        
        // Phishing keywords
        val suspiciousKeywords = listOf(
            "login-", "secure-", "update-", "verify-", "signin-", "account-",
            "g00gle", "paypa1", "netf1ix"
        )
        for (kw in suspiciousKeywords) {
            if (host.contains(kw)) return false
        }
        
        // Phishing TLDs
        val riskyTlds = listOf(".xyz", ".top", ".club", ".country", ".gdn", ".work", ".bid")
        for (tld in riskyTlds) {
            if (host.endsWith(tld)) return false
        }
        
        return true
    }
}
