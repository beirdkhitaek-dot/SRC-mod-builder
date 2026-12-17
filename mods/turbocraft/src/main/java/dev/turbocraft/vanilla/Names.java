package dev.turbocraft.vanilla;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;

/** Turns vanilla objects into short display names for the profiler overlay. */
public final class Names {
	private Names() {
	}

	public static String entity(Object type) {
		try {
			if (type instanceof EntityType<?> t) {
				return BuiltInRegistries.ENTITY_TYPE.getKey(t).getPath();
			}
		} catch (Throwable ignored) {
			// fall through
		}
		return String.valueOf(type);
	}

	public static String particle(Class<?> cls) {
		String n = cls.getSimpleName();
		if (n.isEmpty()) {
			n = cls.getName().substring(cls.getName().lastIndexOf('.') + 1);
		}
		return n.endsWith("Particle") && n.length() > 8 ? n.substring(0, n.length() - 8) : n;
	}
}
