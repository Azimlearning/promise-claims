package com.promise.core.approvals;

import com.promise.core.approvals.Approvals.Subject;
import com.promise.core.auth.CurrentUser;
import com.promise.core.claims.Assessments;
import com.promise.core.claims.Claim;
import com.promise.core.claims.ClaimChecks;
import com.promise.core.claims.ClaimCommands;
import com.promise.core.claims.ClaimStatus;
import com.promise.core.web.ApiExceptions.RuleViolation;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The officer's reserve and offer. Up to the officer's limit it happens now; above it a manager decides. */
@Service
class MoneyActions {

    private final ClaimCommands commands;
    private final Approvals approvals;
    private final Assessments assessments;
    private final MoneyHistory history;

    MoneyActions(ClaimCommands commands, Approvals approvals, Assessments assessments, MoneyHistory history) {
        this.commands = commands;
        this.approvals = approvals;
        this.assessments = assessments;
        this.history = history;
    }

    @Transactional
    public Claim changeReserve(UUID claimId, CurrentUser user, int version, BigDecimal amount, String reason) {
        boolean needsApproval = amount.compareTo(approvals.limitOf(user.id())) > 0;
        String action = needsApproval ? "RESERVE_APPROVAL_REQUESTED" : "RESERVE_CHANGED";
        Instant at = commands.now();
        Claim after = commands.execute(claimId, user, version, action, reason, at, c -> {
            ClaimChecks.assignedTo(c, user);
            ClaimChecks.inState(c, ClaimStatus.UNDER_REVIEW, ClaimStatus.INFO_REQUESTED, ClaimStatus.PENDING_APPROVAL, ClaimStatus.OFFERED);
            if (approvals.hasPending(c.id(), Subject.RESERVE)) {
                throw new RuleViolation("APPROVAL_PENDING", "A reserve change is already waiting for a manager");
            }
            reserveCoversOffer(c, amount);
            // While a manager decides, the old reserve stays in force.
            return needsApproval ? c : c.withReserve(amount);
        });
        if (needsApproval) {
            approvals.request(claimId, Subject.RESERVE, amount, reason, user.id(), at);
        } else {
            history.addReserve(claimId, amount, reason, user.id(), at);
        }
        return after;
    }

    @Transactional
    public Claim makeOffer(UUID claimId, CurrentUser user, int version, BigDecimal amount, String reason) {
        boolean needsApproval = amount.compareTo(approvals.limitOf(user.id())) > 0;
        String action = needsApproval ? "OFFER_APPROVAL_REQUESTED" : "OFFER_MADE";
        Instant at = commands.now();
        Claim after = commands.execute(claimId, user, version, action, reason, at, c -> {
            ClaimChecks.assignedTo(c, user);
            ClaimChecks.inState(c, ClaimStatus.UNDER_REVIEW);
            checkOffer(c, amount);
            return c.withOffer(amount).withStatus(needsApproval ? ClaimStatus.PENDING_APPROVAL : ClaimStatus.OFFERED);
        });
        history.addOffer(claimId, amount, reason, user.id(), at);
        if (needsApproval) {
            approvals.request(claimId, Subject.SETTLEMENT, amount, reason, user.id(), at);
        }
        return after;
    }

    private void checkOffer(Claim c, BigDecimal amount) {
        if (amount.signum() <= 0) {
            throw new RuleViolation("OFFER_NOT_POSITIVE", "An offer must be more than zero");
        }
        if (!assessments.isCurrent(c)) {
            throw new RuleViolation("ASSESSMENT_REQUIRED", "Record an assessment of the latest information first");
        }
        if (amount.compareTo(c.reserveAmount()) > 0) {
            throw new RuleViolation("OFFER_ABOVE_RESERVE", "The offer is above the reserve");
        }
        if (amount.compareTo(history.policyLimit(c.policyId())) > 0) {
            throw new RuleViolation("OFFER_ABOVE_POLICY_LIMIT", "The offer is above the policy limit");
        }
    }

    /** An offer that is waiting or made must stay covered. */
    static void reserveCoversOffer(Claim c, BigDecimal reserve) {
        boolean offerInPlay = c.status() == ClaimStatus.PENDING_APPROVAL || c.status() == ClaimStatus.OFFERED;
        if (offerInPlay && reserve.compareTo(c.offeredAmount()) < 0) {
            throw new RuleViolation("RESERVE_BELOW_OFFER", "The reserve cannot go below the current offer");
        }
    }
}
