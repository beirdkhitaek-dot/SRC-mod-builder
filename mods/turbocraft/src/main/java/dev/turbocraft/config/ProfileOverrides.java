package dev.turbocraft.config;

/**
 * Per-situation overrides. Every field is optional: {@code null} means "use the global value".
 * Stored under {@code profiles.<id>} in turbocraft.json (ids: overworld, nether, end, combat).
 */
public final class ProfileOverrides {
	public Integer entityCullDistance;
	public Integer itemCullDistance;
	public Integer maxParticlesPerTick;
	public Integer blockEntityDistance;
	public Integer entityLodDistance;
	public Integer targetFps;
	public Integer maxRenderDistance;
	public Boolean chunkThrottle;
	/** When true the frame-time tuner keeps its current level while this profile is active. */
	public Boolean tunerHold;

	public ProfileOverrides() {
	}

	void sanitize() {
		entityCullDistance = clamp(entityCullDistance, 16, 256);
		itemCullDistance = clamp(itemCullDistance, 8, 128);
		maxParticlesPerTick = clamp(maxParticlesPerTick, 10, 2000);
		blockEntityDistance = clamp(blockEntityDistance, 8, 128);
		entityLodDistance = clamp(entityLodDistance, 8, 128);
		targetFps = clamp(targetFps, 20, 240);
		maxRenderDistance = clamp(maxRenderDistance, 2, 32);
	}

	private static Integer clamp(Integer v, int lo, int hi) {
		return v == null ? null : Math.max(lo, Math.min(hi, v));
	}
}
