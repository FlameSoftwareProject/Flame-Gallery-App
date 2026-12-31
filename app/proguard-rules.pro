# Keep LiteRT-LM JNI bindings intact under R8 full optimization.
-keep class com.google.ai.edge.litertlm.** { *; }
-dontwarn com.google.ai.edge.litertlm.**
