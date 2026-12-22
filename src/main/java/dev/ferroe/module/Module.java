package dev.ferroe.module;

import dev.ferroe.settings.KeybindSetting;
import dev.ferroe.settings.Setting;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;

public abstract class Module {
    private final String name;
    private final String description;
    private final Category category;
    private final KeybindSetting keybind;
    private final List<Setting<?>> settings = new ArrayList<>();
    private boolean enabled;
    private BiConsumer<Module, Boolean> toggleCallback;

    protected Module(String name, String description, Category category) {
        this.name = name;
        this.description = description;
        this.category = category;
        this.keybind = new KeybindSetting("Keybind", "Toggles " + name, -1);
    }

    protected <S extends Setting<?>> S addSetting(S setting) {
        settings.add(setting);
        return setting;
    }

    public String getName() { return name; }
    public String getDescription() { return description; }
    public Category getCategory() { return category; }
    public KeybindSetting getKeybind() { return keybind; }
    public List<Setting<?>> getSettings() { return Collections.unmodifiableList(settings); }
    public boolean isEnabled() { return enabled; }

    /** Whether this module appears in the HUD enabled-modules arraylist. */
    public boolean showsInArrayList() {
        return true;
    }

    public void setEnabled(boolean enabled) {
        if (this.enabled != enabled) {
            this.enabled = enabled;
            try {
                if (enabled) onEnable();
                else onDisable();
            } catch (Throwable ignored) {
                // Keep the toggled state even if a module mishandles menu/world-null setup.
            }
            if (toggleCallback != null) {
                try {
                    toggleCallback.accept(this, enabled);
                } catch (Throwable ignored) {
                }
            }
        }
    }

    void setToggleCallback(BiConsumer<Module, Boolean> callback) {
        this.toggleCallback = callback;
    }

    public void toggle() {
        setEnabled(!enabled);
    }

    protected void onEnable() {}
    protected void onDisable() {}
    public void onTick() {}
    public boolean onKeyPress(int keyCode) { return false; }
}
