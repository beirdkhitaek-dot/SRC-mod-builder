package com.lifecity.core.health;

public enum InjuryType {
    BRUISE("Bruise"), BLEEDING("Bleeding wound"), FRACTURE("Fracture"), BURN("Burn"), ILLNESS("Illness");
    public final String label;
    InjuryType(String label) { this.label = label; }
}
