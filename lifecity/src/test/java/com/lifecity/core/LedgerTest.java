package com.lifecity.core;

import static org.junit.jupiter.api.Assertions.*;

import com.lifecity.core.bank.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class LedgerTest {
    private static final UUID A = UUID.randomUUID(), B = UUID.randomUUID();

    private Ledger ledger() {
        Ledger l = new Ledger();
        l.open(A, AccountType.PERSONAL, "A"); l.open(B, AccountType.PERSONAL, "B");
        assertTrue(l.mintToAccount(A, 1000, TxType.ADJUST, "seed", 0).ok());
        return l;
    }

    @Test void transferMovesMoney() {
        Ledger l = ledger();
        assertEquals(Result.OK, l.transfer(A, B, 300, TxType.TRANSFER, "x", 1, null));
        assertEquals(700, l.balance(A)); assertEquals(300, l.balance(B));
    }
    @Test void rejectsInvalidAndOverdraft() {
        Ledger l = ledger();
        assertEquals(Result.INVALID_AMOUNT, l.transfer(A, B, 0, TxType.TRANSFER, "", 1, null));
        assertEquals(Result.INVALID_AMOUNT, l.transfer(A, B, -5, TxType.TRANSFER, "", 1, null));
        assertEquals(Result.INSUFFICIENT, l.transfer(A, B, 1001, TxType.TRANSFER, "", 1, null));
        assertEquals(Result.SAME_ACCOUNT, l.transfer(A, A, 1, TxType.TRANSFER, "", 1, null));
        assertEquals(Result.NO_ACCOUNT, l.transfer(A, UUID.randomUUID(), 1, TxType.TRANSFER, "", 1, null));
        assertEquals(1000, l.balance(A));
    }
    @Test void idempotencyKeyBlocksReplay() {
        Ledger l = ledger();
        assertEquals(Result.OK, l.transfer(A, B, 100, TxType.TRANSFER, "", 1, "k1"));
        assertEquals(Result.DUPLICATE, l.transfer(A, B, 100, TxType.TRANSFER, "", 2, "k1"));
        assertEquals(900, l.balance(A));
    }
    @Test void frozenAccountBlocked() {
        Ledger l = ledger(); l.get(A).frozen = true;
        assertEquals(Result.FROZEN, l.transfer(A, B, 1, TxType.TRANSFER, "", 1, null));
    }
    @Test void depositWithdrawAndLimit() {
        Ledger l = ledger(); Wallet w = new Wallet(500);
        assertEquals(Result.OK, l.deposit(w, A, 500, 1, null));
        assertEquals(0, w.cash); assertEquals(1500, l.balance(A));
        assertEquals(Result.NO_CASH, l.deposit(w, A, 1, 1, null));
        assertEquals(Result.OK, l.withdraw(w, A, 800, 1, null, 1000, 5));
        assertEquals(Result.LIMIT, l.withdraw(w, A, 300, 1, null, 1000, 5));
        assertEquals(Result.OK, l.withdraw(w, A, 300, 1, null, 1000, 6)); // next day
        assertEquals(1100, w.cash);
    }
    @Test void cannotWithdrawMoreThanBalance() {
        Ledger l = ledger(); Wallet w = new Wallet();
        assertEquals(Result.INSUFFICIENT, l.withdraw(w, A, 1001, 1, null, 0, 1));
        assertEquals(0, w.cash);
    }
    @Test void historyIsCapped() {
        Ledger l = ledger();
        for (int i = 0; i < 500; i++) l.transfer(A, B, 1, TxType.TRANSFER, "", i, null);
        assertEquals(Ledger.HISTORY_CAP, l.get(A).history.size());
        assertEquals(499, l.get(A).history.peekFirst().tick());
    }
    @Test void overflowRejected() {
        Ledger l = new Ledger(); l.open(A, AccountType.PERSONAL, "A"); l.open(B, AccountType.PERSONAL, "B");
        l.mintToAccount(A, Ledger.MAX_BALANCE, TxType.ADJUST, "", 0);
        l.mintToAccount(B, 5, TxType.ADJUST, "", 0);
        assertEquals(Result.OVERFLOW, l.transfer(B, A, 5, TxType.TRANSFER, "", 0, null));
    }
    @Test void moneyIsConservedUnderRandomOperations() {
        Ledger l = new Ledger(); Random r = new Random(42);
        List<UUID> ids = new ArrayList<>(); List<Wallet> wallets = new ArrayList<>();
        for (int i = 0; i < 8; i++) { UUID id = UUID.randomUUID(); ids.add(id); l.open(id, AccountType.PERSONAL, "p" + i); wallets.add(new Wallet()); }
        for (int i = 0; i < 20000; i++) {
            int a = r.nextInt(8), b = r.nextInt(8); long amt = r.nextInt(500) - 50;
            switch (r.nextInt(6)) {
                case 0 -> l.transfer(ids.get(a), ids.get(b), amt, TxType.TRANSFER, "", i, null);
                case 1 -> l.deposit(wallets.get(a), ids.get(a), amt, i, null);
                case 2 -> l.withdraw(wallets.get(a), ids.get(a), amt, i, null, 300, i / 100);
                case 3 -> l.mintToAccount(ids.get(a), Math.abs(amt), TxType.SALARY, "", i);
                case 4 -> l.mintCash(wallets.get(a), Math.abs(amt));
                default -> Ledger.payCash(wallets.get(a), wallets.get(b), amt);
            }
            for (UUID id : ids) assertTrue(l.balance(id) >= 0, "negative personal balance");
            for (Wallet w : wallets) assertTrue(w.cash >= 0, "negative cash");
        }
        long wallets_sum = 0; for (Wallet w : wallets) wallets_sum += w.cash;
        assertEquals(l.cashMinted() - l.cashBurned(), l.sumBalances() + wallets_sum);
    }
}
