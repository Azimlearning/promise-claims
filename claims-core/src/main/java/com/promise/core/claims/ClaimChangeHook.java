package com.promise.core.claims;

import java.time.Instant;
import java.util.UUID;

/** Runs inside the claim's transaction, after the claim is saved and before its event is written. */
public interface ClaimChangeHook {

    /** before is null when the claim is new. */
    record Change(String action, Claim before, Claim after, UUID actorId, String reason, Instant at) {
    }

    void onChange(Change change);
}
