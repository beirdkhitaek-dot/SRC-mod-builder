package com.lifecity.core.biz;

import com.lifecity.core.bank.Ledger;
import com.lifecity.core.bank.Result;
import com.lifecity.core.bank.TxType;
import com.lifecity.core.bank.Wallet;
import com.lifecity.core.job.Tax;
import com.lifecity.core.market.Catalog;
import com.lifecity.core.market.Market;
import java.util.UUID;

/** Business rules. Prices, stock and payment are always decided here, never by a client. */
public final class BizOps {
    public record Sale(boolean ok, String message, long total, Catalog.Entry entry, int qty) {}
    public static final int MAX_QTY = 64;
    private BizOps() {}

    public static boolean isOpen(Business b, int hour) {
        if (!b.open) return false;
        int o = b.type.openHour, c = b.type.closeHour;
        if (o == 0 && c == 24) return true;
        return o < c ? hour >= o && hour < c : hour >= o || hour < c;
    }

    public static long retailPrice(Business b, Catalog.Entry e, Market m) {
        int markup = b.cityRun() ? 20 : Math.max(0, Math.min(100, b.markup));
        return Math.max(1, Math.round(e.price(m) * (100 + markup) / 100.0));
    }

    /** Sell to a buyer paying by card (account) or cash (wallet). */
    public static Sale sell(Ledger l, Market m, Business b, String key, int qty, UUID buyerAcct, Wallet cash, int hour, int salesTaxPct, long tick) {
        Catalog.Entry e = Catalog.get(key);
        if (e == null || !b.type.products.contains(key) && !b.stock.containsKey(key)) return new Sale(false, "Not sold here.", 0, null, 0);
        if (qty < 1 || qty > MAX_QTY) return new Sale(false, "Quantity must be 1-" + MAX_QTY + ".", 0, e, 0);
        if (!isOpen(b, hour)) return new Sale(false, b.name + " is closed.", 0, e, 0);
        int have = b.stock.getOrDefault(key, 0);
        if (have < qty) return new Sale(false, "Out of stock (" + have + " left).", 0, e, 0);
        long unit = retailPrice(b, e, m);
        long total = Math.multiplyExact(unit, (long) qty);
        Result r = cash != null
            ? l.payFromWallet(cash, b.id, total, TxType.PURCHASE, e.name() + " x" + qty, tick)
            : l.transfer(buyerAcct, b.id, total, TxType.PURCHASE, e.name() + " x" + qty, tick, null);
        if (!r.ok()) return new Sale(false, r.message, 0, e, 0);
        b.stock.merge(key, -qty, Integer::sum);
        if (b.stock.get(key) <= 0) b.stock.remove(key);
        long tax = Tax.sales(total, salesTaxPct);
        if (tax > 0 && l.transfer(b.id, Ledger.TREASURY, tax, TxType.TAX, "Sales tax", tick, null).ok()) b.expensesToday += tax;
        b.revenueToday += total;
        b.lifetimeRevenue += total;
        m.recordSale(e.commodity(), qty);
        return new Sale(true, "Bought " + qty + " x " + e.name() + " for $" + total + ".", total, e, qty);
    }

    /** Owner/manager restock from the wholesaler. */
    public static Result restock(Ledger l, Market m, Business b, String key, int qty, long tick) {
        Catalog.Entry e = Catalog.get(key);
        if (e == null || !b.type.products.contains(key)) return Result.DENIED;
        if (qty < 1 || qty > 200) return Result.INVALID_AMOUNT;
        int have = b.stock.getOrDefault(key, 0);
        if (have + qty > b.stockCap()) return Result.OVERFLOW;
        if (!b.stock.containsKey(key) && b.stock.size() >= b.maxProducts()) return Result.LIMIT;
        long cost = Math.multiplyExact(e.wholesale(m), (long) qty);
        Result r = l.transfer(b.id, Ledger.SUPPLIER, cost, TxType.SUPPLY, "Restock " + e.name() + " x" + qty, tick, null);
        if (!r.ok()) return r;
        b.stock.merge(key, qty, Integer::sum);
        b.expensesToday += cost;
        m.recordSupply(e.commodity(), qty);
        return Result.OK;
    }

    /** City-run shops restock themselves; the treasury covers shortfalls. */
    public static void autoRestock(Ledger l, Market m, Business b, long tick) {
        if (!b.type.retail()) return;
        for (String key : b.type.products) {
            if (b.stock.getOrDefault(key, 0) >= 20) continue;
            Catalog.Entry e = Catalog.get(key); if (e == null) continue;
            int qty = 30; long cost = e.wholesale(m) * qty;
            if (b.cityRun() && l.balance(b.id) < cost) l.transfer(Ledger.TREASURY, b.id, cost, TxType.SUBSIDY, "Supply subsidy", tick, null);
            restock(l, m, b, key, qty, tick);
        }
    }

    /** Buy a city-run business. */
    public static Result purchase(Ledger l, Business b, UUID buyer, long tick) {
        if (!b.cityRun()) return Result.DENIED;
        Result r = l.transfer(buyer, Ledger.TREASURY, b.salePrice(), TxType.PURCHASE, "Bought " + b.name, tick, null);
        if (r.ok()) { b.owner = buyer; b.unpaidDays = 0; }
        return r;
    }
    /** Sell back to the city for 60% of the price (plus any money left in the business account). */
    public static Result sellBack(Ledger l, Business b, long tick) {
        if (b.cityRun()) return Result.DENIED;
        UUID owner = b.owner;
        long payout = Math.round(b.salePrice() * 0.6);
        Result r = l.transfer(Ledger.TREASURY, owner, payout, TxType.SALE, "Sold " + b.name, tick, null);
        if (!r.ok()) return r;
        long left = l.balance(b.id);
        if (left > 0) l.transfer(b.id, owner, left, TxType.TRANSFER, "Closing balance " + b.name, tick, null);
        b.owner = null; b.staff.clear(); b.markup = 25;
        return Result.OK;
    }
    public static Result upgrade(Ledger l, Business b, long tick) {
        long cost = b.upgradeCost();
        if (cost < 0) return Result.LIMIT;
        Result r = l.transfer(b.id, Ledger.TREASURY, cost, TxType.FEE, "Upgrade " + b.name, tick, null);
        if (r.ok()) { b.level++; b.expensesToday += cost; }
        return r;
    }

    /** End-of-day: pay upkeep, file the report, repossess after repeated non-payment. Returns true if repossessed. */
    public static boolean dailyClose(Ledger l, Business b, long day, long tick) {
        long upkeep = b.type.upkeepPerDay * b.level;
        boolean repossessed = false;
        Result r = l.transfer(b.id, Ledger.TREASURY, upkeep, TxType.RENT, "Upkeep " + b.name, tick, null);
        if (r.ok()) { b.expensesToday += upkeep; b.unpaidDays = 0; }
        else if (!b.cityRun()) { if (++b.unpaidDays >= 7) { b.owner = null; b.staff.clear(); b.unpaidDays = 0; repossessed = true; } }
        b.reports.addFirst(new Business.DayReport(day, b.revenueToday, b.expensesToday));
        while (b.reports.size() > 14) b.reports.removeLast();
        b.revenueToday = 0; b.expensesToday = 0;
        return repossessed;
    }
}
