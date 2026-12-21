package dev.ferroe.module;

public enum Category {
    COMBAT("Combat", "combat"),
    MISC("Misc", "misc"),
    DONUT("Donut", "donut"),
    RENDER("Render", "render"),
    CLIENT("Client", "client"),
    ADDON("Addons", "misc");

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
