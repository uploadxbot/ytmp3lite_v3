-ignorewarnings

# NewPipeExtractor
-keep class org.schabi.newpipe.extractor.** { *; }
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.ClassFileWriter
-dontwarn org.mozilla.javascript.tools.**
-dontwarn javax.script.**
-dontwarn java.beans.**
-keep class * extends com.google.protobuf.GeneratedMessageLite { *; }

# MP3 encoder (JNI)
-keep class com.naman14.androidlame.** { *; }
-keepclasseswithmembernames class * { native <methods>; }
