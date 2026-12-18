package com.lifecity.core.bank;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.UUID;

/**
 * Authoritative double-entry style ledger. Every operation validates amounts, balances, limits and overflow, and
 * may carry an idempotency key so a replayed request cannot be applied twice.
 * <p>Conservation invariant: sum(all account balances) + sum(all wallets) == cashMinted - cashBurned.</p>
 */
public final class Ledger {
    public static final int HISTORY_CAP = 200;
    public static final int KEY_CAP = 4096;
    public static final long MAX_BALANCE = 1_000_000_000_000L;
    public static final UUID TREASURY = new UUID(0, 1);
    public static final UUID SUPPLIER = new UUID(0, 2);
    public static final UUID CENTRAL_BANK = new UUID(0, 3);
    public static final UUID CASH = new UUID(0, 4);

    private final Map<UUID, Account> accounts = new LinkedHashMap<>();
    private final LinkedHashSet<String> seenKeys = new LinkedHashSet<>();
    private long nextTx = 1;
    private long cashMinted;
    private long cashBurned;

    public Ledger() {
        open(TREASURY, AccountType.TREASURY, "City Treasury");
        open(SUPPLIER, AccountType.SYSTEM, "Wholesale Supply");
        open(CENTRAL_BANK, AccountType.SYSTEM, "Central Bank");
    }

    // ---- accounts ----
    public Account open(UUID id, AccountType type, String name) {
        return accounts.computeIfAbsent(id, k -> new Account(id, type, name));
    }
    public Account get(UUID id) { return accounts.get(id); }
    public boolean has(UUID id) { return accounts.containsKey(id); }
    public long balance(UUID id) { Account a = accounts.get(id); return a == null ? 0 : a.balance; }
    public Map<UUID, Account> accounts() { return Collections.unmodifiableMap(accounts); }
    public void restore(Account a) { accounts.put(a.id, a); }
    public long nextTxId() { return nextTx; }
    public long cashMinted() { return cashMinted; }
    public long cashBurned() { return cashBurned; }
    public void restoreCounters(long nextTx, long minted, long burned) {
        this.nextTx = Math.max(1, nextTx); this.cashMinted = Math.max(0, minted); this.cashBurned = Math.max(0, burned);
    }
    public java.util.Set<String> keys() { return Collections.unmodifiableSet(seenKeys); }
    public void restoreKey(String k) { remember(k); }

    // ---- operations ----
    /** Bank-to-bank transfer. */
    public Result transfer(UUID from, UUID to, long amount, TxType type, String memo, long tick, String key) {
        if (amount <= 0 || amount > MAX_BALANCE) return Result.INVALID_AMOUNT;
        if (from == null || to == null) return Result.NO_ACCOUNT;
        if (from.equals(to)) return Result.SAME_ACCOUNT;
        Account a = accounts.get(from), b = accounts.get(to);
        if (a == null || b == null) return Result.NO_ACCOUNT;
        if ((a.frozen && !a.type.allowsNegative) || (b.frozen && !b.type.allowsNegative)) return Result.FROZEN;
        if (key != null && seenKeys.contains(key)) return Result.DUPLICATE;
        if (!a.type.allowsNegative && a.balance < amount) return Result.INSUFFICIENT;
        if (!b.type.allowsNegative && b.balance + amount > MAX_BALANCE) return Result.OVERFLOW;
        a.balance -= amount;
        b.balance += amount;
        Tx tx = new Tx(nextTx++, tick, from, to, amount, type, clip(memo));
        a.push(tx);
        b.push(tx);
        remember(key);
        return Result.OK;
    }

    /** Move cash from a wallet into an account. */
    public Result deposit(Wallet w, UUID acct, long amount, long tick, String key) {
        if (amount <= 0 || amount > MAX_BALANCE) return Result.INVALID_AMOUNT;
        Account a = accounts.get(acct);
        if (a == null) return Result.NO_ACCOUNT;
        if (a.frozen) return Result.FROZEN;
        if (key != null && seenKeys.contains(key)) return Result.DUPLICATE;
        if (w.cash < amount) return Result.NO_CASH;
        if (!a.type.allowsNegative && a.balance + amount > MAX_BALANCE) return Result.OVERFLOW;
        w.cash -= amount;
        a.balance += amount;
        a.push(new Tx(nextTx++, tick, CASH, acct, amount, TxType.DEPOSIT, "ATM deposit"));
        remember(key);
        return Result.OK;
    }

