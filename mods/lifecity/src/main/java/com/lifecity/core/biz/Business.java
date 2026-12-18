package com.lifecity.core.biz;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public final class Business {
    public record DayReport(long day, long revenue, long expenses) { public long profit() { return revenue - expenses; } }
    public static final int MAX_LEVEL = 3;

    /** Same id as its bank account. */
    public UUID id;
    public String name = "Business";
    public BizType type = BizType.CONVENIENCE;
    /** Owner player id, or null when the city runs it (and it is for sale). */
    public UUID owner;
    public UUID poi;
    public int level = 1, markup = 25, unpaidDays;
    public boolean open = true;
    public long revenueToday, expensesToday, lifetimeRevenue;
    public final Map<String, Integer> stock = new LinkedHashMap<>();
    /** Staff: person id -> job id. Players on shift are paid from the business account. */
    public final Map<UUID, String> staff = new LinkedHashMap<>();
    public final ArrayDeque<DayReport> reports = new ArrayDeque<>();

    public boolean cityRun() { return owner == null; }
    public int maxProducts() { return 6 + 4 * level; }
    public int stockCap() { return 100 * level; }
    public int jobSlots() { return type.slots * level; }
    public long salePrice() { return type.basePrice * level; }
    public long upgradeCost() { return level >= MAX_LEVEL ? -1 : type.basePrice / 2 * level; }
    public int totalStock() { int s = 0; for (int v : stock.values()) s += v; return s; }
}
