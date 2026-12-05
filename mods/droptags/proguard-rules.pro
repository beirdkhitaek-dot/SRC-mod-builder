# ProGuard: obfuscate internal names only. No shrinking, no optimization —
# both are risky with Fabric's reflection-based mod loading and mixins, and
# the goal here is just name obfuscation, not a smaller jar.
-dontshrink
-dontoptimize
-keepattributes SourceFile,LineNumberTable,Exceptions,InnerClasses,Signature,*Annotation*

# Entrypoints: fabric.mod.json references these classes by fully-qualified
# name as a string, so their package/class name (and no-arg constructor)
# must survive. Everything else in the mod is fair game to rename.
-keep class com.droptags.DropTags {
    public <init>();
    public void onInitializeClient();
}
-keep class com.droptags.DropTagsModMenu {
    public <init>();
    public *;
}

-dontwarn **
-dontnote **
