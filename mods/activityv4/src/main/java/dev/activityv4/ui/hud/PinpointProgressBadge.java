package dev.activityv4.ui.hud;

import dev.activityv4.finder.entityage.EntityAgePinpointer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.Arm;

public final class PinpointProgressBadge {
    private static final int[] BADGE_ROW_COLORS = new int[]{-654338147, -592562875, -975082635, -892119966, -927055022, -911788733, -796253647, -613476825, -548073442, -498463977, -464975338, -431224297, -481095649, -580643805, -880990668, -1013169847};

    public static int layoutHeight() {
        return 16;
    }

    public static void render(DrawContext context, EntityAgePinpointer.PinpointView areaView, boolean guideEnabled) {
        if (areaView == null) {
            return;
        }
        TextRenderer textRenderer = MinecraftClient.getInstance().textRenderer;
        int percent = Math.clamp((long)areaView.progress(), 0, 100);
        String percentText = percent + "%";
        int badgeWidth = Math.max(34, textRenderer.getWidth(percentText) + 14);
        int screenWidth = context.getScaledWindowWidth();
        int screenHeight = context.getScaledWindowHeight();
        int badgeX = screenWidth / 2 + 96;
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player != null && player.getMainArm() == Arm.LEFT && !player.getOffHandStack().isEmpty()) {
            badgeX += 29;
        }
        int badgeY = screenHeight - 19;
        if (badgeX + badgeWidth + 2 > screenWidth) {
            badgeX = Math.max(2, Math.min(screenWidth - badgeWidth - 2, screenWidth / 2 + 91 - badgeWidth));
            badgeY = screenHeight - 57;
        }
        int[] rowColors = BADGE_ROW_COLORS;
        for (int row = 0; row < rowColors.length; ++row) {
            int cornerInset = switch (Math.min(row, rowColors.length - 1 - row)) {
                case 0 -> 5;
                case 1 -> 3;
                case 2 -> 2;
                case 3 -> 1;
                default -> 0;
            };
            context.fill(badgeX + cornerInset, badgeY + row, badgeX + badgeWidth - cornerInset, badgeY + row + 1, rowColors[row]);
        }
        context.drawText(textRenderer, percentText, badgeX + (badgeWidth - textRenderer.getWidth(percentText)) / 2, badgeY + 4, -2833, true);
    }
}
