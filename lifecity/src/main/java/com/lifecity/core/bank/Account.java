package com.lifecity.core.bank;

import java.util.ArrayDeque;
import java.util.UUID;

public final class Account {
    public final UUID id;
    public final AccountType type;
    public String name;
    public long balance;
    public boolean frozen;
    public long withdrawnToday;
    public long withdrawDay = -1;
    /** Newest first, capped at {@link Ledger#HISTORY_CAP}. */
    public final ArrayDeque<Tx> history = new ArrayDeque<>();

    public Account(UUID id, AccountType type, String name) {
        this.id = id; this.type = type; this.name = name == null ? "" : name;
    }

    void push(Tx tx) {
        history.addFirst(tx);
        while (history.size() > Ledger.HISTORY_CAP) history.removeLast();
    }
}
