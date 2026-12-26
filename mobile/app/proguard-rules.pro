# Keep Kotlinx Serialization models & generated serializers for Room, Seed JSON & Vision AI API
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt

-keep class com.chefai.app.data.model.** { *; }
-keep class com.chefai.app.domain.vision.** { *; }
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.chefai.app.data.model.**$$serializer { *; }
-keep,includedescriptorclasses class com.chefai.app.domain.vision.**$$serializer { *; }
-keepclassmembers class com.chefai.app.data.model.** {
    *** Companion;
}
-keepclassmembers class com.chefai.app.domain.vision.** {
    *** Companion;
}
-keepclasseswithmembers class com.chefai.app.data.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class com.chefai.app.domain.vision.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Room entities & generated implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Keep ML Kit OCR & Barcode classes intact under R8
-keep class com.google.mlkit.vision.text.** { *; }
-keep class com.google.mlkit.vision.barcode.** { *; }

# Keep Google Play Billing & AdMob callbacks
-keep class com.android.billingclient.api.** { *; }
-dontwarn com.google.android.gms.ads.**
