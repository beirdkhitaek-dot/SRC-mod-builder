package dev.activityv4.ui.widget;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2fStack;

public final class ThemedButton
extends ButtonWidget {
    static final Style STYLE = Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("activity_v4", "jakarta")));
    boolean panel;

    public ThemedButton(int buttonX, int buttonY, int buttonWidth, String label, Runnable onPress) {
        super(buttonX, buttonY, buttonWidth, 20, net.minecraft.text.Text.literal(label), pressedButton -> onPress.run(), DEFAULT_NARRATION_SUPPLIER);
    }

    public ThemedButton(int buttonX, int buttonY, int buttonWidth, int buttonHeight, String label, Runnable onPress) {
        super(buttonX, buttonY, buttonWidth, buttonHeight, net.minecraft.text.Text.literal(label), clickedButton -> onPress.run(), DEFAULT_NARRATION_SUPPLIER);
        this.panel = true;
    }

    static MutableText text(String content) {
        return net.minecraft.text.Text.literal(content).setStyle(STYLE);
    }

    public static void drawLeftAligned(DrawContext context, TextRenderer textRenderer, String content, int textX, int textY, int color) {
        Matrix3x2fStack matrices = context.getMatrices();
        matrices.pushMatrix();
        try {
            matrices.translate((float)textX, (float)textY).scale(0.5f, 0.5f);
            MutableText styledText = net.minecraft.text.Text.literal(content).setStyle(Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("activity_v4", "jakarta_hd"))));
            context.drawText(textRenderer, styledText, 0, 0, color, false);
        }
        finally {
            matrices.popMatrix();
        }
    }

    public static void drawCentered(DrawContext context, TextRenderer textRenderer, String content, int centerX, int textY, int color) {
        ThemedButton.drawLeftAligned(context, textRenderer, content, centerX - textRenderer.getWidth(ThemedButton.text(content)) / 2, textY, color);
    }

    @Override
    protected void drawIcon(DrawContext context, int mouseX, int mouseY, float tickDelta) {
        boolean highlighted;
        int buttonLeft = this.getX();
        int buttonTop = this.getY();
        int buttonWidth = this.getWidth();
        highlighted = this.isSelected() || this.isFocused();
        if (this.panel) {
            if (highlighted) {
                int buttonHeight = this.getHeight();
                context.fill(buttonLeft + 2, buttonTop + 2, buttonLeft + buttonWidth - 2, buttonTop + buttonHeight - 2, 620735842);
                if (buttonWidth == 87) {
                    context.fill(buttonLeft, buttonTop + 4, buttonLeft + 2, buttonTop + buttonHeight - 4, -31712);
                }
            }
            return;
        }
        context.fill(buttonLeft, buttonTop, buttonLeft + buttonWidth, buttonTop + 20, highlighted ? -31714 : -9619430);
        context.fill(buttonLeft + 1, buttonTop + 1, buttonLeft + buttonWidth - 1, buttonTop + 19, highlighted ? -7718647 : -14870506);
        ThemedButton.drawCentered(context, MinecraftClient.getInstance().textRenderer, this.getMessage().getString(), buttonLeft + buttonWidth / 2, buttonTop + 5, -1);
    }
}
