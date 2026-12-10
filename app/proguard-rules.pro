# MadaImmo Release ProGuard / R8 Rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Kotlinx Serialization DTOs & Serializers
-keepattributes *Annotation*
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.example.data.remote.**$$serializer { *; }
-keepclassmembers class com.example.data.remote.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.data.remote.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class com.example.data.remote.** { *; }
-keep @kotlinx.serialization.Serializable class com.example.ui.navigation.** { *; }

# Room entities, DAOs & TypeConverters
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class com.example.data.model.** { *; }
-keep @androidx.room.Dao interface com.example.data.local.** { *; }

# Ktor Client & OkHttp
-dontwarn io.ktor.**
-dontwarn org.slf4j.**
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class io.ktor.** { *; }

# Coil & OSMDroid
-dontwarn coil.**
-dontwarn org.osmdroid.**
-keep class org.osmdroid.** { *; }
