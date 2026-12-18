package com.lifecity.core;

import static org.junit.jupiter.api.Assertions.*;

import com.lifecity.core.bank.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LoanTest {
    private final UUID A = UUID.randomUUID();
    private Ledger l = new Ledger();
    private LoanBook book = new LoanBook();
    { l.open(A, AccountType.PERSONAL, "A"); }

    @Test void approvalRespectsCreditCeiling() {
        String[] why = new String[1];
        assertNull(book.apply(l, A, 20_000, 30, 0, why)); // score 600 -> 10k ceiling
        assertNotNull(why[0]);
        Loan loan = book.apply(l, A, 5_000, 30, 0, why);
        assertNotNull(loan);
        assertEquals(5_000, l.balance(A));
        assertEquals(5_000, book.outstanding(A));
        assertNull(book.apply(l, A, 6_000, 30, 0, why)); // would exceed ceiling in total
    }
    @Test void autoPayReducesBalanceAndBuildsCredit() {
        String[] why = new String[1];
        Loan loan = book.apply(l, A, 1_000, 10, 0, why);
        int before = book.credit(A).score;
        for (int d = 0; d < 10 && !loan.paidOff; d++) book.dailyCycle(l, d);
        assertTrue(loan.paidOff, "loan should be repaid by auto-pay");
        assertTrue(book.credit(A).score > before);
    }
    @Test void missedPaymentsLeadToDefault() {
        String[] why = new String[1];
        Loan loan = book.apply(l, A, 1_000, 10, 0, why);
        l.transfer(A, Ledger.TREASURY, 1_000, TxType.TRANSFER, "spend", 0, null); // empty the account
        for (int d = 0; d < 6; d++) book.dailyCycle(l, d);
        assertTrue(loan.defaulted);
        assertTrue(book.credit(A).score < 600);
        assertTrue(book.hasDefault(A));
        assertNull(book.apply(l, A, 500, 10, 10, why));
    }
    @Test void invalidTermsRejected() {
        String[] why = new String[1];
        assertNull(book.apply(l, A, 50, 10, 0, why));
        assertNull(book.apply(l, A, 500, 1, 0, why));
        assertNull(book.apply(l, UUID.randomUUID(), 500, 10, 0, why));
    }
    @Test void earlyRepaymentCannotExceedBalanceOrFunds() {
        String[] why = new String[1];
        Loan loan = book.apply(l, A, 1_000, 10, 0, why);
        long paid = book.repay(l, loan.id, 999_999, 1);
        assertEquals(1_000, paid);
        assertTrue(loan.paidOff);
    }
}
