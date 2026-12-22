package dev.ferroe.module;

public enum Category {
    COMBAT("Combat", "combat"),
    MISC("Misc", "misc"),
    DONUT("Donut", "donut"),
    RENDER("Render", "render"),
    CLIENT("Client", "client"),
    ADDON("Addons", "misc"),
    CHUKL_VISUAL("Chukl Visual", "render");

    /** Addon categories are shown under the Addons switch in the menus. */
    public boolean isAddon() {
        return this == ADDON || this == CHUKL_VISUAL;
    }

    private final String displayName;
    private final String iconId;

    Category(String displayName, String iconId) {
        this.displayName = displayName;
        this.iconId = iconId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getIconId() {
        return iconId;
    }
}
