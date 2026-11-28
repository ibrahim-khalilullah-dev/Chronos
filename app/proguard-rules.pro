# Chronos v1.9 R8 / ProGuard Production Rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable

# Domain Models, Repository, Engine, Receivers & Services
-keep class com.example.model.** { *; }
-keep class com.example.data.** { *; }
-keep class com.example.engine.** { *; }
-keep class com.example.service.* { *; }
-keep class com.example.receiver.* { *; }

# ViewModel & Top-Level Navigation/Sort Enums
-keep class com.example.ui.RoutineViewModel { *; }
-keep class com.example.ui.TimelineSortMode { *; }
-keep class com.example.ui.NavigationTab { *; }

-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keep class * extends androidx.lifecycle.AndroidViewModel {
    <init>(android.app.Application);
}

# JSON & Coroutines Safety
-keep class org.json.** { *; }
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}
-dontwarn kotlinx.coroutines.**

# Compose @Immutable Stability
-keep @androidx.compose.runtime.Immutable class * { *; }
