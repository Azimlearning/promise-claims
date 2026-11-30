package com.promise.core.claims;

import com.promise.core.auth.CurrentUser;
import com.promise.core.web.ApiExceptions.RuleViolation;
import java.util.Arrays;

/** Checks shared by the commands. Each failure is a 422 with its own code. */
public final class ClaimChecks {

    private ClaimChecks() {
    }

    public static void assignedTo(Claim claim, CurrentUser officer) {
        if (!officer.id().equals(claim.officerId())) {
            throw new RuleViolation("NOT_YOUR_CLAIM", "Only the assigned officer may do this");
        }
    }

    public static void inState(Claim claim, ClaimStatus... allowed) {
        inState(claim, claim.status(), allowed);
    }

    /** The same check, but the message names the status the claimant sees (D-28). */
    public static void inStateForClaimant(Claim claim, ClaimStatus... allowed) {
        inState(claim, claim.status().asSeenByClaimant(), allowed);
    }

    private static void inState(Claim claim, ClaimStatus shown, ClaimStatus... allowed) {
        if (!Arrays.asList(allowed).contains(claim.status())) {
            throw new RuleViolation("WRONG_STATE", "This cannot be done while the claim is " + shown);
        }
    }

    public static void reasonGiven(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new RuleViolation("REASON_REQUIRED", "Give a reason");
        }
    }
}
