# Add project specific ProGuard rules here.

# R8 Full Mode optimizations - aggressively optimize and repackage class hierarchies
-repackageclasses 'com.pixeleye.qrscanner.optimized'
-allowaccessmodification

# Room Database compression rules (Prevents stripping database structure reflection)
-keepattributes *Annotation*
-keep class * extends androidx.room.RoomDatabase
-keep class androidx.room.RoomDatabase {
    <methods>;
}
-keep class * extends androidx.room.RoomDatabase$Callback
-dontwarn androidx.room.paging.**

# Keep database Entity class safe from obfuscation to maintain exact SQLite schema mappings
-keep class com.pixeleye.qrscanner.data.ScanHistoryEntity { *; }

# Google Mobile Ads compression safety rules
-keep class com.google.android.gms.ads.** { *; }
-dontwarn com.google.android.gms.ads.**
-keep class com.google.android.gms.internal.ads.** { *; }
-dontwarn com.google.android.gms.internal.ads.**

# ML Kit thin barcode scanner safety rules
-keep class com.google.mlkit.vision.barcode.** { *; }
-dontwarn com.google.mlkit.vision.barcode.**

# ZXing compression safety rules
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**

# Standard Jetpack Compose attributes preservation
-keepattributes Signature,InnerClasses,EnclosingMethod
