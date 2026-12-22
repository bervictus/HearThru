# Preserve source/line metadata for readable crash logs & stack-walking libraries
-keepattributes SourceFile,LineNumberTable

# Keep MediaPipe Tasks Audio classes, AutoValue options, and native JNI bindings
-keep class com.google.mediapipe.** { *; }
-dontwarn com.google.mediapipe.**

# Keep Google Flogger (FluentLogger.forEnclosingClass walks call stack; R8 obfuscation breaks it)
-keep class com.google.common.flogger.** { *; }
-dontwarn com.google.common.flogger.**

# Keep LiteRT runtime & AutoValue classes referenced by MediaPipe
-keep class com.google.ai.edge.litert.** { *; }
-dontwarn com.google.ai.edge.litert.**
-keep class com.google.auto.value.** { *; }

# Keep Protobuf message classes used by MediaPipe Tasks
-keep class com.google.protobuf.** { *; }
-dontwarn com.google.protobuf.**

# Keep DataStore runtime classes
-keep class androidx.datastore.** { *; }

# Silence harmless compile-only annotation warnings from Guava / ErrorProne / JSR305
-dontwarn javax.annotation.**
-dontwarn com.google.errorprone.**
-dontwarn org.checkerframework.**
-dontwarn com.google.j2objc.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
-dontwarn sun.misc.Unsafe
-dontwarn java.lang.ClassValue

# Keep Glance widget receivers and ActionCallbacks for R8 reflection
-keep class com.bervictus.hearthru.widget.** { *; }
