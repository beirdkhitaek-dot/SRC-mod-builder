package dev.ferroe.mixin;

import dev.ferroe.FerroeClient;
import dev.ferroe.module.ModuleManager;
import dev.ferroe.module.modules.misc.NameProtectModule;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ChatComponent.class)
public class ChatComponentMixin {
    @ModifyVariable(
            method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private Component ferroeclient$censorChat(Component component) {
        ModuleManager modules = FerroeClient.modules();
        if (modules == null) {
            return component;
        }
        NameProtectModule nameProtect = modules.nameProtect;
        if (nameProtect != null && nameProtect.isEnabled()) {
            return nameProtect.censorChat(component);
        }
        return component;
    }
}
