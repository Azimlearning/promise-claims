package com.promise.core.claims;

import com.promise.core.auth.CurrentUser;
import com.promise.core.web.ApiExceptions.RuleViolation;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** What the claimant may do with their own claim. */
@Service
class ClaimantActions {

    private final ClaimCommands commands;
    private final InfoItems items;

    ClaimantActions(ClaimCommands commands, InfoItems items) {
        this.commands = commands;
        this.items = items;
    }

    public Claim withdraw(UUID claimId, CurrentUser user, int version, String reason) {
        return commands.execute(claimId, user, version, "CLAIM_WITHDRAWN", reason, c -> {
            ClaimChecks.inStateForClaimant(c, ClaimStatus.REPORTED, ClaimStatus.UNDER_REVIEW, ClaimStatus.INFO_REQUESTED,
                    ClaimStatus.PENDING_APPROVAL, ClaimStatus.OFFERED);
            return c.withStatus(ClaimStatus.WITHDRAWN);
        });
    }

    /** The claim moves on only when the last item is answered. */
    @Transactional
    public Claim answer(UUID claimId, CurrentUser user, int version, List<InfoItems.Answer> answers) {
        Instant at = commands.now();
        Claim after = commands.execute(claimId, user, version, "INFO_ANSWERED", null, at, c -> {
            ClaimChecks.inStateForClaimant(c, ClaimStatus.INFO_REQUESTED);
            Set<UUID> waiting = items.unanswered(c.id());
            for (InfoItems.Answer a : answers) {
                if (!waiting.remove(a.itemId())) {
                    throw new RuleViolation("ITEM_NOT_WAITING", "One of these items is not waiting for an answer");
                }
            }
            return waiting.isEmpty()
                    ? c.withStatus(ClaimStatus.UNDER_REVIEW).withStageRestarted(at, "All requested information arrived")
                    : c;
        });
        items.answer(claimId, answers, at);
        return after;
    }

    public Claim acceptOffer(UUID claimId, CurrentUser user, int version) {
        return commands.execute(claimId, user, version, "OFFER_ACCEPTED", null, c -> {
            ClaimChecks.inStateForClaimant(c, ClaimStatus.OFFERED);
            return c.withAccepted(c.offeredAmount()).withStatus(ClaimStatus.ACCEPTED);
        });
    }

    public Claim declineOffer(UUID claimId, CurrentUser user, int version, String reason) {
        return commands.execute(claimId, user, version, "OFFER_DECLINED", reason, c -> {
            ClaimChecks.inStateForClaimant(c, ClaimStatus.OFFERED);
            ClaimChecks.reasonGiven(reason);
            return c.withOffer(null).withStatus(ClaimStatus.UNDER_REVIEW);
        });
    }
}
