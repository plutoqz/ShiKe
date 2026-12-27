# Gson / reflection attributes
-keepattributes Signature, *Annotation*, EnclosingMethod, InnerClasses

# Keep SQLCipher native bindings
-keep class net.zetetic.** { *; }

# Keep Room entities & Gson serialization models intact under R8 minification
-keep class com.shike.app.core.backup.** { *; }
-keep class com.shike.app.core.database.journal.** { *; }
-keep class com.shike.app.core.database.vault.** { *; }
-keep class com.shike.app.core.repository.VaultBackupPayload { *; }
-keep class com.shike.app.core.location.TrackPoint { *; }
-keep class com.shike.app.core.update.** { *; }

# Keep osmdroid tile providers & reflection internals intact under R8
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**
