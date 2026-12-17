package dev.turbocraft.core;

import dev.turbocraft.api.TurboCraftApi;
import dev.turbocraft.config.TurboConfig;
import dev.turbocraft.vanilla.EntityKinds;
import net.minecraft.world.entity.Entity;

import java.util.HashSet;
import java.util.Set;

/** Distance-based entity culling. Called from {@code EntityRendererMixin} on the render thread. */
public final class EntityCuller {
	private static Set<String> whitelist = Set.of();
	/** Number of entity renders skipped since the game started (shown by /turbocraft status). */
	public static long culledTotal = 0;
	public static int culledThisFrame = 0;
	public static int culledLastFrame = 0;

	private EntityCuller() {
	}

	/** Rebuilds the whitelist lookup; call after the config changes. */
	public static void refresh() {
		whitelist = new HashSet<>(TurboConfig.get().entityCullWhitelist);
	}

	static boolean isWhitelisted(Entity entity) {
		if (whitelist.isEmpty()) {
			return false;
		}
		return whitelist.contains(EntityKinds.id(entity));
	}

	public static void newFrame() {
		culledLastFrame = culledThisFrame;
		culledThisFrame = 0;
	}

	public static boolean shouldCull(Entity entity, double camX, double camY, double camZ) {
		TurboCraftApi api = TurboCraftApi.INSTANCE;
		boolean rules = api.hasEntityRules();
		if (!TurboRuntime.entityCullOn && !rules) {
			return false;
		}

		double dx = entity.getX() - camX;
		double dy = entity.getY() - camY;
		double dz = entity.getZ() - camZ;
		double distSq = dx * dx + dy * dy + dz * dz;

		if (rules) {
			TurboCraftApi.Decision d = api.evaluateEntity(entity, distSq);
			if (d == TurboCraftApi.Decision.KEEP) {
				return false;
			}
			if (d == TurboCraftApi.Decision.CULL) {
				culledTotal++;
				culledThisFrame++;
				return true;
			}
		}
		if (!TurboRuntime.entityCullOn) {
			return false;
		}

		double limitSq = EntityKinds.isItem(entity) ? TurboRuntime.itemCullSq : TurboRuntime.entityCullSq;
		if (distSq <= limitSq) {
			return false; // the common case, kept as cheap as possible
		}

		if (TurboConfig.get().neverCullPlayers && EntityKinds.isPlayer(entity)) {
			return false;
		}
		if (isWhitelisted(entity) || api.isBypassed(entity)) {
			return false;
		}

		culledTotal++;
		culledThisFrame++;
		return true;
	}
}
