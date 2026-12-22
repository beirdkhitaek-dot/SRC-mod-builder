package dev.ferroe.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.ferroe.FerroeClient;
import dev.ferroe.module.ModuleManager;
import dev.ferroe.render.BlockEspRenderer;
import dev.ferroe.render.ChunkFinderRenderer;
import dev.ferroe.render.EntityEspRenderer;
import dev.ferroe.render.HoleEspRenderer;
import dev.ferroe.render.NetheriteFinderRenderer;
import dev.ferroe.render.OverlayRenderer;
import dev.ferroe.render.ScreenTracerRenderer;
import dev.ferroe.render.StorageEspRenderer;
import dev.ferroe.render.SusChunkRenderer;
import dev.ferroe.render.TunnelBaseFinderRenderer;
import dev.ferroe.render.WorldProjection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.state.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public class LevelRendererMixin {
    @Inject(
        method = "renderBlockOutline(Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;Lcom/mojang/blaze3d/vertex/PoseStack;ZLnet/minecraft/client/renderer/state/LevelRenderState;)V",
        at = @At("HEAD")
    )
    private void ferroeclient$renderEsp(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack,
                                        boolean translucentPass, LevelRenderState levelRenderState, CallbackInfo ci) {
        ModuleManager modules = FerroeClient.modules();
        if (modules == null || !translucentPass) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (!OverlayRenderer.worldUnderlayVisible(mc)) {
            WorldProjection.invalidate();
            ScreenTracerRenderer.clear();
            return;
        }
        ScreenTracerRenderer.clear();
        WorldProjection.captureFromRenderState(
                levelRenderState.cameraRenderState,
                mc.getDeltaTracker().getGameTimeDeltaPartialTick(true));
        var cam = levelRenderState.cameraRenderState.pos;

        if (modules.susChunkFinder.isEnabled()) {
            SusChunkRenderer.render(bufferSource, poseStack, cam, modules.susChunkFinder);
        }
        if (modules.chunkFinder != null && modules.chunkFinder.isEnabled()) {
            ChunkFinderRenderer.render(bufferSource, poseStack, cam, modules.chunkFinder);
        }
        if (modules.storageEsp.isEnabled()) {
            StorageEspRenderer.render(bufferSource, poseStack, cam, modules.storageEsp);
        }
        if (modules.blockEsp.isEnabled()) {
            BlockEspRenderer.render(bufferSource, poseStack, cam, modules.blockEsp);
        }
        if (modules.holeEsp.isEnabled()) {
            HoleEspRenderer.render(bufferSource, poseStack, cam, modules.holeEsp);
        }
        if (modules.playerEsp.isEnabled()) {
            EntityEspRenderer.renderPlayers(bufferSource, poseStack, cam, modules.playerEsp);
        }
        if (modules.mobEsp.isEnabled()) {
            EntityEspRenderer.renderMobs(bufferSource, poseStack, cam, modules.mobEsp);
        }
        if (modules.netheriteFinder.isEnabled()) {
            NetheriteFinderRenderer.render(bufferSource, poseStack, cam, modules.netheriteFinder);
        }
        for (var cv : new dev.ferroe.module.modules.chuklvisual.ChuklVisualModule[] {
                modules.goobaSusChunk, modules.susChunkV2, modules.chunkFinderV1, modules.amethystEsp}) {
            if (cv != null && cv.isEnabled()) {
                cv.renderWorld(bufferSource, poseStack, cam);
            }
        }
        dev.ferroe.render.EspBoxRenderer.flush(bufferSource);
        if (modules.tunneler != null && modules.tunneler.isEnabled()) {
            dev.ferroe.render.TunnelerRenderer.render(bufferSource, poseStack, cam, modules.tunneler);
        }
        if (modules.tunnelBaseFinder != null && modules.tunnelBaseFinder.isEnabled()) {
            TunnelBaseFinderRenderer.render(bufferSource, poseStack, cam);
        }
    }
}
