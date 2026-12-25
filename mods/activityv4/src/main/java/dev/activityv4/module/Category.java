package dev.activityv4.module;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(value=EnvType.CLIENT)
public enum Category {
    COMBAT("Combat"),
    BETA("Beta"),
    TESTER("Tester"),
    DONUT("Donut"),
    VISUAL("Visual"),
    MISC("Misc"),
    RENDER("Render"),
    CLIENT("Client");

    private final String displayName;

    private Category(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return this.displayName;
    }
}
