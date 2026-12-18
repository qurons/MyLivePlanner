# R8 rules for the MyLivePlanner Android app (release build).
# Most libraries (kotlinx.serialization, Ktor, Room3, Koin, Firebase, Credential Manager) ship their own
# consumer rules; this file only adds what the app itself needs.

# Keep line numbers for readable crash stack traces; hide the original source file name.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# kotlinx.serialization: keep the generated serializers of the app's @Serializable classes.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class uz.mylive.planner.** {
    static ** Companion;
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class uz.mylive.planner.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class uz.mylive.planner.**$$serializer { *; }

# Ktor: optional JVM-only integrations that are not on Android.
-dontwarn org.slf4j.**
-dontwarn io.ktor.util.debug.**
-dontwarn java.lang.management.**

# Credential Manager: the Play Services provider is found by reflection.
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
