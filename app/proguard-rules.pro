# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in /home/nobel/v2/VgodSecurity/app/build.gradle.kts
# You can edit this file to change which code is kept or removed.

-keep class com.chaquo.python.** { *; }
-keep class io.github.ljcamargo.** { *; }
-dontwarn org.python.**
-dontwarn com.chaquo.**
