# kotlinx.serialization: keep generated serializers for type-safe navigation routes.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers @kotlinx.serialization.Serializable class com.dalmeda.store.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class com.dalmeda.store.** {
    kotlinx.serialization.KSerializer serializer(...);
}
