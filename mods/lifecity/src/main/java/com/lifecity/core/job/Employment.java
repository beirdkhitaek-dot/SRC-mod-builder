package com.lifecity.core.job;

import com.lifecity.core.bank.Ledger;
import java.util.UUID;

/** A person's current job record (players and citizens use the same class). */
public final class Employment {
    public String jobId = Jobs.UNEMPLOYED;
    public UUID employer = Ledger.TREASURY;
    public UUID workplace;
    public int rank, xp, shifts, performance = 70, warnings;
    public long hiredTick, lastShiftDay = -1, firedDay = -1, blockedUntilDay = -1;

    public boolean employed() { return Jobs.isEmployedId(jobId); }
    public JobDef job() { return Jobs.get(jobId); }
    public String rankTitle() { JobDef j = job(); return j == null ? "-" : j.rankTitles[Math.max(0, Math.min(3, rank))]; }
    public void hire(String id, UUID employer, UUID workplace, long tick) {
        jobId = id; this.employer = employer; this.workplace = workplace; rank = 0; xp = 0; shifts = 0; performance = 70; warnings = 0; hiredTick = tick; lastShiftDay = -1;
    }
    public void end(long day, boolean fired) {
        jobId = Jobs.UNEMPLOYED; employer = Ledger.TREASURY; workplace = null; rank = 0; xp = 0; performance = 70; warnings = 0;
        firedDay = day; if (fired) blockedUntilDay = day + 1;
    }
}
