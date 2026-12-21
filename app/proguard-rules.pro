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

# ---------------------------------------------------------------------------
# Firestore CustomClassMapper (toObject/toObjects/set) maps by reflection on
# no-arg constructors, getters/setters and field names. Keep the exact DTOs
# so stored document field names stay unchanged.
# ---------------------------------------------------------------------------
# Legacy app DTOs
-keep class com.garam.todolist.data.source.network.NetworkTodo { *; }
-keep class com.garam.todolist.data.source.network.NetworkGoal { *; }
-keep class com.garam.todolist.data.source.network.NetworkCategory { *; }
-keep class com.garam.todolist.data.source.network.FirebaseUserData { *; }
-keep class com.garam.todolist.data.UserData { *; }
-keep class com.garam.todolist.data.source.local.LocalUserData { *; }

# KMP shared (Android) DTOs
-keep class com.garam.shared.data.source.network.NetworkTodo { *; }
-keep class com.garam.shared.data.source.network.NetworkGoal { *; }
-keep class com.garam.shared.data.source.network.NetworkCategory { *; }
-keep class com.garam.shared.data.source.local.LocalUserData { *; }

# ---------------------------------------------------------------------------
# Room TypeConverter: Gson + Guava TypeToken<MutableMap<String, TodoStatus>>
# ---------------------------------------------------------------------------
# TypeToken reads the generic superclass of the anonymous subclass.
-keepattributes Signature
-keep,allowobfuscation,allowshrinking class * extends com.google.common.reflect.TypeToken

# Gson 2.9.0 resolves enum constants via reflection on declared fields;
# keep constant names and prevent enum unboxing so persisted values match.
-keep enum com.garam.todolist.data.TodoStatus { *; }