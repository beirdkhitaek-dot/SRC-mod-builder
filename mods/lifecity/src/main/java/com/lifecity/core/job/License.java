package com.lifecity.core.job;

public enum License {
    DRIVER("Driver's licence", 150), COMMERCIAL("Commercial driver's licence", 600), PILOT("Pilot's licence", 2500),
    FIREARM("Firearms permit", 500), MEDICAL("Medical licence", 1500), SECURITY("Security licence", 300), FOOD_HANDLER("Food handler card", 80);
    public final String label; public final long fee;
    License(String label, long fee) { this.label = label; this.fee = fee; }
}
