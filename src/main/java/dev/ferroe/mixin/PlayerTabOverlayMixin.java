package dev.ferroe.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.authlib.GameProfile;
import dev.ferroe.FerroeClient;
import dev.ferroe.module.ModuleManager;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Tab list name protection only. Fake Stats must not rewrite tab header/footer
 * or ping/score columns.
 */
@Mixin(PlayerTabOverlay.class)
public class PlayerTabOverlayMixin {
    @ModifyReturnValue(method = "getNameForDisplay", at = @At("RETURN"))
    private Component ferroeclient$protectTabName(Component original, PlayerInfo playerInfo) {
        ModuleManager modules = FerroeClient.modules();
        if (modules == null || modules.nameProtect == null || !modules.nameProtect.isEnabled()) {
            return original;
        }
        if (playerInfo != null) {
            GameProfile profile = playerInfo.getProfile();
            if (profile != null && profile.name() != null) {
                modules.nameProtect.rememberName(profile.name());
            }
        }
        return modules.nameProtect.censorChat(original);
    }
}
