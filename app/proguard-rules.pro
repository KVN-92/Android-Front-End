# Preserve readable stack traces in release crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room database entities, DAOs, and generated implementations
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep interface com.kvn92.androidfrontend.data.local.dao.** { *; }
-keep class com.kvn92.androidfrontend.data.local.dao.** { *; }
-keep class androidx.room.** { *; }
-dontwarn androidx.room.**

# DataStore & Coroutines
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# OkHttp / Okio optional platform annotations
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Coil image loader components
-keep class coil.** { *; }
-dontwarn coil.**

# Shizuku API, Provider, and Remote UserService (AIDL)
-keep class rikka.shizuku.** { *; }
-dontwarn rikka.shizuku.**
-keep class com.kvn92.androidfrontend.core.shizuku.IEmulatorControlService { *; }
-keep class com.kvn92.androidfrontend.core.shizuku.IEmulatorControlService$** { *; }
-keep class com.kvn92.androidfrontend.core.shizuku.ShizukuEmulatorControlService {
    public <init>(...);
    *;
}

