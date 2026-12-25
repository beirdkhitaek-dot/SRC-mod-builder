package dev.activityv4.license;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class AuthMixinPlugin
implements IMixinConfigPlugin {
    private boolean enabled = true;

    public void onLoad(String mixinPackage) {
        this.enabled = true;
    }

    public String getRefMapperConfig() {
        return null;
    }

    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return this.enabled;
    }

    public void acceptTargets(Set<String> ownTargets, Set<String> otherTargets) {
    }

    public List<String> getMixins() {
        return null;
    }

    public void preApply(String targetName, ClassNode targetClass, String mixinName, IMixinInfo mixinInfo) {
    }

    public void postApply(String targetName, ClassNode targetClass, String mixinName, IMixinInfo mixinInfo) {
    }
}
