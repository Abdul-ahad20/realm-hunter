# Keep rules for Realm Hunters release builds (Firebase, Credential Manager, WebRTC, and game models)

# Preserve Firestore data models annotated with @Keep
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class com.example.game.model.** { *; }

# Keep Jetpack Credential Manager & Google Identity Services
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Keep Firebase Auth & Firestore reflection classes
-keep class com.google.firebase.auth.** { *; }
-keep class com.google.firebase.firestore.** { *; }

# Keep WebRTC native bindings
-keep class org.webrtc.** { *; }
