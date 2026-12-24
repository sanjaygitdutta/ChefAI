# Keep Kotlinx Serialization models & generated serializers for Room & Seed JSON
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt

-keep class com.chefai.app.data.model.** { *; }
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.chefai.app.data.model.**$$serializer { *; }
-keepclassmembers class com.chefai.app.data.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.chefai.app.data.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Room entities & generated implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Keep ML Kit Custom Image Labeling & LocalModel classes intact under R8
-keep class com.google.mlkit.common.model.** { *; }
-keep class com.google.mlkit.vision.label.** { *; }
-keep class com.google.mlkit.vision.text.** { *; }
-keep class com.google.mlkit.vision.barcode.** { *; }
