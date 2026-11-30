package com.promise.core.approvals;

import com.promise.core.approvals.Approvals.Approval;
import com.promise.core.approvals.Approvals.Outcome;
import com.promise.core.approvals.Approvals.Subject;
import com.promise.core.auth.CurrentUser;
import com.promise.core.claims.Claim;
import com.promise.core.claims.ClaimChecks;
import com.promise.core.claims.ClaimCommands;
import com.promise.core.claims.ClaimStatus;
import com.promise.core.web.ApiExceptions.Conflict;
import com.promise.core.web.ApiExceptions.NotFound;
import com.promise.core.web.ApiExceptions.RuleViolation;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** A different manager, in the same market and with enough authority, approves or refuses. */
@Service
class ApprovalDecisions {

    private final ClaimCommands commands;
    private final Approvals approvals;
    private final MoneyHistory history;

    ApprovalDecisions(ClaimCommands commands, Approvals approvals, MoneyHistory history) {
        this.commands = commands;
        this.approvals = approvals;
        this.history = history;
    }

    @Transactional
    public Claim decide(UUID approvalId, CurrentUser manager, int version, boolean approved, String reason) {
        Approval approval = approvals.find(approvalId, manager.market()).orElseThrow(NotFound::new);
        String action = (approval.subject() == Subject.RESERVE ? "RESERVE_" : "OFFER_") + (approved ? "APPROVED" : "REFUSED");
        Instant at = commands.now();
        Claim after = commands.execute(approval.claimId(), manager, version, action, reason, at, c -> {
            checkMayDecide(approval, manager);
            if (!approved) {
                ClaimChecks.reasonGiven(reason);
            }
            return approval.subject() == Subject.RESERVE ? reserve(c, approval, approved) : offer(c, approved);
        });
        Outcome outcome = approved ? Outcome.APPROVED : Outcome.REFUSED;
        if (!approvals.decide(approvalId, outcome, manager.id(), reason, at)) {
            throw new Conflict("This was decided already. Reload the approvals.");
        }
        if (approved && approval.subject() == Subject.RESERVE) {
            history.addReserve(approval.claimId(), approval.amount(), approval.reason(), manager.id(), at);
        }
        return after;
    }

    private void checkMayDecide(Approval approval, CurrentUser manager) {
        if (!approval.pending()) {
            throw new RuleViolation("APPROVAL_NOT_PENDING", "This was decided or cancelled already");
        }
        if (approval.requestedBy().equals(manager.id())) {
            throw new RuleViolation("SELF_APPROVAL", "Someone else must decide your own request");
        }
        if (approval.amount().compareTo(approvals.limitOf(manager.id())) > 0) {
            throw new RuleViolation("ABOVE_YOUR_AUTHORITY", "This amount is above your own limit");
        }
    }

    private static Claim reserve(Claim c, Approval approval, boolean approved) {
        if (!approved) {
            return c;
        }
        MoneyActions.reserveCoversOffer(c, approval.amount());
        return c.withReserve(approval.amount());
    }

    private static Claim offer(Claim c, boolean approved) {
        ClaimChecks.inState(c, ClaimStatus.PENDING_APPROVAL);
        return approved ? c.withStatus(ClaimStatus.OFFERED) : c.withOffer(null).withStatus(ClaimStatus.UNDER_REVIEW);
    }
}
