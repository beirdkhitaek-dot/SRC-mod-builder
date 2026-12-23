## ProGuard configuration for NeverSkid (dev.ferroe, Fabric 1.21.11)
## Runs on the remapped (named-mappings) jar produced by Fabric Loom.
## Renames classes/methods/fields to random 5-8 char lowercase identifiers
## (see obfuscation-dictionary.txt), strips debug attributes, and keeps
## everything Fabric/Mixin/the module system resolve by name.

-obfuscationdictionary        obfuscation-dictionary.txt
-classobfuscationdictionary   obfuscation-dictionary.txt
-packageobfuscationdictionary obfuscation-dictionary.txt

-dontshrink
-dontoptimize
# We're not shrinking/optimizing, only renaming -- a peripheral class ProGuard
# can't fully resolve (annotation-only references, optional libs, etc.) isn't
# a reason to abort; it just won't get renamed consistently if referenced.
-dontwarn **
-useuniqueclassmembernames
-allowaccessmodification
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,Exceptions

# Strip debug info (smaller jar, no source/line leakage)
-renamesourcefileattribute ""
-keepattributes !SourceFile,!LineNumberTable,!LocalVariableTable,!LocalVariableTypeTable

# --- Fabric entrypoint referenced by fabric.mod.json ("client": ["dev.ferroe.FerroeClient"]) ---
-keep class dev.ferroe.FerroeClient { *; }

# --- Mixin package: keep every class + annotated members referenced by ferroclient.mixins.json ---
-keep class dev.ferroe.mixin.** { *; }
-keepclassmembers class * {
    @org.spongepowered.asm.mixin.Shadow *;
    @org.spongepowered.asm.mixin.Inject *;
    @org.spongepowered.asm.mixin.Redirect *;
    @org.spongepowered.asm.mixin.ModifyArg *;
    @org.spongepowered.asm.mixin.ModifyArgs *;
    @org.spongepowered.asm.mixin.ModifyVariable *;
    @org.spongepowered.asm.mixin.ModifyConstant *;
    @org.spongepowered.asm.mixin.Overwrite *;
    @org.spongepowered.asm.mixin.Accessor *;
    @org.spongepowered.asm.mixin.Invoker *;
}

# --- Module system: ModuleManager registers modules by direct `new XModule()` calls, not
#     reflection, so renaming module classes is safe. Keep only the base contracts stable
#     so the registry's own code still compiles/links against them. ---
-keep class dev.ferroe.module.Module { *; }
-keep class dev.ferroe.module.Category { *; }

# --- Config persistence: ConfigManager/ConfigStore build Gson JsonObjects with explicit
#     string keys (root.add("theme", ...)), not reflective POJO (de)serialization, so no
#     keep rules are needed for field names there. ---

# --- Enum values()/valueOf() support (used by Category, settings, theme enums) ---
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

-printmapping mapping.txt
-verbose
