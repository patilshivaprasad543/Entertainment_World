package com.talentplatform.brand.bph.model;

public enum BphRequestStatus {
    DRAFT("Draft", 0),
    PUBLISHED("Published", 1),
    PITCHED("Pitched", 1),
    PROPOSAL_RECEIVED("Proposal Received", 2),
    SHORTLISTED("Shortlisted", 3),
    IN_NEGOTIATION("In Negotiation", 4),
    AGREEMENT_SIGNED("Agreement Signed", 5),
    ADVANCE_PAID("Advance Paid", 6),
    IN_PRODUCTION("In Production", 7),
    DRAFT_REVIEW("Draft Review", 8),
    FINAL_DELIVERY("Final Delivery", 9),
    COMPLETED("Completed", 10),
    CANCELLED("Cancelled", -1),
    DISPUTED("Disputed", -2);

    private final String label;
    private final int stageIndex;

    BphRequestStatus(String label, int stageIndex) {
        this.label = label;
        this.stageIndex = stageIndex;
    }

    public String getLabel() {
        return label;
    }

    public int getStageIndex() {
        return stageIndex;
    }

    public boolean isTerminal() {
        return this == COMPLETED || this == CANCELLED;
    }
}
