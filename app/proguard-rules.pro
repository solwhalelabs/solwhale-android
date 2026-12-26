# Keep SolWhale data models, crypto, billing, auth, and tool enums intact in minified Release builds
-keep class com.solwhalelabs.app.data.** { *; }
-keep class com.solwhalelabs.app.vault.** { *; }
-keep class com.solwhalelabs.app.billing.** { *; }
-keep class com.solwhalelabs.app.auth.** { *; }
-keep class com.solwhalelabs.app.tools.** { *; }
-keep class com.solwhalelabs.app.community.** { *; }
-keep class com.solwhalelabs.app.settings.** { *; }
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep Google Play Billing and Android Credential Manager (Passkeys)
-keep class com.android.billingclient.api.** { *; }
-keep class androidx.credentials.** { *; }
-keep class com.google.android.gms.auth.** { *; }

-keepattributes SourceFile,LineNumberTable
