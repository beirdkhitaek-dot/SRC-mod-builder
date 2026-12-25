package dev.activityv4.ui.screen;

import dev.activityv4.ExplorationInit;
import dev.activityv4.ui.hud.HudBadge;
import dev.activityv4.ui.widget.DashboardStyle;
import dev.activityv4.ui.widget.HomeMenuLabels;
import dev.activityv4.ui.widget.ThemedButton;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class HomeMenuScreen
extends Screen {
    public static final Identifier badge = HomeMenuScreen.texture("badge");
    static final Identifier[] panels = new Identifier[]{HomeMenuScreen.texture("panel0"), HomeMenuScreen.texture("panel1"), HomeMenuScreen.texture("panel2"), HomeMenuScreen.texture("panel3")};

    static Identifier texture(String textureName) {
        String fileName = textureName;
        return Identifier.of("activity_v4", "textures/gui/" + fileName + ".png");
    }

    public HomeMenuScreen() {
        super(Text.literal("Activity V4"));
    }

    static void home() {
        MinecraftClient.getInstance().setScreen(new HomeMenuScreen());
    }

    void section(int sectionIndex) {
        ActivityMenuScreen sectionScreen = new ActivityMenuScreen();
        this.client.setScreen(sectionScreen);
        sectionScreen.enter(sectionIndex);
    }

    void button(int offsetX, int offsetY, int buttonWidth, int buttonHeight, String label, Runnable onPress) {
        this.addDrawableChild(new ThemedButton(this.width / 2 - 156 + offsetX, this.height / 2 - 100 + offsetY, buttonWidth, buttonHeight, label, onPress));
    }

    @Override
    protected void init() {
        String[] sectionNames = new String[]{"Activity V4", "Markers", "Auto RTP", "Activity Debug"};
        for (int index = 0; index < 4; ++index) {
            int sectionId = index;
            this.button(6, 50 + index * 24, 87, 22, sectionNames[index], () -> this.section(sectionId));
        }
        this.button(6, 169, 87, 24, "Settings", () -> FinderVisualsScreen.open(this, 4));
        this.button(121, 73, 82, 22, "Toggle detection", () -> ExplorationInit.sightings.toggle());
        this.button(260, 115, 34, 21, "Toggle HUD", () -> {
            HudBadge.visible = !HudBadge.visible;
            HudBadge.save();
        });
        this.button(180, 117, 65, 17, "Reset position", HudBadge::reset);
        this.button(283, 6, 20, 20, "Close", this::close);
        DraggableScreens.layout(this);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float tickDelta) {
        int panelVariant = (ExplorationInit.sightings.isEnabled() ? 1 : 0) + (HudBadge.visible ? 2 : 0);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, panels[panelVariant], this.width / 2 - 156 + DraggableScreens.screenOffsetX(this), this.height / 2 - 100 + DraggableScreens.screenOffsetY(this), 0.0f, 0.0f, 312, 200, 312, 200);
        HomeMenuLabels.paint(context, MinecraftClient.getInstance().textRenderer, this.width / 2 - 156 + DraggableScreens.screenOffsetX(this), this.height / 2 - 100 + DraggableScreens.screenOffsetY(this));
        DashboardStyle.round(context, this.width / 2 - 9 + DraggableScreens.screenOffsetX(this), this.height / 2 - 97 + DraggableScreens.screenOffsetY(this), 18, 2, 1, -11184804);
        super.render(context, mouseX, mouseY, tickDelta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
