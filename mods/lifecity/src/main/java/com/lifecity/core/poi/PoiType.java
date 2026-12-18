package com.lifecity.core.poi;

/** Kinds of place a city is made from. Admin tools and the generator register these as points of interest. */
public enum PoiType {
    HOME("House", true), APARTMENT("Apartment", true), HOTEL("Hotel", true),
    SUPERMARKET("Supermarket", false), CONVENIENCE("Convenience store", false), RESTAURANT("Restaurant", false),
    CLOTHING("Clothing shop", false), DEALERSHIP("Vehicle dealership", false), GARAGE("Repair garage", false),
    HOSPITAL("Hospital", false), BANK("Bank branch", false), GAS_STATION("Gas station", false),
    FACTORY("Factory", false), FARM("Farm", false), OFFICE("Office", false), MALL("Shopping mall", false),
    POLICE_STATION("Police station", false), FIRE_STATION("Fire station", false), SCHOOL("School", false),
    UNIVERSITY("University", false), AIRPORT("Airport", false), PARK("Park", false), BUS_DEPOT("Bus depot", false),
    TAXI_STAND("Taxi stand", false), DELIVERY_HUB("Delivery hub", false), CONSTRUCTION_SITE("Construction site", false),
    MINE("Mine", false), PRISON("Prison", false), COURTHOUSE("Courthouse", false), CITY_HALL("City hall", false),
    ATM("ATM", false), BUS_STOP("Bus stop", false);

    public final String label;
    public final boolean residential;
    PoiType(String label, boolean residential) { this.label = label; this.residential = residential; }
    public static PoiType parse(String s) {
        if (s == null) return null;
        try { return valueOf(s.trim().toUpperCase(java.util.Locale.ROOT)); } catch (IllegalArgumentException e) { return null; }
    }
}
