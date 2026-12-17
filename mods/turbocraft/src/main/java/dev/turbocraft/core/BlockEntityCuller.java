package dev.turbocraft.core;

import dev.turbocraft.api.TurboCraftApi;
import dev.turbocraft.config.TurboConfig;
import dev.turbocraft.vanilla.BlockEntityKinds;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Skips distant chests, signs, banners and beds. Beyond the hard distance they are never drawn; between the
 * near and the hard distance only a limited number is drawn each frame.
 */
public final class BlockEntityCuller {
	private static double camX = Double.NaN;
	private static double camY;
	private static double camZ;
	private static int farUsed = 0;
	public static long culledTotal = 0;
	public static int culledThisFrame = 0;
	public static int culledLastFrame = 0;

	private BlockEntityCuller() {
	}

	public static void setCamera(double x, double y, double z) {
		camX = x;
		camY = y;
		camZ = z;
	}

	public static void newFrame() {
		farUsed = 0;
		culledLastFrame = culledThisFrame;
		culledThisFrame = 0;
	}

	/** @return true if this block entity must not be rendered this frame. */
	public static boolean shouldSkip(BlockEntity be) {
		TurboCraftApi api = TurboCraftApi.INSTANCE;
		boolean rules = api.hasBlockEntityRules();
		if ((!TurboRuntime.blockEntityCullOn && !rules) || Double.isNaN(camX)) {
			return false;
		}
		double dx = BlockEntityKinds.x(be) - camX;
		double dy = BlockEntityKinds.y(be) - camY;
		double dz = BlockEntityKinds.z(be) - camZ;
		double distSq = dx * dx + dy * dy + dz * dz;

		if (rules) {
			TurboCraftApi.Decision d = api.evaluateBlockEntity(be, distSq);
			if (d == TurboCraftApi.Decision.KEEP) {
				return false;
			}
			if (d == TurboCraftApi.Decision.CULL) {
				return count();
			}
		}
		if (!TurboRuntime.blockEntityCullOn || distSq <= TurboRuntime.blockEntityNearSq) {
			return false;
		}

		int kind = BlockEntityKinds.kind(be);
		if (kind == BlockEntityKinds.NONE || !kindEnabled(kind)) {
			return false;
		}
		if (distSq > TurboRuntime.blockEntityFarSq) {
			return count();
		}
		if (++farUsed > TurboRuntime.blockEntityFarBudget) {
			return count();
		}
		return false;
	}

	private static boolean count() {
		culledTotal++;
		culledThisFrame++;
		return true;
	}

	private static boolean kindEnabled(int kind) {
		TurboConfig c = TurboConfig.get();
		return switch (kind) {
			case BlockEntityKinds.CHEST -> c.cullChests;
			case BlockEntityKinds.SIGN -> c.cullSigns;
			case BlockEntityKinds.BANNER -> c.cullBanners;
			case BlockEntityKinds.BED -> c.cullBeds;
			default -> false;
		};
	}
}
