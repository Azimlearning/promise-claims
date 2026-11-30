package com.promise.core.claims;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** One version of a claim, exactly as stored. Changes make a new copy; ClaimCommands saves it. */
public record Claim(UUID id, String claimNumber, int version, ClaimStatus status, UUID policyId, UUID claimantId,
                    UUID officerId, String officerName, String market, String line, String currency,
                    LocalDate incidentDate, String location, String description, BigDecimal reserveAmount,
                    BigDecimal offeredAmount, BigDecimal acceptedAmount, Instant reportedAt, Instant stageStartedAt,
                    int stageRestarts, String lastRestartReason) {

    public Claim withStatus(ClaimStatus next) {
        return copy(version, next, officerId, reserveAmount, offeredAmount, acceptedAmount, stageStartedAt, stageRestarts, lastRestartReason);
    }

    public Claim withOfficer(UUID officer) {
        return copy(version, status, officer, reserveAmount, offeredAmount, acceptedAmount, stageStartedAt, stageRestarts, lastRestartReason);
    }

    public Claim withReserve(BigDecimal amount) {
        return copy(version, status, officerId, amount, offeredAmount, acceptedAmount, stageStartedAt, stageRestarts, lastRestartReason);
    }

    public Claim withOffer(BigDecimal amount) {
        return copy(version, status, officerId, reserveAmount, amount, acceptedAmount, stageStartedAt, stageRestarts, lastRestartReason);
    }

    public Claim withAccepted(BigDecimal amount) {
        return copy(version, status, officerId, reserveAmount, offeredAmount, amount, stageStartedAt, stageRestarts, lastRestartReason);
    }

    /** The stage clock restarts; the total clock (reportedAt) never changes. */
    public Claim withStageRestarted(Instant at, String reason) {
        return copy(version, status, officerId, reserveAmount, offeredAmount, acceptedAmount, at, stageRestarts + 1, reason);
    }

    Claim nextVersion() {
        return copy(version + 1, status, officerId, reserveAmount, offeredAmount, acceptedAmount, stageStartedAt, stageRestarts, lastRestartReason);
    }

    private Claim copy(int version, ClaimStatus status, UUID officer, BigDecimal reserve, BigDecimal offered,
                       BigDecimal accepted, Instant stageStart, int restarts, String restartReason) {
        return new Claim(id, claimNumber, version, status, policyId, claimantId, officer, officerName, market, line,
                currency, incidentDate, location, description, reserve, offered, accepted, reportedAt, stageStart,
                restarts, restartReason);
    }
}
