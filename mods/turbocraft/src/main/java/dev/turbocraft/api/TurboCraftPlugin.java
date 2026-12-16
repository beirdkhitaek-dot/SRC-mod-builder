package dev.turbocraft.api;

/**
 * Implement this and register it under the {@code "turbocraft"} entrypoint in your
 * {@code fabric.mod.json} to hook into TurboCraft:
 *
 * <pre>{@code
 * "entrypoints": { "turbocraft": ["com.example.MyTurboPlugin"] }
 * }</pre>
 */
public interface TurboCraftPlugin {
	void register(TurboCraftApi api);
}
