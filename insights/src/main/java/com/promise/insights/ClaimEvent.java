package com.promise.insights;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** The parts of the Kafka message this service uses. Fields it does not know are ignored. */
public record ClaimEvent(int schemaVersion, Instant occurredAt, String correlationId, State claim) {

    public record State(UUID claimId, String claimNumber, int version, String status, String market, String line,
                        String currency, UUID officerId, BigDecimal exposureAmount, int stageRestarts) {
    }

    /** Throws if the message cannot be trusted, so that it goes to the dead-letter topic. */
    void requireUsable() {
        if (schemaVersion != 1) {
            throw new IllegalArgumentException("Unknown schema version " + schemaVersion);
        }
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(claim, "claim");
        Objects.requireNonNull(claim.claimId(), "claimId");
        Objects.requireNonNull(claim.status(), "status");
        Objects.requireNonNull(claim.market(), "market");
        Objects.requireNonNull(claim.exposureAmount(), "exposureAmount");
        if (claim.version() < 1) {
            throw new IllegalArgumentException("Claim version must be at least 1");
        }
    }
}
