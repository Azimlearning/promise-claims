package com.promise.core.claims;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The Kafka message. Its shape is fixed by contracts/examples/claim-event.json. */
public record ClaimEvent(UUID eventId, String eventType, int schemaVersion, Instant occurredAt, String correlationId,
                         State claim) {

    public record State(UUID claimId, String claimNumber, int version, String status, String market, String line,
                        String currency, UUID officerId, String reserveAmount, String exposureAmount,
                        Instant reportedAt, Instant stageStartedAt, int stageRestarts, List<PromiseReader.Published> promises) {
    }

    static State stateOf(Claim c, List<PromiseReader.Published> promises) {
        return new State(c.id(), c.claimNumber(), c.version(), c.status().name(), c.market(), c.line(), c.currency(),
                c.officerId(), money(c.reserveAmount()), money(exposure(c)), c.reportedAt(), c.stageStartedAt(),
                c.stageRestarts(), promises);
    }

    /** The reserve until the claimant accepts, then the accepted amount until paid, then zero (D-11). */
    static BigDecimal exposure(Claim c) {
        return switch (c.status()) {
            case SETTLED, REJECTED, WITHDRAWN -> BigDecimal.ZERO;
            case ACCEPTED -> c.acceptedAmount();
            default -> c.reserveAmount();
        };
    }

    static String money(BigDecimal amount) {
        return amount.setScale(2).toPlainString();
    }
}
