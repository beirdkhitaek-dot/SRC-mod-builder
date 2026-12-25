package dev.activityv4.ui.widget;

import dev.activityv4.ui.screen.HomeMenuScreen;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

public class DashboardStyle {
    static int left;
    static int top;
    static int sidebarWidth;
    static final Map<String, double[]> easeStates;
    static final Identifier DISC_TEXTURE;

    public static void separator(DrawContext context, int startX, int startY, int endX, int endY, int color) {
    }

    static double ease(String animationKey, double target) {
        double nowSeconds = (double)System.nanoTime() * 1.0E-9;
        double[] easeState = easeStates.computeIfAbsent(animationKey, ignoredKey -> new double[]{target, nowSeconds});
        easeState[0] = easeState[0] + (target - easeState[0]) * (1.0 - Math.exp(-14.0 * Math.min(0.1, nowSeconds - easeState[1])));
        easeState[1] = nowSeconds;
        return easeState[0];
    }

    public static void round(DrawContext context, int boxLeft, int boxTop, int boxWidth, int boxHeight, int radius, int color) {
        int cornerRadius = Math.min(radius, Math.min(boxWidth, boxHeight) / 2);
        if (cornerRadius <= 0) {
            context.fill(boxLeft, boxTop, boxLeft + boxWidth, boxTop + boxHeight, color);
            return;
        }
        context.drawTexture(RenderPipelines.GUI_TEXTURED, DISC_TEXTURE, boxLeft, boxTop, 0.0f, 0.0f, cornerRadius * 2, cornerRadius * 2, cornerRadius * 2, cornerRadius * 2, color);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, DISC_TEXTURE, boxLeft + boxWidth - cornerRadius * 2, boxTop, 0.0f, 0.0f, cornerRadius * 2, cornerRadius * 2, cornerRadius * 2, cornerRadius * 2, color);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, DISC_TEXTURE, boxLeft, boxTop + boxHeight - cornerRadius * 2, 0.0f, 0.0f, cornerRadius * 2, cornerRadius * 2, cornerRadius * 2, cornerRadius * 2, color);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, DISC_TEXTURE, boxLeft + boxWidth - cornerRadius * 2, boxTop + boxHeight - cornerRadius * 2, 0.0f, 0.0f, cornerRadius * 2, cornerRadius * 2, cornerRadius * 2, cornerRadius * 2, color);
        context.fill(boxLeft + cornerRadius, boxTop, boxLeft + boxWidth - cornerRadius, boxTop + boxHeight, color);
        context.fill(boxLeft, boxTop + cornerRadius, boxLeft + cornerRadius, boxTop + boxHeight - cornerRadius, color);
        context.fill(boxLeft + boxWidth - cornerRadius, boxTop + cornerRadius, boxLeft + boxWidth, boxTop + boxHeight - cornerRadius, color);
    }

    static void text(DrawContext context, String content, int textX, int textY, int color) {
        ThemedButton.drawLeftAligned(context, MinecraftClient.getInstance().textRenderer, content, textX, textY, color);
    }

    public static void panel(DrawContext context, int panelLeft, int panelTop, int panelWidth, int panelHeight, int railWidth) {
        left = panelLeft;
        top = panelTop;
        sidebarWidth = railWidth;
        DashboardStyle.round(context, panelLeft, panelTop, panelWidth, panelHeight, 12, -13290183);
        DashboardStyle.round(context, panelLeft + 1, panelTop + 1, panelWidth - 2, panelHeight - 2, 11, -15724526);
        DashboardStyle.round(context, panelLeft + 2, panelTop + 2, railWidth - 2, panelHeight - 4, 10, -16250871);
        context.fill(panelLeft + railWidth - 12, panelTop + 2, panelLeft + railWidth, panelTop + panelHeight - 2, -16250871);
        DashboardStyle.round(context, panelLeft + railWidth + 6, panelTop + 35, panelWidth - railWidth - 12, panelHeight - 42, 10, -15132388);
        DashboardStyle.round(context, panelLeft + panelWidth / 2 - 9, panelTop + 3, 18, 2, 1, -11184804);
    }

    public static void pill(DrawContext context, int pillX, int pillY, int pillWidth, int pillHeight, String label, String value, boolean selected, boolean hovered) {
        boolean isToggle;
        boolean isHeaderItem;
        TextRenderer textRenderer = MinecraftClient.getInstance().textRenderer;
        boolean isRailItem = pillX == left + 8 && pillY >= top + 48;
        isHeaderItem = pillY < top + 35;
        if (label.equals("Dashboard")) {
            context.drawTexture(RenderPipelines.GUI_TEXTURED, HomeMenuScreen.badge, pillX, pillY - 1, 0.0f, 0.0f, 78, 22, 78, 22);
            return;
        }
        int rowY = pillY;
        int rowX = pillX;
        double hoverProgress = DashboardStyle.ease("h" + rowX + ":" + rowY, hovered ? 1.0 : 0.0);
        int shade = 25 + (int)(hoverProgress * 12.0);
        if (isRailItem) {
            if (selected || hoverProgress > 0.01) {
                DashboardStyle.round(context, pillX, pillY, pillWidth, pillHeight - 1, 5, selected ? -13623272 : -15198181);
            }
            if (selected) {
                DashboardStyle.round(context, pillX, pillY + 4, 2, pillHeight - 9, 1, -32721);
            }
        } else {
            DashboardStyle.round(context, pillX, pillY, pillWidth, pillHeight - 1, isHeaderItem ? 7 : 5, selected && isHeaderItem ? -32721 : 0xFF000000 | shade << 16 | shade << 8 | shade + 3);
        }
        isToggle = value.equals("On") || value.equals("Off");
        int valueWidth = value.isBlank() ? 0 : (isToggle ? 26 : textRenderer.getWidth(ThemedButton.text(value)));
        int maxLabelWidth = pillWidth - (valueWidth == 0 ? 12 : valueWidth + 23);
        String trimmedLabel = label;
        while (trimmedLabel.length() > 0 && textRenderer.getWidth(ThemedButton.text(trimmedLabel)) > maxLabelWidth) {
            trimmedLabel = trimmedLabel.substring(0, trimmedLabel.length() - 1);
        }
        DashboardStyle.text(context, trimmedLabel, pillX + 6, pillY + (pillHeight - 8) / 2, selected && isHeaderItem ? -15331831 : -592396);
        if (isToggle) {
            boolean isOn = value.equals("On");
            int toggleKeyX = pillX;
            String toggleKeyLabel = label;
            double knobProgress = DashboardStyle.ease("t" + toggleKeyLabel + ":" + toggleKeyX, isOn ? 1.0 : 0.0);
            int toggleX = pillX + pillWidth - 29;
            DashboardStyle.round(context, toggleX, pillY + 3, 24, 12, 6, isOn ? -32721 : -12303285);
            DashboardStyle.round(context, toggleX + 2 + (int)(12.0 * knobProgress), pillY + 5, 8, 8, 4, -1);
        } else if (valueWidth > 0) {
            if (!isRailItem) {
                DashboardStyle.round(context, pillX + pillWidth - valueWidth - 12, pillY + 2, valueWidth + 8, pillHeight - 5, 4, -14079698);
            }
            DashboardStyle.text(context, value, pillX + pillWidth - valueWidth - 8, pillY + (pillHeight - 8) / 2, isRailItem ? -7171431 : -1052686);
        }
    }

    static {
        easeStates = new HashMap<String, double[]>();
        DISC_TEXTURE = Identifier.of("activity_v4", "textures/gui/smooth-disc.png");
    }
}
