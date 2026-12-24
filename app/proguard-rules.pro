# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# Called from native code by name (Arabic receipt names)
-keep class ai.onnxruntime.** { *; }

# A screen that nothing opens yet would lose its serializer, and the navigation graph crashes at start without it
-keepclassmembers @kotlinx.serialization.Serializable class com.mousa.mizani.presentation.navigation.** {
    public static ** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
