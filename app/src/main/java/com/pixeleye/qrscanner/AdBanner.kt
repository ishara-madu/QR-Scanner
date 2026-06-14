package com.pixeleye.qrscanner

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView

@Composable
fun AdBanner(modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { context ->
            AdView(context).apply {
                // Determine display width to calculate adaptive size
                val displayMetrics = context.resources.displayMetrics
                val widthPixels = displayMetrics.widthPixels
                val density = displayMetrics.density
                val adWidth = (widthPixels / density).toInt()

                // Request Orientation-Anchored Adaptive Banner size
                setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, adWidth))
                
                // Use dynamic configuration from BuildConfig
                adUnitId = BuildConfig.AD_BANNER_UNIT_ID
                
                // OPTIMIZATION: Post the loadAd task to the next loop iteration of the main thread.
                // This prevents initial frame drops or ANRs during Composable transitions.
                post {
                    loadAd(AdRequest.Builder().build())
                }
            }
        }
    )
}
