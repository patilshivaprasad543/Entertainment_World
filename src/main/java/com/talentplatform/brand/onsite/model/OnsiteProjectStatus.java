package com.talentplatform.brand.onsite.model;

public enum OnsiteProjectStatus {
    DRAFT("Draft", 0),
    OPEN_FOR_INVITES("Open for Invites", 1),
    INVITES_SENT("Invites Sent", 2),
    ACCEPTED("Accepted", 3),
    DECLINED("Declined", 3),
    AGREEMENT_SIGNED("Agreement Signed", 4),
    SHOOT_CONFIRMED("Shoot Confirmed", 5),
    CHECKED_IN("Checked In", 6),
    SHOOT_COMPLETED("Shoot Completed", 7),
    CONTENT_SUBMITTED("Content Submitted", 8),
    UNDER_REVIEW("Under Review", 9),
    APPROVED("Approved", 10),
    COMPLETED("Completed", 11),
    CANCELLED("Cancelled", -1),
    NO_SHOW("No-show", -2);

    private final String label;
    private final int stageIndex;

    OnsiteProjectStatus(String label, int stageIndex) {
        this.label = label;
        this.stageIndex = stageIndex;
    }

    public String getLabel() { return label; }
    public int getStageIndex() { return stageIndex; }
}
