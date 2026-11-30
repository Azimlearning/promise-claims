package com.promise.core.claims;

import static com.promise.core.claims.ClaimStatus.ACCEPTED;
import static com.promise.core.claims.ClaimStatus.INFO_REQUESTED;
import static com.promise.core.claims.ClaimStatus.OFFERED;
import static com.promise.core.claims.ClaimStatus.PENDING_APPROVAL;
import static com.promise.core.claims.ClaimStatus.REJECTED;
import static com.promise.core.claims.ClaimStatus.SETTLED;
import static com.promise.core.claims.ClaimStatus.UNDER_REVIEW;

import com.promise.core.auth.CurrentUser;
import com.promise.core.web.ApiExceptions.RuleViolation;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** What the assigned officer may do. Money that needs authority is in the approvals package. */
@Service
class OfficerActions {

    private final ClaimCommands commands;
    private final InfoItems items;
    private final Assessments assessments;
    private final PromiseReader promises;

    OfficerActions(ClaimCommands commands, InfoItems items, Assessments assessments, PromiseReader promises) {
        this.commands = commands;
        this.items = items;
        this.assessments = assessments;
        this.promises = promises;
    }

    @Transactional
    public Claim requestInfo(UUID claimId, CurrentUser user, int version, String reason, List<InfoItems.Asked> asked) {
        Instant at = commands.now();
        Claim after = commands.execute(claimId, user, version, "INFO_REQUESTED", reason, at, c -> {
            ClaimChecks.assignedTo(c, user);
            ClaimChecks.inState(c, UNDER_REVIEW);
            return c.withStatus(INFO_REQUESTED);
        });
        items.ask(claimId, user.id(), asked, at);
        return after;
    }

    /** For a claim that needs no checklist. Answering a checklist has the same effect. */
    public Claim documentsComplete(UUID claimId, CurrentUser user, int version) {
        return commands.execute(claimId, user, version, "DOCUMENTS_COMPLETE", null, c -> {
            ClaimChecks.assignedTo(c, user);
            ClaimChecks.inState(c, UNDER_REVIEW);
            if (documentsAreComplete(c)) {
                throw new RuleViolation("DOCUMENTS_ALREADY_COMPLETE", "The documents were already complete");
            }
            return c;
        });
    }

    @Transactional
    public Claim assess(UUID claimId, CurrentUser user, int version, BigDecimal amount, String reason) {
        Instant at = commands.now();
        Claim after = commands.execute(claimId, user, version, "ASSESSMENT_RECORDED", reason, at, c -> {
            ClaimChecks.assignedTo(c, user);
            ClaimChecks.inState(c, UNDER_REVIEW);
            if (!documentsAreComplete(c)) {
                throw new RuleViolation("DOCUMENTS_NOT_COMPLETE", "Confirm the documents are complete first");
            }
            return c;
        });
        assessments.add(after, amount, reason, user.id(), at);
        return after;
    }

    public Claim updateStatus(UUID claimId, CurrentUser user, int version, String message) {
        return commands.execute(claimId, user, version, "STATUS_UPDATE_RECORDED", message, c -> {
            ClaimChecks.assignedTo(c, user);
            ClaimChecks.inState(c, UNDER_REVIEW, INFO_REQUESTED, PENDING_APPROVAL, OFFERED, ACCEPTED);
            return c;
        });
    }

    public Claim reject(UUID claimId, CurrentUser user, int version, String reason) {
        return commands.execute(claimId, user, version, "CLAIM_REJECTED", reason, c -> {
            ClaimChecks.assignedTo(c, user);
            ClaimChecks.inState(c, UNDER_REVIEW);
            return c.withStatus(REJECTED);
        });
    }

    public Claim pay(UUID claimId, CurrentUser user, int version) {
        return commands.execute(claimId, user, version, "PAYMENT_RECORDED", null, c -> {
            ClaimChecks.assignedTo(c, user);
            ClaimChecks.inState(c, ACCEPTED);
            return c.withStatus(SETTLED);
        });
    }

    /**
     * Complete documents open ASSESS; a new question closes it (CANCELLED, or MISSED if overdue) until the answers
     * arrive and open a new one.
     */
    private boolean documentsAreComplete(Claim c) {
        return promises.shown(c.id()).stream()
                .anyMatch(p -> p.type().equals("ASSESS") && List.of("OPEN", "KEPT", "KEPT_LATE").contains(p.outcome()));
    }
}
