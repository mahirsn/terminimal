-keep class com.termux.terminal.JNI { *; }
-keepclassmembers class com.termux.terminal.TerminalSession { *; }

-dontwarn org.apache.commons.compress.**
-dontwarn com.github.luben.zstd.**
-dontwarn org.tukaani.xz.**
-dontwarn org.brotli.dec.**
-dontwarn org.objectweb.asm.**
