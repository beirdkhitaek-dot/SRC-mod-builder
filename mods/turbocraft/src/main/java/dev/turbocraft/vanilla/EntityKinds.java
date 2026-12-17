package dev.turbocraft.vanilla;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;

/** Classifies entities for the culling / LOD code so that code never touches registries itself. */
public final class EntityKinds {
	private EntityKinds() {
	}

	public static boolean isPlayer(Entity e) {
		return e instanceof Player;
	}

	public static boolean isItem(Entity e) {
		return e instanceof ItemEntity;
	}

	public static String id(Entity e) {
		return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
	}
}
