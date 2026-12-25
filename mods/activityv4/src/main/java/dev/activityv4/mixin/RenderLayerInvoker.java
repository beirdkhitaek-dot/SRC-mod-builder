package dev.activityv4.mixin;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value={RenderLayer.class})
public interface RenderLayerInvoker {
    @Invoker(value="of")
    public static RenderLayer specterplus$of(String layerName, RenderSetup renderSetup) {
        throw new AssertionError();
    }
}
