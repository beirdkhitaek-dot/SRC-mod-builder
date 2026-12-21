package dev.ferroe.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ferroe.FerroeClient;
import dev.ferroe.module.ModuleManager;
import dev.ferroe.module.modules.donut.FakeStatsModule;
import dev.ferroe.module.modules.misc.NameProtectModule;
import dev.ferroe.module.modules.render.NameTagsModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Players render nametags through {@link AvatarRenderer}.
 * Name Tags can suppress vanilla labels; Name Protect rewrites text.
 */
@Mixin(AvatarRenderer.class)
public class AvatarRendererMixin {
    @Inject(
        method = "submitNameTag(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void ferroeclient$avatarNameTag(AvatarRenderState state, PoseStack poseStack,
                                            SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
        ModuleManager modules = FerroeClient.modules();
        if (modules == null || state == null) {
            return;
        }

        NameTagsModule tags = modules.nameTags;
        if (tags != null && tags.isEnabled()) {
            boolean self = isLocalAvatar(state);
            if (self && tags.hideOwnTag.get()) {
                ci.cancel();
                return;
            }
            if (!self && tags.hidePlayerTags.get()) {
                ci.cancel();
                return;
            }
        }

        NameProtectModule nameProtect = modules.nameProtect;
        if (nameProtect != null && nameProtect.isEnabled() && state.nameTag != null) {
            state.nameTag = nameProtect.censorChat(state.nameTag);
        }

        if (state.scoreText != null && isLocalAvatar(state)) {
            FakeStatsModule fs = modules.fakeStats;
            if (fs != null && fs.isEnabled()) {
                state.scoreText = fs.rewriteBelowName(state.scoreText);
            }
            if (nameProtect != null && nameProtect.isEnabled()) {
                state.scoreText = nameProtect.censorChat(state.scoreText);
            }
        }
    }

    private static boolean isLocalAvatar(AvatarRenderState state) {
        LocalPlayer self = Minecraft.getInstance().player;
        return self != null && state.id == self.getId();
    }
}
