# 健康日记 — release / optimized 均开启 R8；依赖自带的 consumer rules 随构建合并。
# ONNX JNI resolves Java types and constructors by their original names.
# https://onnxruntime.ai/docs/build/android.html
-keep class ai.onnxruntime.** { *; }
# Keep the real inference boundary callable in optimized APK regression tests.
-keepclassmembers,allowobfuscation class com.healthdiary.app.util.RmbgCutout {
    public android.graphics.Bitmap runInference(android.content.Context, android.graphics.Bitmap);
}

# Hide internal package structure and original source filenames in distributed code.
-repackageclasses 'e'
-renamesourcefileattribute SourceFile
# Keep warnings/errors for fault diagnosis; remove verbose development logs.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
