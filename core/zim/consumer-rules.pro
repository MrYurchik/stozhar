# libzim_wrapper.so and libkiwix_wrapper.so look up org.kiwix.libzim.* and
# org.kiwix.libkiwix.* classes, constructors and members by name via JNI.
# org.kiwix:libkiwix:2.7.0 ships no proguard.txt, so :core:zim publishes these
# consumer rules for minifying consumers such as alpha/release app builds.
-keep class org.kiwix.libkiwix.** { *; }
-keep class org.kiwix.libzim.** { *; }
