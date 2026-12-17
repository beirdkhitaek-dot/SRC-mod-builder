package dev.turbocraft.core;

import dev.turbocraft.api.TurboCraftApi;
import dev.turbocraft.config.TurboConfig;
import dev.turbocraft.vanilla.EntityKinds;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.Entity;

/**
 * Level of detail for far entities. Works on the finished render state (so it is correct per entity even
 * though models are shared): name tag removed, walk/idle animation frozen, shadow not computed.
 *
 * Limitation: vanilla still runs the model pose code; only the animation INPUTS are frozen. Entity-specific
 * animations (attack swing, eating, ...) are untouched.
 */
public final class EntityLod {
	public static int lodThisFrame = 0;
	public static int lodLastFrame = 0;

	private EntityLod() {
	}

	public static void newFrame() {
		lodLastFrame = lodThisFrame;
		lodThisFrame = 0;
	}

	/** @return true if the shadow computation should be skipped for this entity. */
	public static boolean apply(Entity entity, EntityRenderState state) {
		if (!TurboRuntime.lodOn) {
			return false;
		}
		if (state.distanceToCameraSq <= TurboRuntime.lodSq) {
			return false;
		}
		TurboConfig cfg = TurboConfig.get();
		if (!cfg.lodAffectsPlayers && EntityKinds.isPlayer(entity)) {
			return false;
		}
		if (EntityCuller.isWhitelisted(entity) || TurboCraftApi.INSTANCE.isBypassed(entity)) {
			return false;
		}
		lodThisFrame++;
		if (cfg.lodSkipNameTags) {
			state.nameTag = null;
		}
		if (cfg.lodSkipAnimations && state instanceof LivingEntityRenderState living) {
			living.walkAnimationPos = 0.0F;
			living.walkAnimationSpeed = 0.0F;
			state.ageInTicks = 0.0F;
		}
		return cfg.lodSkipShadows;
	}
}
