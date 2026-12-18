package com.lifecity.core.crime;

public enum CrimeType {
    TRESPASS("Trespassing", 1, 1.0, 100, 1), PROPERTY_DAMAGE("Property damage", 2, 3.0, 250, 2), THEFT("Theft", 2, 4.0, 300, 2),
    ILLEGAL_TRADE("Illegal trading", 2, 4.0, 400, 3), RECKLESS_DRIVING("Reckless driving", 1, 2.0, 200, 1), VEHICLE_THEFT("Vehicle theft", 3, 6.0, 600, 4),
    ASSAULT("Assault", 3, 7.0, 500, 4), HIT_AND_RUN("Hit and run", 3, 7.0, 700, 5), ROBBERY("Robbery", 4, 10.0, 900, 7),
    RESISTING_ARREST("Resisting arrest", 2, 5.0, 300, 3), ESCAPE_CUSTODY("Escaping custody", 3, 8.0, 800, 6), MURDER("Murder", 5, 25.0, 3000, 10);
    public final String label; public final int severity; public final double heat; public final long baseFine; public final int jailMinutes;
    CrimeType(String label, int severity, double heat, long baseFine, int jailMinutes) {
        this.label = label; this.severity = severity; this.heat = heat; this.baseFine = baseFine; this.jailMinutes = jailMinutes;
    }
}
