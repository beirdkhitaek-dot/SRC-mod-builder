package com.lifecity.core.bank;

public enum Result {
    OK("Done."),
    INVALID_AMOUNT("That amount is not valid."),
    NO_ACCOUNT("That account does not exist."),
    INSUFFICIENT("Insufficient funds."),
    NO_CASH("You do not have that much cash."),
    FROZEN("That account is frozen."),
    SAME_ACCOUNT("You cannot pay the same account."),
    LIMIT("Daily limit reached."),
    OVERFLOW("Balance limit reached."),
    DUPLICATE("Duplicate request ignored."),
    DENIED("Not allowed.");
    public final String message;
    Result(String message) { this.message = message; }
    public boolean ok() { return this == OK; }
}
