# Gson reads these by reflection.
-keep class com.ebos.dashboard.network.dto.** { *; }
-keepattributes Signature, *Annotation*
# Retrofit
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keep,allowobfuscation interface com.ebos.dashboard.network.MobileApi
-dontwarn javax.annotation.**
# SQLCipher
-keep class net.zetetic.database.** { *; }
-keep class net.sqlcipher.** { *; }
