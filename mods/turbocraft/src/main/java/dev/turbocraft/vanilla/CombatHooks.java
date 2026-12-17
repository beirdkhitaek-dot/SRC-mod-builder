package dev.turbocraft.vanilla;

import dev.turbocraft.core.ProfileManager;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.world.InteractionResult;

/** Tells the profile manager when the local player starts a fight. */
public final class CombatHooks {
	private CombatHooks() {
	}

	public static void register() {
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
			if (level.isClientSide()) {
				ProfileManager.noteCombat();
			}
			return InteractionResult.PASS;
		});
	}
}
