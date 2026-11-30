package com.promise.core.assignment;

import com.promise.core.claims.ClaimStatus;
import java.math.BigDecimal;
import java.util.UUID;

/** The parts of a claim that decide who may handle it. */
record ClaimToAssign(UUID id, int version, ClaimStatus status, UUID officerId, String market, String line,
                     String currency, BigDecimal reserveAmount) {

    boolean isWaitingForAnOfficer() {
        return status == ClaimStatus.REPORTED && officerId == null;
    }
}
