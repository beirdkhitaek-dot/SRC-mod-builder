package com.lifecity.core.biz;

import com.lifecity.core.poi.PoiType;
import java.util.List;

/** Business archetypes: what they sell, when they open, what they cost and how many staff they employ. */
public enum BizType {
    SUPERMARKET(PoiType.SUPERMARKET, 30000, 6, 22, 60, 4, "cashier", List.of("bread", "apple", "baked_potato", "cooked_chicken", "water_bottle", "coffee", "soap", "bandage", "painkiller", "pizza_slice", "salad")),
    CONVENIENCE(PoiType.CONVENIENCE, 15000, 0, 24, 30, 2, "cashier", List.of("bread", "apple", "water_bottle", "coffee", "energy_drink", "soap", "painkiller", "bandage")),
    RESTAURANT(PoiType.RESTAURANT, 35000, 8, 23, 70, 4, "restaurant_worker", List.of("burger", "pizza_slice", "salad", "cooked_beef", "coffee", "water_bottle")),
    CLOTHING(PoiType.CLOTHING, 28000, 9, 20, 50, 2, "cashier", List.of("tee_red", "tee_blue", "tee_white", "jeans", "sneakers", "cap", "work_vest", "suit_jacket")),
    DEALERSHIP(PoiType.DEALERSHIP, 90000, 9, 18, 120, 3, "shop_manager", List.of("repair_kit", "fuel_can")),
    GARAGE(PoiType.GARAGE, 45000, 8, 18, 60, 3, "mechanic", List.of("repair_kit", "fuel_can")),
    HOSPITAL(PoiType.HOSPITAL, 250000, 0, 24, 400, 8, "nurse", List.of("bandage", "medkit", "painkiller")),
    HOTEL(PoiType.HOTEL, 110000, 0, 24, 150, 3, "cashier", List.of("coffee", "water_bottle", "soap")),
    BANK(PoiType.BANK, 120000, 9, 16, 160, 3, "office_employee", List.of()),
    GAS_STATION(PoiType.GAS_STATION, 65000, 0, 24, 80, 2, "cashier", List.of("fuel_can", "coffee", "energy_drink", "water_bottle", "bread")),
    FACTORY(PoiType.FACTORY, 160000, 6, 18, 220, 8, "factory_worker", List.of()),
    FARM(PoiType.FARM, 40000, 5, 19, 50, 3, "farmer", List.of("bread", "apple", "baked_potato")),
    OFFICE(PoiType.OFFICE, 80000, 8, 18, 100, 5, "office_employee", List.of()),
    MALL(PoiType.MALL, 200000, 9, 21, 300, 6, "security_guard", List.of("smartphone", "tee_red", "tee_blue", "jeans", "sneakers", "burger", "coffee"));

    public final PoiType poi;
    public final long basePrice, upkeepPerDay;
    public final int openHour, closeHour, slots;
    public final String mainJob;
    public final List<String> products;

    BizType(PoiType poi, long price, int open, int close, long upkeep, int slots, String mainJob, List<String> products) {
        this.poi = poi; this.basePrice = price; this.openHour = open; this.closeHour = close; this.upkeepPerDay = upkeep; this.slots = slots; this.mainJob = mainJob; this.products = products;
    }
    public static BizType forPoi(PoiType t) { for (BizType b : values()) if (b.poi == t) return b; return null; }
    public boolean retail() { return !products.isEmpty(); }
}
