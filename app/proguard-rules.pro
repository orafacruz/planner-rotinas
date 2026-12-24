# Add project specific ProGuard rules here.

# Keep AndroidX & Keep annotations
-keep @interface androidx.annotation.Keep
-keep @androidx.annotation.Keep class * { *; }
-keepclasseswithmembers class * {
    @androidx.annotation.Keep <fields>;
}
-keepclasseswithmembers class * {
    @androidx.annotation.Keep <methods>;
}

# Jetpack Compose rules (allow R8 code shrinking and tree shaking)
-dontwarn androidx.compose.**

# Room Database rules
-keep class * extends androidx.room.RoomDatabase
-keep class * extends androidx.room.Entity
-keep @androidx.room.Dao class * { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Database class * { *; }
-keepclassmembers class * {
    @androidx.room.* <fields>;
    @androidx.room.* <methods>;
}
-dontwarn androidx.room.paging.**

# Retrofit, OkHttp & Network rules
-keep class retrofit2.** { *; }
-keepclasseswithmembers class * {
    @retrofit2.http.* <methods>;
}
-keep interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn retrofit2.**
-dontwarn okio.**
-dontwarn okhttp3.**
-keep class okhttp3.** { *; }

# Moshi & Gson reflection / serialization rules
-keepclassmembers class * {
    @com.squareup.moshi.* <fields>;
    @com.google.gson.annotations.SerializedName <fields>;
}
-keep @com.squareup.moshi.JsonClass class * { *; }
-keep class com.squareup.moshi.** { *; }
-keep class com.google.gson.** { *; }

# Glance App Widget rules
-keep class androidx.glance.** { *; }

# Keep data models and app packages
-keep class com.example.** { *; }
-keep class com.aistudio.** { *; }

# Kotlin Coroutines
-keepclassmembers class * {
    *** invoke(...);
}
-dontwarn kotlinx.coroutines.**

# Preserve source file line numbers for stack traces
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

