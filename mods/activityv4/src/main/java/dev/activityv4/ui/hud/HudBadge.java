package dev.activityv4.ui.hud;

import dev.activityv4.ExplorationInit;
import dev.activityv4.ui.screen.DraggableScreens;
import dev.activityv4.ui.screen.HomeMenuScreen;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.util.Window;

public final class HudBadge {
    static final int BADGE_WIDTH = 78;
    static final int BADGE_HEIGHT = 22;
    public static boolean visible = true;
    static boolean dragging;
    static int x;
    static int y;
    static int grabOffsetX;
    static int grabOffsetY;

    static Path file() {
        return ExplorationInit.settingsFile().resolveSibling("activity-v4-hud.txt");
    }

    public static void save() {
        try {
            boolean shown = visible;
            int savedY = y;
            int savedX = x;
            Files.writeString(HudBadge.file(), (CharSequence)(savedX + " " + savedY + " " + shown));
        }
        catch (Exception saveError) {
            String errorText = String.valueOf(saveError);
            System.err.println("[Activity v4] HUD save failed: " + errorText);
        }
    }

    public static void reset() {
        x = 10;
        y = 10;
        visible = true;
        HudBadge.save();
    }

    static void limit(int screenWidth, int screenHeight) {
        x = Math.clamp((long)x, 0, Math.max(0, screenWidth - 78));
        y = Math.clamp((long)y, 0, Math.max(0, screenHeight - 22 - 16));
    }

    static boolean press(int mouseX, int mouseY, int button) {
        if (button != 0 || !visible || mouseX < x || mouseX >= x + 78 || mouseY < y || mouseY >= y + 22) {
            return false;
        }
        dragging = true;
        grabOffsetX = mouseX - x;
        grabOffsetY = mouseY - y;
        return true;
    }

    static void move(int mouseX, int mouseY, int screenWidth, int screenHeight) {
        if (dragging) {
            x = mouseX - grabOffsetX;
            y = mouseY - grabOffsetY;
            HudBadge.limit(screenWidth, screenHeight);
        }
    }

    static void release() {
        if (dragging) {
            dragging = false;
            HudBadge.save();
        }
    }

    public static void register() {
        DraggableScreens.register();
        try {
            String[] storedParts = Files.readString(HudBadge.file()).trim().split(" ");
            int storedX = Integer.parseInt(storedParts[0]);
            int storedY = Integer.parseInt(storedParts[1]);
            visible = Boolean.parseBoolean(storedParts[2]);
            x = storedX;
            y = storedY;
        }
        catch (Exception loadError) {
            // Ignored.
        }
        ScreenEvents.AFTER_INIT.register((initClient, initScreen, scaledWidth, scaledHeight) -> {
            if (!(initScreen instanceof ChatScreen)) {
                return;
            }
            HudBadge.limit(scaledWidth, scaledHeight);
            ScreenMouseEvents.allowMouseClick(initScreen).register((clickScreen, click) -> !HudBadge.press((int)click.x(), (int)click.y(), click.button()));
            ScreenMouseEvents.allowMouseDrag(initScreen).register((dragScreen, dragClick, dragDeltaX, dragDeltaY) -> {
                if (!dragging || dragClick.button() != 0) {
                    return true;
                }
                HudBadge.move((int)dragClick.x(), (int)dragClick.y(), dragScreen.width, dragScreen.height);
                return false;
            });
            ScreenMouseEvents.allowMouseRelease(initScreen).register((releaseScreen, releaseClick) -> {
                if (!dragging || releaseClick.button() != 0) {
                    return true;
                }
                HudBadge.move((int)releaseClick.x(), (int)releaseClick.y(), releaseScreen.width, releaseScreen.height);
                HudBadge.release();
                return false;
            });
            ScreenEvents.remove(initScreen).register(removedScreen -> HudBadge.release());
            ScreenEvents.afterRender(initScreen).register((renderedScreen, renderContext, cursorX, cursorY, tickDelta) -> {
                HudBadge.move(cursorX, cursorY, renderedScreen.width, renderedScreen.height);
                HudBadge.paint(renderContext, true);
            });
        });
    }

    public static void paint(DrawContext context, boolean chatOpen) {
        if (!visible) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden || !chatOpen && client.currentScreen != null) {
            return;
        }
        Window window = client.getWindow();
        HudBadge.limit(window.getScaledWidth(), window.getScaledHeight());
        context.drawTexture(RenderPipelines.GUI_TEXTURED, HomeMenuScreen.badge, x, y, 0.0f, 0.0f, 78, 22, 78, 22);
    }

    static {
        x = 10;
        y = 10;
    }
}
