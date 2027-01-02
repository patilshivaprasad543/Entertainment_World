package com.example.demo.mainph.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Exact BigDecimal profit/loss and payout calculator for Main Production House investments.
 *
 * Formulas:
 * - contribution = investment / budget
 * - profit       = receipts - deductions - budget
 * - If profit > 0 (PROFIT): payout = investment + profit * (investorPoolPercent / 100) * contribution
 * - If profit <= 0 (LOSS / BREAK_EVEN): payout = max(0, receipts - deductions) * contribution
 *
 * Producer bears extra cost overruns unless a signed amendment explicitly states otherwise.
 * No guaranteed profit is ever implied or returned.
 */
public final class ProfitLossCalculator {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    public static final int RATIO_SCALE = 12;
    public static final int MONEY_SCALE = 2;

    private ProfitLossCalculator() {}

    public record Statement(
            BigDecimal budget,
            BigDecimal investment,
            BigDecimal investorPoolPercent,
            BigDecimal contributionRatio,
            BigDecimal receipts,
            BigDecimal deductions,
            BigDecimal extraCost,
            BigDecimal netProfitOrLoss,
            BigDecimal payoutAmount,
            String outcome,
            String disclaimer
    ) {}

    public static Statement calculate(
            BigDecimal budget,
            BigDecimal investment,
            BigDecimal investorPoolPercent,
            BigDecimal receipts,
            BigDecimal deductions,
            BigDecimal extraCost,
            boolean extraCostAmendmentSigned
    ) {
        BigDecimal safeBudget = nonNull(budget);
        BigDecimal safeInv = nonNull(investment);
        BigDecimal safePool = nonNull(investorPoolPercent);
        BigDecimal safeReceipts = nonNull(receipts);
        BigDecimal safeDeductions = nonNull(deductions);
        BigDecimal safeExtraCost = nonNull(extraCost);

        if (safeBudget.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Movie budget must be greater than zero.");
        }
        if (safeInv.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Investment amount must be greater than zero.");
        }
        if (safePool.compareTo(BigDecimal.ZERO) < 0 || safePool.compareTo(HUNDRED) > 0) {
            throw new IllegalArgumentException("Investor pool percentage must be between 0 and 100.");
        }

        // Extra cost is borne by Producer unless a signed amendment allows deducting it
        BigDecimal effectiveDeductions = extraCostAmendmentSigned
                ? safeDeductions.add(safeExtraCost)
                : safeDeductions;

        BigDecimal contribution = safeInv.divide(safeBudget, RATIO_SCALE, RoundingMode.HALF_UP);
        BigDecimal netReceipts = safeReceipts.subtract(effectiveDeductions);
        BigDecimal profit = netReceipts.subtract(safeBudget);

        BigDecimal payout;
        String outcome;
        if (profit.compareTo(BigDecimal.ZERO) > 0) {
            outcome = "PROFIT";
            BigDecimal poolFraction = safePool.divide(HUNDRED, RATIO_SCALE, RoundingMode.HALF_UP);
            BigDecimal share = profit.multiply(poolFraction).multiply(contribution);
            payout = safeInv.add(share).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        } else {
            outcome = profit.compareTo(BigDecimal.ZERO) == 0 ? "BREAK_EVEN" : "LOSS";
            BigDecimal distributable = netReceipts.compareTo(BigDecimal.ZERO) > 0 ? netReceipts : BigDecimal.ZERO;
            payout = distributable.multiply(contribution).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        }

        return new Statement(
                safeBudget.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                safeInv.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                safePool.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                contribution,
                safeReceipts.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                effectiveDeductions.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                safeExtraCost.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                profit.setScale(MONEY_SCALE, RoundingMode.HALF_UP),
                payout,
                outcome,
                "Returns are not guaranteed and depend strictly on actual movie receipts and approved deductions."
        );
    }

    private static BigDecimal nonNull(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }
}
