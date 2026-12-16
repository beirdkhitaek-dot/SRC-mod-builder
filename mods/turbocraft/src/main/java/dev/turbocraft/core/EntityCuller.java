package dev.turbocraft.core;

import dev.turbocraft.api.TurboCraftApi;
import dev.turbocraft.config.TurboConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;

import java.util.HashSet;
import java.util.Set;

/** Distance-based entity culling. Called from {@code EntityRendererMixin} on the render thread. */
public final class EntityCuller {
	private static Set<String> whitelist = Set.of();
	/** Number of entity renders skipped since the game started (shown by /turbocraft status). */
	public static long culledTotal = 0;

	private EntityCuller() {
	}

	/** Rebuilds the whitelist lookup; call after the config changes. */
	public static void refresh() {
		whitelist = new HashSet<>(TurboConfig.get().entityCullWhitelist);
	}

	public static boolean shouldCull(Entity entity, double camX, double camY, double camZ) {
		TurboConfig cfg = TurboConfig.get();
		if (!cfg.enabled || !cfg.entityCulling) {
			return false;
		}

		double dx = entity.getX() - camX;
		double dy = entity.getY() - camY;
		double dz = entity.getZ() - camZ;
		double distSq = dx * dx + dy * dy + dz * dz;

		double limit = entity instanceof ItemEntity ? cfg.itemCullDistance : cfg.entityCullDistance;
		if (distSq <= limit * limit) {
			return false; // the common case, kept as cheap as possible
		}

		if (cfg.neverCullPlayers && entity instanceof Player) {
			return false;
		}
		if (!whitelist.isEmpty()) {
			String id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
			if (whitelist.contains(id)) {
				return false;
			}
		}
		if (TurboCraftApi.INSTANCE.isBypassed(entity)) {
			return false;
		}

		culledTotal++;
		return true;
	}
}
