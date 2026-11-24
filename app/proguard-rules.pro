# Hilt
-keep class androidx.hilt.** { *; }
-keep class dagger.hilt.** { *; }
-keep class * extends dagger.hilt.android.AndroidInjector
-keep @interface dagger.hilt.android.*
-keep @interface dagger.hilt.*
-keep class * extends dagger.hilt.android.EntryPointAccessor
-dontnote dagger.hilt.android.*
-dontwarn dagger.hilt.**

# Retrofit / Gson
-keep class com.google.gson.** { *; }
-keep class * implements com.google.gson.TypeAdapter
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer
-keepattributes Signature
-keepattributes EnclosingMethod
-keepnames class * implements com.google.gson.reflect.TypeToken
-dontwarn com.google.gson.**

# Room
-keep class androidx.room.** { *; }
-keep class * extends androidx.room.RoomDatabase
-keep class * extends androidx.room.RoomMigration

# Jetpack Compose
-keep class androidx.compose.** { *; }
-keep @androidx.compose.runtime.Composable interface *
-keep @interface androidx.compose.runtime.Composable

# ML Kit / CameraX / Coil / Navigation
-keep class com.google.mlkit.** { *; }
-keep class androidx.camera.** { *; }
-keep class coil.** { *; }
-keep class androidx.navigation.** { *; }

# Keep R class and generated build config
-keep class com.kagzio.doc.R { *; }
-keep class com.kagzio.doc.BuildConfig { *; }
-keepnames class * extends android.app.Activity
-keepnames class * extends android.app.Application
-keepnames class * extends android.app.Service
-keepnames class * extends android.content.BroadcastReceiver
-keepnames class * extends android.content.ContentProvider

-keepattributes *Annotation*
-keepattributes Exceptions
-keepattributes InnerClasses
-keepattributes Signature
