package dev.turbocraft.vanilla;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

/** Small read-only helpers around the client world, screens, chat and clipboard. */
public final class WorldAccess {
	private WorldAccess() {
	}

	public static boolean inWorld() {
		Minecraft mc = Minecraft.getInstance();
		return mc.level != null && mc.player != null;
	}

	/** True while a screen is open or the game is paused: frame times are meaningless then. */
	public static boolean frameTimesMeaningless() {
		Minecraft mc = Minecraft.getInstance();
		return mc.level == null || mc.screen != null || mc.isPaused();
	}

	/** One of "overworld", "nether", "end", "other". */
	public static String dimensionId() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			return "other";
		}
		if (mc.level.dimension() == Level.OVERWORLD) {
			return "overworld";
		}
		if (mc.level.dimension() == Level.NETHER) {
			return "nether";
		}
		if (mc.level.dimension() == Level.END) {
			return "end";
		}
		return "other";
	}

	public static boolean playerRecentlyHurt() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && mc.player.hurtTime > 0;
	}

	/** Shows a short text above the hotbar. */
	public static void overlayMessage(String text) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui != null) {
			mc.gui.setOverlayMessage(Component.literal(text), false);
		}
	}

	public static void openScreen(Screen screen) {
		Minecraft.getInstance().setScreen(screen);
	}

	public static Screen currentScreen() {
		return Minecraft.getInstance().screen;
	}

	public static String clipboard() {
		try {
			return Minecraft.getInstance().keyboardHandler.getClipboard();
		} catch (Throwable t) {
			return "";
		}
	}

	public static boolean setClipboard(String text) {
		try {
			Minecraft.getInstance().keyboardHandler.setClipboard(text);
			return true;
		} catch (Throwable t) {
			return false;
		}
	}
}
