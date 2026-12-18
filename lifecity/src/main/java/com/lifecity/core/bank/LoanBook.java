package com.lifecity.core.bank;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Loans, interest, automatic repayment and credit history. All amounts are validated against the {@link Ledger}. */
public final class LoanBook {
    public static final int DEFAULT_AFTER_MISSED = 5;
    public static final int MIN_TERM = 5, MAX_TERM = 60;
    private final Map<Long, Loan> loans = new LinkedHashMap<>();
    private final Map<UUID, CreditFile> credit = new LinkedHashMap<>();
    private long nextId = 1;
    public long badDebt;

    public Map<Long, Loan> loans() { return Collections.unmodifiableMap(loans); }
    public Map<UUID, CreditFile> credits() { return Collections.unmodifiableMap(credit); }
    public CreditFile credit(UUID id) { return credit.computeIfAbsent(id, k -> new CreditFile()); }
    public void restore(Loan l) { loans.put(l.id, l); nextId = Math.max(nextId, l.id + 1); }
    public void restoreCredit(UUID id, CreditFile f) { credit.put(id, f); }
    public long nextId() { return nextId; }
    public void restoreNextId(long n) { nextId = Math.max(nextId, n); }

    public List<Loan> active(UUID borrower) {
        List<Loan> out = new ArrayList<>();
        for (Loan l : loans.values()) if (l.borrower.equals(borrower) && !l.paidOff && !l.defaulted) out.add(l);
        return out;
    }
    public long outstanding(UUID borrower) { long s = 0; for (Loan l : active(borrower)) s += l.balance; return s; }
    public boolean hasDefault(UUID borrower) { for (Loan l : loans.values()) if (l.borrower.equals(borrower) && l.defaulted) return true; return false; }

    /** Maximum principal a borrower with this score may hold in total. */
    public static long creditCeiling(int score) {
        if (score < 500) return 0; if (score < 580) return 2_000; if (score < 650) return 10_000;
        if (score < 720) return 25_000; if (score < 780) return 50_000; return 100_000;
    }
    public static int aprBp(int score) { if (score >= 720) return 900; if (score >= 650) return 1300; if (score >= 580) return 1900; return 2800; }
    public long availableCredit(UUID borrower) {
        if (hasDefault(borrower)) return 0;
        return Math.max(0, creditCeiling(credit(borrower).score) - outstanding(borrower));
    }

    /** Approve and disburse a loan. Returns the loan on success, otherwise a reason in {@code reason[0]}. */
    public Loan apply(Ledger ledger, UUID borrower, long amount, int termDays, long tick, String[] reason) {
        if (!ledger.has(borrower)) { reason[0] = "No bank account."; return null; }
        if (amount < 100) { reason[0] = "Minimum loan is $100."; return null; }
        if (termDays < MIN_TERM || termDays > MAX_TERM) { reason[0] = "Term must be " + MIN_TERM + "-" + MAX_TERM + " days."; return null; }
        if (ledger.get(borrower).frozen) { reason[0] = "Account frozen."; return null; }
        if (hasDefault(borrower)) { reason[0] = "You have a defaulted loan."; return null; }
        if (active(borrower).size() >= 3) { reason[0] = "Too many active loans."; return null; }
        long avail = availableCredit(borrower);
        if (amount > avail) { reason[0] = "Credit limit: you can borrow up to $" + avail + "."; return null; }
        int apr = aprBp(credit(borrower).score);
        Loan l = new Loan();
        l.id = nextId++; l.borrower = borrower; l.principal = amount; l.balance = amount;
        l.aprBp = apr; l.termDays = termDays; l.takenTick = tick;
        long totalInterest = ceilDiv(amount * apr * termDays, 10_000L * 365L);
        l.dailyPayment = Math.max(1, ceilDiv(amount + totalInterest, termDays));
        Result r = ledger.transfer(Ledger.CENTRAL_BANK, borrower, amount, TxType.LOAN_DISBURSE, "Loan #" + l.id, tick, null);
        if (!r.ok()) { nextId--; reason[0] = r.message; return null; }
        loans.put(l.id, l);
        return l;
    }

    /** Voluntary repayment. Returns the amount actually paid. */
    public long repay(Ledger ledger, long loanId, long amount, long tick) {
        Loan l = loans.get(loanId);
        if (l == null || l.paidOff || l.defaulted || amount <= 0) return 0;
        long pay = Math.min(Math.min(amount, l.balance), ledger.balance(l.borrower));
        if (pay <= 0) return 0;
        if (!ledger.transfer(l.borrower, Ledger.CENTRAL_BANK, pay, TxType.LOAN_REPAY, "Loan #" + l.id, tick, null).ok()) return 0;
        l.balance -= pay;
        if (l.balance <= 0) { l.paidOff = true; credit(l.borrower).adjust(+15); }
        return pay;
    }

    /** One game-day: accrue interest, auto-pay, record on-time/missed, default after repeated misses. */
    public void dailyCycle(Ledger ledger, long tick) {
        for (Loan l : new ArrayList<>(loans.values())) {
            if (l.paidOff || l.defaulted) continue;
            l.ageDays++;
            long interest = Math.max(1, ceilDiv(l.balance * l.aprBp, 10_000L * 365L));
            l.balance += interest;
            long due = Math.min(l.dailyPayment, l.balance);
            CreditFile cf = credit(l.borrower);
            if (ledger.transfer(l.borrower, Ledger.CENTRAL_BANK, due, TxType.LOAN_REPAY, "Auto-pay loan #" + l.id, tick, null).ok()) {
                l.balance -= due; l.consecutiveMissed = 0; cf.onTime++; cf.adjust(+1);
                if (l.balance <= 0) { l.paidOff = true; cf.adjust(+15); }
            } else {
                l.consecutiveMissed++; cf.missed++; cf.adjust(-8);
                if (l.consecutiveMissed >= DEFAULT_AFTER_MISSED) {
                    long seize = Math.min(l.balance, Math.max(0, ledger.balance(l.borrower)));
                    if (seize > 0) ledger.transfer(l.borrower, Ledger.CENTRAL_BANK, seize, TxType.LOAN_REPAY, "Collections loan #" + l.id, tick, null);
                    badDebt += Math.max(0, l.balance - seize);
                    l.balance = 0; l.defaulted = true; cf.defaults++; cf.adjust(-80);
                }
            }
        }
    }

    private static long ceilDiv(long a, long b) { return (a + b - 1) / b; }
}
