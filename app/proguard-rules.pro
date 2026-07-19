# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class **$$serializer { *; }
-keepclassmembers class com.mustafasaricay.campaigntrack.** {
    *** Companion;
}
-keepclasseswithmembers class com.mustafasaricay.campaigntrack.** {
    kotlinx.serialization.KSerializer serializer(...);
}