    /** Move money from an account into a wallet, honouring an optional daily limit (0 = none). */
    public Result withdraw(Wallet w, UUID acct, long amount, long tick, String key, long dailyLimit, long day) {
        if (amount <= 0 || amount > MAX_BALANCE) return Result.INVALID_AMOUNT;
        Account a = accounts.get(acct);
        if (a == null) return Result.NO_ACCOUNT;
        if (a.frozen) return Result.FROZEN;
        if (key != null && seenKeys.contains(key)) return Result.DUPLICATE;
        if (!a.type.allowsNegative && a.balance < amount) return Result.INSUFFICIENT;
        if (a.withdrawDay != day) { a.withdrawDay = day; a.withdrawnToday = 0; }
        if (dailyLimit > 0 && a.withdrawnToday + amount > dailyLimit) return Result.LIMIT;
        if (w.cash + amount > MAX_BALANCE) return Result.OVERFLOW;
        a.balance -= amount;
        a.withdrawnToday += amount;
        w.cash += amount;
        a.push(new Tx(nextTx++, tick, acct, CASH, amount, TxType.WITHDRAW, "ATM withdrawal"));
        remember(key);
        return Result.OK;
    }

    /** Pay an account directly from a wallet (cash sale). Nothing is created or destroyed. */
    public Result payFromWallet(Wallet w, UUID acct, long amount, TxType type, String memo, long tick) {
        if (amount <= 0 || amount > MAX_BALANCE) return Result.INVALID_AMOUNT;
        Account a = accounts.get(acct);
        if (a == null) return Result.NO_ACCOUNT;
        if (a.frozen) return Result.FROZEN;
        if (w.cash < amount) return Result.NO_CASH;
        if (!a.type.allowsNegative && a.balance + amount > MAX_BALANCE) return Result.OVERFLOW;
        w.cash -= amount; a.balance += amount;
        a.push(new Tx(nextTx++, tick, CASH, acct, amount, type, clip(memo)));
        return Result.OK;
    }

    /** Create bank money in an account (salaries of city jobs, subsidies, loans). Funded by the central bank account. */
    public Result mintToAccount(UUID acct, long amount, TxType type, String memo, long tick) {
        return transfer(CENTRAL_BANK, acct, amount, type, memo, tick, null);
    }

    /** Create physical cash (e.g. admin command). Tracked so the conservation invariant holds. */
    public Result mintCash(Wallet w, long amount) {
        if (amount <= 0 || amount > MAX_BALANCE || w.cash + amount > MAX_BALANCE) return Result.INVALID_AMOUNT;
        w.cash += amount; cashMinted += amount; return Result.OK;
    }

    /** Destroy physical cash. */
    public Result burnCash(Wallet w, long amount) {
        if (amount <= 0) return Result.INVALID_AMOUNT;
        if (w.cash < amount) return Result.NO_CASH;
        w.cash -= amount; cashBurned += amount; return Result.OK;
    }

    /** Pay in cash between two wallets (player-to-player trade, shop cash sale). */
    public static Result payCash(Wallet from, Wallet to, long amount) {
        if (amount <= 0 || amount > MAX_BALANCE) return Result.INVALID_AMOUNT;
        if (from == to) return Result.SAME_ACCOUNT;
        if (from.cash < amount) return Result.NO_CASH;
        if (to.cash + amount > MAX_BALANCE) return Result.OVERFLOW;
        from.cash -= amount; to.cash += amount; return Result.OK;
    }

    /** Sum of all account balances (system accounts included, which may be negative). */
    public long sumBalances() { long s = 0; for (Account a : accounts.values()) s += a.balance; return s; }

    /** Money held by people and businesses (excludes system and treasury). */
    public long publicMoneySupply() {
        long s = 0;
        for (Account a : accounts.values()) if (a.type == AccountType.PERSONAL || a.type == AccountType.BUSINESS) s += a.balance;
        return s;
    }

    private void remember(String key) {
        if (key == null) return;
        seenKeys.add(key);
        while (seenKeys.size() > KEY_CAP) { var it = seenKeys.iterator(); it.next(); it.remove(); }
    }
    private static String clip(String s) { return s == null ? "" : (s.length() > 80 ? s.substring(0, 80) : s); }
}
