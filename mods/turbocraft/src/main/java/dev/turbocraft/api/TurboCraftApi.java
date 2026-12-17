package dev.turbocraft.api;

import dev.turbocraft.TurboCraft;
import dev.turbocraft.config.TurboConfig;
import dev.turbocraft.core.FrameTimeTuner;
import dev.turbocraft.core.FrameTimer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Public extension surface for other mods (API version 2; v1 plugins keep working unchanged).
 * Register from a {@link TurboCraftPlugin}. Every callback is wrapped so a faulty plugin can never
 * crash rendering; a rule that throws is simply ignored.
 */
public final class TurboCraftApi {
	public static final int API_VERSION = 2;
	public static final TurboCraftApi INSTANCE = new TurboCraftApi();

	/** What a culling rule decides. */
	public enum Decision {
		/** No opinion, TurboCraft's own logic decides. */
		PASS,
		/** Always render it (skips TurboCraft's culling for this one). */
		KEEP,
		/** Do not render it. */
		CULL
	}

	/** Called for every entity that is about to be drawn, so keep it cheap. */
	@FunctionalInterface
	public interface EntityCullRule {
		Decision decide(Entity entity, double distanceSquared);
	}

	/** Called for every block entity that is about to be drawn, so keep it cheap. */
	@FunctionalInterface
	public interface BlockEntityCullRule {
		Decision decide(BlockEntity blockEntity, double distanceSquared);
	}

	public record SettingDef(String id, String label, boolean isToggle, int min, int max, int step, int def) {
	}

	public record PresetDef(String id, String label, Consumer<TurboConfig> applier) {
	}

	private final List<Predicate<Entity>> cullBypass = new CopyOnWriteArrayList<>();
	private final List<EntityCullRule> entityRules = new CopyOnWriteArrayList<>();
	private final List<BlockEntityCullRule> blockEntityRules = new CopyOnWriteArrayList<>();
	private final List<PresetDef> presets = new CopyOnWriteArrayList<>();
	private final List<SettingDef> settings = new CopyOnWriteArrayList<>();
	private final List<Consumer<String>> settingListeners = new CopyOnWriteArrayList<>();

	private TurboCraftApi() {
	}

	// ------------------------------------------------------------------ culling (v1 + v2)

	/**
	 * Entities for which any registered predicate returns {@code true} are never culled
	 * (and never reduced by the level-of-detail system). v1 method, unchanged.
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

	/** v2: add a rule that may force an entity to be kept or culled. First non-PASS answer wins. */
	public void addEntityCullRule(EntityCullRule rule) {
		entityRules.add(rule);
	}

	/** v2: add a rule for block entities (chests, signs, banners, beds and everything else). */
	public void addBlockEntityCullRule(BlockEntityCullRule rule) {
		blockEntityRules.add(rule);
	}

	public boolean hasEntityRules() {
		return !entityRules.isEmpty();
	}

	public boolean hasBlockEntityRules() {
		return !blockEntityRules.isEmpty();
	}

	public Decision evaluateEntity(Entity entity, double distSq) {
		for (EntityCullRule r : entityRules) {
			try {
				Decision d = r.decide(entity, distSq);
				if (d != null && d != Decision.PASS) {
					return d;
				}
			} catch (RuntimeException ignored) {
				// ignore faulty rule
			}
		}
		return Decision.PASS;
	}

	public Decision evaluateBlockEntity(BlockEntity be, double distSq) {
		for (BlockEntityCullRule r : blockEntityRules) {
			try {
				Decision d = r.decide(be, distSq);
				if (d != null && d != Decision.PASS) {
					return d;
				}
			} catch (RuntimeException ignored) {
				// ignore faulty rule
			}
		}
		return Decision.PASS;
	}

	// ------------------------------------------------------------------ presets (v2)

	/**
	 * v2: register a named settings bundle. It shows up as a button in the "Presets" section of the config
	 * screen and can be applied with {@code /turbocraft apply <id>}. The applier edits the config object
	 * it is given; TurboCraft saves it afterwards.
	 */
	public void registerPreset(String id, String label, Consumer<TurboConfig> applier) {
		presets.add(new PresetDef(id, label, applier));
	}

	public List<PresetDef> presets() {
		return Collections.unmodifiableList(presets);
	}

	public boolean applyPreset(String id) {
		for (PresetDef p : presets) {
			if (p.id().equals(id)) {
				try {
					p.applier().accept(TurboConfig.get());
					TurboConfig.save();
					return true;
				} catch (RuntimeException e) {
					TurboCraft.LOGGER.warn("Plugin preset {} failed", id, e);
					return false;
				}
			}
		}
		return false;
	}

	// ------------------------------------------------------------------ settings (v2)

	/**
	 * v2: add a yes/no setting to the "Plugins" section of the config screen.
	 * Use a namespaced id such as {@code "mymod:fast_leaves"}. Read it with {@link #getBoolean}.
	 */
	public void addToggleSetting(String id, String label, boolean defaultValue) {
		settings.add(new SettingDef(id, label, true, 0, 1, 1, defaultValue ? 1 : 0));
	}

	/** v2: add a whole-number setting with [-] / [+] buttons. Read it with {@link #getInt}. */
	public void addIntSetting(String id, String label, int min, int max, int step, int defaultValue) {
		settings.add(new SettingDef(id, label, false, min, max, Math.max(1, step), defaultValue));
	}

	public List<SettingDef> settings() {
		return Collections.unmodifiableList(settings);
	}

	private SettingDef def(String id) {
		for (SettingDef s : settings) {
			if (s.id().equals(id)) {
				return s;
			}
		}
		return null;
	}

	public boolean getBoolean(String id) {
		SettingDef d = def(id);
		String raw = TurboConfig.get().pluginSettings.get(id);
		if (raw == null) {
			return d != null && d.def() != 0;
		}
		return Boolean.parseBoolean(raw);
	}

	public int getInt(String id) {
		SettingDef d = def(id);
		int fallback = d == null ? 0 : d.def();
		String raw = TurboConfig.get().pluginSettings.get(id);
		if (raw == null) {
			return fallback;
		}
		try {
			int v = Integer.parseInt(raw.trim());
			return d == null ? v : Math.max(d.min(), Math.min(d.max(), v));
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	/** Used by the config screen. Notifies listeners. */
	public void setValue(String id, String value) {
		TurboConfig.get().pluginSettings.put(id, value);
		for (Consumer<String> l : settingListeners) {
			try {
				l.accept(id);
			} catch (RuntimeException ignored) {
				// ignore faulty listener
			}
		}
	}

	/** v2: called with the setting id every time one of the plugin settings changes. */
	public void addSettingListener(Consumer<String> listener) {
		settingListeners.add(listener);
	}

	// ------------------------------------------------------------------ read-only runtime info (v2)

	/** Smoothed frame time in milliseconds. */
	public double getFrameTimeMs() {
		return FrameTimer.emaMs();
	}

	/** 0 = full quality ... 8 = the tuner has lowered everything as far as it goes. */
	public int getTunerLevel() {
		return FrameTimeTuner.level();
	}

	public List<String> presetIds() {
		List<String> ids = new ArrayList<>();
		for (PresetDef p : presets) {
			ids.add(p.id());
		}
		return ids;
	}
}
