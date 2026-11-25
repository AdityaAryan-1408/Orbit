# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.SerializationKt
-keep,includedescriptorclasses class com.orbit.app.**$$serializer { *; }
-keepclassmembers class com.orbit.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.orbit.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room & Hilt
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**
-dontwarn java.lang.invoke.StringConcatFactory
