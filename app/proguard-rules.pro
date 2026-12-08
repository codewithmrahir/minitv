# Shrink unused code & resources WITHOUT obfuscating class/method names
# (Prevents Google Play Protect heuristic false positives on sideloaded APKs)
-dontobfuscate

# Keep Kotlin metadata and standard runtime annotations for Firebase & reflection
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations

# Keep all @Keep annotated classes and members (Firebase models, etc.)
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Keep MiniTV Firestore & Serializable data models completely intact
-keep class com.mtv.minitv.data.** { *; }
-keep class com.mtv.minitv.Channel { *; }
-keep class com.mtv.minitv.StreamServer { *; }

# Keep Firebase Firestore annotations & serialization properties
-keepclassmembers class * {
    @com.google.firebase.firestore.DocumentId *;
    @com.google.firebase.firestore.ServerTimestamp *;
    @com.google.firebase.firestore.PropertyName *;
    @com.google.firebase.firestore.Exclude *;
}

# Keep Credential Manager, Google Identity Services, & Firebase Auth entry points
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class com.google.android.gms.auth.** { *; }
-keep class com.google.firebase.auth.** { *; }

# Keep Media3 ExoPlayer & Glide generated / reflective components
-keep class androidx.media3.exoplayer.** { *; }
-keep class androidx.media3.datasource.** { *; }
-keep class androidx.media3.ui.** { *; }
-keep public class * implements com.bumptech.glide.module.GlideModule
-keep class * extends com.bumptech.glide.module.AppGlideModule {
    <init>(...);
}
-keep public enum com.bumptech.glide.load.ImageHeaderParser$** {
    **[] $VALUES;
    public *;
}

# Keep Volley network stack classes
-keep class com.android.volley.** { *; }

# Keep Android Activity / View constructors inflated from XML
-keepclassmembers class * extends android.view.View {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
}

# Ignore optional / compile-only classes referenced by Volley & Firebase gRPC under R8
-dontwarn org.apache.http.**
-dontwarn android.net.http.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn sun.misc.Unsafe
