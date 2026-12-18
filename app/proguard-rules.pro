-keep class com.mitube.player.** { *; }
-dontwarn org.checkerframework.**

# NewPipeExtractor & Rhino JS engine
-keep class org.schabi.newpipe.extractor.** { *; }
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.** { *; }
-dontwarn org.mozilla.javascript.**
-dontwarn org.mozilla.classfile.**
-dontwarn org.schabi.newpipe.extractor.**
-dontwarn javax.naming.**
-dontwarn org.w3c.dom.**
