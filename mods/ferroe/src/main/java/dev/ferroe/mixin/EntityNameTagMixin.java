package dev.ferroe.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ferroe.FerroeClient;
import dev.ferroe.module.ModuleManager;
import dev.ferroe.module.modules.misc.NameProtectModule;
import dev.ferroe.module.modules.render.NameTagsModule;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Non-player entities. Players go through {@link AvatarRendererMixin}. */
@Mixin(EntityRenderer.class)
public class EntityNameTagMixin {
    @Inject(method = "submitNameTag", at = @At("HEAD"), cancellable = true)
    private void ferroeclient$nameTag(EntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState cameraRenderState, CallbackInfo ci) {
        ModuleManager modules = FerroeClient.modules();
        if (modules == null) {
            return;
        }
        NameTagsModule tags = modules.nameTags;
        if (tags != null && tags.isEnabled() && tags.hideOtherTags.get()) {
            ci.cancel();
            return;
        }
        if (state.nameTag == null) {
            return;
        }
        NameProtectModule nameProtect = modules.nameProtect;
        if (nameProtect != null && nameProtect.isEnabled()) {
            state.nameTag = nameProtect.censorChat(state.nameTag);
        }
    }
}
