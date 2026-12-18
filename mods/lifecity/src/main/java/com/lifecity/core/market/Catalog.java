package com.lifecity.core.market;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Everything that can be sold in shops. Keys are stable ids stored in saves and sent by the client; prices are always
 * computed server-side from the {@link Market}.
 */
public final class Catalog {
    /** @param item registry id of the item given to the buyer; @param dye leather dye colour or -1 */
    public record Entry(String key, String name, String item, Commodity commodity, double factor, int dye) {
        public long price(Market m) { return Math.max(1, Math.round(m.price(commodity) * factor)); }
        public long wholesale(Market m) { return Math.max(1, Math.round(m.wholesale(commodity) * factor)); }
    }
    private static final Map<String, Entry> ENTRIES = new LinkedHashMap<>();
    private static void add(String key, String name, String item, Commodity c, double f) { ENTRIES.put(key, new Entry(key, name, item, c, f, -1)); }
    private static void dyed(String key, String name, String item, double f, int rgb) { ENTRIES.put(key, new Entry(key, name, item, Commodity.CLOTHING, f, rgb)); }
    static {
        add("bread", "Bread", "minecraft:bread", Commodity.FOOD, 0.8);
        add("apple", "Apple", "minecraft:apple", Commodity.FOOD, 0.4);
        add("baked_potato", "Baked potato", "minecraft:baked_potato", Commodity.FOOD, 0.6);
        add("cooked_beef", "Steak", "minecraft:cooked_beef", Commodity.MEAL, 0.9);
        add("cooked_chicken", "Roast chicken", "minecraft:cooked_chicken", Commodity.MEAL, 0.8);
        add("burger", "Burger", "lifecity:burger", Commodity.MEAL, 0.8);
        add("pizza_slice", "Pizza slice", "lifecity:pizza_slice", Commodity.MEAL, 0.6);
        add("salad", "Salad", "lifecity:salad", Commodity.MEAL, 0.7);
        add("water_bottle", "Water bottle", "lifecity:water_bottle", Commodity.DRINK, 0.4);
        add("coffee", "Coffee", "lifecity:coffee", Commodity.DRINK, 0.6);
        add("energy_drink", "Energy drink", "lifecity:energy_drink", Commodity.DRINK, 0.9);
        add("soap", "Soap", "lifecity:soap", Commodity.GROCERIES, 0.25);
        add("bandage", "Bandage", "lifecity:bandage", Commodity.MEDICINE, 0.4);
        add("painkiller", "Painkillers", "lifecity:painkiller", Commodity.MEDICINE, 0.6);
        add("medkit", "Medical kit", "lifecity:medkit", Commodity.MEDICINE, 1.8);
        add("fuel_can", "Fuel can (20 L)", "lifecity:fuel_can", Commodity.FUEL, 20);
        add("repair_kit", "Repair kit", "lifecity:repair_kit", Commodity.PARTS, 2.0);
        add("extinguisher", "Fire extinguisher", "lifecity:fire_extinguisher", Commodity.PARTS, 2.5);
        add("handcuffs", "Handcuffs", "lifecity:handcuffs", Commodity.PARTS, 1.5);
        add("notebook", "Detective notebook", "lifecity:notebook", Commodity.SERVICE, 1.2);
        add("smartphone", "Smartphone", "lifecity:smartphone", Commodity.ELECTRONICS, 1.0);
        add("torch", "Torch", "minecraft:torch", Commodity.MATERIALS, 0.2);
        add("oak_planks", "Oak planks", "minecraft:oak_planks", Commodity.MATERIALS, 0.25);
        add("iron_pickaxe", "Iron pickaxe", "minecraft:iron_pickaxe", Commodity.MATERIALS, 12);
        add("iron_axe", "Iron axe", "minecraft:iron_axe", Commodity.MATERIALS, 12);
        add("iron_hoe", "Iron hoe", "minecraft:iron_hoe", Commodity.MATERIALS, 10);
        dyed("tee_red", "Red T-shirt", "minecraft:leather_chestplate", 0.9, 0xB02E26);
        dyed("tee_blue", "Blue T-shirt", "minecraft:leather_chestplate", 0.9, 0x3C44AA);
        dyed("tee_white", "White T-shirt", "minecraft:leather_chestplate", 0.9, 0xF0F0F0);
        dyed("jeans", "Jeans", "minecraft:leather_leggings", 1.2, 0x2F4F8F);
        dyed("sneakers", "Sneakers", "minecraft:leather_boots", 1.1, 0xE0E0E0);
        dyed("cap", "Baseball cap", "minecraft:leather_helmet", 0.7, 0x1D1D21);
        dyed("work_vest", "Hi-vis work vest", "minecraft:leather_chestplate", 1.0, 0xF9801D);
        dyed("suit_jacket", "Suit jacket", "minecraft:leather_chestplate", 2.5, 0x2B2B33);
    }
    private Catalog() {}
    public static Entry get(String key) { return key == null ? null : ENTRIES.get(key); }
    public static Map<String, Entry> all() { return Collections.unmodifiableMap(ENTRIES); }
}
