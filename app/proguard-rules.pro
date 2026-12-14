# Platitalk R8 / ProGuard optimization rules

# Keep Room entities, DAOs and generated implementations
-keep class com.platitalk.app.data.local.** { *; }
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Keep Hilt & WorkManager workers
-keep class com.platitalk.app.workers.** { *; }
-keep class com.platitalk.app.notifications.** { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep enum values used in Room type converters
-keepclassmembers enum com.platitalk.app.domain.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Kotlin Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**

# Haze / Compose RenderEffect
-dontwarn dev.chrisbanes.haze.**
