package com.promise.core.assignment;

import com.promise.core.assignment.Suggestion.Outcome;
import com.promise.core.claims.ClaimChangeHook;
import com.promise.core.claims.ClaimStatus;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * When a claim stops waiting for an officer, its live suggestion ends in the same transaction. This also covers
 * changes made elsewhere, such as a withdrawal.
 */
@Component
class SuggestionEnder implements ClaimChangeHook {

    private final AssignmentRepository repository;

    SuggestionEnder(AssignmentRepository repository) {
        this.repository = repository;
    }

    @Override
    public void onChange(Change change) {
        boolean stoppedWaiting = change.before() != null && change.before().status() == ClaimStatus.REPORTED
                && change.after().status() != ClaimStatus.REPORTED;
        if (!stoppedWaiting) {
            return;
        }
        UUID claimId = change.after().id();
        repository.expireOverdue(claimId, change.at());
        repository.live(claimId, change.at()).ifPresent(s -> {
            switch (change.action()) {
                case AssignmentService.ACCEPTED -> repository.end(s, Outcome.ACCEPTED, change.actorId(), null, change.at());
                case AssignmentService.REASSIGNED ->
                        repository.end(s, Outcome.OVERRIDDEN, change.actorId(), change.reason(), change.at());
                default -> repository.end(s, Outcome.EXPIRED, change.actorId(),
                        "The claim stopped waiting for an officer", change.at());
            }
        });
    }
}
