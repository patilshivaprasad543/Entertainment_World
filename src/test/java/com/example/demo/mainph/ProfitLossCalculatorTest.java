package com.example.demo.mainph;

import com.example.demo.mainph.service.ProfitLossCalculator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class ProfitLossCalculatorTest {

    @Test
    void profitCaseMatchesExactSpecification() {
        ProfitLossCalculator.Statement st = ProfitLossCalculator.calculate(
                new BigDecimal("1000000"),
                new BigDecimal("100000"),
                new BigDecimal("50"),
                new BigDecimal("1500000"),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                false
        );
        assertEquals("PROFIT", st.outcome());
        assertEquals(0, new BigDecimal("500000.00").compareTo(st.netProfitOrLoss()));
        assertEquals(0, new BigDecimal("125000.00").compareTo(st.payoutAmount()));
        assertTrue(st.disclaimer().toLowerCase().contains("not guaranteed"));
    }

    @Test
    void lossCaseMatchesExactSpecification() {
        ProfitLossCalculator.Statement st = ProfitLossCalculator.calculate(
                new BigDecimal("1000000"),
                new BigDecimal("100000"),
                new BigDecimal("50"),
                new BigDecimal("600000"),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                false
        );
        assertEquals("LOSS", st.outcome());
        assertEquals(0, new BigDecimal("-400000.00").compareTo(st.netProfitOrLoss()));
        assertEquals(0, new BigDecimal("60000.00").compareTo(st.payoutAmount()));
    }

    @Test
    void producerPaysExtraCostUnlessSignedAmendment() {
        ProfitLossCalculator.Statement withoutAmendment = ProfitLossCalculator.calculate(
                new BigDecimal("1000000"), new BigDecimal("100000"), new BigDecimal("50"),
                new BigDecimal("1500000"), BigDecimal.ZERO, new BigDecimal("200000"), false
        );
        assertEquals(0, new BigDecimal("125000.00").compareTo(withoutAmendment.payoutAmount()));

        ProfitLossCalculator.Statement withAmendment = ProfitLossCalculator.calculate(
                new BigDecimal("1000000"), new BigDecimal("100000"), new BigDecimal("50"),
                new BigDecimal("1500000"), BigDecimal.ZERO, new BigDecimal("200000"), true
        );
        // Net receipts = 1,300,000, profit = 300,000, payout = 100,000 + 300,000 * 0.5 * 0.1 = 115,000
        assertEquals(0, new BigDecimal("115000.00").compareTo(withAmendment.payoutAmount()));
    }
}
