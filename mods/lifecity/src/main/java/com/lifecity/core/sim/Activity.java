package com.lifecity.core.sim;

public enum Activity {
    SLEEP("sleeping"), HOME("at home"), COMMUTE_WORK("heading to work"), WORK("working"), LUNCH("on a break"),
    SHOP("shopping"), SOCIAL("out with friends"), RECREATE("relaxing"), COMMUTE_HOME("heading home");
    public final String label;
    Activity(String label) { this.label = label; }
}
