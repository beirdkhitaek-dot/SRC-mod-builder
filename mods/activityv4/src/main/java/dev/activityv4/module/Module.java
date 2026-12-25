package dev.activityv4.module;

import dev.activityv4.access.AccessManager;
import dev.activityv4.module.setting.NumberSetting;
import dev.activityv4.module.setting.Setting;
import dev.activityv4.util.InputEdit;
import dev.activityv4.util.Reaction;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

@Environment(value=EnvType.CLIENT)
public abstract class Module {
    public static final int NO_KEY = -1;
    protected final MinecraftClient client = MinecraftClient.getInstance();
    private final String name;
    private final String description;
    private final Category category;
    private final List<Setting<?>> settings = new ArrayList();
    private boolean enabled;
    private boolean remembersState;
    private int key;
    private String warning;

    protected Module(String displayName, String summary, Category moduleCategory) {
        this(displayName, summary, moduleCategory, -1);
    }

    protected Module(String displayName, String summary, Category moduleCategory, int defaultKey) {
        this.name = displayName;
        this.description = summary;
        this.category = moduleCategory;
        this.key = defaultKey;
    }

    protected <S extends Setting<?>> S add(S setting) {
        this.settings.add(setting);
        return setting;
    }

    protected Reaction reaction(String actionDescription, double defaultMinimum, double defaultMaximum) {
        NumberSetting minimumSetting = this.add(new NumberSetting("Min Reaction", "Shortest wait before " + actionDescription + ", in seconds. Each wait is picked at random between Min and Max.", defaultMinimum, 0.0, 1.0, 0.01));
        NumberSetting maximumSetting = this.add(new NumberSetting("Max Reaction", "Longest wait before " + actionDescription + ", in seconds. Each wait is picked at random between Min and Max.", defaultMaximum, 0.0, 1.0, 0.01));
        return new Reaction(minimumSetting, maximumSetting);
    }

    public void toggle() {
        this.setEnabled(!this.enabled);
    }

    public void setEnabled(boolean shouldEnable) {
        if (shouldEnable && !AccessManager.allowed(this.name)) {
            return;
        }
        if (this.enabled != shouldEnable) {
            this.enabled = shouldEnable;
            if (shouldEnable) {
                this.onEnable();
            } else {
                this.onDisable();
            }
        }
    }

    protected void onEnable() {
    }

    protected void onDisable() {
    }

    public void onTick() {
    }

    public void onClientTick() {
    }

    public void onFrame(float tickDelta) {
    }

    public void onRender3D(WorldRenderContext renderContext) {
    }

    public void onRenderHud(DrawContext drawContext, RenderTickCounter tickCounter) {
    }

    public void onMovementInput(InputEdit movementInput) {
    }

    public boolean showInGui() {
        return true;
    }

    protected void enabledByDefault() {
        this.enabled = true;
        this.remembersState = true;
    }

    public boolean remembersState() {
        return this.remembersState;
    }

    protected void setWarning(String warningText) {
        this.warning = warningText;
    }

    public String getWarning() {
        return this.warning;
    }

    public String getName() {
        return this.name;
    }

    public String getDescription() {
        return this.description;
    }

    public Category getCategory() {
        return this.category;
    }

    public List<Setting<?>> getSettings() {
        return Collections.unmodifiableList(this.settings);
    }

    public boolean isEnabled() {
        return this.enabled;
    }

    public int getKey() {
        return this.key;
    }

    public void setKey(int keyCode) {
        this.key = keyCode;
    }
}
