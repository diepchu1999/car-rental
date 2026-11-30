package com.carrental.payment.domain;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class BookingLedgerBalanceTest {
    @ParameterizedTest @CsvSource({"30,0,100,30,0,false", "100,0,100,70,0,true", "120,0,100,90,20,true",
            "170,20,100,50,50,true", "170,70,100,50,0,true"})
    void calculatesOnlyNewExcessFromFrozenDeposit(String received, String refunded, String deposit, String receipt, String excess, boolean covered) {
        var balance = new BookingLedgerBalance(money(received), money(refunded));
        assertEquals(money(excess), balance.excess(money(deposit), money(receipt)));
        assertEquals(covered, balance.covers(money(deposit)));
    }
    @Test void cancellationSubtractsAllExistingObligationsEvenAfterCompletion() {
        assertEquals(money("70"), new BookingLedgerBalance(money("120"), money("50")).cancellationRefund());
        assertEquals(BigDecimal.ZERO, new BookingLedgerBalance(money("120"), money("120")).cancellationRefund());
    }
    @ParameterizedTest @ValueSource(strings = {"-1", "0.5"})
    void rejectsInvalidTotals(String invalid) {
        assertThrows(IllegalArgumentException.class, () -> new BookingLedgerBalance(money(invalid), BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> new BookingLedgerBalance(money("10"), money(invalid)));
    }
    @Test void rejectsOverRefundInsteadOfHidingItWithZero() {
        assertThrows(IllegalStateException.class, () -> new BookingLedgerBalance(money("100"), money("101")));
    }
    @Test void refusesToAttachOlderUnallocatedExcessToSmallNewReceipt() {
        assertThrows(IllegalStateException.class, () -> new BookingLedgerBalance(money("200"), BigDecimal.ZERO).excess(money("100"), money("10")));
    }
    @Test void validatesDepositAndSourceAmountAndSupportsLargeWholeVnd() {
        var balance = new BookingLedgerBalance(money("100"), BigDecimal.ZERO);
        assertThrows(IllegalArgumentException.class, () -> balance.covers(BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> balance.excess(money("10"), money("101")));
        assertThrows(IllegalArgumentException.class, () -> balance.excess(money("10"), BigDecimal.ZERO));
        var large = money("100000000000000000000000000000");
        assertEquals(BigDecimal.ONE, new BookingLedgerBalance(large.add(BigDecimal.ONE), BigDecimal.ZERO).excess(large, BigDecimal.ONE));
    }
    private static BigDecimal money(String value) { return new BigDecimal(value); }
}
