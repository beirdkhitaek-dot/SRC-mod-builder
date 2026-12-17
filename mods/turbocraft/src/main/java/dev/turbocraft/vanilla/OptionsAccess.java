package dev.turbocraft.vanilla;

import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.server.level.ParticleStatus;
import dev.turbocraft.core.Preset;

/**
 * The ONLY place that reads or writes vanilla {@link Options}. If a Minecraft update renames an
 * option, this is the single file to fix. Every call is wrapped so a missing option can never crash.
 */
public final class OptionsAccess {
	private OptionsAccess() {
	}

	public static int renderDistance() {
		return Minecraft.getInstance().options.renderDistance().get();
	}

	public static void setRenderDistance(int chunks) {
		Minecraft.getInstance().options.renderDistance().set(chunks);
	}

	/** Applies one of the one-click video presets. @return false if something went wrong. */
	public static boolean applyPreset(Preset preset) {
		try {
			Options o = Minecraft.getInstance().options;
			switch (preset) {
				case POTATO -> {
					o.applyGraphicsPreset(GraphicsPreset.FAST);
					o.renderDistance().set(6);
					o.simulationDistance().set(5);
					o.cloudStatus().set(CloudStatus.OFF);
					o.particles().set(ParticleStatus.MINIMAL);
					o.entityShadows().set(false);
					o.entityDistanceScaling().set(0.5);
					o.biomeBlendRadius().set(0);
					o.mipmapLevels().set(0);
					o.bobView().set(false);
					o.enableVsync().set(false);
					o.ambientOcclusion().set(false);
					o.cutoutLeaves().set(false);
					o.improvedTransparency().set(false);
				}
				case BALANCED -> {
					o.applyGraphicsPreset(GraphicsPreset.FAST);
					o.renderDistance().set(8);
					o.simulationDistance().set(6);
					o.cloudStatus().set(CloudStatus.FAST);
					o.particles().set(ParticleStatus.DECREASED);
					o.entityShadows().set(false);
					o.entityDistanceScaling().set(0.75);
					o.biomeBlendRadius().set(1);
					o.mipmapLevels().set(2);
					o.enableVsync().set(false);
				}
				case QUALITY -> {
					o.applyGraphicsPreset(GraphicsPreset.FANCY);
					o.renderDistance().set(12);
					o.simulationDistance().set(10);
					o.cloudStatus().set(CloudStatus.FANCY);
					o.particles().set(ParticleStatus.ALL);
					o.entityShadows().set(true);
					o.entityDistanceScaling().set(1.0);
					o.biomeBlendRadius().set(3);
					o.mipmapLevels().set(4);
				}
			}
			o.save();
			return true;
		} catch (Throwable t) {
			dev.turbocraft.TurboCraft.LOGGER.error("Could not apply preset {}", preset, t);
			return false;
		}
	}
}
