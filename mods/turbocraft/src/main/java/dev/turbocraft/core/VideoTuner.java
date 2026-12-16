package dev.turbocraft.core;

import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.ParticleStatus;

/**
 * Applies vanilla video-option presets. All direct access to {@link Options} lives in this
 * one class so that it is the only place to touch if a Minecraft update renames an option.
 */
public final class VideoTuner {
	private VideoTuner() {
	}

	public static void apply(Preset preset) {
		Minecraft mc = Minecraft.getInstance();
		Options o = mc.options;
		AdaptiveRenderDistance.forgetBase();

		switch (preset) {
			case POTATO -> {
				o.renderDistance().set(6);
				o.simulationDistance().set(5);
				o.graphicsMode().set(GraphicsStatus.FAST);
				o.cloudStatus().set(CloudStatus.OFF);
				o.particles().set(ParticleStatus.MINIMAL);
				o.entityShadows().set(false);
				o.entityDistanceScaling().set(0.5);
				o.biomeBlendRadius().set(0);
				o.mipmapLevels().set(0);
				o.bobView().set(false);
				o.enableVsync().set(false);
			}
			case BALANCED -> {
				o.renderDistance().set(8);
				o.simulationDistance().set(6);
				o.graphicsMode().set(GraphicsStatus.FAST);
				o.cloudStatus().set(CloudStatus.FAST);
				o.particles().set(ParticleStatus.DECREASED);
				o.entityShadows().set(false);
				o.entityDistanceScaling().set(0.75);
				o.biomeBlendRadius().set(1);
				o.mipmapLevels().set(2);
				o.enableVsync().set(false);
			}
			case QUALITY -> {
				o.renderDistance().set(12);
				o.simulationDistance().set(10);
				o.graphicsMode().set(GraphicsStatus.FANCY);
				o.cloudStatus().set(CloudStatus.FANCY);
				o.particles().set(ParticleStatus.ALL);
				o.entityShadows().set(true);
				o.entityDistanceScaling().set(1.0);
				o.biomeBlendRadius().set(3);
				o.mipmapLevels().set(4);
			}
		}
		o.save();
	}
}
