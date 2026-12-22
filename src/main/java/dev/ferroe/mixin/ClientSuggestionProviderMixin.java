package dev.ferroe.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.ferroe.FerroeClient;
import dev.ferroe.module.ModuleManager;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.client.multiplayer.ClientSuggestionProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Rewrites player-name suggestions in the command / chat bar (e.g. /msg, /tp).
 */
@Mixin(ClientSuggestionProvider.class)
public class ClientSuggestionProviderMixin {
    @ModifyReturnValue(method = "getOnlinePlayerNames", at = @At("RETURN"))
    private Collection<String> ferroeclient$protectSuggestionNames(Collection<String> original) {
        ModuleManager modules = FerroeClient.modules();
        if (modules == null || modules.nameProtect == null || !modules.nameProtect.isEnabled() || original == null || original.isEmpty()) {
            return original;
        }
        List<String> out = new ArrayList<>(original.size());
        for (String name : original) {
            String replaced = modules.nameProtect.replacementForDisplay(name);
            out.add(replaced != null ? replaced : name);
        }
        return out;
    }
}
