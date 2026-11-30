package com.promise.core.claims;

import com.promise.core.auth.CurrentUser;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** The API form of a claim. Claimants never see the reserve. */
public record ClaimView(UUID claimId, String claimNumber, int version, ClaimStatus status, String market, String line,
                        LocalDate incidentDate, String location, String description, Instant reportedAt,
                        String officerName, Money reserve, Money offer, List<InfoItem> infoItems, List<PromiseReader.Shown> promises,
                        Clocks clocks) {

    public record Money(String amount, String currency) {
    }

    public record Clocks(Instant notifiedAt, Instant stageStartedAt, int stageRestarts, String lastRestartReason) {
    }

    public record InfoItem(UUID itemId, String label, String whyNeeded, String answer) {
    }

    public static ClaimView of(Claim c, CurrentUser viewer, List<InfoItem> infoItems, List<PromiseReader.Shown> promises) {
        Money reserve = viewer.isClaimant() ? null : new Money(ClaimEvent.money(c.reserveAmount()), c.currency());
        // A claimant sees an amount only once it has been offered, never while it waits for approval.
        boolean offerVisible = c.offeredAmount() != null && (!viewer.isClaimant() || c.status() == ClaimStatus.OFFERED
                || c.status() == ClaimStatus.ACCEPTED || c.status() == ClaimStatus.SETTLED);
        Money offer = offerVisible ? new Money(ClaimEvent.money(c.offeredAmount()), c.currency()) : null;
        ClaimStatus status = viewer.isClaimant() ? c.status().asSeenByClaimant() : c.status();
        return new ClaimView(c.id(), c.claimNumber(), c.version(), status, c.market(), c.line(), c.incidentDate(),
                c.location(), c.description(), c.reportedAt(), c.officerName(), reserve, offer, infoItems, promises,
                new Clocks(c.reportedAt(), c.stageStartedAt(), c.stageRestarts(), c.lastRestartReason()));
    }
}
