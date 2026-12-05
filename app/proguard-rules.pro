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

# Gson maps JSON to fields by name, and most models here carry no
# @SerializedName, so renaming a field silently empties it. Keep every
# field name in the app's own classes; the classes and methods still get
# renamed and unused code still goes.
-keepclassmembers class com.example.cashbookbd.** { <fields>; }
-keepattributes Signature, InnerClasses, EnclosingMethod, *Annotation*

# Readable crash stack traces (Play de-obfuscates with the bundled mapping).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Gson builds response classes by reflection, so R8 never sees them created. In
# 1.0.14/1.0.15 it decided the version-check response (no @SerializedName field,
# reached only through a suspend Retrofit call) could never exist, and compiled
# the check down to "always nothing": no update prompt ever showed. Keeping the
# constructors marks every such class as one that can exist.
-keepclassmembers,allowobfuscation class com.example.cashbookbd.** { <init>(...); }
