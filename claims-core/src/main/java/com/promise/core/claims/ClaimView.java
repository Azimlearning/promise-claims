package com.promise.core.claims;

import com.promise.core.auth.CurrentUser;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** The API form of a claim. Claimants never see the reserve. */
public record ClaimView(UUID claimId, String claimNumber, int version, ClaimStatus status, String market, String line,
                        LocalDate incidentDate, String location, String description, Instant reportedAt,
                        String officerName, Money reserve, Money offer, List<Object> infoItems, List<Object> promises,
                        Clocks clocks) {

    public record Money(String amount, String currency) {
    }

    public record Clocks(Instant notifiedAt, Instant stageStartedAt, int stageRestarts, String lastRestartReason) {
    }

    static ClaimView of(Claim c, CurrentUser viewer) {
        Money reserve = viewer.isClaimant() ? null : new Money(ClaimEvent.money(c.reserveAmount()), c.currency());
        return new ClaimView(c.id(), c.claimNumber(), c.version(), c.status(), c.market(), c.line(), c.incidentDate(),
                c.location(), c.description(), c.reportedAt(), c.officerName(), reserve, null, List.of(), List.of(),
                new Clocks(c.reportedAt(), c.stageStartedAt(), c.stageRestarts(), null));
    }
}
