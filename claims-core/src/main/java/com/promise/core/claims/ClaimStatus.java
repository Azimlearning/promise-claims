package com.promise.core.claims;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/** The state table from PRD section 3.2. Nothing else decides which moves are legal. */
public enum ClaimStatus {
    REPORTED, UNDER_REVIEW, INFO_REQUESTED, PENDING_APPROVAL, OFFERED, ACCEPTED, SETTLED, REJECTED, WITHDRAWN;

    private static final Map<ClaimStatus, Set<ClaimStatus>> MOVES = Map.of(
            REPORTED, EnumSet.of(UNDER_REVIEW, WITHDRAWN),
            UNDER_REVIEW, EnumSet.of(INFO_REQUESTED, PENDING_APPROVAL, OFFERED, REJECTED, WITHDRAWN),
            INFO_REQUESTED, EnumSet.of(UNDER_REVIEW, WITHDRAWN),
            PENDING_APPROVAL, EnumSet.of(OFFERED, UNDER_REVIEW, WITHDRAWN),
            OFFERED, EnumSet.of(ACCEPTED, UNDER_REVIEW, WITHDRAWN),
            ACCEPTED, EnumSet.of(SETTLED));

    public boolean canMoveTo(ClaimStatus next) {
        return MOVES.getOrDefault(this, Set.of()).contains(next);
    }

    /** Approval is internal (D-28): to the claimant a claim waiting for a manager is still under review. */
    public ClaimStatus asSeenByClaimant() {
        return this == PENDING_APPROVAL ? UNDER_REVIEW : this;
    }

    public boolean isClosed() {
        return this == SETTLED || this == REJECTED || this == WITHDRAWN;
    }
}
