package dev.activityv4.feature;

import dev.activityv4.feature.option.SettingsChangeNotifier;
import net.minecraft.client.util.InputUtil;

public final class ModuleKeybind {
    public static final int UNBOUND = -1;
    private volatile int keyCode = -1;

    public int getKeyCode() {
        return this.keyCode;
    }

    public boolean isBound() {
        return this.keyCode != -1;
    }

    public void setKeyCode(int newKeyCode) {
        if (this.keyCode != newKeyCode) {
            this.keyCode = newKeyCode;
            SettingsChangeNotifier.notifyChanged();
        }
    }

    void loadKeyCode(int savedKeyCode) {
        this.keyCode = savedKeyCode;
    }

    public void unbind() {
        this.setKeyCode(-1);
    }

    public boolean matches(int pressedKeyCode) {
        return this.keyCode != -1 && this.keyCode == pressedKeyCode;
    }

    public String keyLabel() {
        return this.keyCode == -1 ? "None" : InputUtil.Type.KEYSYM.createFromCode(this.keyCode).getLocalizedText().getString();
    }
}
