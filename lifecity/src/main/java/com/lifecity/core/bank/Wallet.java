package com.lifecity.core.bank;

/** Physical cash carried by a person. Only {@link Ledger} methods may change it for bank operations. */
public final class Wallet {
    public long cash;
    public Wallet() {}
    public Wallet(long cash) { this.cash = cash; }
}
