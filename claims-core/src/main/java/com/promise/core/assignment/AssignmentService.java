package com.promise.core.assignment;

import com.promise.core.assignment.Suggestion.Outcome;
import com.promise.core.auth.CurrentUser;
import com.promise.core.claims.Claim;
import com.promise.core.claims.ClaimCommands;
import com.promise.core.claims.ClaimRepository;
import com.promise.core.claims.ClaimStatus;
import com.promise.core.web.ApiExceptions.Conflict;
import com.promise.core.web.ApiExceptions.NotFound;
import com.promise.core.web.ApiExceptions.RuleViolation;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Who handles a claim. A suggestion is advice: only accepting or reassigning changes the claim. */
@Service
public class AssignmentService {

    static final String ACCEPTED = "ASSIGNMENT_ACCEPTED";
    static final String REASSIGNED = "REASSIGNED";

    private final AssignmentRepository repository;
    private final ClaimRepository claims;
    private final ClaimCommands commands;
    private final Duration suggestionLifetime;

    AssignmentService(AssignmentRepository repository, ClaimRepository claims, ClaimCommands commands,
                      @Value("${promise.assignment.suggestion-ttl}") Duration suggestionLifetime) {
        this.repository = repository;
        this.claims = claims;
        this.commands = commands;
        this.suggestionLifetime = suggestionLifetime;
    }

    /**
     * Makes the first suggestion for a claim. Safe to call any number of times: the claim in the database decides,
     * and a claim that was ever suggested is left to its officers, so an old event cannot start it again.
     */
    @Transactional
    public void suggestFirst(UUID claimId) {
        Optional<ClaimToAssign> claim = repository.lockClaim(claimId).filter(ClaimToAssign::isWaitingForAnOfficer);
        if (claim.isPresent() && !repository.everSuggested(claimId)) {
            suggest(claim.get(), commands.now());
        }
    }

    public Claim accept(UUID claimId, CurrentUser officer, int expectedVersion) {
        Instant at = commands.now();
        return commands.execute(claimId, officer, expectedVersion, ACCEPTED, null, at, claim -> {
            ClaimToAssign current = lock(claimId, expectedVersion);
            requireWaiting(current);
            Optional<Suggestion> live = repository.live(claimId, at);
            if (live.isPresent() && !live.get().officerId().equals(officer.id())) {
                throw new RuleViolation("NOT_SUGGESTED_TO_YOU", "This claim is suggested to another officer");
            }
            requireQualified(current, officer.id(), at);
            return claim.withOfficer(officer.id()).withStatus(ClaimStatus.UNDER_REVIEW);
        });
    }

    /**
     * Declining does not change the claim, so it makes no new version, audit row or event; the suggestion row is
     * its record. expectedVersion must still equal the version of the claim, checked while its row is locked.
     * That refuses an answer about a claim that has since moved on. A second decline of the same suggestion has
     * the same version, and is refused because the suggestion is no longer live.
     */
    @Transactional
    public Claim decline(UUID claimId, CurrentUser officer, int expectedVersion, String reason) {
        claims.findVisible(claimId, officer).orElseThrow(NotFound::new);
        ClaimToAssign current = lock(claimId, expectedVersion);
        requireWaiting(current);
        Instant now = commands.now();
        Suggestion mine = repository.live(claimId, now).filter(s -> s.officerId().equals(officer.id()))
                .orElseThrow(AssignmentService::notSuggestedToYou);
        if (!repository.end(mine, Outcome.DECLINED, officer.id(), reason, now)) {
            throw notSuggestedToYou();
        }
        suggest(current, now);
        return claims.findVisible(claimId, officer).orElseThrow(NotFound::new);
    }

    public Claim reassign(UUID claimId, CurrentUser manager, int expectedVersion, UUID officerId, String reason) {
        Instant at = commands.now();
        return commands.execute(claimId, manager, expectedVersion, REASSIGNED, reason, at, claim -> {
            ClaimToAssign current = lock(claimId, expectedVersion);
            if (claim.status().isClosed()) {
                throw new RuleViolation("CLAIM_CLOSED", "A closed claim cannot be reassigned");
            }
            if (officerId.equals(claim.officerId())) {
                throw new RuleViolation("ALREADY_ASSIGNED", "This officer already handles the claim");
            }
            requireQualified(current, officerId, at);
            Claim moved = claim.withOfficer(officerId);
            return claim.status() == ClaimStatus.REPORTED ? moved.withStatus(ClaimStatus.UNDER_REVIEW) : moved;
        });
    }

    private void suggest(ClaimToAssign claim, Instant now) {
        Set<UUID> declined = repository.declinedBy(claim.id());
        List<OfficerWork> officers = repository.officersIn(claim.market(), now).stream()
                .filter(o -> !declined.contains(o.id())).toList();
        AssignmentScoring.choose(claim, officers)
                .ifPresent(choice -> repository.add(claim.id(), choice, now, now.plus(suggestionLifetime)));
    }

    private ClaimToAssign lock(UUID claimId, int expectedVersion) {
        ClaimToAssign current = repository.lockClaim(claimId).orElseThrow(NotFound::new);
        if (current.version() != expectedVersion) {
            throw new Conflict("This claim changed since you opened it. Reload it and try again.");
        }
        return current;
    }

    private static void requireWaiting(ClaimToAssign claim) {
        if (!claim.isWaitingForAnOfficer()) {
            throw new RuleViolation("NOT_WAITING_FOR_AN_OFFICER", "This claim is not waiting for an officer");
        }
    }

    private void requireQualified(ClaimToAssign claim, UUID officerId, Instant now) {
        // The same answer for someone in another market and someone who does not exist.
        OfficerWork officer = repository.officer(officerId, now).filter(o -> o.market().equals(claim.market()))
                .orElseThrow(() -> new RuleViolation("NOT_QUALIFIED", "Not an officer who can take claims in this market"));
        AssignmentScoring.whyNotQualified(claim, officer).ifPresent(why -> {
            throw new RuleViolation("NOT_QUALIFIED", why);
        });
    }

    private static RuleViolation notSuggestedToYou() {
        return new RuleViolation("NOT_SUGGESTED_TO_YOU", "This claim is not suggested to you");
    }
}
