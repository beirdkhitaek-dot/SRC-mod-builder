package dev.ferroe.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.ferroe.FerroeClient;
import dev.ferroe.module.ModuleManager;
import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BossEvent.class)
public class BossEventMixin {
    @ModifyReturnValue(method = "getName", at = @At("RETURN"))
    private Component ferroeclient$protectBossName(Component original) {
        ModuleManager modules = FerroeClient.modules();
        if (modules == null || modules.nameProtect == null || !modules.nameProtect.isEnabled() || original == null) {
            return original;
        }
        return modules.nameProtect.censorChat(original);
    }
}
