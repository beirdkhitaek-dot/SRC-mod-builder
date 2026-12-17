package dev.turbocraft.vanilla;

import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BedBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;

/** Classifies block entities. Chest covers trapped chests (subclass) and ender chests. */
public final class BlockEntityKinds {
	public static final int NONE = 0;
	public static final int CHEST = 1;
	public static final int SIGN = 2;
	public static final int BANNER = 3;
	public static final int BED = 4;

	private BlockEntityKinds() {
	}

	public static int kind(BlockEntity be) {
		if (be instanceof ChestBlockEntity || be instanceof EnderChestBlockEntity) {
			return CHEST;
		}
		if (be instanceof SignBlockEntity) { // includes hanging signs
			return SIGN;
		}
		if (be instanceof BannerBlockEntity) {
			return BANNER;
		}
		if (be instanceof BedBlockEntity) {
			return BED;
		}
		return NONE;
	}

	public static double x(BlockEntity be) {
		return be.getBlockPos().getX() + 0.5;
	}

	public static double y(BlockEntity be) {
		return be.getBlockPos().getY() + 0.5;
	}

	public static double z(BlockEntity be) {
		return be.getBlockPos().getZ() + 0.5;
	}
}
