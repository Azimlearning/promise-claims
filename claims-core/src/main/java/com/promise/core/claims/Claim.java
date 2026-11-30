package com.promise.core.claims;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** One version of a claim, exactly as stored. */
public record Claim(UUID id, String claimNumber, int version, ClaimStatus status, UUID policyId, UUID claimantId,
                    UUID officerId, String officerName, String market, String line, String currency,
                    LocalDate incidentDate, String location, String description, BigDecimal reserveAmount,
                    Instant reportedAt, Instant stageStartedAt, int stageRestarts) {
}
