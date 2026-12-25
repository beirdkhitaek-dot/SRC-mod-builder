package dev.activityv4.ui.widget;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

public class HomeMenuLabels {
    public static void paint(DrawContext context, TextRenderer textRenderer, int originX, int originY) {
        String[] labels = new String[]{"Activity V4", "Markers", "Auto RTP", "Activity Debug"};
        for (int index = 0; index < 4; ++index) {
            int rowY = originY + 61 + 24 * index;
            context.fill(originX + 29, rowY - 7, originX + 91, rowY + 7, -16777216);
            ThemedButton.drawLeftAligned(context, textRenderer, labels[index], originX + 31, rowY - 4, -1);
        }
        context.fill(originX + 119, originY + 38, originX + 195, originY + 53, -15066595);
        ThemedButton.drawLeftAligned(context, textRenderer, "Activity Debug", originX + 121, originY + 41, -1);
    }
}
