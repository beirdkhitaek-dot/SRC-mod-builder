package com.lifecity.core.prop;

import com.lifecity.core.bank.Ledger;
import com.lifecity.core.bank.Result;
import com.lifecity.core.bank.TxType;
import java.util.UUID;

public final class PropOps {
    public static final int EVICT_AFTER_DAYS = 3, POWER_OFF_DAYS = 7, FORECLOSE_DAYS = 14;
    private PropOps() {}

    public static Result buy(Ledger l, Property p, UUID buyer, long tick) {
        if (!p.forSale) return Result.DENIED;
        if (buyer.equals(p.owner)) return Result.SAME_ACCOUNT;
        UUID seller = p.owner == null ? Ledger.TREASURY : p.owner;
        Result r = l.transfer(buyer, seller, p.price, TxType.PURCHASE, "Bought " + p.name, tick, null);
        if (r.ok()) { p.owner = buyer; p.forSale = false; p.tenant = null; p.keys.clear(); p.unpaidDays = 0; p.powerOn = true; p.forRent = false; }
        return r;
    }

    public static Result rent(Ledger l, Property p, UUID tenant, long tick) {
        if (!p.forRent || p.tenant != null) return Result.DENIED;
        if (tenant.equals(p.owner)) return Result.SAME_ACCOUNT;
        UUID landlord = p.owner == null ? Ledger.TREASURY : p.owner;
        Result r = l.transfer(tenant, landlord, p.rent * 2, TxType.RENT, "Deposit + first day " + p.name, tick, null);
        if (r.ok()) { p.tenant = tenant; p.forRent = false; p.unpaidDays = 0; p.keys.clear(); }
        return r;
    }

    public static Result leave(Property p, UUID tenant) {
        if (!tenant.equals(p.tenant)) return Result.DENIED;
        p.tenant = null; p.keys.clear(); p.forRent = true; p.unpaidDays = 0; return Result.OK;
    }

    /** Daily billing: rent (tenant -> landlord) and utilities / property tax. Returns a short event string or null. */
    public static String dailyBilling(Ledger l, Property p, long tick) {
        String event = null;
        UUID landlord = p.owner == null ? Ledger.TREASURY : p.owner;
        if (p.tenant != null) {
            if (l.transfer(p.tenant, landlord, p.rent, TxType.RENT, "Rent " + p.name, tick, null).ok()) p.unpaidDays = 0;
            else if (++p.unpaidDays >= EVICT_AFTER_DAYS) { event = "evicted"; p.tenant = null; p.keys.clear(); p.forRent = true; p.unpaidDays = 0; }
        }
        UUID payer = p.resident();
        if (payer != null && !p.hotel()) {
            long tax = Math.max(1, Math.round(p.price * 0.0004));
            boolean paid = l.transfer(payer, Ledger.TREASURY, p.utilities() + (p.tenant == null ? tax : 0), TxType.UTILITY, "Utilities " + p.name, tick, null).ok();
            if (paid) { if (!p.powerOn) p.powerOn = true; if (p.tenant == null) p.unpaidDays = 0; }
            else if (p.tenant == null) {
                p.unpaidDays++;
                if (p.unpaidDays >= FORECLOSE_DAYS) { p.owner = null; p.keys.clear(); p.forSale = true; p.powerOn = true; p.unpaidDays = 0; event = "foreclosed"; }
                else if (p.unpaidDays >= POWER_OFF_DAYS) { p.powerOn = false; event = "power cut"; }
            }
        }
        return event;
    }

    public static Result upgrade(Ledger l, Property p, UUID payer, long tick) {
        long cost = p.upgradeCost();
        if (cost < 0) return Result.LIMIT;
        if (!payer.equals(p.owner)) return Result.DENIED;
        Result r = l.transfer(payer, Ledger.TREASURY, cost, TxType.FEE, "Upgrade " + p.name, tick, null);
        if (r.ok()) { p.level++; p.storageSlots = Math.min(54, p.storageSlots + 9); }
        return r;
    }
}
