# ProGuard: obfuscate internal names only. No shrinking, no optimization —
# both are risky with Fabric's reflection-based mod loading and mixins, and
# the goal here is just name obfuscation, not a smaller jar.
-dontshrink
-dontoptimize
-keepattributes SourceFile,LineNumberTable,Exceptions,InnerClasses,Signature,*Annotation*

# Entrypoint: fabric.mod.json references this class by fully-qualified name
# as a string, so its package/class name and all overridden lifecycle
# methods must survive. Everything else in the mod is fair game to rename.
-keep class com.example.activityfinder.ActivityFinder {
    public <init>();
    public *;
}

# Mixin config references this package by name even though it is currently
# empty; keep it stable in case mixins are added later.
-keep class com.example.activityfinder.mixin.** { *; }

-dontwarn **
-dontnote **
