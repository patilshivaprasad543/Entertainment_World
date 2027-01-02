package com.example.demo.mainph.entity;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Strict lifecycle state machine for Main Production House investor deals.
 * No step may be skipped.
 */
public enum MainPhDealStatus {
    REQUESTED,
    ADMIN_APPROVED,
    OFFER_SENT,          // Requirement-first flow: Admin sent private movie offer(s)
    CHANGES_REQUESTED,   // Investor requested changes during offer/negotiation
    NEGOTIATION,
    AGREEMENT_DRAFT,
    AGREEMENT_SIGNED,
    PAYMENT_SUBMITTED,
    PAYMENT_VERIFIED,
    PRE_PRODUCTION,
    SHOOTING,
    POST_PRODUCTION,
    RELEASED,
    STATEMENTS_READY,
    PAYOUT_RECORDED,
    PAYOUT_CONFIRMED,
    CLOSED,
    REJECTED;

    public static final List<MainPhDealStatus> ORDERED_PIPELINE = List.of(
            REQUESTED,
            ADMIN_APPROVED,
            NEGOTIATION,
            AGREEMENT_DRAFT,
            AGREEMENT_SIGNED,
            PAYMENT_SUBMITTED,
            PAYMENT_VERIFIED,
            PRE_PRODUCTION,
            SHOOTING,
            POST_PRODUCTION,
            RELEASED,
            STATEMENTS_READY,
            PAYOUT_RECORDED,
            PAYOUT_CONFIRMED,
            CLOSED
    );

    /** Statuses that reserve funds against a movie's remainingNeeded budget cap. */
    public static final Set<MainPhDealStatus> FUNDS_RESERVING = Set.of(
            ADMIN_APPROVED,
            NEGOTIATION,
            AGREEMENT_DRAFT,
            AGREEMENT_SIGNED,
            PAYMENT_SUBMITTED,
            PAYMENT_VERIFIED,
            PRE_PRODUCTION,
            SHOOTING,
            POST_PRODUCTION,
            RELEASED,
            STATEMENTS_READY,
            PAYOUT_RECORDED,
            PAYOUT_CONFIRMED,
            CLOSED
    );

    private static final Map<MainPhDealStatus, Set<MainPhDealStatus>> ALLOWED_NEXT = Map.ofEntries(
            Map.entry(REQUESTED, Set.of(ADMIN_APPROVED, OFFER_SENT, REJECTED)),
            Map.entry(OFFER_SENT, Set.of(ADMIN_APPROVED, NEGOTIATION, CHANGES_REQUESTED, REJECTED)),
            Map.entry(CHANGES_REQUESTED, Set.of(OFFER_SENT, NEGOTIATION, ADMIN_APPROVED, REJECTED)),
            Map.entry(ADMIN_APPROVED, Set.of(NEGOTIATION, REJECTED)),
            Map.entry(NEGOTIATION, Set.of(AGREEMENT_DRAFT, CHANGES_REQUESTED, REJECTED)),
            Map.entry(AGREEMENT_DRAFT, Set.of(AGREEMENT_SIGNED, CHANGES_REQUESTED, NEGOTIATION, REJECTED)),
            Map.entry(AGREEMENT_SIGNED, Set.of(PAYMENT_SUBMITTED)),
            Map.entry(PAYMENT_SUBMITTED, Set.of(PAYMENT_VERIFIED, AGREEMENT_SIGNED)),
            Map.entry(PAYMENT_VERIFIED, Set.of(PRE_PRODUCTION)),
            Map.entry(PRE_PRODUCTION, Set.of(SHOOTING)),
            Map.entry(SHOOTING, Set.of(POST_PRODUCTION)),
            Map.entry(POST_PRODUCTION, Set.of(RELEASED)),
            Map.entry(RELEASED, Set.of(STATEMENTS_READY)),
            Map.entry(STATEMENTS_READY, Set.of(PAYOUT_RECORDED)),
            Map.entry(PAYOUT_RECORDED, Set.of(PAYOUT_CONFIRMED)),
            Map.entry(PAYOUT_CONFIRMED, Set.of(CLOSED)),
            Map.entry(CLOSED, Set.of()),
            Map.entry(REJECTED, Set.of())
    );

    public boolean canTransitionTo(MainPhDealStatus next) {
        return next != null && ALLOWED_NEXT.getOrDefault(this, Set.of()).contains(next);
    }
}
