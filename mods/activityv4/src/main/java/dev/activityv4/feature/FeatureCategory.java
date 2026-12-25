package dev.activityv4.feature;

public enum FeatureCategory {
    BUILDING("Building"),
    BASE_FINDING("Base Finding"),
    MINING("Mining"),
    DEVELOPER("Developer");

    public final String title;

    private FeatureCategory(String displayTitle) {
        this.title = displayTitle;
    }
}
