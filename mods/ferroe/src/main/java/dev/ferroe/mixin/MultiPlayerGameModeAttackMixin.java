package dev.ferroe.mixin;

import dev.ferroe.FerroeClient;
import dev.ferroe.module.ModuleManager;
import dev.ferroe.module.modules.combat.MaceSwapModule;
import dev.ferroe.module.modules.render.TargetLock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
public class MultiPlayerGameModeAttackMixin {
    @Inject(method = "attack", at = @At("HEAD"))
    private void ferroeclient$onAttack(Player player, Entity target, CallbackInfo ci) {
        if (player instanceof LocalPlayer) {
            MaceSwapModule.onPlayerAttack(player, target);
        }
        // Keep a soft lock for other systems; Target HUD itself is crosshair-only.
        ModuleManager modules = FerroeClient.modules();
        if (modules == null || modules.targetHud == null || !modules.targetHud.isEnabled()) {
            return;
        }
        if (target instanceof LivingEntity living && living.isAlive()) {
            TargetLock.lock(living, 0.05);
        }
    }

    @Inject(method = "attack", at = @At("RETURN"))
    private void ferroeclient$afterAttack(Player player, Entity target, CallbackInfo ci) {
        MaceSwapModule.onAttackFinished();
        ferroeclient$optimizeCrystal(target);
    }

    /**
     * Drop a hit crystal from the client world immediately. The attack packet is
     * already sent, so the server is unaffected — this only stops the dead
     * crystal's hitbox from blocking the next placement for a full round trip.
     */
    private static void ferroeclient$optimizeCrystal(Entity target) {
        if (!(target instanceof EndCrystal)) {
            return;
        }
        ModuleManager modules = FerroeClient.modules();
        if (modules != null && modules.crystalOptimizer != null && modules.crystalOptimizer.isEnabled()) {
            target.discard();
        }
    }

    @Inject(method = "useItemOn", at = @At("RETURN"))
    private void ferroeclient$trackStorageOpen(LocalPlayer player, InteractionHand hand, BlockHitResult hit,
                                               CallbackInfoReturnable<InteractionResult> cir) {
        InteractionResult result = cir.getReturnValue();
        if (result == null || !result.consumesAction()) {
            return;
        }
        ModuleManager modules = FerroeClient.modules();
        if (modules == null || modules.storageEsp == null || !modules.storageEsp.isEnabled()
                || !modules.storageEsp.hideOpened()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        BlockPos pos = hit.getBlockPos();
        BlockState state = mc.level.getBlockState(pos);
        if (modules.storageEsp.coversBlock(state.getBlock())) {
            modules.storageEsp.trackInteraction(pos);
        }
    }
}
