package dev.turbocraft.api;

import net.minecraft.world.entity.Entity;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

/** Public extension surface for other mods. */
public final class TurboCraftApi {
	public static final TurboCraftApi INSTANCE = new TurboCraftApi();

	private final List<Predicate<Entity>> cullBypass = new CopyOnWriteArrayList<>();

	private TurboCraftApi() {
	}

	/**
	 * Entities for which any registered predicate returns {@code true} are never culled
	 * by TurboCraft (useful for bosses, cutscene actors, map markers, ...).
	 */
	public void addEntityCullBypass(Predicate<Entity> predicate) {
		cullBypass.add(predicate);
	}

	public boolean isBypassed(Entity entity) {
		for (Predicate<Entity> p : cullBypass) {
			try {
				if (p.test(entity)) {
					return true;
				}
			} catch (RuntimeException ignored) {
				// never let a faulty plugin crash rendering
			}
		}
		return false;
	}
}
