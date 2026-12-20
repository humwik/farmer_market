# Retrofit interfaces and Gson DTO fields are accessed reflectively.
-keepattributes Signature, *Annotation*
-keep,allowobfuscation interface ru.mirea.farmermarket.android.net.FarmerMarketApi
-keep class ru.mirea.farmermarket.android.model.** { *; }

# OkHttp / Retrofit / Gson
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
-dontwarn com.google.gson.**
