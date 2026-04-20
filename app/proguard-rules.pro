# Add project specific ProGuard rules here.
-keepattributes *Annotation*

# Hilt
-keep class dagger.hilt.** { *; }

# Protobuf
-keep class com.google.protobuf.** { *; }
-keep class * extends com.google.protobuf.GeneratedMessageLite { *; }

# Meshtastic AIDL
-keep class com.geeksville.mesh.** { *; }

# OsmAnd AIDL
-keep class net.osmand.aidl.** { *; }
