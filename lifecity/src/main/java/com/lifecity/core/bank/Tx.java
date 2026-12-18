package com.lifecity.core.bank;

import java.util.UUID;

/** One immutable ledger entry. {@code from}/{@code to} are account ids; {@link Ledger#CASH} stands for physical cash. */
public record Tx(long id, long tick, UUID from, UUID to, long amount, TxType type, String memo) {}
