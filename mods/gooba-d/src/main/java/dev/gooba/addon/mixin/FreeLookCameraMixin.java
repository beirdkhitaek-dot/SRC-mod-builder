package dev.gooba.addon.mixin;

import dev.gooba.addon.modules.GoobaFreeLook;
import dev.gooba.addon.modules.GoobaFreecam;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(Camera.class)
public abstract class FreeLookCameraMixin {
    @Shadow protected abstract void setPos(Vec3d pos);
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    /** Free Look: the camera uses its own yaw and pitch. */
    @ModifyArgs(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/Camera;setRotation(FF)V"))
    private void gooba$rotation(Args args) {
        GoobaFreeLook f = GoobaFreeLook.get();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (f == null || !f.controlsCamera() || mc.player == null) return;
        float[] v = f.frame(mc.player.getYaw(), mc.player.getPitch());
        if (v != null) { args.set(0, v[0]); args.set(1, v[1]); }
    }

    /** Free Look: scroll zoom and zoom animation scale the camera distance. */
    @ModifyArg(method = "update", index = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/Camera;clipToSpace(F)F"))
    private float gooba$zoom(float distance) {
        GoobaFreeLook f = GoobaFreeLook.get();
        return (f != null && f.controlsCamera()) ? distance * f.zoom() : distance;
    }

    /** Free Look: camera clip off lets the camera pass through walls. */
    @Inject(method = "clipToSpace", at = @At("HEAD"), cancellable = true)
    private void gooba$noClip(float distance, CallbackInfoReturnable<Float> cir) {
        GoobaFreeLook f = GoobaFreeLook.get();
        if (f != null && f.controlsCamera() && !f.clipsWalls()) cir.setReturnValue(distance);
    }

    /** Freecam: put the camera where the free camera is. */
    @Inject(method = "update", at = @At("TAIL"))
    private void gooba$freecam(World area, Entity focused, boolean thirdPerson, boolean inverseView, float tickProgress, CallbackInfo ci) {
        GoobaFreecam fc = GoobaFreecam.get();
        if (fc != null && fc.detached()) {
            setRotation(fc.yaw(tickProgress), fc.pitch(tickProgress));
            setPos(fc.pos(tickProgress));
        }
    }

    /** Freecam: draw your own body while the camera is away. */
    @Inject(method = "isThirdPerson", at = @At("HEAD"), cancellable = true)
    private void gooba$ownBody(CallbackInfoReturnable<Boolean> cir) {
        GoobaFreecam fc = GoobaFreecam.get();
        if (fc != null && fc.detached() && fc.showBody()) cir.setReturnValue(true);
    }
}
