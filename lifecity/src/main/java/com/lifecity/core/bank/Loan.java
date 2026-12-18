package com.lifecity.core.bank;

import java.util.UUID;

public final class Loan {
    public long id;
    public UUID borrower;
    public long principal, balance;
    public int aprBp;
    public int termDays, ageDays;
    public long dailyPayment;
    public int consecutiveMissed;
    public boolean defaulted, paidOff;
    public long takenTick;
}
