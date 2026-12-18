package com.lifecity.core.bank;

/** Kinds of ledger account. System and treasury accounts may run negative (they represent the wider economy). */
public enum AccountType {
    PERSONAL(false), BUSINESS(false), TREASURY(true), SYSTEM(true);
    public final boolean allowsNegative;
    AccountType(boolean allowsNegative) { this.allowsNegative = allowsNegative; }
}
