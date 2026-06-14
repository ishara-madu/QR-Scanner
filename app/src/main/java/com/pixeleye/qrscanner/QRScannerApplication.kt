package com.pixeleye.qrscanner

import android.app.Application
import com.google.android.gms.ads.MobileAds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class QRScannerApplication : Application() {
    
    lateinit var appOpenAdManager: AppOpenAdManager

    override fun onCreate() {
        super.onCreate()
        
        // Setup App Open Ads manager
        appOpenAdManager = AppOpenAdManager(this)
        
        // Offload AdMob initialization and preloading to background thread to prevent startup ANR
        CoroutineScope(Dispatchers.Default).launch {
            MobileAds.initialize(this@QRScannerApplication) {
                CoroutineScope(Dispatchers.Main).launch {
                    AdManager.loadInterstitialAd(this@QRScannerApplication)
                    AdManager.loadRewardedAd(this@QRScannerApplication)
                    appOpenAdManager.fetchAd()
                }
            }
        }
    }
}
