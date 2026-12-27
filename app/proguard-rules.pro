# Keep InputMethodService entry point
-keep class com.typewriter.keyboard.TypewriterInputMethodService { *; }
-keep class com.typewriter.keyboard.MainActivity { *; }
-keep class com.typewriter.keyboard.LocalAiEngine { *; }

# LiteRT-LM's native code finds these classes and methods by name.
-keep class com.google.ai.edge.litertlm.* { *; }
-keep class * extends androidx.room.RoomDatabase { void <init>(); }
